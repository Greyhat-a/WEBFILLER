package ug.formpilot.data

import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import ug.formpilot.security.SecureVault

class BeneficiaryRepository(
    private val dao: BeneficiaryDao,
    private val vault: SecureVault,
    private val documents: EncryptedDocumentStore
) {
    suspend fun getAll(): List<BeneficiaryRecord> =
        dao.getAll().map { row ->
            val clearText = vault.decrypt(row.iv, row.encryptedPayload).toString(Charsets.UTF_8)
            decode(clearText)
        }

    suspend fun save(record: BeneficiaryRecord) {
        val previous = dao.getById(record.id)?.let { row ->
            decode(vault.decrypt(row.iv, row.encryptedPayload).toString(Charsets.UTF_8))
        }
        val sealed = vault.encrypt(encode(record).toByteArray(Charsets.UTF_8))
        dao.upsert(
            SecureRecordEntity(
                id = record.id,
                iv = sealed.iv,
                encryptedPayload = sealed.ciphertext,
                updatedAt = record.updatedAt
            )
        )
        val retainedIds = (record.documentIds + record.documents.map { it.id }).toSet()
        val previousIds = (previous?.documentIds.orEmpty() + previous?.documents.orEmpty().map { it.id }).toSet()
        previousIds.filterNot(retainedIds::contains).forEach(documents::delete)
    }

    suspend fun delete(record: BeneficiaryRecord) {
        dao.delete(record.id)
        (record.documentIds + record.documents.map { it.id }).distinct().forEach(documents::delete)
    }

    suspend fun deleteAll() {
        documents.deleteAll()
        dao.deleteAll()
    }

    fun importDocument(uri: Uri): StoredDocument = documents.import(uri)

    fun readDocument(id: String): ByteArray = documents.read(id)

    fun deleteDocument(id: String) = documents.delete(id)

    private fun encode(record: BeneficiaryRecord): String = JSONObject().apply {
        put("id", record.id)
        put("fullName", record.fullName)
        put("nin", record.nin)
        put("dateOfBirth", record.dateOfBirth)
        put("sex", record.sex)
        put("phone", record.phone)
        put("alternativePhone", record.alternativePhone)
        put("email", record.email)
        put("poBox", record.poBox)
        put("district", record.district)
        put("county", record.county)
        put("subcounty", record.subcounty)
        put("parish", record.parish)
        put("village", record.village)
        put("address", record.address)
        put("education", record.education)
        put("comments", record.comments)
        put("ocrText", record.ocrText)
        put("documentIds", JSONArray(record.documentIds))
        put("documents", JSONArray().apply {
            record.documents.forEach { document ->
                put(JSONObject().apply {
                    put("id", document.id)
                    put("displayName", document.displayName)
                    put("mimeType", document.mimeType)
                    put("ocrText", document.ocrText)
                    put("ocrError", document.ocrError)
                })
            }
        })
        put("extractionSuggestions", JSONObject().apply {
            record.extractionSuggestions.forEach { (key, suggestion) ->
                put(key, JSONObject().apply {
                    put("value", suggestion.value)
                    put("confidence", suggestion.confidence)
                    put("evidence", suggestion.evidence)
                })
            }
        })
        put("extractionWarnings", JSONArray(record.extractionWarnings))
        put("fieldSources", JSONObject(record.fieldSources))
        put("verifiedFields", JSONArray(record.verifiedFields.toList()))
        put("verified", record.verified)
        put("updatedAt", record.updatedAt)
    }.toString()

    private fun decode(json: String): BeneficiaryRecord {
        val value = JSONObject(json)
        val ids = value.optJSONArray("documentIds") ?: JSONArray()
        val documentValues = value.optJSONArray("documents") ?: JSONArray()
        val documents = List(documentValues.length()) { index ->
            documentValues.getJSONObject(index).let { document ->
                ug.formpilot.data.BeneficiaryDocument(
                    id = document.getString("id"),
                    displayName = document.optString("displayName"),
                    mimeType = document.optString("mimeType", "application/octet-stream"),
                    ocrText = document.optString("ocrText"),
                    ocrError = document.optString("ocrError").takeIf(String::isNotBlank)
                )
            }
        }
        val suggestionsJson = value.optJSONObject("extractionSuggestions") ?: JSONObject()
        val suggestions = buildMap {
            val keys = suggestionsJson.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val suggestion = suggestionsJson.optJSONObject(key) ?: continue
                put(
                    key,
                    ug.formpilot.data.ExtractedValue(
                        value = suggestion.optString("value"),
                        confidence = suggestion.optDouble("confidence").coerceIn(0.0, 1.0),
                        evidence = suggestion.optString("evidence")
                    )
                )
            }
        }
        val warningsJson = value.optJSONArray("extractionWarnings") ?: JSONArray()
        val warnings = List(warningsJson.length()) { index -> warningsJson.getString(index) }
        val sourceJson = value.optJSONObject("fieldSources") ?: JSONObject()
        val fieldSources = buildMap {
            val keys = sourceJson.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                put(key, sourceJson.optString(key))
            }
        }
        val verifiedJson = value.optJSONArray("verifiedFields") ?: JSONArray()
        val verifiedFields = buildSet {
            repeat(verifiedJson.length()) { index -> add(verifiedJson.getString(index)) }
        }
        return BeneficiaryRecord(
            id = value.getString("id"),
            fullName = value.getString("fullName"),
            nin = value.optString("nin"),
            dateOfBirth = value.optString("dateOfBirth"),
            sex = value.optString("sex"),
            phone = value.optString("phone"),
            alternativePhone = value.optString("alternativePhone"),
            email = value.optString("email"),
            poBox = value.optString("poBox"),
            district = value.optString("district"),
            county = value.optString("county"),
            subcounty = value.optString("subcounty"),
            parish = value.optString("parish"),
            village = value.optString("village"),
            address = value.optString("address"),
            education = value.optString("education"),
            comments = value.optString("comments"),
            ocrText = value.optString("ocrText"),
            documentIds = List(ids.length()) { index -> ids.getString(index) },
            documents = documents,
            extractionSuggestions = suggestions,
            extractionWarnings = warnings,
            fieldSources = fieldSources,
            verifiedFields = verifiedFields,
            verified = value.optBoolean("verified"),
            updatedAt = value.optLong("updatedAt", System.currentTimeMillis())
        )
    }
}
