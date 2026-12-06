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
        val sealed = vault.encrypt(encode(record).toByteArray(Charsets.UTF_8))
        dao.upsert(
            SecureRecordEntity(
                id = record.id,
                iv = sealed.iv,
                encryptedPayload = sealed.ciphertext,
                updatedAt = record.updatedAt
            )
        )
    }

    suspend fun delete(record: BeneficiaryRecord) {
        dao.delete(record.id)
        record.documentIds.forEach(documents::delete)
    }

    suspend fun deleteAll() {
        documents.deleteAll()
        dao.deleteAll()
    }

    fun importDocument(uri: Uri): String = documents.import(uri)

    fun readDocument(id: String): ByteArray = documents.read(id)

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
        put("verified", record.verified)
        put("updatedAt", record.updatedAt)
    }.toString()

    private fun decode(json: String): BeneficiaryRecord {
        val value = JSONObject(json)
        val ids = value.optJSONArray("documentIds") ?: JSONArray()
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
            verified = value.optBoolean("verified"),
            updatedAt = value.optLong("updatedAt", System.currentTimeMillis())
        )
    }
}
