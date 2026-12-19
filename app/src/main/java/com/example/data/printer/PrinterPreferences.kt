package com.example.data.printer

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.PairedPrinterDevice
import com.example.data.model.PaperWidth
import com.example.data.model.PrinterConfig

class PrinterPreferences(context: Context) {
    private val prefs: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE,
    )

    fun loadConfig(): PrinterConfig = PrinterConfig(
        selectedName = prefs.getString(KEY_PRINTER_NAME, "") ?: "",
        selectedAddress = prefs.getString(KEY_PRINTER_ADDRESS, "") ?: "",
        paperWidth = PaperWidth.fromMm(prefs.getInt(KEY_PAPER_WIDTH_MM, PaperWidth.MM_58.mm)),
        branchName = prefs.getString(KEY_BRANCH_NAME, DEFAULT_BRANCH_NAME) ?: DEFAULT_BRANCH_NAME,
        branchPhone = prefs.getString(KEY_BRANCH_PHONE, DEFAULT_BRANCH_PHONE) ?: DEFAULT_BRANCH_PHONE,
    )

    fun saveSelectedPrinter(device: PairedPrinterDevice) {
        prefs.edit()
            .putString(KEY_PRINTER_NAME, device.name)
            .putString(KEY_PRINTER_ADDRESS, device.address)
            .apply()
    }

    fun clearSelectedPrinter() {
        prefs.edit()
            .remove(KEY_PRINTER_NAME)
            .remove(KEY_PRINTER_ADDRESS)
            .apply()
    }

    fun savePaperWidth(paperWidth: PaperWidth) {
        prefs.edit()
            .putInt(KEY_PAPER_WIDTH_MM, paperWidth.mm)
            .apply()
    }

    fun saveBranchInfo(branchName: String, branchPhone: String) {
        prefs.edit()
            .putString(KEY_BRANCH_NAME, branchName.trim().ifBlank { DEFAULT_BRANCH_NAME })
            .putString(KEY_BRANCH_PHONE, branchPhone.trim().ifBlank { DEFAULT_BRANCH_PHONE })
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "he_core_printer_prefs"
        private const val KEY_PRINTER_NAME = "printer_name"
        private const val KEY_PRINTER_ADDRESS = "printer_address"
        private const val KEY_PAPER_WIDTH_MM = "paper_width_mm"
        private const val KEY_BRANCH_NAME = "branch_name"
        private const val KEY_BRANCH_PHONE = "branch_phone"
        const val DEFAULT_BRANCH_NAME = "Main Showroom"
        const val DEFAULT_BRANCH_PHONE = "+1 (555) 234-8910"
    }
}
