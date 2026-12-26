package com.cobweb.browser.ui.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.components.EngineBadge
import com.cobweb.browser.ui.components.LetterBadge
import com.cobweb.browser.ui.components.WebLogo
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.PillShape
import com.cobweb.browser.ui.theme.SpaceAccents
import com.cobweb.browser.ui.theme.cobwebPalette
import com.cobweb.browser.ui.theme.tintAccent

private sealed interface PinEntry {
    val label: String
    data class Single(val tab: TabEntity) : PinEntry {
        override val label: String get() = tab.title.ifBlank { UrlClassifier.displayDomain(tab.url) }
    }
    data class Folder(val name: String, val tabs: List<TabEntity>) : PinEntry {
        override val label: String get() = name
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NewTabScreen(
    state: UiState,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    val space = state.spaces.firstOrNull { it.id == state.activeSpaceId }
    val accent = space?.colorHex ?: SpaceAccents.GRAPHITE
    var folderEditTab by remember { mutableStateOf<TabEntity?>(null) }
    val backdrop: Brush? = remember(state.prefs.newTabBackdrop, accent, colors.canvas, colors.isDark) {
        when (state.prefs.newTabBackdrop) {
            "gradient" -> Brush.verticalGradient(
                listOf(tintAccent(accent, 0.10f, colors.canvas), colors.canvas)
            )
            "mural" -> Brush.radialGradient(
                colors = listOf(
                    tintAccent(accent, 0.16f, colors.canvas),
                    tintAccent(accent, 0.05f, colors.canvas),
                    colors.canvas
                ),
                radius = 1400f
            )
            else -> null
        }
    }
    val pinned = state.tabs
        .filter { it.isPinned && it.spaceId == state.activeSpaceId && !it.isPrivate }
        .sortedBy { it.sortOrder }
    val entries: List<PinEntry> = remember(pinned) {
        val folders = LinkedHashMap<String, MutableList<TabEntity>>()
        val singles = mutableListOf<PinEntry>()
        pinned.forEach { tab ->
            val folder = tab.folder?.takeIf { it.isNotBlank() }
            if (folder != null) folders.getOrPut(folder) { mutableListOf() }.add(tab)
            else singles.add(PinEntry.Single(tab))
        }
        (singles + folders.map { (name, tabs) -> PinEntry.Folder(name, tabs) }).take(12)
    }
    val activePrivate = state.activeTab()?.isPrivate == true
    val recent = remember(state.history) {
        state.history.asSequence()
            .filter { it.url.startsWith("https://") || it.url.startsWith("http://") }
            .sortedByDescending { it.visitedAt }
            .map { it to UrlClassifier.displayDomain(it.url) }
            .filter { it.second.isNotBlank() }
            .distinctBy { it.second }
            .take(6)
            .toList()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (backdrop != null) Modifier.background(backdrop) else Modifier.background(colors.canvas))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            // Intentional breathing room: the top stays mostly empty.
            Spacer(Modifier.fillMaxWidth().weight(0.16f))
            Text(
                text = space?.name ?: "Cobweb",
                style = CobwebText.sectionLabel,
                color = colors.textMuted,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
            Spacer(Modifier.height(8.dp))
            WebLogo(
                modifier = Modifier.size(40.dp).align(Alignment.CenterHorizontally),
                tint = colors.textMuted,
                contentDescription = "Cobweb"
            )
            Spacer(Modifier.height(20.dp))
            HomeOmnibox(state, viewModel, activePrivate)
            if (!activePrivate && recent.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    recent.forEach { (entry, host) ->
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.surface.copy(alpha = 0.8f))
                                .border(1.dp, colors.hairline, RoundedCornerShape(12.dp))
                                .combinedClickable(onClick = { viewModel.openUrl(entry.url) })
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .semantics { contentDescription = "Open recent $host" },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                host,
                                style = CobwebText.rowSubtitle,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 140.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))

            if (entries.isNotEmpty()) {
                PinnedGrid(entries, state, accent, viewModel, onEditFolder = { folderEditTab = it })
            } else {
                Text(
                    text = "Pin a tab to keep it here",
                    style = CobwebText.rowSubtitle,
                    color = colors.textMuted,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
            Spacer(Modifier.weight(1f))

            // Quiet Spaces pill row, anchored above the omnibox pill.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.spaces.forEach { s ->
                    val active = s.id == state.activeSpaceId
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) tintAccent(s.colorHex, 0.14f, colors.surface) else colors.surface.copy(alpha = 0.7f))
                            .border(1.dp, if (active) SpaceAccents.color(s.colorHex).copy(alpha = 0.45f) else colors.hairline, RoundedCornerShape(10.dp))
                            .combinedClickable(onClick = { viewModel.switchSpace(s.id) })
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(SpaceAccents.color(s.colorHex))
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(s.name, style = CobwebText.rowSubtitle, color = if (active) colors.textPrimary else colors.textSecondary)
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(onClick = { viewModel.setSheet(SheetState.Spaces) }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Manage Spaces", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }

    folderEditTab?.let { tab ->
        var folderText by remember(tab.id) { mutableStateOf(tab.folder.orEmpty()) }
        AlertDialog(
            onDismissRequest = { folderEditTab = null },
            containerColor = colors.surface,
            title = { Text("Pin folder", style = CobwebText.pageTitle, color = colors.textPrimary) },
            text = {
                Column {
                    Text(
                        "Group pinned shortcuts into folders up to 3 levels deep (e.g. Work/Docs).",
                        style = CobwebText.rowSubtitle,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceElevated)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        BasicTextField(
                            value = folderText,
                            onValueChange = { folderText = it.take(80) },
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 15.sp, color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { inner ->
                                if (folderText.isEmpty()) {
                                    Text("Folder path (blank to remove)", style = CobwebText.rowTitle, color = colors.textMuted)
                                }
                                inner()
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setPinFolder(tab.id, folderText)
                    folderEditTab = null
                }) { Text("Move", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.togglePin(tab.id)
                        folderEditTab = null
                    }) { Text("Unpin", color = colors.danger) }
                    TextButton(onClick = { folderEditTab = null }) { Text("Cancel") }
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeOmnibox(
    state: UiState,
    viewModel: BrowserViewModel,
    isPrivate: Boolean
) {
    val colors = cobwebPalette
    var query by remember { mutableStateOf("") }
    val accent = if (isPrivate) colors.privateAccent else colors.accent
    val onSubmit = {
        val text = query.trim()
        if (text.isNotEmpty()) {
            viewModel.submitInput(text, private = isPrivate)
            query = ""
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PillShape)
            .background(if (isPrivate) colors.privateBg else colors.surface)
            .border(
                1.dp,
                if (isPrivate) colors.privateAccent.copy(alpha = 0.65f) else colors.hairline,
                PillShape
            )
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        EngineBadge(
            engineKey = state.prefs.searchEngine,
            privateMode = isPrivate,
            size = 28.dp
        )
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = query,
            onValueChange = { query = it.take(2048) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(fontSize = 15.sp, color = colors.textPrimary),
            cursorBrush = SolidColor(accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            decorationBox = { inner ->
                if (query.isEmpty()) {
                    Text(
                        if (isPrivate) "Search privately or enter address" else "Search or enter address",
                        style = CobwebText.omniboxDomain,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                inner()
            }
        )
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .widthIn(min = 52.dp)
                .height(48.dp)
                .clip(PillShape)
                .background(if (query.isBlank()) colors.surfaceElevated else accent)
                .combinedClickable(onClick = onSubmit)
                .semantics { contentDescription = "Go" }
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Go",
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (query.isBlank()) colors.textMuted else colors.onAccent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PinnedGrid(
    entries: List<PinEntry>,
    state: UiState,
    accent: String,
    viewModel: BrowserViewModel,
    onEditFolder: (TabEntity) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 12.dp
        val columns = if (maxWidth >= 600.dp) 6 else 4
        val tileWidth = (maxWidth - gap * (columns - 1)) / columns
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            entries.chunked(columns).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    row.forEach { entry ->
                        when (entry) {
                            is PinEntry.Single -> PinnedTile(
                                tab = entry.tab,
                                width = tileWidth,
                                state = state,
                                accent = accent,
                                viewModel = viewModel,
                                onEditFolder = onEditFolder
                            )
                            is PinEntry.Folder -> PinnedFolderTile(
                                name = entry.name,
                                tabs = entry.tabs,
                                width = tileWidth,
                                state = state,
                                accent = accent,
                                viewModel = viewModel,
                                onEditFolder = onEditFolder
                            )
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.width(tileWidth)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedTile(
    tab: TabEntity,
    width: Dp,
    state: UiState,
    accent: String,
    viewModel: BrowserViewModel,
    onEditFolder: (TabEntity) -> Unit
) {
    val colors = cobwebPalette
    val host = UrlClassifier.displayDomain(tab.url)
    val title = tab.title.ifBlank { host.ifBlank { "Pinned" } }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = { viewModel.openUrl(tab.url) },
                onLongClick = { onEditFolder(tab) }
            )
            .padding(vertical = 2.dp)
    ) {
        Box(modifier = Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            if (state.favicons.containsKey(host)) {
                Image(
                    bitmap = remember(state.favicons[host]) { state.favicons.getValue(host).asImageBitmap() },
                    contentDescription = null,
                    modifier = Modifier
                        .size(52.dp)
                        .background(tintAccent(accent, 0.10f, colors.surface), RoundedCornerShape(16.dp))
                        .padding(10.dp)
                )
            } else {
                LetterBadge(host.ifBlank { title }, accent, colors.surface, size = 52.dp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            fontSize = 11.sp,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedFolderTile(
    name: String,
    tabs: List<TabEntity>,
    width: Dp,
    state: UiState,
    accent: String,
    viewModel: BrowserViewModel,
    onEditFolder: (TabEntity) -> Unit
) {
    val colors = cobwebPalette
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(width)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = { tabs.firstOrNull()?.let { viewModel.openUrl(it.url) } },
                onLongClick = { tabs.firstOrNull()?.let(onEditFolder) }
            )
            .padding(vertical = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .border(1.dp, colors.hairline, RoundedCornerShape(16.dp))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.take(4).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        pair.forEach { tab ->
                            val host = UrlClassifier.displayDomain(tab.url)
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(tintAccent(accent, 0.14f, colors.surface)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    host.take(1).uppercase().ifBlank { "•" },
                                    fontSize = 9.sp,
                                    color = SpaceAccents.color(accent)
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = name.substringAfterLast('/'),
            fontSize = 11.sp,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
