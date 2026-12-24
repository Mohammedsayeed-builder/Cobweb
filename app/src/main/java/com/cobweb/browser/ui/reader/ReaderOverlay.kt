package com.cobweb.browser.ui.reader

import androidx.compose.foundation.combinedClickable
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.TextFormat
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.engine.Article

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ReaderOverlay(
    state: UiState,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val article = state.readerArticle ?: return
    var showTypography by remember { mutableStateOf(false) }
    val palette = when (state.readerTheme) {
        "sepia" -> Triple(Color(0xFFF5EFE2), Color(0xFF3B2F23), Color(0xFF8C7B68))
        "dark" -> Triple(Color(0xFF16161A), Color(0xFFEAEAEF), Color(0xFF9E9EA8))
        else -> Triple(Color(0xFFFAFAFA), Color(0xFF141417), Color(0xFF63636B))
    }
    val (bg, ink, muted) = palette
    val fontPx = (14f + state.readerFontScale * 10f).toInt().coerceIn(14, 24)

    Column(modifier = modifier.fillMaxWidth().background(bg).statusBarsPadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { viewModel.exitReaderMode() }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back to webpage", tint = ink)
            }
            Text("Reading Mode", fontSize = 15.sp, color = ink, modifier = Modifier.weight(1f))
            IconButton(onClick = { showTypography = !showTypography }) {
                Icon(Icons.Default.TextFormat, contentDescription = "Typography", tint = ink)
            }
        }
        if (showTypography) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("light", "sepia", "dark").forEach { theme ->
                    Text(
                        theme.replaceFirstChar { it.uppercase() },
                        fontSize = 13.sp,
                        color = if (state.readerTheme == theme) ink else muted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (state.readerTheme == theme) muted.copy(alpha = 0.15f) else Color.Transparent)
                            .combinedClickable { viewModel.setReaderAppearance(theme = theme) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Text(
                    if (state.readerSerif) "Serif" else "Sans",
                    fontSize = 13.sp,
                    color = ink,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(muted.copy(alpha = 0.12f))
                        .combinedClickable { viewModel.setReaderAppearance(serif = !state.readerSerif) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
                Spacer(Modifier.weight(1f))
                Text("${fontPx}sp", fontSize = 12.sp, color = muted)
            }
            Slider(
                value = state.readerFontScale,
                onValueChange = { viewModel.setReaderAppearance(scale = it) },
                valueRange = 0f..1f,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { context ->
                WebView(context).apply {
                    settings.javaScriptEnabled = false
                    settings.blockNetworkLoads = true
                    settings.blockNetworkImage = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.useWideViewPort = false
                    settings.loadWithOverviewMode = true
                    settings.textZoom = fontPx * 100 / 16
                }
            },
            update = { web ->
                web.loadDataWithBaseURL(
                    "https://appassets.androidplatform.net/",
                    readerHtml(article, state, bg, ink, muted, fontPx),
                    "text/html", "utf-8", null
                )
            }
        )
    }
}

private fun readerHtml(
    article: Article,
    state: UiState,
    bg: Color,
    ink: Color,
    muted: Color,
    fontPx: Int
): String {
    val family = if (state.readerSerif) "Georgia, 'Times New Roman', serif" else "system-ui, Roboto, sans-serif"
    // Strip active content and remote media so Reader Mode makes zero network requests.
    val clean = article.content
        .replace(Regex("<(script|iframe|form|button|svg|img|video|audio)\\b[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<(img|iframe|video|audio|source)\\b[^>]*/?>", RegexOption.IGNORE_CASE), "")
    val colorHex = { c: Color -> "#%06X".format(0xFFFFFF and android.graphics.Color.argb(255, (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())) }
    return """
      <!doctype html><html><head><meta charset="utf-8">
      <meta name="viewport" content="width=device-width, initial-scale=1">
      <style>
        body { background:${colorHex(bg)}; color:${colorHex(ink)}; font-family:$family;
               font-size:${fontPx}px; line-height:1.6; margin:0; padding:24px 20px 80px; }
        main { max-width:65ch; margin:0 auto; }
        h1 { font-size:1.55em; line-height:1.25; letter-spacing:-0.3px; margin:0 0 12px; }
        .meta { color:${colorHex(muted)}; font-size:0.8em; margin-bottom:28px; }
        a { color:${colorHex(ink)}; text-decoration:underline; }
        pre, code { white-space:pre-wrap; word-break:break-word; }
        blockquote { border-left:2px solid ${colorHex(muted)}; margin:1.2em 0; padding-left:16px; color:${colorHex(muted)}; }
      </style></head><body><main>
      <h1>${escapeHtml(article.title)}</h1>
      <div class="meta">${escapeHtml(listOfNotNull(article.byline.ifBlank { null }, article.siteName.ifBlank { null }).joinToString(" · "))}</div>
      $clean
      </main></body></html>
    """.trimIndent()
}

private fun escapeHtml(text: String): String = text
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
