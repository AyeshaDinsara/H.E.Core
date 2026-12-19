package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.data.PosDataSource
import com.example.data.model.CartItem
import com.example.data.model.Invoice
import com.example.data.model.InvoiceItem
import com.example.data.model.PaymentMethod
import com.example.data.model.Product
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Lightweight on-device POS store for Guest Mode (no Gmail login required).
 * Persists guest products and invoices locally via SharedPreferences + org.json
 * without touching Cloud Firestore or anonymous auth.
 */
class GuestLocalStore(context: Context) : PosDataSource {
    override val isLocalGuest: Boolean = true

    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    private val mutex = Mutex()
    private val _products = MutableStateFlow(loadOrInitProducts())
    private val _invoices = MutableStateFlow(loadInvoices())

    override fun observeProducts(): Flow<List<Product>> = _products.asStateFlow()

    override fun observeInvoices(): Flow<List<Invoice>> = _invoices.asStateFlow()

    override suspend fun completeSale(
        branchName: String,
        customerName: String,
        customerPhone: String,
        cartItems: List<CartItem>,
        discount: Double,
        paymentMethod: PaymentMethod,
    ): Result<Invoice> = mutex.withLock {
        try {
            require(cartItems.isNotEmpty()) { "Cart is empty." }

            val currentProducts = _products.value.toMutableList()
            cartItems.forEach { cartItem ->
                val prod = currentProducts.firstOrNull { it.id == cartItem.product.id }
                    ?: error("${cartItem.product.name} is no longer available.")
                require(cartItem.qty > 0) { "Invalid quantity for ${prod.name}." }
                require(cartItem.qty <= prod.stockQty) {
                    "Insufficient stock for ${prod.name} (${prod.stockQty} left)."
                }
            }

            // Decrement stock locally
            val updatedProducts = currentProducts.map { prod ->
                val soldQty = cartItems.firstOrNull { it.product.id == prod.id }?.qty ?: 0
                if (soldQty > 0) {
                    prod.copy(
                        stockQty = (prod.stockQty - soldQty).coerceAtLeast(0),
                        updatedAt = Timestamp.now(),
                    )
                } else {
                    prod
                }
            }.sortedBy { it.name.lowercase(Locale.ROOT) }

            val subtotal = cartItems.sumOf { it.lineTotal }
            val safeDiscount = discount.coerceIn(0.0, subtotal)
            val total = (subtotal - safeDiscount).coerceAtLeast(0.0)
            val invoice = Invoice(
                id = "guest_inv_${UUID.randomUUID().toString().take(8)}",
                userId = GUEST_USER_ID,
                invoiceNo = generateInvoiceNumber(),
                branchName = branchName.trim().ifBlank { "Main Showroom" },
                customerName = customerName.trim(),
                customerPhone = customerPhone.trim(),
                items = cartItems.map { item ->
                    InvoiceItem(
                        productId = item.product.id,
                        name = item.product.name,
                        variant = item.product.variant,
                        sku = item.product.sku,
                        unitPrice = item.product.unitPrice,
                        qty = item.qty,
                        lineTotal = item.lineTotal,
                    )
                },
                subtotal = subtotal,
                discount = safeDiscount,
                total = total,
                paymentMethod = paymentMethod.label,
                createdAt = Timestamp.now(),
            )

            val updatedInvoices = listOf(invoice) + _invoices.value
            saveProducts(updatedProducts)
            saveInvoices(updatedInvoices)
            _products.value = updatedProducts
            _invoices.value = updatedInvoices

            Result.success(invoice)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun seedSampleProducts(): Result<Int> = mutex.withLock {
        try {
            val current = _products.value.toMutableList()
            val existingIds = current.map { it.id }.toSet()
            var added = 0
            defaultSampleProducts().forEach { sample ->
                if (sample.id !in existingIds) {
                    current.add(sample)
                    added++
                }
            }
            if (added > 0) {
                val sorted = current.sortedBy { it.name.lowercase(Locale.ROOT) }
                saveProducts(sorted)
                _products.value = sorted
            }
            Result.success(added)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun loadOrInitProducts(): List<Product> {
        val raw = prefs.getString(KEY_PRODUCTS_JSON, null)
        if (raw.isNullOrBlank()) {
            val seeded = defaultSampleProducts().sortedBy { it.name.lowercase(Locale.ROOT) }
            saveProducts(seeded)
            return seeded
        }
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        Product(
                            id = obj.optString("id"),
                            userId = GUEST_USER_ID,
                            name = obj.optString("name"),
                            category = obj.optString("category"),
                            variant = obj.optString("variant"),
                            sku = obj.optString("sku"),
                            unitPrice = obj.optDouble("unitPrice", 0.0),
                            stockQty = obj.optInt("stockQty", 0),
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                            updatedAt = Timestamp(Date(obj.optLong("updatedAtMs", System.currentTimeMillis()))),
                        )
                    )
                }
            }.sortedBy { it.name.lowercase(Locale.ROOT) }
        } catch (_: Exception) {
            defaultSampleProducts().sortedBy { it.name.lowercase(Locale.ROOT) }
        }
    }

    private fun loadInvoices(): List<Invoice> {
        val raw = prefs.getString(KEY_INVOICES_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                    val items = buildList {
                        for (j in 0 until itemsArr.length()) {
                            val itemObj = itemsArr.getJSONObject(j)
                            add(
                                InvoiceItem(
                                    productId = itemObj.optString("productId"),
                                    name = itemObj.optString("name"),
                                    variant = itemObj.optString("variant"),
                                    sku = itemObj.optString("sku"),
                                    unitPrice = itemObj.optDouble("unitPrice", 0.0),
                                    qty = itemObj.optInt("qty", 0),
                                    lineTotal = itemObj.optDouble("lineTotal", 0.0),
                                )
                            )
                        }
                    }
                    add(
                        Invoice(
                            id = obj.optString("id"),
                            userId = GUEST_USER_ID,
                            invoiceNo = obj.optString("invoiceNo"),
                            branchName = obj.optString("branchName"),
                            customerName = obj.optString("customerName"),
                            customerPhone = obj.optString("customerPhone"),
                            items = items,
                            subtotal = obj.optDouble("subtotal", 0.0),
                            discount = obj.optDouble("discount", 0.0),
                            total = obj.optDouble("total", 0.0),
                            paymentMethod = obj.optString("paymentMethod", PaymentMethod.CASH.label),
                            createdAt = Timestamp(Date(obj.optLong("createdAtMs", System.currentTimeMillis()))),
                        )
                    )
                }
            }.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveProducts(products: List<Product>) {
        val arr = JSONArray()
        products.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("category", p.category)
                    put("variant", p.variant)
                    put("sku", p.sku)
                    put("unitPrice", p.unitPrice)
                    put("stockQty", p.stockQty)
                    put("createdAtMs", p.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedAtMs", p.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_PRODUCTS_JSON, arr.toString()).apply()
    }

    private fun saveInvoices(invoices: List<Invoice>) {
        val arr = JSONArray()
        invoices.forEach { inv ->
            val itemsArr = JSONArray()
            inv.items.forEach { item ->
                itemsArr.put(
                    JSONObject().apply {
                        put("productId", item.productId)
                        put("name", item.name)
                        put("variant", item.variant)
                        put("sku", item.sku)
                        put("unitPrice", item.unitPrice)
                        put("qty", item.qty)
                        put("lineTotal", item.lineTotal)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", inv.id)
                    put("invoiceNo", inv.invoiceNo)
                    put("branchName", inv.branchName)
                    put("customerName", inv.customerName)
                    put("customerPhone", inv.customerPhone)
                    put("items", itemsArr)
                    put("subtotal", inv.subtotal)
                    put("discount", inv.discount)
                    put("total", inv.total)
                    put("paymentMethod", inv.paymentMethod)
                    put("createdAtMs", inv.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        prefs.edit().putString(KEY_INVOICES_JSON, arr.toString()).apply()
    }

    private fun defaultSampleProducts(): List<Product> {
        val now = Timestamp.now()
        return listOf(
            Product(
                id = "guest_sealant_1l",
                userId = GUEST_USER_ID,
                name = "HydroSeal PU Sealant",
                category = "Sealants",
                variant = "1L Tin",
                sku = "HE-SEAL-1L",
                unitPrice = 18.50,
                stockQty = 45,
                createdAt = now,
                updatedAt = now,
            ),
            Product(
                id = "guest_coating_4l",
                userId = GUEST_USER_ID,
                name = "AquaShield Waterproof Coating",
                category = "Coatings",
                variant = "4L Bucket",
                sku = "HE-COAT-4L",
                unitPrice = 49.00,
                stockQty = 32,
                createdAt = now,
                updatedAt = now,
            ),
            Product(
                id = "guest_membrane_roll",
                userId = GUEST_USER_ID,
                name = "Bitumen APP Membrane Roll",
                category = "Membranes",
                variant = "1m x 10m (4mm)",
                sku = "HE-MEM-10M",
                unitPrice = 74.00,
                stockQty = 18,
                createdAt = now,
                updatedAt = now,
            ),
            Product(
                id = "guest_primer_5l",
                userId = GUEST_USER_ID,
                name = "GripPrime Bituminous Primer",
                category = "Primers",
                variant = "5L Jerrycan",
                sku = "HE-PRIM-5L",
                unitPrice = 26.75,
                stockQty = 28,
                createdAt = now,
                updatedAt = now,
            ),
            Product(
                id = "guest_mortar_20kg",
                userId = GUEST_USER_ID,
                name = "FlexPlug Crystalline Mortar",
                category = "Repair",
                variant = "20kg Bag",
                sku = "HE-MORT-20K",
                unitPrice = 34.00,
                stockQty = 24,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    private fun generateInvoiceNumber(): String {
        val datePart = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val suffix = ((System.currentTimeMillis() / 100) % 9000 + 1000).toInt()
        return "HE-G$datePart-$suffix"
    }

    companion object {
        private const val PREFS_NAME = "he_core_guest_pos_store"
        private const val KEY_PRODUCTS_JSON = "guest_products_json"
        private const val KEY_INVOICES_JSON = "guest_invoices_json"
        const val GUEST_USER_ID = "guest_local"
    }
}
