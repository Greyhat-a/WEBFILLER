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
}
