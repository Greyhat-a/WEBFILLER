package ug.formpilot.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.http.SslError
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.json.JSONArray
import org.json.JSONObject

private const val SEGOP_HOST = "segop.mglsd.go.ug"
private const val SEGOP_REGISTRATION_URL =
    "https://segop.mglsd.go.ug/dashboard/registration/elder-registration"

private enum class GovernmentSystem(val title: String, val description: String) {
    SEGOP(
        title = "SEGOP",
        description = "Older Persons Registration"
    ),
    DMIS(
        title = "DMIS",
        description = "Disability Management Information System"
    )
}

@Composable
fun WebsiteScreen(
    modifier: Modifier = Modifier,
    onNotice: (String) -> Unit
) {
    var selectedSystem by remember { mutableStateOf<GovernmentSystem?>(null) }
    val context = LocalContext.current

    BackHandler(enabled = selectedSystem != null) {
        selectedSystem = null
    }

    if (selectedSystem == GovernmentSystem.SEGOP) {
        SegopBrowser(
            context = context,
            modifier = modifier,
            onBack = { selectedSystem = null },
            onNotice = onNotice
        )
    } else {
        WebsiteDirectory(
            modifier = modifier,
            selectedSystem = selectedSystem,
            onSelect = { system ->
                selectedSystem = system
                if (system == GovernmentSystem.DMIS) {
                    onNotice("The official DMIS website address has not been verified. No address was opened.")
                }
            }
        )
    }
}

@Composable
private fun WebsiteDirectory(
    modifier: Modifier,
    selectedSystem: GovernmentSystem?,
    onSelect: (GovernmentSystem) -> Unit
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Websites", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Choose a government system. Sign in on its official website using your own credentials.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        GovernmentSystem.values().forEach { system ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(system) }
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(system.title, style = MaterialTheme.typography.titleLarge)
                    Text(system.description, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (system == GovernmentSystem.SEGOP) {
                        Text("Open SEGOP in FormPilot", color = MaterialTheme.colorScheme.primary)
                    } else {
                        Text(
                            "Website address not verified — unavailable until confirmed",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
        if (selectedSystem == GovernmentSystem.DMIS) {
            Card {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("DMIS cannot be opened yet.", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "The project contains no DMIS address, and an official address could not be verified. " +
                            "FormPilot will not guess or open an unrelated site."
                    )
                }
            }
        }
        Text(
            "Website access does not require an AI API key. Passwords and authentication codes are entered only on the government website.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SegopBrowser(
    context: Context,
    modifier: Modifier,
    onBack: () -> Unit,
    onNotice: (String) -> Unit
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(SEGOP_REGISTRATION_URL) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var marker by remember { mutableStateOf("") }
    var sessionMarkerFound by remember { mutableStateOf(false) }
    var inspectedFields by remember { mutableStateOf<List<String>>(emptyList()) }
    var inspectionMessage by remember {
        mutableStateOf("Inspect the current SEGOP page to see its form structure.")
    }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> webView?.onResume()
                Lifecycle.Event.ON_PAUSE -> {
                    webView?.onPause()
                    CookieManager.getInstance().flush()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            webView?.let { view ->
                view.stopLoading()
                view.onPause()
                (view.parent as? android.view.ViewGroup)?.removeView(view)
                view.destroy()
            }
            CookieManager.getInstance().flush()
        }
    }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBack) { Text("Websites") }
            Column(modifier = Modifier.weight(1f)) {
                Text("SEGOP", style = MaterialTheme.typography.titleMedium)
                Text(
                    currentUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { webView?.goBack() },
                enabled = canGoBack,
                modifier = Modifier.weight(1f)
            ) { Text("Back") }
            OutlinedButton(
                onClick = { webView?.goForward() },
                enabled = canGoForward,
                modifier = Modifier.weight(1f)
            ) { Text("Forward") }
            OutlinedButton(
                onClick = {
                    errorMessage = null
                    isLoading = true
                    webView?.reload()
                },
                enabled = webView != null,
                modifier = Modifier.weight(1f)
            ) { Text("Refresh") }
            OutlinedButton(
                onClick = {
                    webView?.stopLoading()
                    isLoading = false
                    errorMessage = "Page loading was stopped."
                },
                enabled = isLoading,
                modifier = Modifier.weight(1f)
            ) { Text("Stop") }
        }

        Box(modifier = Modifier.fillMaxWidth().height(440.dp)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    WebView(viewContext).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.setSupportMultipleWindows(false)
                        settings.safeBrowsingEnabled = true
                        settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        CookieManager.getInstance().setAcceptCookie(true)
                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, false)
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest
                            ): Boolean {
                                val allowed = isAuthorisedSegopUrl(request.url)
                                if (!allowed) {
                                    onNotice("Navigation blocked: FormPilot only opens the verified SEGOP HTTPS domain.")
                                }
                                return !allowed
                            }

                            override fun onPageStarted(
                                view: WebView?,
                                url: String?,
                                favicon: Bitmap?
                            ) {
                                super.onPageStarted(view, url, favicon)
                                isLoading = true
                                errorMessage = null
                                sessionMarkerFound = false
                                inspectedFields = emptyList()
                                url?.let { currentUrl = it }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                isLoading = false
                                url?.let { currentUrl = it }
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    errorMessage = if (!hasNetworkConnection(context)) {
                                        "You appear to be offline. Reconnect to the internet, then refresh SEGOP."
                                    } else {
                                        "SEGOP could not be loaded. Check your connection or try again later."
                                    }
                                }
                            }

                            override fun onReceivedHttpError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                errorResponse: android.webkit.WebResourceResponse?
                            ) {
                                super.onReceivedHttpError(view, request, errorResponse)
                                if (request?.isForMainFrame == true) {
                                    isLoading = false
                                    errorMessage = "SEGOP returned an HTTP error (${errorResponse?.statusCode ?: "unknown"})."
                                }
                            }

                            override fun onReceivedSslError(
                                view: WebView?,
                                handler: SslErrorHandler?,
                                error: SslError?
                            ) {
                                handler?.cancel()
                                isLoading = false
                                errorMessage = "SEGOP's HTTPS certificate could not be verified. Navigation was stopped."
                            }
                        }
                        webView = this
                        loadUrl(SEGOP_REGISTRATION_URL)
                    }
                },
                update = { webView = it }
            )

            if (isLoading || errorMessage != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator()
                        Text("Loading SEGOP…", modifier = Modifier.padding(top = 12.dp))
                    } else {
                        Text(
                            errorMessage.orEmpty(),
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Button(
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                webView?.loadUrl(currentUrl)
                            },
                            modifier = Modifier.padding(top = 12.dp)
                        ) { Text("Try again") }
                    }
                }
            }
        }

        Card {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Read-only page tools", style = MaterialTheme.typography.titleMedium)
                Text(
                    "These tools inspect visible page text or form structure only. They do not read field values or submit forms.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = marker,
                    onValueChange = {
                        marker = it
                        sessionMarkerFound = false
                    },
                    label = { Text("Visible text expected after sign-in") },
                    supportingText = { Text("This is a page-text check, not proof of account authentication.") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        val value = marker.trim()
                        if (value.isBlank()) {
                            sessionMarkerFound = false
                            onNotice("Enter visible page text before checking for its presence.")
                        } else {
                            val script = """
                                (function() {
                                  const marker = ${JSONObject.quote(value)};
                                  const bodyText = document.body ? document.body.innerText : "";
                                  return JSON.stringify({
                                    matched: bodyText.includes(marker),
                                    url: location.href
                                  });
                                })()
                            """.trimIndent()
                            webView?.evaluateJavascript(script) { result ->
                                val parsed = parseJavascriptJson(result)
                                val resultHost = runCatching {
                                    Uri.parse(parsed?.optString("url").orEmpty()).host
                                }.getOrNull()
                                sessionMarkerFound =
                                    parsed?.optBoolean("matched", false) == true && resultHost == SEGOP_HOST
                                onNotice(
                                    if (sessionMarkerFound) {
                                        "The visible text was found on the SEGOP domain; this does not verify account identity."
                                    } else {
                                        "The visible text was not found on the current SEGOP page."
                                    }
                                )
                            } ?: run {
                                sessionMarkerFound = false
                                onNotice("Wait for the SEGOP page to open before checking its visible text.")
                            }
                        }
                    },
                    enabled = !isLoading && errorMessage == null,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Check visible text") }
                Text(
                    if (sessionMarkerFound) "Visible text found on SEGOP."
                    else "No visible-text match has been checked.",
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedButton(
                    onClick = {
                        val script = """
                            (function() {
                              const fields = Array.from(document.querySelectorAll("input, textarea, select"));
                              return JSON.stringify(fields.map((el) => ({
                                tag: el.tagName.toLowerCase(),
                                type: (el.type || "").toLowerCase(),
                                label: (el.labels && el.labels.length)
                                  ? Array.from(el.labels).map((label) => label.innerText).join(" ").trim()
                                  : (el.getAttribute("aria-label") || ""),
                                name: el.name || "",
                                id: el.id || "",
                                required: !!el.required
                              })));
                            })()
                        """.trimIndent()
                        webView?.evaluateJavascript(script) { result ->
                            val fields = parseJavascriptArray(result)
                            if (fields == null) {
                                inspectionMessage = "The page could not be inspected. Reload the page and try again."
                                inspectedFields = emptyList()
                            } else {
                                inspectedFields = fields
                                inspectionMessage = if (fields.isEmpty()) {
                                    "No supported form fields were found on the current page."
                                } else {
                                    "Found ${fields.size} field(s). Values are not read or stored."
                                }
                            }
                        } ?: run {
                            inspectionMessage = "Wait for the SEGOP page to open before inspecting it."
                        }
                    },
                    enabled = !isLoading && errorMessage == null,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Inspect current form") }
                Text(inspectionMessage, style = MaterialTheme.typography.bodyMedium)
                inspectedFields.take(80).forEach { Text(it) }
                if (inspectedFields.size > 80) Text("Showing first 80 fields.")
            }
        }
    }
}

private fun isAuthorisedSegopUrl(uri: Uri): Boolean =
    uri.scheme == "https" && uri.host == SEGOP_HOST

private fun parseJavascriptJson(result: String?): JSONObject? {
    if (result.isNullOrBlank() || result == "null") return null
    return runCatching { JSONObject("""{"value":$result}""").optString("value") }
        .getOrNull()
        ?.let { runCatching { JSONObject(it) }.getOrNull() }
}

private fun parseJavascriptArray(result: String?): List<String>? {
    if (result.isNullOrBlank() || result == "null") return null
    val json = runCatching { JSONObject("""{"value":$result}""").optString("value") }.getOrNull()
        ?: return null
    return runCatching {
        val array = JSONArray(json)
        List(array.length()) { index ->
            val field = array.getJSONObject(index)
            val label = field.optString("label")
                .ifBlank { field.optString("name").ifBlank { field.optString("id") } }
            val required = if (field.optBoolean("required")) "required" else "optional"
            "${field.optString("tag")} ${field.optString("type")} · ${label.ifBlank { "(unlabelled)" }} · $required"
        }
    }.getOrNull()
}

private fun hasNetworkConnection(context: Context): Boolean {
    val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = connectivityManager.activeNetwork ?: return false
    val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
