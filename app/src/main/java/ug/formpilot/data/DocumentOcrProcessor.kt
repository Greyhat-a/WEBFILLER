package ug.formpilot.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.io.FileOutputStream

class DocumentOcrProcessor(context: Context) {
    private val cacheDirectory = File(context.cacheDir, "document-ocr").apply { mkdirs() }

    fun process(bytes: ByteArray, mimeType: String): String =
        if (mimeType == PDF_MIME_TYPE) processPdf(bytes) else processImage(bytes)

    private fun processImage(bytes: ByteArray): String {
        require(bytes.isNotEmpty()) { "The selected image is empty." }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "The selected image could not be decoded."
        }
        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
        ) {
            sampleSize *= 2
        }
        val bitmap = requireNotNull(
            BitmapFactory.decodeByteArray(
                bytes,
                0,
                bytes.size,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            )
        ) { "The selected image could not be decoded." }
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            Tasks.await(recognizer.process(InputImage.fromBitmap(bitmap, 0))).text
        } finally {
            recognizer.close()
            bitmap.recycle()
        }
    }

    private fun processPdf(bytes: ByteArray): String {
        require(bytes.isNotEmpty()) { "The selected PDF is empty." }
        val temporary = File.createTempFile("ocr-", ".pdf", cacheDirectory)
        try {
            FileOutputStream(temporary).use { it.write(bytes) }
            val descriptor = ParcelFileDescriptor.open(temporary, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor.use { parcelFileDescriptor ->
                PdfRenderer(parcelFileDescriptor).use { renderer ->
                    require(renderer.pageCount in 1..MAX_PDF_PAGES) {
                        "PDFs must contain between 1 and $MAX_PDF_PAGES pages for OCR."
                    }
                    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                    return try {
                        buildString {
                            for (pageIndex in 0 until renderer.pageCount) {
                                renderer.openPage(pageIndex).use { page ->
                                    val scale = minOf(
                                        1f,
                                        MAX_RENDER_DIMENSION.toFloat() / maxOf(page.width, page.height)
                                    )
                                    val bitmap = Bitmap.createBitmap(
                                        (page.width * scale).toInt().coerceAtLeast(1),
                                        (page.height * scale).toInt().coerceAtLeast(1),
                                        Bitmap.Config.ARGB_8888
                                    )
                                    try {
                                        val matrix = Matrix().apply { setScale(scale, scale) }
                                        page.render(
                                            bitmap,
                                            null,
                                            matrix,
                                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                                        )
                                        val text = Tasks.await(
                                            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                                        ).text
                                        if (text.isNotBlank()) {
                                            if (isNotEmpty()) append("\n\n")
                                            append("[Page ${pageIndex + 1}]\n")
                                            append(text)
                                        }
                                    } finally {
                                        bitmap.recycle()
                                    }
                                }
                            }
                        }
                    } finally {
                        recognizer.close()
                    }
                }
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    private companion object {
        const val PDF_MIME_TYPE = "application/pdf"
        const val MAX_PDF_PAGES = 30
        const val MAX_RENDER_DIMENSION = 1800
        const val MAX_IMAGE_DIMENSION = 3000
    }
}
