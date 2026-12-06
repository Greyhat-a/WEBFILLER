package ug.formpilot.data

object BeneficiaryValidation {
    fun validate(record: BeneficiaryRecord): String? {
        if (record.fullName.isBlank()) return "Enter the beneficiary's full name."
        if (record.email.isNotBlank() && !EMAIL_REGEX.matches(record.email.trim())) {
            return "Enter a valid email address."
        }
        return null
    }

    fun isDuplicate(candidate: BeneficiaryRecord, others: List<BeneficiaryRecord>): Boolean {
        val nin = candidate.nin.normalized()
        val name = candidate.fullName.normalized()
        return others.any { other ->
            other.id != candidate.id && (
                (nin.isNotEmpty() && nin == other.nin.normalized()) ||
                    (name.isNotEmpty() && name == other.fullName.normalized() &&
                        candidate.dateOfBirth.isNotBlank() &&
                        candidate.dateOfBirth == other.dateOfBirth)
                )
        }
    }

    private fun String.normalized(): String = trim().replace(Regex("\\s+"), "").uppercase()

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
}
