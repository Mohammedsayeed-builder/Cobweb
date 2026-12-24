package com.cobweb.browser.ui.browser

import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.components.LetterBadge
import com.cobweb.browser.ui.components.WebLogo
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.tintAccent

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun NewTabScreen(
    state: UiState,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val space = state.spaces.firstOrNull { it.id == state.activeSpaceId }
    val accent = space?.colorHex ?: SpaceAccents.SLATE
    val backdrop = when (state.prefs.newTabBackdrop) {
        "gradient" -> Brush.verticalGradient(
            listOf(tintAccent(accent, 0.08f, colors.canvas), colors.canvas)
        )
        else -> null
    }
    val pinned = state.tabs.filter { it.isPinned && it.spaceId == state.activeSpaceId && !it.isPrivate }

    Box(
        modifier = modifier
            .fillMaxSize()
            .let { if (backdrop != null) it.background(backdrop) else it.background(colors.canvas) }
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            WebLogo(
                modifier = Modifier.size(72.dp),
                tint = colors.textPrimary,
                contentDescription = "Cobweb"
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = "Cobweb",
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "A quiet web browser  ·  🕸️",
                fontSize = 13.sp,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(44.dp))
            if (pinned.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    maxItemsInEachRow = 4
                ) {
                    pinned.take(8).forEach { tab ->
                        PinnedTile(tab, accent, colors.surface, colors.textSecondary, viewModel)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedTile(
    tab: TabEntity,
    accent: String,
    surface: Color,
    secondary: Color,
    viewModel: BrowserViewModel
) {
    val host = UrlClassifier.displayDomain(tab.url)
    val favicon = stateFavicon(host, viewModel)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(horizontal = 6.dp)
            .combinedClickable(
                onClick = { viewModel.activateTab(tab.id) },
                onLongClick = { viewModel.togglePin(tab.id) }
            )
    ) {
        Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            if (favicon != null) {
                androidx.compose.foundation.Image(
                    bitmap = favicon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(48.dp)
                        .background(tintAccent(accent, 0.10f, surface), RoundedCornerShape(14.dp))
                        .padding(8.dp)
                )
            } else {
                LetterBadge(host, accent, surface, size = 48.dp)
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            host.take(18),
            fontSize = 12.sp,
            color = secondary,
            maxLines = 1
        )
    }
}

@Composable
private fun stateFavicon(host: String, viewModel: BrowserViewModel): androidx.compose.ui.graphics.ImageBitmap? {
    val favicons by viewModel.state.collectAsState()
    val bitmap = favicons.favicons[host] ?: return null
    return androidx.compose.runtime.remember(bitmap) { bitmap.asImageBitmap() }
}
