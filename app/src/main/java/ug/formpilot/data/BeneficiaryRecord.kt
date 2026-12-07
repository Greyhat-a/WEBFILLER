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
    val verified: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
