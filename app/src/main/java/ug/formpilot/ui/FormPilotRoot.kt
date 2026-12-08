package ug.formpilot.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ug.formpilot.data.BeneficiaryRecord
import ug.formpilot.data.BeneficiaryFields
import ug.formpilot.security.PinSecurity
import java.util.UUID

private enum class AppTab(val label: String) {
    HOME("Home"),
    RECORDS("Records"),
    WEBSITES("Websites"),
    SETTINGS("Settings")
}

@Composable
fun FormPilotRoot(
    viewModel: FormPilotViewModel,
    pinSecurity: PinSecurity,
    isUnlocked: Boolean,
    onUnlock: () -> Unit,
    onLock: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    var selectedTab by remember { mutableStateOf(AppTab.HOME) }
    var editingRecord by remember { mutableStateOf<BeneficiaryRecord?>(null) }
    var deleteRecord by remember { mutableStateOf<BeneficiaryRecord?>(null) }
    var showEraseConfirmation by remember { mutableStateOf(false) }
    var verifyRecord by remember { mutableStateOf<BeneficiaryRecord?>(null) }
    val snackbarHost = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.message, state.error) {
        val message = state.error ?: state.message
        if (message != null) {
            snackbarHost.showSnackbar(message)
            viewModel.clearMessages()
        }
    }

    BackHandler(enabled = isUnlocked && selectedTab != AppTab.HOME) {
        selectedTab = AppTab.HOME
    }

    if (!isUnlocked) {
        PinGate(
            pinSecurity = pinSecurity,
            onUnlocked = onUnlock,
            onEraseAll = {
                showEraseConfirmation = true
            }
        )
    } else {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHost) },
            bottomBar = {
                NavigationBar {
                    AppTab.values().forEach { tab ->
                        val icon = when (tab) {
                            AppTab.HOME -> Icons.Default.Home
                            AppTab.RECORDS -> Icons.Default.People
                            AppTab.WEBSITES -> Icons.Default.Language
                            AppTab.SETTINGS -> Icons.Default.Settings
                        }
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(icon, contentDescription = null) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        ) { padding ->
            when (selectedTab) {
                AppTab.HOME -> HomeScreen(
                    records = state.records,
                    modifier = Modifier.padding(padding),
                    onAddRecord = { editingRecord = newRecord() },
                    onOpenRecords = { selectedTab = AppTab.RECORDS }
                )
                AppTab.RECORDS -> BeneficiariesScreen(
                    records = state.records,
                    isLoading = state.isLoading,
                    modifier = Modifier.padding(padding),
                    onAdd = { editingRecord = newRecord() },
                    onEdit = { editingRecord = it },
                    onDelete = { deleteRecord = it },
                    onVerify = { verifyRecord = it }
                )
                AppTab.WEBSITES -> WebsiteScreen(
                    modifier = Modifier.padding(padding),
                    onNotice = { scope.launch { snackbarHost.showSnackbar(it) } }
                )
                AppTab.SETTINGS -> SettingsScreen(
                    recordCount = state.records.size,
                    geminiKeyConfigured = state.geminiKeyConfigured,
                    isTestingGemini = state.isTestingGemini,
                    modifier = Modifier.padding(padding),
                    onLock = onLock,
                    onErase = { showEraseConfirmation = true },
                    onSaveGeminiKey = viewModel::saveGeminiKey,
                    onTestGeminiConnection = viewModel::testGeminiConnection,
                    onRemoveGeminiKey = viewModel::removeGeminiKey
                )
            }
        }
    }

    editingRecord?.let { record ->
        RecordEditorDialog(
            record = record,
            onDismiss = { editingRecord = null },
            onSave = { record -> viewModel.save(record) { editingRecord = null } },
            onImportDocument = { uri, onImported, onError ->
                viewModel.importDocument(uri, onImported, onError)
            },
            onReadDocument = viewModel::readDocument,
            onDeleteDocument = viewModel::deleteDocument,
            isExtractingInformation = state.isExtractingInformation,
            geminiKeyConfigured = state.geminiKeyConfigured,
            onExtractInformation = viewModel::extractBeneficiaryInformation
        )
    }

    deleteRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { deleteRecord = null },
            title = { Text("Delete beneficiary?") },
            text = { Text("This permanently removes the encrypted record and its stored documents from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(record)
                    deleteRecord = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteRecord = null }) { Text("Cancel") }
            }
        )
    }

    verifyRecord?.let { record ->
        AlertDialog(
            onDismissRequest = { verifyRecord = null },
            title = { Text("Verify this record?") },
            text = { Text("Confirm that you reviewed the beneficiary details and supporting documents. This will mark the record as verified.") },
            confirmButton = {
                TextButton(onClick = {
                    val verifiedFields = BeneficiaryFields.labels.keys.filterTo(mutableSetOf()) { key ->
                        !BeneficiaryFields.value(record, key).isNullOrBlank()
                    }
                    viewModel.save(record.copy(verified = true, verifiedFields = verifiedFields))
                    verifyRecord = null
                }) { Text("Mark verified") }
            },
            dismissButton = {
                TextButton(onClick = { verifyRecord = null }) { Text("Cancel") }
            }
        )
    }

    if (showEraseConfirmation) {
        AlertDialog(
            onDismissRequest = { showEraseConfirmation = false },
            title = { Text("Erase all local data?") },
            text = { Text("All beneficiaries and encrypted documents on this device will be deleted. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.eraseAll {
                        pinSecurity.erasePin()
                        onLock()
                    }
                    showEraseConfirmation = false
                }) { Text("Erase all") }
            },
            dismissButton = {
                TextButton(onClick = { showEraseConfirmation = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun HomeScreen(
    records: List<BeneficiaryRecord>,
    modifier: Modifier = Modifier,
    onAddRecord: () -> Unit,
    onOpenRecords: () -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("FormPilot", style = MaterialTheme.typography.headlineMedium)
        Text("A private workspace for beneficiary registration.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricCard("Beneficiaries", records.size.toString(), Modifier.weight(1f))
            MetricCard("Verified", records.count { it.verified }.toString(), Modifier.weight(1f))
        }
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Keep records accurate", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Capture supporting documents, review extracted text, then verify records before using a website.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onAddRecord) { Text("Add beneficiary") }
            }
        }
        Text("Recent beneficiaries", style = MaterialTheme.typography.titleLarge)
        if (records.isEmpty()) {
            EmptyCard("No beneficiaries yet", "Add a record to start your first registration.")
        } else {
            records.take(3).forEach { record ->
                Card {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text(record.fullName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (record.verified) "Verified" else "Needs review",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            OutlinedButton(onClick = onOpenRecords, modifier = Modifier.fillMaxWidth()) {
                Text("View all beneficiaries")
            }
        }
        Card {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Privacy first", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Beneficiary records and imported documents are encrypted on this device. Website sign-in happens manually in the browser.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
            Text(title, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyCard(title: String, message: String) {
    Card {
        Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsScreen(
    recordCount: Int,
    geminiKeyConfigured: Boolean,
    isTestingGemini: Boolean,
    modifier: Modifier = Modifier,
    onLock: () -> Unit,
    onErase: () -> Unit,
    onSaveGeminiKey: (String) -> Unit,
    onTestGeminiConnection: () -> Unit,
    onRemoveGeminiKey: () -> Unit
) {
    var geminiApiKey by remember { mutableStateOf("") }
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Card {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("App lock", style = MaterialTheme.typography.titleMedium)
                Text("The app locks after five minutes in the background. PIN retry delays are stored on this device.")
                OutlinedButton(onClick = onLock) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Lock now")
                }
            }
        }
        Card {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AI assistance", style = MaterialTheme.typography.titleMedium)
                Text("Gemini connection settings")
                androidx.compose.material3.OutlinedTextField(
                    value = geminiApiKey,
                    onValueChange = { geminiApiKey = it },
                    label = { Text("Gemini API key") },
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        onSaveGeminiKey(geminiApiKey)
                        geminiApiKey = ""
                    },
                    enabled = geminiApiKey.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Save key encrypted") }
                Text(
                    if (geminiKeyConfigured) "An encrypted Gemini API key is saved on this device."
                    else "No Gemini API key is saved."
                )
                OutlinedButton(
                    onClick = onTestGeminiConnection,
                    enabled = geminiKeyConfigured && !isTestingGemini,
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (isTestingGemini) "Testing connection…" else "Test connection") }
                if (geminiKeyConfigured) {
                    TextButton(onClick = onRemoveGeminiKey) { Text("Remove saved key") }
                }
                Text(
                    "The connection test sends no beneficiary data. Keys in a distributed APK cannot be guaranteed secret; use a protected backend for production. Revoke any key shared in chat and save a replacement here.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Card {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Local data", style = MaterialTheme.typography.titleMedium)
                Text("$recordCount encrypted beneficiary record(s) stored on this device.")
                OutlinedButton(onClick = onErase) { Text("Erase all local data") }
            }
        }
    }
}

private fun newRecord() = BeneficiaryRecord(id = UUID.randomUUID().toString(), fullName = "")
