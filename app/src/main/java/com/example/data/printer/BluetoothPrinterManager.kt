package com.example.data.printer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.dantsu.escposprinter.EscPosPrinter
import com.dantsu.escposprinter.connection.bluetooth.BluetoothConnection
import com.example.data.model.Invoice
import com.example.data.model.PairedPrinterDevice
import com.example.data.model.PrinterConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BluetoothPrinterManager(context: Context) {
    private val appContext = context.applicationContext

    private val bluetoothAdapter: BluetoothAdapter?
        get() {
            val manager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            return manager?.adapter
        }

    fun hasRequiredBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.BLUETOOTH_SCAN,
                ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun requiredRuntimePermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            )
        } else {
            emptyArray()
        }
    }

    @SuppressLint("MissingPermission")
    fun listPairedDevices(): Result<List<PairedPrinterDevice>> {
        if (!hasRequiredBluetoothPermissions()) {
            return Result.failure(
                SecurityException("Bluetooth permission is required to view paired printers.")
            )
        }
        val adapter = bluetoothAdapter
            ?: return Result.failure(IllegalStateException("Bluetooth is not supported on this device."))
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth is turned off. Please enable it in Android Settings."))
        }
        return try {
            val devices = adapter.bondedDevices
                ?.map { device ->
                    PairedPrinterDevice(
                        name = device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device",
                        address = device.address,
                    )
                }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
            Result.success(devices)
        } catch (e: SecurityException) {
            Result.failure(SecurityException("Bluetooth permission denied."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to read paired devices."))
        }
    }

    suspend fun printInvoice(
        invoice: Invoice,
        config: PrinterConfig,
        isReprint: Boolean = false,
    ): Result<String> {
        val text = EscPosReceiptFormatter.buildEscPosInvoiceText(
            invoice = invoice,
            config = config,
            isReprint = isReprint,
        )
        return sendEscPosPayload(
            config = config,
            formattedText = text,
            successMessage = if (isReprint) {
                "Reprinted ${invoice.invoiceNo} to ${config.selectedName.ifBlank { "printer" }}"
            } else {
                "Printed ${invoice.invoiceNo} to ${config.selectedName.ifBlank { "printer" }}"
            },
        )
    }

    suspend fun printTestReceipt(config: PrinterConfig): Result<String> {
        val text = EscPosReceiptFormatter.buildEscPosTestReceipt(config)
        return sendEscPosPayload(
            config = config,
            formattedText = text,
            successMessage = "Test receipt sent to ${config.selectedName.ifBlank { "printer" }}",
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun sendEscPosPayload(
        config: PrinterConfig,
        formattedText: String,
        successMessage: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!config.hasPrinter) {
            return@withContext Result.failure(
                IllegalStateException("No printer selected. Configure one in Settings.")
            )
        }
        if (!hasRequiredBluetoothPermissions()) {
            return@withContext Result.failure(
                SecurityException("Bluetooth permission required. Enable it in Settings.")
            )
        }
        val adapter = bluetoothAdapter
            ?: return@withContext Result.failure(
                IllegalStateException("Bluetooth hardware is not available on this device.")
            )
        if (!adapter.isEnabled) {
            return@withContext Result.failure(
                IllegalStateException("Bluetooth is turned off. Turn on Bluetooth and retry.")
            )
        }

        var connection: BluetoothConnection? = null
        try {
            val targetDevice = adapter.bondedDevices
                ?.firstOrNull { it.address.equals(config.selectedAddress, ignoreCase = true) }
                ?: return@withContext Result.failure(
                    IllegalStateException("Printer '${config.selectedName}' is not paired. Re-pair in Android Bluetooth settings.")
                )

            connection = BluetoothConnection(targetDevice)
            connection.connect()

            val printer = EscPosPrinter(
                connection,
                PRINTER_DPI,
                config.paperWidth.widthMmFloat,
                config.paperWidth.charsPerLine,
            )
            printer.printFormattedTextAndCut(formattedText, FEED_DOTS_BEFORE_CUT)
            Result.success(successMessage)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Printer disconnected or unreachable: ${e.localizedMessage ?: "check power and range"}"
                )
            )
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
                // Ignore disconnect cleanup errors
            }
        }
    }

    companion object {
        private const val PRINTER_DPI = 203
        private const val FEED_DOTS_BEFORE_CUT = 20f
    }
}
