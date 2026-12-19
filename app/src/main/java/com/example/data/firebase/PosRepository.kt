package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.model.CartItem
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PosRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google before accessing showroom data.")
        }
        return uid
    }

    fun observeProducts(userId: String): Flow<List<Product>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = COLLECTION_PRODUCTS
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Product::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.name.lowercase(Locale.ROOT) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeInvoices(userId: String): Flow<List<Invoice>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = COLLECTION_INVOICES
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Invoice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun completeSale(
        userId: String,
        branchName: String,
        customerName: String,
        customerPhone: String,
        cartItems: List<CartItem>,
        discount: Double,
        paymentMethod: PaymentMethod,
    ): Result<Invoice> {
        var docPath = COLLECTION_INVOICES
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in account changed. Please retry." }
            require(cartItems.isNotEmpty()) { "Cart is empty." }
            require(cartItems.size <= 100) { "Too many line items in a single invoice." }

            val subtotal = cartItems.sumOf { it.lineTotal }
            val safeDiscount = discount.coerceIn(0.0, subtotal)
            val total = (subtotal - safeDiscount).coerceAtLeast(0.0)
            val cleanBranch = branchName.trim().ifBlank { "Main Showroom" }.take(100)
            val cleanCustomerName = customerName.trim().take(100)
            val cleanCustomerPhone = customerPhone.trim().take(30)

            cartItems.forEach { item ->
                require(item.product.id.isNotBlank()) { "Missing product ID for ${item.product.name}." }
                require(item.qty > 0) { "Invalid quantity for ${item.product.name}." }
                require(item.qty <= item.product.stockQty) {
                    "Insufficient stock for ${item.product.name} (${item.product.stockQty} left)."
                }
            }

            val invoiceNo = generateInvoiceNumber()
            val invoiceRef = db.collection(COLLECTION_INVOICES).document()
            docPath = invoiceRef.path

            val invoiceItems = cartItems.map { cartItem ->
                InvoiceItem(
                    productId = cartItem.product.id,
                    name = cartItem.product.name.take(120),
                    variant = cartItem.product.variant.take(60),
                    sku = cartItem.product.sku.take(50),
                    unitPrice = cartItem.product.unitPrice,
                    qty = cartItem.qty,
                    lineTotal = cartItem.lineTotal,
                )
            }

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("invoiceNo", invoiceNo)
                put("branchName", cleanBranch)
                if (cleanCustomerName.isNotEmpty()) {
                    put("customerName", cleanCustomerName)
                }
                if (cleanCustomerPhone.isNotEmpty()) {
                    put("customerPhone", cleanCustomerPhone)
                }
                put("items", invoiceItems.map { it.toMap() })
                put("subtotal", subtotal)
                put("discount", safeDiscount)
                put("total", total)
                put("paymentMethod", paymentMethod.label)
                put("createdAt", FieldValue.serverTimestamp())
            }

            val batch = db.batch()
            batch.set(invoiceRef, payload)

            cartItems.forEach { cartItem ->
                val productRef = db.collection(COLLECTION_PRODUCTS).document(cartItem.product.id)
                batch.update(
                    productRef,
                    mapOf(
                        "stockQty" to FieldValue.increment(-cartItem.qty.toLong()),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }

            batch.commit().await()

            Result.success(
                Invoice(
                    id = invoiceRef.id,
                    userId = uid,
                    invoiceNo = invoiceNo,
                    branchName = cleanBranch,
                    customerName = cleanCustomerName,
                    customerPhone = cleanCustomerPhone,
                    items = invoiceItems,
                    subtotal = subtotal,
                    discount = safeDiscount,
                    total = total,
                    paymentMethod = paymentMethod.label,
                    createdAt = Timestamp.now(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedSampleProducts(userId: String): Result<Int> {
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in account changed. Please retry." }

            val samples = listOf(
                SeedProduct(
                    docKey = "seed_sealant_1l",
                    name = "HydroSeal PU Sealant",
                    category = "Sealants",
                    variant = "1L Tin",
                    sku = "HE-SEAL-1L",
                    unitPrice = 18.50,
                    stockQty = 45,
                ),
                SeedProduct(
                    docKey = "seed_coating_4l",
                    name = "AquaShield Waterproof Coating",
                    category = "Coatings",
                    variant = "4L Bucket",
                    sku = "HE-COAT-4L",
                    unitPrice = 49.00,
                    stockQty = 32,
                ),
                SeedProduct(
                    docKey = "seed_membrane_roll",
                    name = "Bitumen APP Membrane Roll",
                    category = "Membranes",
                    variant = "1m x 10m (4mm)",
                    sku = "HE-MEM-10M",
                    unitPrice = 74.00,
                    stockQty = 18,
                ),
                SeedProduct(
                    docKey = "seed_primer_5l",
                    name = "GripPrime Bituminous Primer",
                    category = "Primers",
                    variant = "5L Jerrycan",
                    sku = "HE-PRIM-5L",
                    unitPrice = 26.75,
                    stockQty = 28,
                ),
                SeedProduct(
                    docKey = "seed_mortar_20kg",
                    name = "FlexPlug Crystalline Mortar",
                    category = "Repair",
                    variant = "20kg Bag",
                    sku = "HE-MORT-20K",
                    unitPrice = 34.00,
                    stockQty = 24,
                ),
            )

            // Use user-scoped deterministic IDs so re-seeding is clean and multi-user safe
            val batch = db.batch()
            val uidPrefix = uid.take(10).replace(Regex("[^a-zA-Z0-9]"), "")
            var seededCount = 0

            for (item in samples) {
                val docId = "${uidPrefix}_${item.docKey}"
                val docRef = db.collection(COLLECTION_PRODUCTS).document(docId)
                val existingSnap = docRef.get().await()
                if (!existingSnap.exists()) {
                    batch.set(
                        docRef,
                        mapOf(
                            "userId" to uid,
                            "name" to item.name,
                            "category" to item.category,
                            "variant" to item.variant,
                            "sku" to item.sku,
                            "unitPrice" to item.unitPrice,
                            "stockQty" to item.stockQty,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    seededCount++
                }
            }

            if (seededCount > 0) {
                batch.commit().await()
            }
            Result.success(seededCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COLLECTION_PRODUCTS)
            Result.failure(e)
        }
    }

    private fun generateInvoiceNumber(): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val suffix = ((System.currentTimeMillis() / 100) % 9000 + 1000).toInt()
        return "HE-$datePart-$suffix"
    }

    private data class SeedProduct(
        val docKey: String,
        val name: String,
        val category: String,
        val variant: String,
        val sku: String,
        val unitPrice: Double,
        val stockQty: Int,
    )

    companion object {
        const val COLLECTION_PRODUCTS = "products"
        const val COLLECTION_INVOICES = "invoices"
    }
}
