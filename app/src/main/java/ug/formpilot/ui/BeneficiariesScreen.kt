package ug.formpilot.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ug.formpilot.ai.GeminiExtraction
import ug.formpilot.data.BeneficiaryDocument
import ug.formpilot.data.BeneficiaryFields
import ug.formpilot.data.BeneficiaryRecord
import java.io.File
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
                    DetailLine("Documents", (record.documentIds + record.documents.map { it.id }).distinct().size.toString())
                    DetailLine("Status", if (record.verified) "Verified" else "Needs review")
                    record.documents.forEach { document ->
                        Text(document.displayName, style = MaterialTheme.typography.titleSmall)
                        if (document.ocrError != null) {
                            Text("OCR needs attention: ${document.ocrError}")
                        } else if (document.ocrText.isNotBlank()) {
                            Text(document.ocrText.take(1600))
                        } else {
                            Text("No readable text was detected.")
                        }
                    }
                    if (record.documents.isEmpty() && record.ocrText.isNotBlank()) {
                        Text("Previous OCR text", style = MaterialTheme.typography.titleSmall)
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
    onImportDocument: (Uri, (BeneficiaryDocument) -> Unit, (String) -> Unit) -> Unit,
    onReadDocument: (String, (ByteArray) -> Unit, (String) -> Unit) -> Unit,
    onDeleteDocument: (String) -> Unit,
    geminiKeyConfigured: Boolean,
    isExtractingInformation: Boolean,
    onExtractInformation: (BeneficiaryRecord, (GeminiExtraction) -> Unit, (String) -> Unit) -> Unit
) {
    var draft by remember(record.id) { mutableStateOf(record) }
    var importError by remember { mutableStateOf<String?>(null) }
    var dialogOpen by remember(record.id) { mutableStateOf(true) }
    var previewLoading by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Pair<BeneficiaryDocument, ByteArray>?>(null) }
    var showAiConsent by remember { mutableStateOf(false) }
    var replaceSuggestionFor by remember { mutableStateOf<String?>(null) }
    val newlyImportedIds = remember(record.id) { mutableStateListOf<String>() }
    val context = LocalContext.current

    fun cancelEditor() {
        if (dialogOpen) {
            dialogOpen = false
            newlyImportedIds.toList().forEach(onDeleteDocument)
            newlyImportedIds.clear()
            onDismiss()
        }
    }

    fun acceptSuggestion(key: String) {
        val allowReplacingExisting = replaceSuggestionFor == key
        draft = BeneficiaryFields.applySuggestion(draft, key, allowReplacingExisting) ?: return
        replaceSuggestionFor = null
    }

    fun importUri(uri: Uri, temporaryCameraFile: File? = null) {
        importError = null
        onImportDocument(
            uri,
            { document ->
                temporaryCameraFile?.delete()
                if (!dialogOpen) {
                    onDeleteDocument(document.id)
                } else {
                    newlyImportedIds.add(document.id)
                    draft = draft.copy(
                        documentIds = (draft.documentIds + document.id).distinct(),
                        documents = draft.documents.filterNot { it.id == document.id } + document,
                        verified = false,
                        extractionSuggestions = emptyMap(),
                        extractionWarnings = emptyList()
                    )
                }
            },
            { message ->
                temporaryCameraFile?.delete()
                if (dialogOpen) importError = message
            }
        )
    }

    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraCapture = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val uri = pendingCameraUri
        val file = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (captured && uri != null && file != null) {
            importUri(uri, file)
        } else {
            file?.delete()
            if (dialogOpen) importError = "Camera capture was cancelled."
        }
    }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { importUri(it) }
    }
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { importUri(it) }
    }

    DisposableEffect(Unit) {
        onDispose { pendingCameraFile?.delete() }
    }

    fun captureDocument() {
        try {
            val directory = File(context.cacheDir, "camera-captures").apply { mkdirs() }
            val file = File.createTempFile("formpilot-", ".jpg", directory)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            pendingCameraFile = file
            pendingCameraUri = uri
            cameraCapture.launch(uri)
        } catch (exception: Exception) {
            importError = exception.message ?: "The camera could not be opened."
        }
    }

    fun update(field: String, transform: BeneficiaryRecord.() -> BeneficiaryRecord) {
        draft = draft.transform().copy(
            verified = false,
            verifiedFields = draft.verifiedFields - field,
            fieldSources = draft.fieldSources + (field to "EDITED_BY_USER")
        )
    }

    AlertDialog(
        onDismissRequest = ::cancelEditor,
        title = { Text(if (record.fullName.isBlank()) "New beneficiary" else "Edit beneficiary") },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RecordField("Full name *", draft.fullName, status = fieldStatus(draft, "fullName")) {
                    update("fullName") { copy(fullName = it) }
                }
                RecordField("NIN", draft.nin, status = fieldStatus(draft, "nin")) {
                    update("nin") { copy(nin = it.uppercase()) }
                }
                RecordField("Date of birth (YYYY-MM-DD)", draft.dateOfBirth, status = fieldStatus(draft, "dateOfBirth")) {
                    update("dateOfBirth") { copy(dateOfBirth = it) }
                }
                RecordField("Sex", draft.sex, status = fieldStatus(draft, "sex")) {
                    update("sex") { copy(sex = it) }
                }
                RecordField("Primary telephone", draft.phone, KeyboardType.Phone, fieldStatus(draft, "phone")) {
                    update("phone") { copy(phone = it) }
                }
                RecordField("Alternative telephone", draft.alternativePhone, KeyboardType.Phone, fieldStatus(draft, "alternativePhone")) {
                    update("alternativePhone") { copy(alternativePhone = it) }
                }
                RecordField("Email", draft.email, KeyboardType.Email, fieldStatus(draft, "email")) {
                    update("email") { copy(email = it) }
                }
                RecordField("P.O. Box", draft.poBox, status = fieldStatus(draft, "poBox")) {
                    update("poBox") { copy(poBox = it) }
                }
                RecordField("District", draft.district, status = fieldStatus(draft, "district")) {
                    update("district") { copy(district = it) }
                }
                RecordField("County", draft.county, status = fieldStatus(draft, "county")) {
                    update("county") { copy(county = it) }
                }
                RecordField("Subcounty", draft.subcounty, status = fieldStatus(draft, "subcounty")) {
                    update("subcounty") { copy(subcounty = it) }
                }
                RecordField("Parish", draft.parish, status = fieldStatus(draft, "parish")) {
                    update("parish") { copy(parish = it) }
                }
                RecordField("Village", draft.village, status = fieldStatus(draft, "village")) {
                    update("village") { copy(village = it) }
                }
                RecordField("Physical address", draft.address, status = fieldStatus(draft, "address")) {
                    update("address") { copy(address = it) }
                }
                RecordField("Education level", draft.education, status = fieldStatus(draft, "education")) {
                    update("education") { copy(education = it) }
                }
                RecordField("Comments", draft.comments) { draft = draft.copy(comments = it, verified = false) }

                Text("Documents", style = MaterialTheme.typography.titleMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = ::captureDocument, modifier = Modifier.weight(1f)) {
                        Text("Use camera")
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Choose image") }
                }
                OutlinedButton(
                    onClick = {
                        documentPicker.launch(arrayOf("image/*", "application/pdf"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import image or PDF")
                }
                Text("Images and PDFs are encrypted on-device. OCR runs locally.")
                val metadataById = draft.documents.associateBy { it.id }
                val documents = (draft.documentIds + draft.documents.map { it.id })
                    .distinct()
                    .map { id ->
                        metadataById[id] ?: BeneficiaryDocument(
                            id = id,
                            displayName = "Previously attached document",
                            mimeType = "application/octet-stream"
                        )
                    }
                if (documents.isEmpty()) Text("No documents attached.")
                documents.forEach { document ->
                    DocumentAttachment(
                        document = document,
                        onPreview = {
                            previewLoading = true
                            onReadDocument(
                                document.id,
                                { bytes ->
                                    preview = document to bytes
                                    previewLoading = false
                                },
                                { message ->
                                    previewLoading = false
                                    importError = message
                                }
                            )
                        },
                        onRemove = {
                            draft = draft.copy(
                                documentIds = draft.documentIds - document.id,
                                documents = draft.documents.filterNot { it.id == document.id },
                                verified = false,
                                extractionSuggestions = emptyMap(),
                                extractionWarnings = emptyList()
                            )
                            if (newlyImportedIds.remove(document.id)) {
                                onDeleteDocument(document.id)
                            }
                        }
                    )
                }
                if (previewLoading) CircularProgressIndicator()
                importError?.let { Text(it, color = MaterialTheme.colorScheme.primary) }

                val missing = listOf("fullName", "nin", "dateOfBirth", "district", "village")
                    .filter { BeneficiaryFields.value(draft, it).isNullOrBlank() }
                Text(
                    if (missing.isEmpty()) {
                        "No gaps found in the basic completeness check; confirm the destination system's requirements."
                    } else {
                        "Potentially missing (check actual requirements): " +
                            missing.joinToString { BeneficiaryFields.labels[it].orEmpty() }
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        if (!geminiKeyConfigured) {
                            importError = "Save a Gemini API key in Settings before requesting AI extraction."
                        } else if (documents.none { metadataById[it.id]?.ocrText?.isNotBlank() == true } &&
                            draft.ocrText.isBlank()
                        ) {
                            importError = "Add a document and complete OCR before requesting AI extraction."
                        } else {
                            showAiConsent = true
                        }
                    },
                    enabled = !isExtractingInformation,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isExtractingInformation) "Extracting suggestions…" else "Review AI extraction consent")
                }

                if (draft.extractionWarnings.isNotEmpty()) {
                    Text("Review these warnings", style = MaterialTheme.typography.titleSmall)
                    draft.extractionWarnings.forEach { warning ->
                        Text("• $warning", color = MaterialTheme.colorScheme.error)
                    }
                }
                val conflicts = BeneficiaryFields.findConflicts(draft, draft.extractionSuggestions)
                draft.extractionSuggestions.forEach { (key, suggestion) ->
                    val label = BeneficiaryFields.labels[key] ?: key
                    val current = BeneficiaryFields.value(draft, key).orEmpty()
                    Card {
                        Column(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(label, style = MaterialTheme.typography.titleSmall)
                            Text("Suggestion: ${suggestion.value}")
                            Text("Confidence: ${(suggestion.confidence * 100).toInt()}%")
                            if (suggestion.evidence.isNotBlank()) {
                                Text("Source excerpt: ${suggestion.evidence}")
                            }
                            if (key in conflicts) {
                                Text(
                                    "Conflicts with the current value: $current",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            if (key in draft.verifiedFields) {
                                Text(
                                    "Current value is verified; replacing it requires confirmation.",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    if (current.isNotBlank()) replaceSuggestionFor = key
                                    else acceptSuggestion(key)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (current.isBlank()) "Use suggestion" else "Review replacement") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                dialogOpen = false
                onSave(draft)
            }) { Text("Save record") }
        },
        dismissButton = { TextButton(onClick = ::cancelEditor) { Text("Cancel") } }
    )

    if (showAiConsent) {
        AlertDialog(
            onDismissRequest = { showAiConsent = false },
            title = { Text("Send OCR text to Gemini?") },
            text = {
                Text(
                    "If you continue, FormPilot sends the OCR text from this beneficiary's attached documents " +
                        "to Google Gemini using your saved API key. OCR text may contain names, identification " +
                        "numbers, dates, and contact or location details. Original images and existing record " +
                        "fields are not sent. Gemini's response is only a suggestion; it will not change this " +
                        "record unless you review and apply fields. Continue only if you are authorized to share " +
                        "this information and accept Google's applicable data terms."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showAiConsent = false
                    importError = null
                    onExtractInformation(
                        draft,
                        { extraction ->
                            draft = draft.copy(
                                extractionSuggestions = extraction.fields,
                                extractionWarnings = extraction.warnings
                            )
                        },
                        { message -> importError = message }
                    )
                }) { Text("I consent — extract") }
            },
            dismissButton = {
                TextButton(onClick = { showAiConsent = false }) { Text("Cancel") }
            }
        )
    }

    replaceSuggestionFor?.let { key ->
        val label = BeneficiaryFields.labels[key] ?: key
        val suggestion = draft.extractionSuggestions[key]
        AlertDialog(
            onDismissRequest = { replaceSuggestionFor = null },
            title = { Text("Replace $label?") },
            text = {
                Text(
                    "Current value: ${BeneficiaryFields.value(draft, key).orEmpty()}\n\n" +
                        "Suggested value: ${suggestion?.value.orEmpty()}\n\n" +
                        "This changes the draft and removes its verified status. Review the source excerpt before continuing."
                )
            },
            confirmButton = {
                TextButton(onClick = { acceptSuggestion(key) }) { Text("Replace in draft") }
            },
            dismissButton = {
                TextButton(onClick = { replaceSuggestionFor = null }) { Text("Keep current") }
            }
        )
    }

    preview?.let { (document, bytes) ->
        DocumentPreviewDialog(
            document = document,
            bytes = bytes,
            onDismiss = { preview = null }
        )
    }
}

@Composable
private fun RecordField(
    label: String,
    value: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    status: String? = null,
    onValueChange: (String) -> Unit
) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = status?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DocumentAttachment(
    document: BeneficiaryDocument,
    onPreview: () -> Unit,
    onRemove: () -> Unit
) {
    Card {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(document.displayName, style = MaterialTheme.typography.titleSmall)
            Text(document.mimeType, color = MaterialTheme.colorScheme.onSurfaceVariant)
            when {
                document.ocrError != null -> Text(
                    "OCR needs attention: ${document.ocrError}",
                    color = MaterialTheme.colorScheme.error
                )
                document.ocrText.isNotBlank() -> Text(
                    "OCR complete · ${document.ocrText.length} characters"
                )
                else -> Text("No readable text detected. The attachment is still available for review.")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onPreview,
                    enabled = document.mimeType != "application/octet-stream",
                    modifier = Modifier.weight(1f)
                ) { Text("Preview") }
                TextButton(onClick = onRemove, modifier = Modifier.weight(1f)) {
                    Text("Remove")
                }
            }
        }
    }
}

@Composable
private fun DocumentPreviewDialog(
    document: BeneficiaryDocument,
    bytes: ByteArray,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val previewState by produceState<PreviewImageState?>(null, bytes, document.mimeType) {
        value = withContext(Dispatchers.IO) {
            runCatching { decodeDocumentPreview(context.cacheDir, bytes, document.mimeType) }
                .fold(
                    onSuccess = { PreviewImageState(bitmap = it, error = null) },
                    onFailure = {
                        PreviewImageState(
                            bitmap = null,
                            error = it.message ?: "Document preview is unavailable."
                        )
                    }
                )
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(document.displayName, style = MaterialTheme.typography.titleMedium)
                when {
                    previewState == null -> CircularProgressIndicator()
                    previewState?.bitmap != null -> Image(
                        bitmap = previewState!!.bitmap!!.asImageBitmap(),
                        contentDescription = "Preview of ${document.displayName}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(260.dp)
                    )
                    else -> Text(
                        previewState?.error ?: "Document preview is unavailable.",
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (document.ocrText.isNotBlank()) {
                    Text("OCR text", style = MaterialTheme.typography.titleSmall)
                    Text(
                        document.ocrText.take(5000),
                        modifier = Modifier.height(160.dp).verticalScroll(rememberScrollState())
                    )
                    if (document.ocrText.length > 5000) {
                        Text("Previewing the first 5,000 OCR characters.")
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
            }
        }
    }
}

private data class PreviewImageState(val bitmap: Bitmap?, val error: String?)

private fun decodeDocumentPreview(
    cacheDirectory: File,
    bytes: ByteArray,
    mimeType: String
): Bitmap {
    require(bytes.isNotEmpty()) { "The document is empty." }
    if (mimeType == "application/pdf" || bytes.take(4).toByteArray().decodeToString() == "%PDF") {
        val directory = File(cacheDirectory, "document-previews").apply { mkdirs() }
        val temporary = File.createTempFile("preview-", ".pdf", directory)
        try {
            temporary.writeBytes(bytes)
            val descriptor = ParcelFileDescriptor.open(temporary, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor.use { parcelFileDescriptor ->
                PdfRenderer(parcelFileDescriptor).use { renderer ->
                    require(renderer.pageCount > 0) { "The PDF has no pages." }
                    renderer.openPage(0).use { page ->
                        val scale = minOf(
                            1f,
                            1600f / maxOf(page.width, page.height)
                        )
                        val bitmap = Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        page.render(
                            bitmap,
                            null,
                            Matrix().apply { setScale(scale, scale) },
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY
                        )
                        return bitmap
                    }
                }
            }
        } finally {
            temporary.delete()
        }
    }

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) {
        "This image format cannot be previewed."
    }
    var sampleSize = 1
    while (
        bounds.outWidth / sampleSize > MAX_PREVIEW_DIMENSION ||
        bounds.outHeight / sampleSize > MAX_PREVIEW_DIMENSION
    ) {
        sampleSize *= 2
    }
    return requireNotNull(
        BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        )
    ) { "The image preview could not be decoded." }
}

private fun fieldStatus(record: BeneficiaryRecord, key: String): String {
    val value = BeneficiaryFields.value(record, key)
    if (value.isNullOrBlank()) return "Not entered"
    val source = when (record.fieldSources[key]) {
        "AI_EXTRACTED" -> "AI suggestion reviewed and applied"
        "EDITED_BY_USER" -> "Entered or edited by you"
        else -> "Entered by you"
    }
    return if (key in record.verifiedFields) "$source · verified" else source
}

private const val MAX_PREVIEW_DIMENSION = 2400
