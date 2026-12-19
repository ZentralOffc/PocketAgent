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
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import app.pocketagent.R
import app.pocketagent.graph
import app.pocketagent.ui.components.EmptyState
import app.pocketagent.ui.components.Hairline
import app.pocketagent.ui.components.IconBtn
import app.pocketagent.ui.components.PaTopBar
import app.pocketagent.ui.components.StatusDot
import app.pocketagent.ui.components.TextAction
import app.pocketagent.ui.theme.MonoFamily
import app.pocketagent.ui.theme.Pa

data class ConsoleLine(val error: Boolean, val text: String)

/** "localhost:3000" -> "http://localhost:3000". Anything with a scheme is left alone. */
private fun normalize(raw: String): String {
    val t = raw.trim()
    return if (Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://").containsMatchIn(t)) t else "http://$t"
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewScreen(onAskAgent: () -> Unit) {
    val g = LocalContext.current.graph
    var field by rememberSaveable { mutableStateOf("localhost:3000") }
    var target by rememberSaveable { mutableStateOf(normalize("localhost:3000")) }
    var web by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    val console = remember { mutableStateListOf<ConsoleLine>() }
    var canBack by remember { mutableStateOf(false) }

    BackHandler(enabled = canBack) { web?.goBack() }
    DisposableEffect(Unit) { onDispose { web?.apply { stopLoading(); destroy() } } }

    val errors = console.count { it.error }
    val warns = console.size - errors
    val startPrompt = stringResource(R.string.preview_start_prompt, target)
    val failedLoad = stringResource(R.string.preview_failed_load)

    Column(Modifier.fillMaxSize()) {
        PaTopBar(title = stringResource(R.string.tab_preview))

        // Address row
        Row(
            Modifier.padding(start = 16.dp, end = 4.dp, bottom = 10.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp)).background(Pa.c.tint).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusDot(if (loadError != null) Pa.c.dan else if (progress in 1..99) Pa.c.warn else Pa.c.acc)
                Box(Modifier.weight(1f).padding(start = 10.dp)) {
                    BasicTextField(
                        value = field, onValueChange = { field = it }, singleLine = true,
                        textStyle = TextStyle(color = Pa.c.ink, fontFamily = MonoFamily, fontSize = 14.sp),
                        cursorBrush = SolidColor(Pa.c.acc),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go,
                        ),
                        keyboardActions = KeyboardActions(onGo = { target = normalize(field) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            IconBtn(Icons.Outlined.Refresh, stringResource(R.string.preview_reload), {
                loadError = null; console.clear()
                val t = normalize(field)
                if (t != target) target = t else web?.reload()
            })
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(Pa.c.line)) {
            if (progress in 1..99) Box(Modifier.fillMaxHeight().fillMaxWidth(progress / 100f).background(Pa.c.acc))
        }

        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(16.dp)).background(Color.White)
                .border(1.dp, Pa.c.line, RoundedCornerShape(16.dp)),
        ) {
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
                                else console += ConsoleLine(true, "$failedLoad ${req.url.lastPathSegment ?: req.url}: ${err.description}")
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
                Box(Modifier.fillMaxSize().background(Pa.c.bg)) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        EmptyState(
                            title = stringResource(R.string.preview_nothing_title),
                            body = stringResource(R.string.preview_nothing_body, e),
                            actionLabel = stringResource(R.string.preview_ask_start),
                            onAction = { g.handoff = startPrompt; onAskAgent() },
                        )
                        Text(
                            stringResource(R.string.preview_http_note), color = Pa.c.mute, fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
        LaunchedEffect(target, web) { web?.let { loadError = null; it.loadUrl(target) } }

        // Console
        Column(Modifier.fillMaxWidth().background(Pa.c.bg)) {
            Hairline()
            Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 10.dp)) {
                Row(Modifier.heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.preview_console), color = Pa.c.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (console.isEmpty()) stringResource(R.string.preview_console_clear)
                        else stringResource(R.string.preview_console_counts, errors, warns),
                        color = if (errors > 0) Pa.c.dan else Pa.c.mute, fontSize = 13.sp,
                        modifier = Modifier.padding(start = 10.dp).weight(1f),
                    )
                    if (console.isNotEmpty()) {
                        val ctxText = stringResource(R.string.preview_send_prompt, target)
                        TextAction(stringResource(R.string.preview_send), {
                            g.handoff = ctxText + "\n```\n" +
                                console.takeLast(20).joinToString("\n") { (if (it.error) "ERROR " else "WARN ") + it.text } + "\n```\n"
                            onAskAgent()
                        })
                    }
                }
                if (console.isNotEmpty()) {
                    Column(Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState())) {
                        console.takeLast(20).forEach {
                            Text(
                                it.text, color = if (it.error) Pa.c.dan else Pa.c.warn, fontFamily = MonoFamily,
                                fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
