package app.pocketagent.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.pocketagent.graph
import app.pocketagent.ui.components.*
import app.pocketagent.ui.theme.*

data class ConsoleLine(val error: Boolean, val text: String)

/** "localhost:3000" -> "http://localhost:3000". Anything with a scheme is left alone. */
private fun normalize(raw: String): String {
    val t = raw.trim()
    return if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(t)) t else "http://$t"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewScreen(onClose: () -> Unit) {
    val g = LocalContext.current.graph
    var field by remember { mutableStateOf("localhost:3000") }
    var target by remember { mutableStateOf(normalize("localhost:3000")) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val console = remember { mutableStateListOf<ConsoleLine>() }
    var canBack by remember { mutableStateOf(false) }

    BackHandler(enabled = canBack) { web?.goBack() }
    DisposableEffect(Unit) { onDispose { web?.apply { stopLoading(); destroy() } } }

    val errors = console.count { it.error }
    val warns = console.size - errors

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(56.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(androidx.compose.material.icons.Icons.Outlined.Close, "Tutup", onClose)
            Box(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                UnderlineField("", field, { field = it }, mono = true, onDone = { target = normalize(field) })
            }
            IconBtn(androidx.compose.material.icons.Icons.Outlined.Refresh, "Muat ulang", { loadError = null; console.clear(); web?.reload() })
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Pa.c.line)) {
            if (progress in 1..99) Box(Modifier.fillMaxHeight().fillMaxWidth(progress / 100f).background(Pa.c.acc))
        }

        Box(Modifier.weight(1f).fillMaxWidth().background(androidx.compose.ui.graphics.Color.White)) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        // The previewed page is untrusted: no file or content provider access, no JS bridge.
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView, newProgress: Int) { progress = newProgress }
                            override fun onConsoleMessage(m: ConsoleMessage): Boolean {
                                val level = m.messageLevel()
                                if (level == ConsoleMessage.MessageLevel.ERROR || level == ConsoleMessage.MessageLevel.WARNING) {
                                    val where = m.sourceId().orEmpty().substringAfterLast('/').let { if (it.isBlank()) "" else " ($it:${m.lineNumber()})" }
                                    console += ConsoleLine(level == ConsoleMessage.MessageLevel.ERROR, m.message() + where)
                                    if (console.size > 100) console.removeAt(0)
                                }
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                loadError = null; canBack = view.canGoBack()
                            }
                            override fun onPageFinished(view: WebView, url: String) { canBack = view.canGoBack() }
                            override fun onReceivedError(view: WebView, req: WebResourceRequest, err: WebResourceError) {
                                if (req.isForMainFrame) loadError = err.description.toString()
                                else console += ConsoleLine(true, "Gagal memuat ${req.url.lastPathSegment ?: req.url}: ${err.description}")
                            }
                            override fun onReceivedHttpError(view: WebView, req: WebResourceRequest, res: WebResourceResponse) {
                                if (res.statusCode >= 400) console += ConsoleLine(true, "HTTP ${res.statusCode} ${req.url.path}")
                            }
                        }
                        web = this
                    }
                },
            )
            loadError?.let { e ->
                Column(Modifier.fillMaxSize().background(Pa.c.bg).padding(24.dp), verticalArrangement = Arrangement.Center) {
                    Text("Tidak bisa membuka halaman", color = Pa.c.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("$e. Pastikan server dev berjalan di Termux, lalu muat ulang.", color = Pa.c.mute, fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
                    Text("Alamat http hanya diizinkan untuk localhost dan 127.0.0.1. Alamat lain harus https.", color = Pa.c.mute, fontSize = 12.sp)
                }
            }
        }
        LaunchedEffect(target, web) { web?.let { loadError = null; it.loadUrl(target) } }

        Column(Modifier.fillMaxWidth().background(Pa.c.bg)) {
            Hairline()
            Column(Modifier.padding(16.dp)) {
                Text(
                    if (console.isEmpty()) "Konsol: tidak ada error atau peringatan" else "Konsol: $errors error, $warns peringatan",
                    color = Pa.c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                )
                if (console.isNotEmpty()) {
                    Column(Modifier.heightIn(max = 140.dp).verticalScroll(rememberScrollState()).padding(top = 6.dp)) {
                        console.takeLast(20).forEach {
                            Text(it.text, color = if (it.error) Pa.c.dan else Pa.c.warn, fontFamily = MonoFamily, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp))
                        }
                    }
                    PrimaryButton("Kirim error ke agent", {
                        g.handoff = "Halaman $target menghasilkan pesan konsol ini:\n```\n" +
                            console.takeLast(20).joinToString("\n") { (if (it.error) "ERROR " else "WARN ") + it.text } + "\n```\nPerbaiki penyebabnya.\n"
                        onClose()
                    }, Modifier.padding(top = 10.dp).fillMaxWidth())
                }
            }
        }
    }
}
