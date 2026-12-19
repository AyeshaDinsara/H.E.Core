package com.example.data.printer

import com.example.data.model.Invoice
import com.example.data.model.PaperWidth
import com.example.data.model.PrinterConfig
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object EscPosReceiptFormatter {
    private val currencyFormat = DecimalFormat("#,##0.00")
    private val dateFormat = SimpleDateFormat("dd MMM yyyy  HH:mm", Locale.US)

    fun formatCurrency(amount: Double): String = "$${currencyFormat.format(amount)}"

    fun formatDate(date: Date): String = dateFormat.format(date)

    /**
     * Builds ESC/POS tagged text compatible with DantSu's ESCPOS-ThermalPrinter-Android.
     */
    fun buildEscPosInvoiceText(
        invoice: Invoice,
        config: PrinterConfig,
        isReprint: Boolean = false,
    ): String {
        val cols = config.paperWidth.charsPerLine
        val divider = "-".repeat(cols)
        val doubleDivider = "=".repeat(cols)
        val dateStr = formatDate(invoice.createdAt?.toDate() ?: Date())
        val branch = invoice.branchName.ifBlank { config.branchName }

        return buildString {
            appendLine("[C]<b><font size='normal'>H.E. ENGINEERING</font></b>")
            appendLine("[C]${sanitize(branch)}")
            if (config.branchPhone.isNotBlank()) {
                appendLine("[C]Tel: ${sanitize(config.branchPhone)}")
            }
            if (isReprint) {
                appendLine("[C]<b>*** REPRINT COPY ***</b>")
            }
            appendLine("[L]$doubleDivider")
            appendLine("[L]Invoice: ${sanitize(invoice.invoiceNo)}")
            appendLine("[L]Date: $dateStr")
            if (invoice.customerName.isNotBlank()) {
                appendLine("[L]Customer: ${sanitize(invoice.customerName)}")
            }
            if (invoice.customerPhone.isNotBlank()) {
                appendLine("[L]Phone: ${sanitize(invoice.customerPhone)}")
            }
            appendLine("[L]$divider")

            for (item in invoice.items) {
                val title = if (item.variant.isNotBlank()) {
                    "${item.name} (${item.variant})"
                } else {
                    item.name
                }
                appendLine("[L]<b>${sanitize(title)}</b>")
                val qtyLine = "${item.qty} x ${formatCurrency(item.unitPrice)}"
                val lineTotal = formatCurrency(item.lineTotal)
                appendLine("[L]$qtyLine[R]$lineTotal")
            }

            appendLine("[L]$divider")
            appendLine("[L]Subtotal[R]${formatCurrency(invoice.subtotal)}")
            if (invoice.discount > 0.0) {
                appendLine("[L]Discount[R]-${formatCurrency(invoice.discount)}")
            }
            appendLine("[L]$doubleDivider")
            appendLine("[L]<b><font size='tall'>TOTAL</font></b>[R]<b><font size='tall'>${formatCurrency(invoice.total)}</font></b>")
            appendLine("[L]$divider")
            appendLine("[L]Payment[R]${sanitize(invoice.paymentMethod)}")
            appendLine("[L]")
            appendLine("[C]Thank you for your business!")
            appendLine("[C]Waterproofing Specialists")
            appendLine("[L]")
        }
    }

    /**
     * Builds ESC/POS tagged text for a printer Test Print.
     */
    fun buildEscPosTestReceipt(config: PrinterConfig): String {
        val cols = config.paperWidth.charsPerLine
        val divider = "-".repeat(cols)
        val doubleDivider = "=".repeat(cols)
        val dateStr = formatDate(Date())

        return buildString {
            appendLine("[C]<b><font size='normal'>H.E. ENGINEERING</font></b>")
            appendLine("[C]${sanitize(config.branchName)}")
            if (config.branchPhone.isNotBlank()) {
                appendLine("[C]Tel: ${sanitize(config.branchPhone)}")
            }
            appendLine("[L]$doubleDivider")
            appendLine("[C]<b>PRINTER TEST RECEIPT</b>")
            appendLine("[L]$divider")
            appendLine("[L]Paper[R]${config.paperWidth.mm}mm ($cols cols)")
            appendLine("[L]Device[R]${sanitize(config.selectedName.take(18))}")
            appendLine("[L]Time[R]$dateStr")
            appendLine("[L]$divider")
            appendLine("[L]1234567890".repeat(cols / 10) + "1234567890".take(cols % 10))
            appendLine("[L]$doubleDivider")
            appendLine("[C]Thank you for your business!")
            appendLine("[L]")
        }
    }

    /**
     * Renders exact fixed-width monospaced preview matching the selected thermal roll width.
     */
    fun buildPlainTextPreview(
        invoice: Invoice,
        config: PrinterConfig,
        isReprint: Boolean = false,
    ): String {
        val cols = config.paperWidth.charsPerLine
        val divider = "-".repeat(cols)
        val doubleDivider = "=".repeat(cols)
        val dateStr = formatDate(invoice.createdAt?.toDate() ?: Date())
        val branch = invoice.branchName.ifBlank { config.branchName }

        return buildString {
            appendLine(center("H.E. ENGINEERING", cols))
            appendLine(center(branch, cols))
            if (config.branchPhone.isNotBlank()) {
                appendLine(center("Tel: ${config.branchPhone}", cols))
            }
            if (isReprint) {
                appendLine(center("*** REPRINT COPY ***", cols))
            }
            appendLine(doubleDivider)
            appendLine("Invoice: ${invoice.invoiceNo}".take(cols))
            appendLine("Date: $dateStr".take(cols))
            if (invoice.customerName.isNotBlank()) {
                appendLine("Customer: ${invoice.customerName}".take(cols))
            }
            if (invoice.customerPhone.isNotBlank()) {
                appendLine("Phone: ${invoice.customerPhone}".take(cols))
            }
            appendLine(divider)

            for (item in invoice.items) {
                val title = if (item.variant.isNotBlank()) {
                    "${item.name} (${item.variant})"
                } else {
                    item.name
                }
                appendLine(wrapLine(title, cols))
                val left = "${item.qty} x ${formatCurrency(item.unitPrice)}"
                val right = formatCurrency(item.lineTotal)
                appendLine(justify(left, right, cols))
            }

            appendLine(divider)
            appendLine(justify("Subtotal", formatCurrency(invoice.subtotal), cols))
            if (invoice.discount > 0.0) {
                appendLine(justify("Discount", "-${formatCurrency(invoice.discount)}", cols))
            }
            appendLine(doubleDivider)
            appendLine(justify("TOTAL", formatCurrency(invoice.total), cols))
            appendLine(divider)
            appendLine(justify("Payment", invoice.paymentMethod, cols))
            appendLine()
            appendLine(center("Thank you for your business!", cols))
        }.trimEnd()
    }

    private fun center(text: String, width: Int): String {
        val clipped = text.take(width)
        val pad = ((width - clipped.length) / 2).coerceAtLeast(0)
        return " ".repeat(pad) + clipped
    }

    private fun justify(left: String, right: String, width: Int): String {
        val space = width - left.length - right.length
        return if (space >= 1) {
            left + " ".repeat(space) + right
        } else {
            val maxLeft = (width - right.length - 1).coerceAtLeast(1)
            left.take(maxLeft) + " " + right
        }
    }

    private fun wrapLine(text: String, width: Int): String {
        if (text.length <= width) return text
        return text.chunked(width).joinToString("\n")
    }

    private fun sanitize(text: String): String =
        text.replace("[", "(").replace("]", ")")
}
