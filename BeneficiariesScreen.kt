package ug.formpilot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import ug.formpilot.data.BeneficiaryRecord
import java.util.UUID

@Composable
fun BeneficiariesScreen(
    records: List<BeneficiaryRecord>,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
    onAdd: () -> Unit,
    onEdit: (BeneficiaryRecord) -> Unit,
    onDelete: (BeneficiaryRecord) -> Unit,
    onVerify: (BeneficiaryRecord) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var details by remember { mutableStateOf<BeneficiaryRecord?>(null) }
    val filtered = records.filter { record ->
        query.isBlank() ||
            record.fullName.contains(query, ignoreCase = true) ||
            record.district.contains(query, ignoreCase = true) ||
            (record.nin.isNotBlank() && record.nin.contains(query, ignoreCase = true))
    }

    Column(modifier = modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Beneficiaries", style = MaterialTheme.typography.headlineMedium)
            IconButton(onClick = onAdd) {
                Icon(Icons.Default.Add, contentDescription = "Add beneficiary")
            }
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search name, district or NIN") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        when {
            isLoading -> CircularProgressIndicator(Modifier.padding(24.dp))
            filtered.isEmpty() -> Column(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(if (records.isEmpty()) "No beneficiary records yet." else "No matching records.")
                if (records.isEmpty()) {
                    Button(onClick = onAdd, modifier = Modifier.padding(top = 12.dp)) {
                        Text("Add beneficiary")
                    }
                }
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { record ->
                    Card(
                        onClick = { details = record },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    record.fullName,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                if (record.verified) {
                                    Icon(
                                        Icons.Default.Verified,
                                        contentDescription = "Verified",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Text(
                                listOfNotNull(
                                    record.district.takeIf(String::isNotBlank),
                                    if (record.nin.isNotBlank()) "NIN ending ${record.nin.takeLast(4)}" else null
                                ).joinToString(" · ").ifBlank { "NIN not provided" },
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                                if (!record.verified) {
                                    TextButton(onClick = { onVerify(record) }) { Text("Verify") }
                                }
                                IconButton(onClick = { onEdit(record) }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit record")
                                }
                                IconButton(onClick = { onDelete(record) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete record")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    details?.let { record ->
        AlertDialog(
            onDismissRequest = { details = null },
            title = { Text(record.fullName) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DetailLine("NIN", if (record.nin.isBlank()) "Not provided" else "••••••${record.nin.takeLast(4)}")
                    DetailLine("Date of birth", record.dateOfBirth)
                    DetailLine("Sex", record.sex)
                    DetailLine("Telephone", record.phone)
                    DetailLine("Email", record.email)
                    DetailLine("P.O. Box", record.poBox)
                    DetailLine("District", record.district)
                    DetailLine("Village", record.village)
                    DetailLine("Documents", record.documentIds.size.toString())
                    DetailLine("Status", if (record.verified) "Verified" else "Needs review")
                    if (record.ocrText.isNotBlank()) {
                        Text("Reviewed OCR text", style = MaterialTheme.typography.titleSmall)
                        Text(record.ocrText.take(1600))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    details = null
                    onEdit(record)
                }) { Text("Edit") }
            },
            dismissButton = {
                TextButton(onClick = { details = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    if (value.isNotBlank()) {
        Text("$label: $value")
    }
}

@Composable
fun RecordEditorDialog(
    record: BeneficiaryRecord,
    onDismiss: () -> Unit,
    onSave: (BeneficiaryRecord) -> Unit,
    onImportDocument: (android.net.Uri, (String) -> Unit, (String) -> Unit) -> Unit
) {
    var draft by remember(record.id) { mutableStateOf(record) }
    var importError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            importError = null
            onImportDocument(
                uri,
                { documentId ->
                    draft = draft.copy(
                        documentIds = draft.documentIds + documentId,
                        verified = false
                    )
                },
                { message -> importError = message }
            )
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            try {
                val image = InputImage.fromFilePath(context, uri)
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        draft = draft.copy(ocrText = result.text, verified = false)
                    }
                    .addOnFailureListener { exception ->
                        importError = exception.message ?: "Text recognition failed. Try another image."
                    }
                    .addOnCompleteListener { recognizer.close() }
            } catch (exception: Exception) {
                recognizer.close()
                importError = exception.message ?: "The selected image could not be opened."
            }
        }
    }

    fun update(transform: BeneficiaryRecord.() -> BeneficiaryRecord) {
        draft = draft.transform().copy(verified = false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (record.fullName.isBlank()) "New beneficiary" else "Edit beneficiary") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RecordField("Full name *", draft.fullName) { update { copy(fullName = it) } }
                RecordField("NIN", draft.nin) { update { copy(nin = it.uppercase()) } }
                RecordField("Date of birth (YYYY-MM-DD)", draft.dateOfBirth) { update { copy(dateOfBirth = it) } }
                RecordField("Sex", draft.sex) { update { copy(sex = it) } }
                RecordField("Primary telephone", draft.phone, KeyboardType.Phone) { update { copy(phone = it) } }
                RecordField("Alternative telephone", draft.alternativePhone, KeyboardType.Phone) { update { copy(alternativePhone = it) } }
                RecordField("Email", draft.email, KeyboardType.Email) { update { copy(email = it) } }
                RecordField("P.O. Box", draft.poBox) { update { copy(poBox = it) } }
                RecordField("District", draft.district) { update { copy(district = it) } }
                RecordField("County", draft.county) { update { copy(county = it) } }
                RecordField("Subcounty", draft.subcounty) { update { copy(subcounty = it) } }
                RecordField("Parish", draft.parish) { update { copy(parish = it) } }
                RecordField("Village", draft.village) { update { copy(village = it) } }
                RecordField("Physical address", draft.address) { update { copy(address = it) } }
                RecordField("Education level", draft.education) { update { copy(education = it) } }
                RecordField("Comments", draft.comments) { update { copy(comments = it) } }
                OutlinedButton(
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import document and run on-device OCR")
                }
                Text(
                    if (draft.documentIds.isEmpty()) "No documents attached."
                    else "${draft.documentIds.size} encrypted document(s) attached."
                )
                importError?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                if (draft.ocrText.isNotBlank()) {
                    Text("OCR text — review and correct the fields above", style = MaterialTheme.typography.titleSmall)
                    androidx.compose.material3.OutlinedTextField(
                        value = draft.ocrText,
                        onValueChange = { update { copy(ocrText = it) } },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) { Text("Save record") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun RecordField(
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    onValueChange: (String) -> Unit
) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
