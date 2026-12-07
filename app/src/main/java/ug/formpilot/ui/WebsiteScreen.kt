package ug.formpilot.ui

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.SslErrorHandler
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

private const val SEGOP_HOST = "segop.mglsd.go.ug"
private const val SEGOP_REGISTRATION_URL =
    "https://segop.mglsd.go.ug/dashboard/registration/elder-registration"

@Composable
fun WebsiteScreen(
    modifier: Modifier = Modifier,
    onNotice: (String) -> Unit
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember { mutableStateOf(SEGOP_REGISTRATION_URL) }
    var pageTitle by remember { mutableStateOf("Connecting to SEGOP…") }
    var marker by remember { mutableStateOf("") }
    var sessionVerified by remember { mutableStateOf(false) }
    var inspectedFields by remember { mutableStateOf<List<String>>(emptyList()) }
    var inspectionMessage by remember { mutableStateOf("Inspect the live page to see its form fields.") }

    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Websites", style = MaterialTheme.typography.headlineMedium)
        Text("SEGOP Older Persons Registration", style = MaterialTheme.typography.titleLarge)
        Text("Sign in yourself. FormPilot does not capture website passwords or submit registrations.")
        OutlinedTextField(
            value = marker,
            onValueChange = { marker = it; sessionVerified = false },
            label = { Text("Signed-in page marker (exact visible text)") },
            supportingText = { Text("Set a phrase that only appears after sign-in. It is checked against page text; no sign-in means no population.") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                val value = marker.trim()
                if (value.isBlank()) {
                    sessionVerified = false
                    onNotice("Set a signed-in marker before checking the page.")
                } else {
                    val script = """
                        (function() {
                          const marker = ${JSONObject.quote(value)};
                          const bodyText = document.body ? document.body.innerText : "";
                          return JSON.stringify({
                            matched: bodyText.includes(marker),
                            title: document.title || "",
                            url: location.href
                          });
                        })()
                    """.trimIndent()
                    webView?.evaluateJavascript(script) { result ->
                        val parsed = parseJavascriptJson(result)
                        val matches = parsed?.optBoolean("matched", false) == true
                        val resultHost = runCatching { Uri.parse(parsed?.optString("url").orEmpty()).host }.getOrNull()
                        sessionVerified = matches && resultHost == SEGOP_HOST
                        pageTitle = parsed?.optString("title").orEmpty().ifBlank { "SEGOP page" }
                        onNotice(
                            if (sessionVerified) "Signed-in marker found on the authorised SEGOP domain."
                            else "Sign-in could not be verified. Form filling remains disabled."
                        )
                    } ?: run {
                        sessionVerified = false
                        onNotice("Open the SEGOP page before checking sign-in.")
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Check signed-in status") }
        Text(
            if (sessionVerified) "Session marker verified — review the page before continuing."
            else "Session not verified — inspect-only mode.",
            color = MaterialTheme.colorScheme.primary
        )
        OutlinedButton(
            onClick = {
                val target = Uri.parse(currentUrl)
                if (target.scheme == "https" && target.host == SEGOP_HOST) {
                    webView?.loadUrl(target.toString())
                    inspectedFields = emptyList()
                    sessionVerified = false
                } else {
                    onNotice("Navigation blocked: only the authorised SEGOP HTTPS domain is allowed.")
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open registration page") }
        Text(pageTitle, style = MaterialTheme.typography.titleSmall)
        Text(currentUrl, color = MaterialTheme.colorScheme.onSurfaceVariant)
        AndroidView(
            modifier = Modifier.fillMaxWidth().height(440.dp),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.javaScriptCanOpenWindowsAutomatically = false
                    settings.setSupportMultipleWindows(false)
                    settings.safeBrowsingEnabled = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest
                        ): Boolean {
                            val allowed = isAuthorisedUrl(request.url)
                            if (!allowed) {
                                onNotice("Navigation blocked: only the authorised SEGOP HTTPS domain is allowed.")
                            }
                            return !allowed
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            sessionVerified = false
                            inspectedFields = emptyList()
                            url?.let { currentUrl = it }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            url?.let { currentUrl = it }
                            pageTitle = view?.title.orEmpty().ifBlank { "SEGOP page" }
                        }

                        override fun onReceivedSslError(
                            view: WebView?,
                            handler: SslErrorHandler?,
                            error: android.net.http.SslError?
                        ) {
                            handler?.cancel()
                            onNotice("The site's HTTPS certificate could not be verified. Navigation was stopped.")
                        }
                    }
                    webView = this
                    loadUrl(SEGOP_REGISTRATION_URL)
                }
            },
            update = { webView = it }
        )
        Button(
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
                        inspectionMessage = "The page could not be inspected. Try reloading after signing in."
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
                    inspectionMessage = "Open the SEGOP page before inspecting."
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Inspect current form") }
        Card {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(inspectionMessage, style = MaterialTheme.typography.titleSmall)
                inspectedFields.take(80).forEach { Text(it) }
                if (inspectedFields.size > 80) Text("Showing first 80 fields.")
            }
        }
        Card {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("Manual entry is enabled; automatic population is not.", style = MaterialTheme.typography.titleSmall)
                Text("Live SEGOP selectors, dependent dropdowns, and signed-in markers have not been independently validated. Never submit automatically.")
            }
        }
    }
}

private fun isAuthorisedUrl(uri: Uri): Boolean =
    uri.scheme == "https" && uri.host == SEGOP_HOST

private fun parseJavascriptJson(result: String?): JSONObject? {
    if (result.isNullOrBlank() || result == "null") return null
    return runCatching { JSONObject("""{"value":$result}""").optString("value") }
        .getOrNull()
        ?.let { runCatching { JSONObject(it) }.getOrNull() }
}

private fun parseJavascriptArray(result: String?): List<String>? {
    if (result.isNullOrBlank() || result == "null") return null
    val json = runCatching { JSONObject("""{"value":$result}""").optString("value") }.getOrNull() ?: return null
    return runCatching {
        val array = JSONArray(json)
        List(array.length()) { index ->
            val field = array.getJSONObject(index)
            val label = field.optString("label").ifBlank { field.optString("name").ifBlank { field.optString("id") } }
            val required = if (field.optBoolean("required")) "required" else "optional"
            "${field.optString("tag")} ${field.optString("type")} · ${label.ifBlank { "(unlabelled)" }} · $required"
        }
    }.getOrNull()
}
