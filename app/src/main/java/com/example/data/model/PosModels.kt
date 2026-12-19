package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "",
    val variant: String = "",
    val sku: String = "",
    val unitPrice: Double = 0.0,
    val stockQty: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class InvoiceItem(
    val productId: String = "",
    val name: String = "",
    val variant: String = "",
    val sku: String = "",
    val unitPrice: Double = 0.0,
    val qty: Int = 0,
    val lineTotal: Double = 0.0,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "productId" to productId,
        "name" to name,
        "variant" to variant,
        "sku" to sku,
        "unitPrice" to unitPrice,
        "qty" to qty,
        "lineTotal" to lineTotal,
    )
}

@Keep
@IgnoreExtraProperties
data class Invoice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val invoiceNo: String = "",
    val branchName: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val items: List<InvoiceItem> = emptyList(),
    val subtotal: Double = 0.0,
    val discount: Double = 0.0,
    val total: Double = 0.0,
    val paymentMethod: String = PaymentMethod.CASH.label,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class CartItem(
    val product: Product,
    val qty: Int,
) {
    val lineTotal: Double get() = product.unitPrice * qty
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    CARD("Card"),
    BANK_TRANSFER("Bank Transfer");

    companion object {
        fun fromLabel(raw: String): PaymentMethod =
            entries.firstOrNull { it.label.equals(raw, ignoreCase = true) } ?: CASH
    }
}

enum class PaperWidth(
    val mm: Int,
    val charsPerLine: Int,
    val widthMmFloat: Float,
    val label: String,
) {
    MM_58(mm = 58, charsPerLine = 32, widthMmFloat = 48f, label = "58mm (32 chars/line)"),
    MM_80(mm = 80, charsPerLine = 48, widthMmFloat = 72f, label = "80mm (48 chars/line)");

    companion object {
        fun fromMm(mm: Int): PaperWidth = entries.firstOrNull { it.mm == mm } ?: MM_58
    }
}

data class PairedPrinterDevice(
    val name: String,
    val address: String,
)

data class PrinterConfig(
    val selectedName: String = "",
    val selectedAddress: String = "",
    val paperWidth: PaperWidth = PaperWidth.MM_58,
    val branchName: String = "Main Showroom",
    val branchPhone: String = "+1 (555) 234-8910",
) {
    val hasPrinter: Boolean get() = selectedAddress.isNotBlank()
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
