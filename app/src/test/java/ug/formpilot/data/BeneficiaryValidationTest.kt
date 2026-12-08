package ug.formpilot.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BeneficiaryValidationTest {
    @Test
    fun requiresANameAndAcceptsAnOptionalEmail() {
        assertEquals(
            "Enter the beneficiary's full name.",
            BeneficiaryValidation.validate(BeneficiaryRecord(id = "one", fullName = " "))
        )
        assertNull(
            BeneficiaryValidation.validate(
                BeneficiaryRecord(id = "one", fullName = "Amina Nsubuga")
            )
        )
    }

    @Test
    fun rejectsMalformedEmailAddresses() {
        assertEquals(
            "Enter a valid email address.",
            BeneficiaryValidation.validate(
                BeneficiaryRecord(id = "one", fullName = "Amina Nsubuga", email = "not-an-email")
            )
        )
    }

    @Test
    fun detectsDuplicateNinsWithoutExposingOtherFields() {
        val saved = BeneficiaryRecord(
            id = "saved",
            fullName = "Amina Nsubuga",
            nin = "CM123456789012"
        )
        val sameNin = BeneficiaryRecord(
            id = "new",
            fullName = "Different Name",
            nin = " cm123456789012 "
        )

        assertTrue(BeneficiaryValidation.isDuplicate(sameNin, listOf(saved)))
        assertFalse(BeneficiaryValidation.isDuplicate(sameNin.copy(id = "saved"), listOf(saved)))
    }

    @Test
    fun detectsSameNameAndBirthDateWhenNinIsMissing() {
        val saved = BeneficiaryRecord(
            id = "saved",
            fullName = "Amina Nsubuga",
            dateOfBirth = "1940-05-12"
        )
        val candidate = BeneficiaryRecord(
            id = "new",
            fullName = "  AMINA   NSUBUGA ",
            dateOfBirth = "1940-05-12"
        )

        assertTrue(BeneficiaryValidation.isDuplicate(candidate, listOf(saved)))
        assertFalse(BeneficiaryValidation.isDuplicate(candidate.copy(dateOfBirth = ""), listOf(saved)))
    }

    @Test
    fun extractionSuggestionsDoNotReplaceExistingOrVerifiedValuesWithoutConfirmation() {
        val record = BeneficiaryRecord(
            id = "person",
            fullName = "Verified Name",
            verified = true,
            verifiedFields = setOf("fullName"),
            extractionSuggestions = mapOf(
                "fullName" to ExtractedValue(
                    value = "Different Name",
                    confidence = 0.72,
                    evidence = "Different Name"
                )
            )
        )

        assertNull(BeneficiaryFields.applySuggestion(record, "fullName"))

        val accepted = requireNotNull(
            BeneficiaryFields.applySuggestion(record, "fullName", allowReplacingExisting = true)
        )
        assertEquals("Different Name", accepted.fullName)
        assertFalse(accepted.verified)
        assertFalse("fullName" in accepted.verifiedFields)
        assertEquals("AI_EXTRACTED", accepted.fieldSources["fullName"])
        assertFalse("fullName" in accepted.extractionSuggestions)
    }

    @Test
    fun extractionConflictDetectionHighlightsDisagreementButNotMatchingValues() {
        val record = BeneficiaryRecord(id = "person", nin = "AB123")
        val suggestions = mapOf(
            "nin" to ExtractedValue("XY999", 0.9, "XY999"),
            "district" to ExtractedValue("Kampala", 0.8, "Kampala")
        )

        assertEquals(setOf("nin"), BeneficiaryFields.findConflicts(record, suggestions))
    }
}
