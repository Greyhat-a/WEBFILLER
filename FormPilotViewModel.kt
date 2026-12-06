package ug.formpilot.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ug.formpilot.FormPilotApplication
import ug.formpilot.ai.GeminiConnectionException
import ug.formpilot.data.BeneficiaryRecord
import ug.formpilot.data.BeneficiaryValidation

data class BeneficiaryUiState(
    val records: List<BeneficiaryRecord> = emptyList(),
    val isLoading: Boolean = true,
    val geminiKeyConfigured: Boolean = false,
    val isTestingGemini: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

class FormPilotViewModel(application: Application) : AndroidViewModel(application) {
    private val formPilotApplication = application as FormPilotApplication
    private val repository = formPilotApplication.repository
    private val mutableState = MutableStateFlow(BeneficiaryUiState())
    val state: StateFlow<BeneficiaryUiState> = mutableState.asStateFlow()

    init {
        mutableState.value = mutableState.value.copy(
            geminiKeyConfigured = formPilotApplication.geminiKeyStore.hasKey()
        )
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isLoading = true, error = null)
            try {
                val records = withContext(Dispatchers.IO) { repository.getAll() }
                mutableState.value = mutableState.value.copy(
                    records = records,
                    isLoading = false,
                    error = null
                )
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Beneficiary records could not be opened."
                )
            }
        }
    }

    fun save(record: BeneficiaryRecord, onSaved: () -> Unit = {}) {
        val validationError = BeneficiaryValidation.validate(record)
        if (validationError != null) {
            mutableState.value = mutableState.value.copy(error = validationError)
            return
        }
        viewModelScope.launch {
            try {
                val current = mutableState.value.records
                if (BeneficiaryValidation.isDuplicate(record, current)) {
                    mutableState.value = mutableState.value.copy(
                        error = "A record with the same NIN or name and date of birth already exists."
                    )
                    return@launch
                }
                val updated = record.copy(updatedAt = System.currentTimeMillis())
                withContext(Dispatchers.IO) { repository.save(updated) }
                mutableState.value = mutableState.value.copy(
                    records = (current.filterNot { it.id == updated.id } + updated)
                        .sortedByDescending { it.updatedAt },
                    error = null,
                    message = "Beneficiary record saved."
                )
                onSaved()
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    error = exception.message ?: "The beneficiary could not be saved."
                )
            }
        }
    }

    fun delete(record: BeneficiaryRecord) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { repository.delete(record) }
                mutableState.value = mutableState.value.copy(
                    records = mutableState.value.records.filterNot { it.id == record.id },
                    message = "Beneficiary record and its stored documents were deleted."
                )
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    error = exception.message ?: "The record could not be deleted."
                )
            }
        }
    }

    fun importDocument(uri: Uri, onImported: (String) -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val id = withContext(Dispatchers.IO) { repository.importDocument(uri) }
                onImported(id)
            } catch (exception: Exception) {
                onError(exception.message ?: "The document could not be stored.")
            }
        }
    }

    fun eraseAll(onComplete: () -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    formPilotApplication.geminiKeyStore.remove()
                    repository.deleteAll()
                    formPilotApplication.secureVault.deleteKey()
                }
                mutableState.value = BeneficiaryUiState(isLoading = false, message = "Local records erased.")
                onComplete()
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    error = exception.message ?: "Local data could not be erased."
                )
            }
        }
    }

    fun clearMessages() {
        mutableState.value = mutableState.value.copy(message = null, error = null)
    }

    fun saveGeminiKey(apiKey: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { formPilotApplication.geminiKeyStore.save(apiKey) }
                mutableState.value = mutableState.value.copy(
                    geminiKeyConfigured = true,
                    message = "Gemini API key stored encrypted on this device.",
                    error = null
                )
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    error = exception.message ?: "The Gemini API key could not be stored."
                )
            }
        }
    }

    fun testGeminiConnection() {
        if (!formPilotApplication.geminiKeyStore.hasKey()) {
            mutableState.value = mutableState.value.copy(error = "Save a Gemini API key before testing.")
            return
        }
        viewModelScope.launch {
            mutableState.value = mutableState.value.copy(isTestingGemini = true, error = null)
            try {
                withContext(Dispatchers.IO) {
                    val key = formPilotApplication.geminiKeyStore.load()
                    formPilotApplication.geminiApiClient.testConnection(key)
                }
                mutableState.value = mutableState.value.copy(
                    isTestingGemini = false,
                    message = "Gemini API connection succeeded."
                )
            } catch (exception: GeminiConnectionException) {
                mutableState.value = mutableState.value.copy(
                    isTestingGemini = false,
                    error = exception.message ?: "Gemini connection failed."
                )
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    isTestingGemini = false,
                    error = exception.message ?: "Gemini connection could not be tested."
                )
            }
        }
    }

    fun removeGeminiKey() {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { formPilotApplication.geminiKeyStore.remove() }
                mutableState.value = mutableState.value.copy(
                    geminiKeyConfigured = false,
                    message = "Saved Gemini API key removed."
                )
            } catch (exception: Exception) {
                mutableState.value = mutableState.value.copy(
                    error = exception.message ?: "The Gemini API key could not be removed."
                )
            }
        }
    }
}
