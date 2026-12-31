package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.model.Order
import com.example.model.QrCodeRecord
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import kotlin.math.min

/**
 * Pure-Kotlin ISO/IEC 18004 QR Code Generator (Byte mode, ECC Level M, Versions 1..10).
 * Produces crisp, scannable QR bitmaps with zero external dependency risk, plus PNG, PDF,
 * PrintManager, CSV export, and UPI dynamic URI utilities.
 */
object QrCodeGenerator {

    private val secureRandom = SecureRandom()

    fun generateSecureToken(length: Int = 20): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789"
        return buildString(length) {
            repeat(length) { append(alphabet[secureRandom.nextInt(alphabet.length)]) }
        }
    }

    fun buildPublicQrUrl(businessId: String, tableId: String?, token: String): String {
        val base = "https://nextgensmartqr.web.app/"
        return if (tableId.isNullOrBlank()) {
            "${base}?b=${enc(businessId)}&tok=${enc(token)}"
        } else {
            "${base}?b=${enc(businessId)}&t=${enc(tableId)}&tok=${enc(token)}"
        }
    }

    fun buildUpiPaymentUri(
        upiId: String,
        businessName: String,
        amount: Double,
        orderNumber: String
    ): String {
        val formattedAmt = String.format(java.util.Locale.US, "%.2f", amount)
        return "upi://pay?pa=${enc(upiId.trim())}&pn=${enc(businessName.take(40))}&am=$formattedAmt&cu=INR&tn=${enc("Order $orderNumber")}"
    }

    private fun enc(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    fun renderQrBitmap(
        content: String,
        sizePx: Int = 720,
        badgeText: String? = null,
        foregroundColor: Int = Color.parseColor("#0F1115"),
        backgroundColor: Int = Color.WHITE,
        accentColor: Int = Color.parseColor("#FACC15")
    ): Bitmap {
        val matrix = encodeMatrix(content)
        val count = matrix.size
        val quietZone = 4
        val totalModules = count + quietZone * 2
        val moduleSize = sizePx.toFloat() / totalModules.toFloat()

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(backgroundColor)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = foregroundColor }
        for (r in 0 until count) {
            for (c in 0 until count) {
                if (matrix[r][c]) {
                    val left = (c + quietZone) * moduleSize
                    val top = (r + quietZone) * moduleSize
                    canvas.drawRect(left, top, left + moduleSize + 0.5f, top + moduleSize + 0.5f, paint)
                }
            }
        }

        if (!badgeText.isNullOrBlank()) {
            val badgeSize = sizePx * 0.22f
            val cx = sizePx / 2f
            val cy = sizePx / 2f
            val rect = RectF(cx - badgeSize / 2f, cy - badgeSize / 2f, cx + badgeSize / 2f, cy + badgeSize / 2f)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = backgroundColor }
            val pad = sizePx * 0.018f
            canvas.drawRoundRect(
                RectF(rect.left - pad, rect.top - pad, rect.right + pad, rect.bottom + pad),
                sizePx * 0.035f, sizePx * 0.035f, borderPaint
            )
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor }
            canvas.drawRoundRect(rect, sizePx * 0.028f, sizePx * 0.028f, bgPaint)
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = foregroundColor
                textSize = badgeSize * 0.44f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val yOffset = (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(badgeText.take(2).uppercase(), cx, cy - yOffset, textPaint)
        }
        return bitmap
    }

    fun shareQrPng(context: Context, qr: QrCodeRecord, businessName: String): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "qr_${qr.tableLabel.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.png")
        val card = renderPrintableCard(qr, businessName)
        FileOutputStream(file).use { out ->
            card.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        shareFile(context, file, "image/png", "Share QR — ${qr.tableLabel}")
    }

    fun exportAndShareQrPdf(context: Context, qr: QrCodeRecord, businessName: String): Result<Unit> = runCatching {
        val file = createQrPdfFile(context, qr, businessName)
        shareFile(context, file, "application/pdf", "QR PDF — ${qr.tableLabel}")
    }

    fun printQrPdf(context: Context, qr: QrCodeRecord, businessName: String): Result<Unit> = runCatching {
        val file = createQrPdfFile(context, qr, businessName)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val jobName = "NextGenQR_${qr.tableLabel}"
        printManager.print(jobName, object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(1)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                FileInputStream(file).use { input ->
                    FileOutputStream(destination.fileDescriptor).use { output ->
                        input.copyTo(output)
                    }
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            }
        }, null)
    }

    fun exportOrdersCsv(context: Context, businessName: String, orders: List<Order>): Result<Unit> = runCatching {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "orders_report_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.appendLine("Order Number,Table,Status,Payment Method,Payment Status,Subtotal,Tax,Total,Notes")
        orders.forEach { o ->
            val safeNotes = o.notes.replace("\"", "\"\"")
            sb.appendLine("${o.orderNumber},\"${o.tableLabel}\",${o.status},${o.paymentMethod},${o.paymentStatus},${o.subtotal},${o.taxAmount},${o.totalAmount},\"$safeNotes\"")
        }
        file.writeText(sb.toString())
        shareFile(context, file, "text/csv", "Sales Report — $businessName")
    }

    private fun renderPrintableCard(qr: QrCodeRecord, businessName: String): Bitmap {
        val width = 900
        val height = 1160
        val card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(card)
        canvas.drawColor(Color.parseColor("#0F1115"))

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FACC15") }
        canvas.drawRoundRect(RectF(40f, 40f, width - 40f, height - 40f), 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        })
        canvas.drawRoundRect(RectF(40f, 40f, width - 40f, 220f), 40f, 40f, headerPaint)
        canvas.drawRect(40f, 160f, width - 40f, 220f, headerPaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1115")
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(businessName.take(26), width / 2f, 130f, brandPaint)

        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1115")
            textSize = 26f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("SCAN TO VIEW MENU & ORDER", width / 2f, 185f, subPaint)

        val initials = businessName.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().toString() }.ifBlank { "NG" }
        val qrBitmap = renderQrBitmap(qr.publicUrl, 660, initials)
        canvas.drawBitmap(qrBitmap, (width - 660) / 2f, 270f, null)

        val tablePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F1115")
            textSize = 52f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(qr.tableLabel, width / 2f, 1005f, tablePaint)

        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#5A6270")
            textSize = 24f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Powered by NEXTGEN SMART QR", width / 2f, 1070f, footerPaint)
        return card
    }

    private fun createQrPdfFile(context: Context, qr: QrCodeRecord, businessName: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "qr_${qr.tableLabel.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.pdf")
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val card = renderPrintableCard(qr, businessName)
        val dest = RectF(60f, 90f, 535f, 702f)
        page.canvas.drawColor(Color.WHITE)
        page.canvas.drawBitmap(card, null, dest, null)
        pdf.finishPage(page)
        FileOutputStream(file).use { out -> pdf.writeTo(out) }
        pdf.close()
        return file
    }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    // ---------- Minimal ISO/IEC 18004 Byte-Mode ECC-M Encoder (Versions 1..10) ----------

    private data class VersionSpec(
        val version: Int,
        val totalCodewords: Int,
        val ecPerBlock: Int,
        val g1Blocks: Int,
        val g1Data: Int,
        val g2Blocks: Int,
        val g2Data: Int,
        val alignment: IntArray
    )

    private val versionSpecs = listOf(
        VersionSpec(1, 26, 10, 1, 16, 0, 0, intArrayOf()),
        VersionSpec(2, 44, 16, 1, 28, 0, 0, intArrayOf(6, 18)),
        VersionSpec(3, 70, 26, 1, 44, 0, 0, intArrayOf(6, 22)),
        VersionSpec(4, 100, 18, 2, 32, 0, 0, intArrayOf(6, 26)),
        VersionSpec(5, 134, 24, 2, 43, 0, 0, intArrayOf(6, 30)),
        VersionSpec(6, 172, 16, 4, 27, 0, 0, intArrayOf(6, 34)),
        VersionSpec(7, 196, 18, 4, 31, 0, 0, intArrayOf(6, 22, 38)),
        VersionSpec(8, 242, 22, 2, 38, 2, 39, intArrayOf(6, 24, 42)),
        VersionSpec(9, 292, 22, 3, 36, 2, 37, intArrayOf(6, 26, 46)),
        VersionSpec(10, 346, 26, 4, 43, 1, 44, intArrayOf(6, 28, 50))
    )

    private val gfExp = IntArray(512)
    private val gfLog = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            gfExp[i] = x
            gfLog[x] = i
            x = x shl 1
            if (x >= 256) x = x xor 0x11d
        }
        for (i in 255 until 512) {
            gfExp[i] = gfExp[i - 255]
        }
    }

    private fun gfMul(a: Int, b: Int): Int {
        if (a == 0 || b == 0) return 0
        return gfExp[gfLog[a] + gfLog[b]]
    }

    private fun reedSolomon(data: IntArray, ecLen: Int): IntArray {
        var gen = intArrayOf(1)
        for (i in 0 until ecLen) {
            val next = IntArray(gen.size + 1)
            val root = gfExp[i]
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
        }
        val res = IntArray(ecLen)
        for (byte in data) {
            val factor = byte xor res[0]
            System.arraycopy(res, 1, res, 0, ecLen - 1)
            res[ecLen - 1] = 0
            for (j in 0 until ecLen) {
                res[j] = res[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return res
    }

    internal fun encodeMatrix(text: String): Array<BooleanArray> {
        val bytes = text.toByteArray(StandardCharsets.UTF_8)
        val spec = versionSpecs.firstOrNull {
            val capacityBytes = (it.g1Blocks * it.g1Data + it.g2Blocks * it.g2Data) - 2
            bytes.size <= capacityBytes
        } ?: versionSpecs.last()

        val totalDataCodewords = spec.g1Blocks * itData(spec) + spec.g2Blocks * spec.g2Data
        val maxBytes = totalDataCodewords - if (spec.version < 10) 2 else 3
        val payload = if (bytes.size > maxBytes) bytes.copyOf(maxBytes) else bytes

        val bits = mutableListOf<Int>()
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) bits.add((value ushr i) and 1)
        }
        appendBits(0b0100, 4) // Byte mode
        appendBits(payload.size, if (spec.version < 10) 8 else 16)
        payload.forEach { appendBits(it.toInt() and 0xFF, 8) }

        val maxBits = totalDataCodewords * 8
        val terminator = min(4, maxBits - bits.size)
        repeat(terminator) { bits.add(0) }
        while (bits.size % 8 != 0) bits.add(0)

        val padBytes = intArrayOf(0xEC, 0x11)
        var padIdx = 0
        while (bits.size < maxBits) {
            appendBits(padBytes[padIdx % 2], 8)
            padIdx++
        }

        val dataCodewords = IntArray(totalDataCodewords) { i ->
            var v = 0
            for (b in 0 until 8) v = (v shl 1) or bits[i * 8 + b]
            v
        }

        val blocks = mutableListOf<IntArray>()
        val ecBlocks = mutableListOf<IntArray>()
        var offset = 0
        repeat(spec.g1Blocks) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.g1Data)
            offset += spec.g1Data
            blocks.add(block)
            ecBlocks.add(reedSolomon(block, spec.ecPerBlock))
        }
        repeat(spec.g2Blocks) {
            val block = dataCodewords.copyOfRange(offset, offset + spec.g2Data)
            offset += spec.g2Data
            blocks.add(block)
            ecBlocks.add(reedSolomon(block, spec.ecPerBlock))
        }

        val streamBits = mutableListOf<Boolean>()
        val maxDataLen = blocks.maxOf { it.size }
        for (i in 0 until maxDataLen) {
            for (block in blocks) {
                if (i < block.size) {
                    val v = block[i]
                    for (b in 7 downTo 0) streamBits.add(((v ushr b) and 1) == 1)
                }
            }
        }
        for (i in 0 until spec.ecPerBlock) {
            for (ec in ecBlocks) {
                val v = ec[i]
                for (b in 7 downTo 0) streamBits.add(((v ushr b) and 1) == 1)
            }
        }

        val size = spec.version * 4 + 17
        val modules = Array(size) { BooleanArray(size) }
        val reserved = Array(size) { BooleanArray(size) }

        fun setFunc(r: Int, c: Int, value: Boolean) {
            if (r in 0 until size && c in 0 until size) {
                modules[r][c] = value
                reserved[r][c] = true
            }
        }

        fun placeFinder(top: Int, left: Int) {
            for (r in -1..7) {
                for (c in -1..7) {
                    val rr = top + r
                    val cc = left + c
                    if (rr !in 0 until size || cc !in 0 until size) continue
                    val dark = r in 0..6 && c in 0..6 && (
                        r == 0 || r == 6 || c == 0 || c == 6 || (r in 2..4 && c in 2..4)
                    )
                    setFunc(rr, cc, dark)
                }
            }
        }

        placeFinder(0, 0)
        placeFinder(0, size - 7)
        placeFinder(size - 7, 0)

        for (i in 8 until size - 8) {
            val dark = (i % 2 == 0)
            setFunc(6, i, dark)
            setFunc(i, 6, dark)
        }

        // Alignment patterns
        val coords = spec.alignment
        for (r in coords) {
            for (c in coords) {
                if ((r == 6 && c == 6) || (r == 6 && c == size - 7) || (r == size - 7 && c == 6)) continue
                for (dr in -2..2) {
                    for (dc in -2..2) {
                        val dark = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                        setFunc(r + dr, c + dc, dark)
                    }
                }
            }
        }

        // Dark module
        setFunc(4 * spec.version + 9, 8, true)

        // Reserve format info
        for (i in 0..8) {
            if (!reserved[8][i]) setFunc(8, i, false)
            if (!reserved[i][8]) setFunc(i, 8, false)
        }
        for (i in 0..7) {
            setFunc(8, size - 1 - i, false)
            setFunc(size - 1 - i, 8, false)
        }
        // Version info (v7..10)
        if (spec.version >= 7) {
            val vBits = computeVersionInfo(spec.version)
            for (i in 0 until 18) {
                val bit = ((vBits ushr i) and 1) == 1
                val a = size - 11 + i % 3
                val b = i / 3
                setFunc(a, b, bit)
                setFunc(b, a, bit)
            }
        }

        // Place data bits in zigzag
        var bitIdx = 0
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col--
            val rows = if (upward) (size - 1 downTo 0) else (0 until size)
            for (r in rows) {
                for (offsetCol in 0..1) {
                    val c = col - offsetCol
                    if (!reserved[r][c]) {
                        val bit = if (bitIdx < streamBits.size) streamBits[bitIdx++] else false
                        // Apply mask 0: (r + c) % 2 == 0
                        modules[r][c] = if ((r + c) % 2 == 0) !bit else bit
                    }
                }
            }
            upward = !upward
            col -= 2
        }

        // Format info for ECC M (00) + mask 0 (000)
        val formatBits = computeFormatInfo(0b00, 0)
        for (i in 0..5) setFunc(8, i, ((formatBits ushr (14 - i)) and 1) == 1)
        setFunc(8, 7, ((formatBits ushr 8) and 1) == 1)
        setFunc(8, 8, ((formatBits ushr 7) and 1) == 1)
        setFunc(7, 8, ((formatBits ushr 6) and 1) == 1)
        for (i in 9..14) setFunc(14 - i, 8, ((formatBits ushr (14 - i)) and 1) == 1)

        for (i in 0..6) setFunc(size - 1 - i, 8, ((formatBits ushr (14 - i)) and 1) == 1)
        for (i in 7..14) setFunc(8, size - 15 + i, ((formatBits ushr (14 - i)) and 1) == 1)

        return modules
    }

    private fun itData(spec: VersionSpec): Int = spec.g1Data

    private fun computeFormatInfo(eccBits: Int, mask: Int): Int {
        val data = (eccBits shl 3) or mask
        var rem = data shl 10
        val poly = 0b10100110111
        for (i in 14 downTo 10) {
            if (((rem ushr i) and 1) == 1) rem = rem xor (poly shl (i - 10))
        }
        return ((data shl 10) or rem) xor 0b101010000010010
    }

    private fun computeVersionInfo(version: Int): Int {
        var rem = version shl 12
        val poly = 0b1111100100101
        for (i in 17 downTo 12) {
            if (((rem ushr i) and 1) == 1) rem = rem xor (poly shl (i - 12))
        }
        return (version shl 12) or rem
    }
}
