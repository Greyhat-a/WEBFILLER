package ug.formpilot.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import ug.formpilot.security.SecureVault
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class StoredDocument(
    val id: String,
    val displayName: String,
    val mimeType: String
)

class EncryptedDocumentStore(
    context: Context,
    private val vault: SecureVault
) {
    private val directory = File(context.filesDir, "protected_documents").apply { mkdirs() }
    private val contentResolver = context.contentResolver

    fun import(uri: Uri): StoredDocument {
        val metadata = queryMetadata(uri)
        val input = requireNotNull(contentResolver.openInputStream(uri)) {
            "The selected document could not be opened."
        }
        val bytes = input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(BUFFER_SIZE)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_DOCUMENT_BYTES) { "The selected document exceeds the 20 MB limit." }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
        require(bytes.isNotEmpty()) { "The selected document is empty." }
        val sealed = vault.encrypt(bytes)
        val id = UUID.randomUUID().toString()
        val output = File(directory, "$id.bin")
        val temporary = File(directory, "$id.tmp")
        try {
            temporary.outputStream().use { stream ->
                stream.write(sealed.iv.size)
                stream.write(sealed.iv)
                stream.write(sealed.ciphertext)
                stream.flush()
            }
            check(temporary.renameTo(output)) { "The encrypted document could not be stored." }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
        return StoredDocument(id, metadata.first, metadata.second)
    }

    fun read(id: String): ByteArray {
        require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Invalid document reference." }
        val bytes = File(directory, "$id.bin").readBytes()
        require(bytes.isNotEmpty()) { "The stored document is empty." }
        val ivLength = bytes[0].toInt() and 0xff
        require(ivLength == 12 && bytes.size > ivLength + 1) { "Invalid stored document." }
        return vault.decrypt(
            bytes.copyOfRange(1, ivLength + 1),
            bytes.copyOfRange(ivLength + 1, bytes.size)
        )
    }

    fun delete(id: String) {
        require(id.matches(Regex("[0-9a-fA-F-]{36}"))) { "Invalid document reference." }
        val file = File(directory, "$id.bin")
        if (file.exists() && !file.delete()) {
            throw IllegalStateException("The selected document could not be securely removed.")
        }
    }

    fun deleteAll() {
        directory.listFiles()?.forEach { file ->
            if (file.isFile && !file.delete()) {
                throw IllegalStateException("A protected document could not be removed.")
            }
        }
    }

    private fun queryMetadata(uri: Uri): Pair<String, String> {
        val displayName = contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
            } else {
                null
            }
        }?.takeIf(String::isNotBlank) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Document"
        val mimeType = contentResolver.getType(uri) ?: when {
            displayName.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            else -> "image/*"
        }
        require(mimeType == "application/pdf" || mimeType.startsWith("image/")) {
            "Choose an image or PDF document."
        }
        return displayName to mimeType
    }

    private companion object {
        const val BUFFER_SIZE = 8 * 1024
        const val MAX_DOCUMENT_BYTES = 20 * 1024 * 1024
    }
}
