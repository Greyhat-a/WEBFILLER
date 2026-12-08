package ug.formpilot.data

data class BeneficiaryRecord(
    val id: String,
    val fullName: String,
    val nin: String = "",
    val dateOfBirth: String = "",
    val sex: String = "",
    val phone: String = "",
    val alternativePhone: String = "",
    val email: String = "",
    val poBox: String = "",
    val district: String = "",
    val county: String = "",
    val subcounty: String = "",
    val parish: String = "",
    val village: String = "",
    val address: String = "",
    val education: String = "",
    val comments: String = "",
    val ocrText: String = "",
    val documentIds: List<String> = emptyList(),
    val documents: List<BeneficiaryDocument> = emptyList(),
    val extractionSuggestions: Map<String, ExtractedValue> = emptyMap(),
    val extractionWarnings: List<String> = emptyList(),
    val fieldSources: Map<String, String> = emptyMap(),
    val verifiedFields: Set<String> = emptySet(),
    val verified: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

data class BeneficiaryDocument(
    val id: String,
    val displayName: String,
    val mimeType: String,
    val ocrText: String = "",
    val ocrError: String? = null
)

data class ExtractedValue(
    val value: String,
    val confidence: Double,
    val evidence: String
)

object BeneficiaryFields {
    val labels = linkedMapOf(
        "fullName" to "Full name",
        "nin" to "National identification number",
        "dateOfBirth" to "Date of birth",
        "sex" to "Sex",
        "phone" to "Primary telephone",
        "alternativePhone" to "Alternative telephone",
        "email" to "Email",
        "poBox" to "P.O. Box",
        "district" to "District",
        "county" to "County",
        "subcounty" to "Subcounty",
        "parish" to "Parish",
        "village" to "Village",
        "address" to "Physical address",
        "education" to "Education level"
    )

    fun value(record: BeneficiaryRecord, key: String): String? = when (key) {
        "fullName" -> record.fullName
        "nin" -> record.nin
        "dateOfBirth" -> record.dateOfBirth
        "sex" -> record.sex
        "phone" -> record.phone
        "alternativePhone" -> record.alternativePhone
        "email" -> record.email
        "poBox" -> record.poBox
        "district" -> record.district
        "county" -> record.county
        "subcounty" -> record.subcounty
        "parish" -> record.parish
        "village" -> record.village
        "address" -> record.address
        "education" -> record.education
        else -> null
    }

    fun withValue(record: BeneficiaryRecord, key: String, value: String): BeneficiaryRecord? =
        when (key) {
            "fullName" -> record.copy(fullName = value)
            "nin" -> record.copy(nin = value)
            "dateOfBirth" -> record.copy(dateOfBirth = value)
            "sex" -> record.copy(sex = value)
            "phone" -> record.copy(phone = value)
            "alternativePhone" -> record.copy(alternativePhone = value)
            "email" -> record.copy(email = value)
            "poBox" -> record.copy(poBox = value)
            "district" -> record.copy(district = value)
            "county" -> record.copy(county = value)
            "subcounty" -> record.copy(subcounty = value)
            "parish" -> record.copy(parish = value)
            "village" -> record.copy(village = value)
            "address" -> record.copy(address = value)
            "education" -> record.copy(education = value)
            else -> null
        }

    fun findConflicts(
        existing: BeneficiaryRecord,
        suggestions: Map<String, ExtractedValue>
    ): Set<String> = suggestions.keys.filterTo(mutableSetOf()) { key ->
        val current = value(existing, key)?.trim().orEmpty()
        val proposed = suggestions[key]?.value?.trim().orEmpty()
        current.isNotEmpty() && proposed.isNotEmpty() &&
            !current.equals(proposed, ignoreCase = true)
    }

    fun applySuggestion(
        record: BeneficiaryRecord,
        key: String,
        allowReplacingExisting: Boolean = false
    ): BeneficiaryRecord? {
        val suggestion = record.extractionSuggestions[key] ?: return null
        val current = value(record, key).orEmpty()
        if (current.isNotBlank() && !allowReplacingExisting) return null
        val updated = withValue(record, key, suggestion.value) ?: return null
        return updated.copy(
            verified = false,
            verifiedFields = updated.verifiedFields - key,
            fieldSources = updated.fieldSources + (key to "AI_EXTRACTED"),
            extractionSuggestions = updated.extractionSuggestions - key
        )
    }
}
