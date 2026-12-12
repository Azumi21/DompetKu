package com.example

import com.example.data.model.DebtRecord
import com.example.data.model.DebtType
import com.example.data.model.FinanceTransaction
import com.example.data.model.FormatUtils
import com.example.data.model.Profile
import com.example.data.model.TransactionType
import com.example.data.model.Wallet
import com.example.data.model.WalletType
import com.example.export.ReportExportBundle
import com.example.export.ReportExporter
import com.example.security.CryptoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class DompetKuUnitTest {

    @Test
    fun pinHashing_verifiesDefaultAndRejectsWrongPin() {
        val crypto = CryptoManager()
        val salt = crypto.generateSalt()
        val hash = crypto.hashPin(CryptoManager.DEFAULT_PIN, salt)

        assertTrue(crypto.verifyPin("123456", salt, hash))
        assertFalse(crypto.verifyPin("654321", salt, hash))
        assertNotEquals("123456", hash)
    }

    @Test
    fun aesEncryption_roundTripsSensitiveText() {
        val crypto = CryptoManager()
        val plain = "No Rek 8880001234 - Rahasia DompetKu"
        val encrypted = crypto.encrypt(plain)

        assertTrue(encrypted.startsWith("ENC1:"))
        assertNotEquals(plain, encrypted)
        assertEquals(plain, crypto.decrypt(encrypted))
    }

    @Test
    fun formatUtils_formatsRupiahAndMasksAccountNumbers() {
        assertEquals("Rp •••••••", FormatUtils.formatRupiah(1_500_000L, hide = true))
        assertEquals("•••• 1234", FormatUtils.maskAccountNumber("8880001234"))
    }

    @Test
    fun excelExport_producesValidMultiSheetXlsxZip() {
        val out = ByteArrayOutputStream()
        val bundle = ReportExportBundle(
            profile = Profile(1L, "Utama", null, "", true, 0xFF0E7C5BL, 0L),
            periodLabel = "Bulan Ini",
            wallets = listOf(Wallet(1L, 1L, "BCA", WalletType.BANK, 2_500_000L, "1234", "", 0xFF0E7C5BL, 0L)),
            transactions = listOf(
                FinanceTransaction(1L, 1L, TransactionType.INCOME, 500_000L, 0L, "Gaji", 1L, null, 1_700_000_000_000L, "Bonus")
            ),
            debts = listOf(
                DebtRecord(1L, 1L, DebtType.PIUTANG, "Budi", "0812", 100_000L, 0L, 1_710_000_000_000L, "", false)
            )
        )

        ReportExporter.writeExcelXlsx(out, bundle)
        val entries = mutableListOf<String>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries.add(entry.name)
                entry = zip.nextEntry
            }
        }

        assertTrue(entries.contains("[Content_Types].xml"))
        assertTrue(entries.contains("xl/workbook.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet1.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet2.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet3.xml"))
        assertTrue(entries.contains("xl/worksheets/sheet4.xml"))
    }
}
