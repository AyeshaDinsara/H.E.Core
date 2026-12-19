package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PosDataSource
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.CartItem
import com.example.data.model.Invoice
import com.example.data.model.PairedPrinterDevice
import com.example.data.model.PaperWidth
import com.example.data.model.PaymentMethod
import com.example.data.model.PrinterConfig
import com.example.data.model.Product
import com.example.data.model.UiState
import com.example.data.printer.BluetoothPrinterManager
import com.example.data.printer.PrinterPreferences
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CartUiState(
    val items: List<CartItem> = emptyList(),
    val discountText: String = "",
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val customerName: String = "",
    val customerPhone: String = "",
    val isCheckingOut: Boolean = false,
) {
    val totalQty: Int get() = items.sumOf { it.qty }
    val subtotal: Double get() = items.sumOf { it.lineTotal }
    val discountAmount: Double
        get() = (discountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val total: Double get() = (subtotal - discountAmount).coerceAtLeast(0.0)
}

data class PrinterUiState(
    val config: PrinterConfig = PrinterConfig(),
    val pairedDevices: List<PairedPrinterDevice> = emptyList(),
    val hasBluetoothPermission: Boolean = false,
    val isScanning: Boolean = false,
    val isPrinting: Boolean = false,
    val isSeeding: Boolean = false,
    val lastError: String? = null,
)

class PosViewModel(
    private val dataSource: PosDataSource,
    private val printerPreferences: PrinterPreferences,
    private val printerManager: BluetoothPrinterManager,
) : ViewModel() {

    val isGuestMode: Boolean get() = dataSource.isLocalGuest

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow(CATEGORY_ALL)
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _cartState = MutableStateFlow(CartUiState())
    val cartState: StateFlow<CartUiState> = _cartState.asStateFlow()

    private val _printerState = MutableStateFlow(
        PrinterUiState(
            config = printerPreferences.loadConfig(),
            hasBluetoothPermission = printerManager.hasRequiredBluetoothPermissions(),
        )
    )
    val printerState: StateFlow<PrinterUiState> = _printerState.asStateFlow()

    private val _lastCompletedInvoice = MutableStateFlow<Invoice?>(null)
    val lastCompletedInvoice: StateFlow<Invoice?> = _lastCompletedInvoice.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    // Two-tier Flow error handling: unwrap snapshots() CancellationException down to FirebaseFirestoreException
    val productsState: StateFlow<UiState<List<Product>>> = dataSource.observeProducts()
        .map<List<Product>, UiState<List<Product>>> { products ->
            syncCartWithLatestStock(products)
            UiState.Success(products)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing products", rootError)
            emit(UiState.Error(friendlyFirestoreMessage(rootError, "Failed to load products.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val invoicesState: StateFlow<UiState<List<Invoice>>> = dataSource.observeInvoices()
        .map<List<Invoice>, UiState<List<Invoice>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing invoices", rootError)
            emit(UiState.Error(friendlyFirestoreMessage(rootError, "Failed to load sales history.")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading,
        )

    val categories: StateFlow<List<String>> = productsState
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            listOf(CATEGORY_ALL) + list.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = listOf(CATEGORY_ALL),
        )

    val filteredProducts: StateFlow<List<Product>> = combine(
        productsState,
        searchQuery,
        selectedCategory,
    ) { state, query, category ->
        val products = (state as? UiState.Success)?.data ?: emptyList()
        val trimmed = query.trim().lowercase()
        products.filter { product ->
            val matchesCategory = category == CATEGORY_ALL || product.category.equals(category, ignoreCase = true)
            val matchesQuery = trimmed.isEmpty() ||
                product.name.lowercase().contains(trimmed) ||
                product.sku.lowercase().contains(trimmed) ||
                product.variant.lowercase().contains(trimmed) ||
                product.category.lowercase().contains(trimmed)
            matchesCategory && matchesQuery
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList(),
    )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun addToCart(product: Product) {
        if (product.stockQty <= 0) {
            emitMessage("${product.name} is out of stock.")
            return
        }
        _cartState.update { state ->
            val existing = state.items.firstOrNull { it.product.id == product.id }
            val updatedItems = if (existing == null) {
                state.items + CartItem(product = product, qty = 1)
            } else {
                if (existing.qty >= product.stockQty) {
                    emitMessage("Only ${product.stockQty} in stock for ${product.name}.")
                    return@update state
                }
                state.items.map {
                    if (it.product.id == product.id) it.copy(product = product, qty = it.qty + 1) else it
                }
            }
            state.copy(items = updatedItems)
        }
    }

    fun updateCartItemQty(productId: String, newQty: Int) {
        _cartState.update { state ->
            val target = state.items.firstOrNull { it.product.id == productId } ?: return@update state
            if (newQty <= 0) {
                return@update state.copy(items = state.items.filterNot { it.product.id == productId })
            }
            val clamped = newQty.coerceAtMost(target.product.stockQty)
            if (newQty > target.product.stockQty) {
                emitMessage("Max available stock is ${target.product.stockQty}.")
            }
            state.copy(
                items = state.items.map {
                    if (it.product.id == productId) it.copy(qty = clamped) else it
                }
            )
        }
    }

    fun updateDiscountText(text: String) {
        val sanitized = text.filter { it.isDigit() || it == '.' }
        val dotCount = sanitized.count { it == '.' }
        if (dotCount <= 1) {
            _cartState.update { it.copy(discountText = sanitized.take(10)) }
        }
    }

    fun selectPaymentMethod(method: PaymentMethod) {
        _cartState.update { it.copy(paymentMethod = method) }
    }

    fun updateCustomerName(name: String) {
        _cartState.update { it.copy(customerName = name.take(100)) }
    }

    fun updateCustomerPhone(phone: String) {
        _cartState.update { it.copy(customerPhone = phone.take(30)) }
    }

    fun clearCart() {
        _cartState.value = CartUiState()
    }

    fun dismissCompletedInvoice() {
        _lastCompletedInvoice.value = null
    }

    fun completeSaleAndPrint(onComplete: () -> Unit = {}) {
        val cart = _cartState.value
        if (cart.isCheckingOut) return
        if (cart.items.isEmpty()) {
            emitMessage("Add at least one product to the cart first.")
            return
        }

        val config = _printerState.value.config
        viewModelScope.launch {
            _cartState.update { it.copy(isCheckingOut = true) }
            val saleResult = dataSource.completeSale(
                branchName = config.branchName,
                customerName = cart.customerName,
                customerPhone = cart.customerPhone,
                cartItems = cart.items,
                discount = cart.discountAmount,
                paymentMethod = cart.paymentMethod,
            )

            saleResult.onSuccess { invoice ->
                _cartState.value = CartUiState()
                _lastCompletedInvoice.value = invoice
                onComplete()

                val savedLocation = if (dataSource.isLocalGuest) "locally (Guest)" else "to Firestore"
                if (config.hasPrinter) {
                    _printerState.update { it.copy(isPrinting = true) }
                    val printResult = printerManager.printInvoice(invoice, config, isReprint = false)
                    _printerState.update { it.copy(isPrinting = false) }
                    printResult
                        .onSuccess { msg -> emitMessage("Sale saved $savedLocation (${invoice.invoiceNo}). $msg") }
                        .onFailure { err ->
                            emitMessage("Sale saved $savedLocation (${invoice.invoiceNo}), print failed: ${err.message}")
                        }
                } else {
                    emitMessage("Sale saved $savedLocation (${invoice.invoiceNo}). Set a printer in Settings to auto-print.")
                }
            }.onFailure { err ->
                _cartState.update { it.copy(isCheckingOut = false) }
                emitMessage(friendlyFirestoreMessage(err, "Could not complete sale."))
            }
        }
    }

    fun reprintInvoice(invoice: Invoice) {
        val config = _printerState.value.config
        if (_printerState.value.isPrinting) return
        viewModelScope.launch {
            _printerState.update { it.copy(isPrinting = true) }
            val result = printerManager.printInvoice(invoice, config, isReprint = true)
            _printerState.update { it.copy(isPrinting = false) }
            result
                .onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "Failed to reprint receipt.") }
        }
    }

    fun seedSampleData() {
        if (_printerState.value.isSeeding) return
        viewModelScope.launch {
            _printerState.update { it.copy(isSeeding = true) }
            val result = dataSource.seedSampleProducts()
            _printerState.update { it.copy(isSeeding = false) }
            result
                .onSuccess { count ->
                    val dest = if (dataSource.isLocalGuest) "locally" else "to Firestore"
                    if (count > 0) {
                        emitMessage("Added $count waterproofing sample products $dest.")
                    } else {
                        emitMessage("All 5 sample products are already present.")
                    }
                }
                .onFailure { err ->
                    emitMessage(friendlyFirestoreMessage(err, "Failed to seed sample products."))
                }
        }
    }

    fun onBluetoothPermissionResult(granted: Boolean) {
        _printerState.update {
            it.copy(
                hasBluetoothPermission = granted,
                lastError = if (granted) null else "Bluetooth permission denied. Grant Nearby Devices to scan printers.",
            )
        }
        if (granted) {
            scanPairedDevices()
        } else {
            emitMessage("Bluetooth permission is needed to list paired thermal printers.")
        }
    }

    fun refreshBluetoothPermissionState() {
        val granted = printerManager.hasRequiredBluetoothPermissions()
        _printerState.update { it.copy(hasBluetoothPermission = granted) }
    }

    fun scanPairedDevices() {
        refreshBluetoothPermissionState()
        _printerState.update { it.copy(isScanning = true, lastError = null) }
        val result = printerManager.listPairedDevices()
        result.onSuccess { devices ->
            _printerState.update {
                it.copy(
                    pairedDevices = devices,
                    isScanning = false,
                    lastError = if (devices.isEmpty()) "No paired Bluetooth devices found. Pair your printer in Android Settings first." else null,
                )
            }
            if (devices.isEmpty()) {
                emitMessage("No paired Bluetooth printers found.")
            } else {
                emitMessage("Found ${devices.size} paired Bluetooth device${if (devices.size == 1) "" else "s"}.")
            }
        }.onFailure { err ->
            val msg = err.message ?: "Unable to scan Bluetooth devices."
            _printerState.update { it.copy(isScanning = false, lastError = msg) }
            emitMessage(msg)
        }
    }

    fun selectPrinter(device: PairedPrinterDevice) {
        printerPreferences.saveSelectedPrinter(device)
        _printerState.update {
            it.copy(
                config = it.config.copy(
                    selectedName = device.name,
                    selectedAddress = device.address,
                ),
                lastError = null,
            )
        }
        emitMessage("Saved printer: ${device.name}")
    }

    fun selectPaperWidth(paperWidth: PaperWidth) {
        printerPreferences.savePaperWidth(paperWidth)
        _printerState.update {
            it.copy(config = it.config.copy(paperWidth = paperWidth))
        }
    }

    fun saveBranchInfo(branchName: String, branchPhone: String) {
        printerPreferences.saveBranchInfo(branchName, branchPhone)
        val updated = printerPreferences.loadConfig()
        _printerState.update { it.copy(config = updated) }
        emitMessage("Branch receipt header saved.")
    }

    fun runTestPrint() {
        val config = _printerState.value.config
        if (_printerState.value.isPrinting) return
        viewModelScope.launch {
            _printerState.update { it.copy(isPrinting = true) }
            val result = printerManager.printTestReceipt(config)
            _printerState.update { it.copy(isPrinting = false) }
            result
                .onSuccess { emitMessage(it) }
                .onFailure { emitMessage(it.message ?: "Test print failed.") }
        }
    }

    private fun syncCartWithLatestStock(latestProducts: List<Product>) {
        val byId = latestProducts.associateBy { it.id }
        _cartState.update { state ->
            if (state.items.isEmpty()) return@update state
            val refreshed = state.items.mapNotNull { cartItem ->
                val latest = byId[cartItem.product.id] ?: return@mapNotNull null
                if (latest.stockQty <= 0) null
                else cartItem.copy(product = latest, qty = cartItem.qty.coerceAtMost(latest.stockQty))
            }
            if (refreshed == state.items) state else state.copy(items = refreshed)
        }
    }

    private fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    companion object {
        const val CATEGORY_ALL = "All"
        private const val TAG = "PosViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
