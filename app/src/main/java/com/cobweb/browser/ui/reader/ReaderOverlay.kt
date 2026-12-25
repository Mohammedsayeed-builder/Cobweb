@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobweb.browser.ui.reader

import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.engine.Article
import com.cobweb.browser.ui.theme.CardShape
import com.cobweb.browser.ui.theme.ChipShape
import com.cobweb.browser.ui.theme.CobwebText
import java.util.Locale
import kotlin.math.roundToInt

private data class ReaderPalette(
    val bg: Color,
    val ink: Color,
    val muted: Color,
    val panel: Color,
    val panelBorder: Color
)

private fun readerPalette(theme: String, highContrast: Boolean): ReaderPalette {
    val (bg, ink, muted) = when (theme) {
        "sepia" -> if (highContrast) Triple(Color(0xFFF4EFE6), Color(0xFF000000), Color(0xFF1A120B))
        else Triple(Color(0xFFF4EFE6), Color(0xFF2B2118), Color(0xFF5E4F3F))
        "dark" -> if (highContrast) Triple(Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFFD6D6DE))
        else Triple(Color(0xFF141416), Color(0xFFECECF0), Color(0xFFA8A8B3))
        else -> if (highContrast) Triple(Color(0xFFFFFFFF), Color(0xFF000000), Color(0xFF262626))
        else Triple(Color(0xFFFAFAFB), Color(0xFF141417), Color(0xFF63636B))
    }
    val panel = when (theme) {
        "sepia" -> Color(0xFFFFFBF3)
        "dark" -> if (highContrast) Color(0xFF000000) else Color(0xFF1F1F23)
        else -> Color(0xFFFFFFFF)
    }
    val panelBorder = if (highContrast) ink else muted.copy(alpha = 0.35f)
    return ReaderPalette(bg, ink, muted, panel, panelBorder)
}

@Composable
fun ReaderOverlay(
    state: UiState,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val article = state.readerArticle ?: return
    var showAppearance by remember { mutableStateOf(false) }
    val highContrast = state.readerHighContrast
    val palette = readerPalette(state.readerTheme, highContrast)
    val scale = state.readerFontScale.coerceIn(MIN_SCALE, MAX_SCALE)
    val html = remember(article, state.readerTheme, state.readerSerif, scale, highContrast) {
        readerHtml(article, state, palette, scale)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(palette.bg)
                .statusBarsPadding()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.exitReaderMode() },
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Exit reading mode",
                    tint = palette.ink
                )
            }
            Text(
                text = "Reading mode",
                style = CobwebText.pageTitle,
                color = palette.ink,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { showAppearance = !showAppearance },
                modifier = Modifier
                    .size(48.dp)
                    .semantics {
                        contentDescription = "Reading appearance"
                        role = Role.Button
                    }
            ) {
                Text(
                    text = "Aa",
                    color = if (showAppearance) palette.bg else palette.ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(if (showAppearance) palette.ink else Color.Transparent)
                        .padding(top = 6.dp),
                    textAlign = TextAlign.Center
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        settings.javaScriptEnabled = false
                        settings.blockNetworkLoads = true
                        settings.blockNetworkImage = true
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.allowFileAccessFromFileURLs = false
                        settings.allowUniversalAccessFromFileURLs = false
                        settings.domStorageEnabled = false
                        settings.databaseEnabled = false
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.builtInZoomControls = false
                        settings.displayZoomControls = false
                        settings.textZoom = 100
                        setBackgroundColor(palette.bg.toArgb())
                    }
                },
                update = { web ->
                    web.setBackgroundColor(palette.bg.toArgb())
                    web.loadDataWithBaseURL(
                        "https://appassets.androidplatform.net/",
                        html,
                        "text/html; charset=utf-8",
                        "utf-8",
                        null
                    )
                }
            )

            if (showAppearance) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .combinedClickable(
                            onClickLabel = "Close appearance options",
                            onClick = { showAppearance = false }
                        )
                )
                ReaderAppearancePopover(
                    state = state,
                    palette = palette,
                    onTheme = { theme -> viewModel.setReaderAppearance(theme = theme) },
                    onSerif = { serif -> viewModel.setReaderAppearance(serif = serif) },
                    onScale = { value -> viewModel.setReaderAppearance(scale = value) },
                    onHighContrast = { enabled -> viewModel.setReaderAppearance(highContrast = enabled) },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                )
            }
        }
    }
}

@Composable
private fun ReaderAppearancePopover(
    state: UiState,
    palette: ReaderPalette,
    onTheme: (String) -> Unit,
    onSerif: (Boolean) -> Unit,
    onScale: (Float) -> Unit,
    onHighContrast: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val scale = state.readerFontScale.coerceIn(MIN_SCALE, MAX_SCALE)
    val percent = (scale * 100).roundToInt()
    Column(
        modifier = modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth()
            .clip(CardShape)
            .background(palette.panel)
            .border(1.dp, palette.panelBorder, CardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "APPEARANCE",
            style = CobwebText.sectionLabel,
            color = palette.muted
        )

        // Theme selector: Light / Sepia / Dark
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(ChipShape)
                .background(palette.ink.copy(alpha = 0.07f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("light" to "Light", "sepia" to "Sepia", "dark" to "Dark").forEach { (key, label) ->
                val selected = state.readerTheme == key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) palette.ink else Color.Transparent)
                        .semantics {
                            contentDescription = "$label theme${if (selected) ", selected" else ""}"
                            role = Role.Button
                        }
                        .combinedClickable(onClick = { onTheme(key) }),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = CobwebText.rowTitle,
                        color = if (selected) palette.panel else palette.ink,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        // Text size 85%–150%
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Text size", style = CobwebText.rowTitle, color = palette.ink)
                Text("$percent%", style = CobwebText.rowSubtitle, color = palette.muted)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ReaderStepButton(
                    label = "A−",
                    description = "Decrease text size",
                    palette = palette,
                    enabled = scale > MIN_SCALE,
                    onClick = { onScale((((scale - 0.05f) * 100f).roundToInt() / 100f).coerceIn(MIN_SCALE, MAX_SCALE)) }
                )
                Slider(
                    value = scale,
                    onValueChange = { raw ->
                        val stepped = (raw / 0.05f).roundToInt() * 0.05f
                        onScale(stepped.coerceIn(MIN_SCALE, MAX_SCALE))
                    },
                    valueRange = MIN_SCALE..MAX_SCALE,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.ink,
                        activeTrackColor = palette.ink,
                        inactiveTrackColor = palette.ink.copy(alpha = 0.2f)
                    ),
                    modifier = Modifier.weight(1f)
                )
                ReaderStepButton(
                    label = "A+",
                    description = "Increase text size",
                    palette = palette,
                    enabled = scale < MAX_SCALE,
                    onClick = { onScale((((scale + 0.05f) * 100f).roundToInt() / 100f).coerceIn(MIN_SCALE, MAX_SCALE)) }
                )
            }
        }

        ReaderSwitchRow(
            title = "Serif type",
            subtitle = if (state.readerSerif) "Serif" else "Sans",
            checked = state.readerSerif,
            palette = palette,
            onCheckedChange = onSerif
        )
        ReaderSwitchRow(
            title = "High contrast",
            subtitle = "Stronger text contrast",
            checked = state.readerHighContrast,
            palette = palette,
            onCheckedChange = onHighContrast
        )
    }
}

@Composable
private fun ReaderStepButton(
    label: String,
    description: String,
    palette: ReaderPalette,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(ChipShape)
            .background(palette.ink.copy(alpha = if (enabled) 0.08f else 0.03f))
            .semantics {
                contentDescription = description
                role = Role.Button
            }
            .combinedClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = CobwebText.rowTitle,
            color = if (enabled) palette.ink else palette.muted.copy(alpha = 0.6f),
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ReaderSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: ReaderPalette,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { role = Role.Switch }
            .combinedClickable(onClick = { onCheckedChange(!checked) }),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = CobwebText.rowTitle, color = palette.ink)
            Text(subtitle, style = CobwebText.rowSubtitle, color = palette.muted)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.panel,
                checkedTrackColor = palette.ink,
                checkedBorderColor = palette.ink,
                uncheckedThumbColor = palette.muted,
                uncheckedTrackColor = palette.ink.copy(alpha = 0.08f),
                uncheckedBorderColor = palette.muted
            )
        )
    }
}

private fun readerHtml(
    article: Article,
    state: UiState,
    palette: ReaderPalette,
    scale: Float
): String {
    val family = if (state.readerSerif) {
        "Georgia, 'Noto Serif', 'Times New Roman', serif"
    } else {
        "system-ui, -apple-system, 'Segoe UI', Roboto, sans-serif"
    }
    // Strip active content and remote media so Reader Mode makes zero network requests.
    val clean = article.content
        .replace(Regex("<(script|iframe|form|button|svg|img|video|audio|object|embed|noscript)\\b[^>]*>[\\s\\S]*?</\\1>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("<(img|iframe|video|audio|source|object|embed|base|link|meta)\\b[^>]*/?>", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\son[a-z]+\\s*=\\s*\"[^\"]*\"", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\son[a-z]+\\s*=\\s*'[^']*'", RegexOption.IGNORE_CASE), "")
        .replace(Regex("javascript:", RegexOption.IGNORE_CASE), "")
    val fontSizePx = String.format(Locale.US, "%.1f", 17f * scale)
    val colorHex = { c: Color ->
        String.format(Locale.US, "#%06X", 0xFFFFFF and c.toArgb())
    }
    return """
      <!doctype html><html><head><meta charset="utf-8">
      <meta name="viewport" content="width=device-width, initial-scale=1">
      <meta name="color-scheme" content="${if (state.readerTheme == "dark") "dark" else "light"}">
      <style>
        * { box-sizing: border-box; }
        html { background: ${colorHex(palette.bg)}; }
        body { background: ${colorHex(palette.bg)}; color: ${colorHex(palette.ink)}; font-family: $family;
               font-size: ${fontSizePx}px; line-height: 1.6; margin: 0;
               -webkit-text-size-adjust: 100%; overflow-wrap: break-word; word-break: break-word; }
        main { max-width: 640px; margin: 0 auto; padding: 20px 20px 96px; }
        h1 { font-size: 1.65em; line-height: 1.25; letter-spacing: -0.3px; margin: 0 0 12px; }
        h2, h3 { line-height: 1.3; margin: 1.4em 0 0.5em; }
        p { margin: 0 0 1.1em; }
        .meta { color: ${colorHex(palette.muted)}; font-size: 0.82em; margin-bottom: 28px; }
        a { color: ${colorHex(palette.ink)}; text-decoration: underline; text-underline-offset: 2px; }
        ul, ol { padding-left: 1.4em; }
        li { margin-bottom: 0.4em; }
        pre, code { font-family: ui-monospace, 'SFMono-Regular', Menlo, monospace; font-size: 0.88em;
                     white-space: pre-wrap; word-break: break-word; }
        pre { background: ${colorHex(palette.ink.copy(alpha = 0.06f))}; padding: 12px; border-radius: 10px; }
        blockquote { border-left: 2px solid ${colorHex(palette.muted)}; margin: 1.2em 0; padding-left: 16px; color: ${colorHex(palette.muted)}; }
        table { max-width: 100%; border-collapse: collapse; }
        img, figure { max-width: 100%; height: auto; }
        figcaption { color: ${colorHex(palette.muted)}; font-size: 0.85em; }
      </style></head><body><main>
      <h1>${escapeHtml(article.title)}</h1>
      <div class="meta">${escapeHtml(listOfNotNull(article.byline.ifBlank { null }, article.siteName.ifBlank { null }).joinToString(" · "))}</div>
      $clean
      </main></body></html>
    """.trimIndent()
}

private const val MIN_SCALE = 0.85f
private const val MAX_SCALE = 1.5f

private fun escapeHtml(text: String): String = text
    .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
