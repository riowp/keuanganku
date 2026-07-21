package com.rio.keuanganku.ocr

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.Calendar

/**
 * Scan struk belanja secara offline (on-device) menggunakan ML Kit.
 * Mengambil: nama toko, nominal total, dan tanggal dari hasil OCR.
 */
object ReceiptScanner {

    data class Result(
        val store: String,
        val amount: Double?,
        val date: Long?,
        val rawText: String
    )

    fun scan(context: Context, uri: Uri, onResult: (Result?) -> Unit) {
        try {
            val image = InputImage.fromFilePath(context, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    onResult(parse(visionText.text))
                }
                .addOnFailureListener {
                    onResult(null)
                }
        } catch (e: Exception) {
            onResult(null)
        }
    }

    fun parse(text: String): Result {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

        // ---- Nama toko: baris pertama yang mengandung huruf ----
        val store = lines.firstOrNull { line ->
            line.count { it.isLetter() } >= 3 && line.length in 3..40
        } ?: ""

        // ---- Nominal ----
        val numRegex = Regex("""(?:[Rr][Pp]\.?\s*)?\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{2})?|\d{4,10}""")
        fun numbersIn(s: String): List<Double> =
            numRegex.findAll(s).mapNotNull { toNumber(it.value) }.toList()

        var amount: Double? = null
        // Prioritas 1: baris yang mengandung kata TOTAL (bukan subtotal)
        val totalLine = lines.lastOrNull {
            it.contains("total", ignoreCase = true) && !it.contains("sub", ignoreCase = true)
        }
        if (totalLine != null) {
            amount = numbersIn(totalLine).maxOrNull()
            // Angka total kadang berada di baris setelahnya
            if (amount == null) {
                val idx = lines.indexOf(totalLine)
                if (idx in 0 until lines.size - 1) {
                    amount = numbersIn(lines[idx + 1]).maxOrNull()
                }
            }
        }
        // Prioritas 2: angka terbesar di seluruh struk
        if (amount == null) {
            amount = lines.flatMap { numbersIn(it) }.maxOrNull()
        }

        // ---- Tanggal: pola dd/mm/yyyy, dd-mm-yy, dd.mm.yyyy ----
        val dateRegex = Regex("""(\d{1,2})[/\-.](\d{1,2})[/\-.](\d{2,4})""")
        var date: Long? = null
        for (line in lines) {
            val m = dateRegex.find(line) ?: continue
            val d = m.groupValues[1].toIntOrNull() ?: continue
            val mo = m.groupValues[2].toIntOrNull() ?: continue
            var y = m.groupValues[3].toIntOrNull() ?: continue
            if (y < 100) y += 2000
            if (d in 1..31 && mo in 1..12 && y in 2000..2100) {
                val cal = Calendar.getInstance()
                cal.set(y, mo - 1, d, 12, 0, 0)
                cal.set(Calendar.MILLISECOND, 0)
                date = cal.timeInMillis
                break
            }
        }

        return Result(store = store, amount = amount, date = date, rawText = text)
    }

    /** Normalisasi angka format Indonesia: "125.500" → 125500, "1.250.000,00" → 1250000 */
    private fun toNumber(raw: String): Double? {
        var s = raw.replace(Regex("[Rr][Pp]\\.?"), "").replace(" ", "").trim()
        if (s.isEmpty()) return null
        // Buang 2 digit desimal di akhir jika masih ada pemisah ribuan sebelumnya
        val m = Regex("^(.*?)([.,])(\\d{2})$").find(s)
        if (m != null && (m.groupValues[1].contains('.') || m.groupValues[1].contains(','))) {
            s = m.groupValues[1]
        }
        s = s.replace(".", "").replace(",", "")
        val v = s.toDoubleOrNull() ?: return null
        // Abaikan angka terlalu kecil (kode item) atau terlalu besar (nomor struk/barcode)
        return v.takeIf { it in 100.0..1_000_000_000.0 }
    }
}
