package com.cobweb.browser.ui.tabs

import androidx.compose.ui.graphics.asImageBitmap
import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.components.LetterBadge
import com.cobweb.browser.ui.theme.CardShape
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.SheetTopShape
import com.cobweb.browser.ui.theme.tintAccent
import java.io.File

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabSwitcherSheet(
    state: UiState,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    var filter by remember { mutableStateOf("") }
    var showPrivate by remember { mutableStateOf(false) }
    val filterFocus = remember { FocusRequester() }
    val space = state.spaces.firstOrNull { it.id == state.activeSpaceId }
    val accent = space?.colorHex ?: SpaceAccents.SLATE
    val visible = state.tabs.filter {
        it.isPrivate == showPrivate && (showPrivate || it.spaceId == state.activeSpaceId)
    }.filter {
        filter.isBlank() || it.title.contains(filter, true) || it.url.contains(filter, true)
    }
    val pinned = visible.filter { it.isPinned }
    val regular = visible.filter { !it.isPinned }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SheetTopShape)
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Tabs",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { runCatching { filterFocus.requestFocus() } }) {
                Icon(Icons.Default.Search, contentDescription = "Search open tabs")
            }
            IconButton(onClick = {
                val next = if (state.tabViewMode == "grid") "cards" else "grid"
                viewModel.updatePrefs { it.copy(tabViewMode = next) }
            }) {
                Icon(
                    if (state.tabViewMode == "grid") Icons.Default.ViewAgenda else Icons.Default.GridView,
                    contentDescription = "Toggle tab view"
                )
            }
            Text(
                "Private",
                fontSize = 12.sp,
                color = if (showPrivate) colors.privateAccent else colors.textSecondary,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (showPrivate) tintAccent(SpaceAccents.INDIGO, 0.14f, colors.surface) else colors.surfaceElevated)
                    .combinedClickable(onClick = { showPrivate = !showPrivate })
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }

        OutlinedTextField(
            value = filter,
            onValueChange = { filter = it },
            placeholder = { Text("Search open tabs", fontSize = 13.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().focusRequester(filterFocus).padding(vertical = 4.dp)
        )

        // Pinned shortcuts row
        if (pinned.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pinned.forEach { tab ->
                    val host = UrlClassifier.displayDomain(tab.url)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(tintAccent(accent, 0.12f, colors.surface))
                                .combinedClickable(
                                    onClick = { viewModel.activateTab(tab.id) },
                                    onLongClick = { viewModel.togglePin(tab.id) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            LetterBadge(host, accent, colors.surface, size = 48.dp)
                        }
                        Text(host.take(12), fontSize = 10.sp, color = colors.textSecondary, maxLines = 1)
                    }
                }
            }
            HorizontalDivider(color = colors.hairline)
        }

        // Active tabs
        if (regular.isEmpty() && pinned.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                Text("No tabs here yet", color = colors.textSecondary, fontSize = 14.sp)
            }
        } else if (state.tabViewMode == "grid") {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.height(360.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(regular, key = { it.id }) { tab ->
                    TabCard(tab, state.activeTabId == tab.id, accent, viewModel, large = false)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.height(360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(regular, key = { it.id }) { tab ->
                    TabCard(tab, state.activeTabId == tab.id, accent, viewModel, large = true)
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = colors.hairline)
        // Bottom Space bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.spaces.forEach { s ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (s.id == state.activeSpaceId) tintAccent(s.colorHex, 0.14f, colors.surface) else colors.surfaceElevated)
                        .combinedClickable(onClick = { viewModel.switchSpace(s.id) })
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(SpaceAccents.color(s.colorHex)))
                    Spacer(Modifier.width(6.dp))
                    Text(s.name, fontSize = 13.sp, color = colors.textPrimary)
                }
            }
            IconButton(onClick = { viewModel.setSheet(SheetState.Spaces) }) {
                Icon(Icons.Default.Add, contentDescription = "New Space")
            }
            Spacer(Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(tintAccent(accent, 0.14f, colors.surface))
                    .combinedClickable(onClick = { viewModel.newTab(showPrivate) })
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = SpaceAccents.color(accent))
                Spacer(Modifier.width(4.dp))
                Text("New Tab", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = colors.textPrimary)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabCard(
    tab: TabEntity,
    active: Boolean,
    accent: String,
    viewModel: BrowserViewModel,
    large: Boolean
) {
    val colors = cobwebPalette
    val host = UrlClassifier.displayDomain(tab.url)
    val thumbnail = tab.thumbnailPath?.let { File(it) }?.takeIf { it.exists() }
    val thumbnailBitmap = remember(tab.thumbnailPath) {
        thumbnail?.let { runCatching { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }.getOrNull() }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (!large) Modifier.aspectRatio(0.72f) else Modifier.height(150.dp))
            .clip(CardShape)
            .background(colors.canvas)
            .border(
                width = if (active) 2.dp else 1.dp,
                color = if (active) SpaceAccents.color(accent) else colors.hairline,
                shape = CardShape
            )
            .combinedClickable(
                onClick = { viewModel.activateTab(tab.id) },
                onLongClick = { viewModel.togglePin(tab.id) }
            )
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                if (thumbnailBitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = remember(thumbnailBitmap) { thumbnailBitmap.asImageBitmap() },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LetterBadge(host, accent, colors.surface, size = 52.dp)
                }
                if (tab.keepAwake) {
                    Text(
                        "☾",
                        fontSize = 16.sp,
                        color = colors.textSecondary,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surface)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tab.title.ifBlank { host.ifBlank { "New tab" } },
                    fontSize = 12.sp,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { viewModel.closeTab(tab.id) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close tab", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}
