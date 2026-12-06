package ug.formpilot

import android.app.Application
import androidx.room.Room
import ug.formpilot.ai.GeminiApiClient
import ug.formpilot.data.BeneficiaryRepository
import ug.formpilot.data.EncryptedDocumentStore
import ug.formpilot.data.FormPilotDatabase
import ug.formpilot.security.PinSecurity
import ug.formpilot.security.GeminiKeyStore
import ug.formpilot.security.SecureVault

class FormPilotApplication : Application() {
    val secureVault by lazy { SecureVault() }
    val pinSecurity by lazy { PinSecurity(this) }
    val geminiKeyStore by lazy { GeminiKeyStore(this, secureVault) }
    val geminiApiClient by lazy { GeminiApiClient() }
    val database by lazy {
        Room.databaseBuilder(this, FormPilotDatabase::class.java, "formpilot.db")
            .build()
    }
    val repository by lazy {
        BeneficiaryRepository(
            database.beneficiaryDao(),
            secureVault,
            EncryptedDocumentStore(this, secureVault)
        )
    }
}
