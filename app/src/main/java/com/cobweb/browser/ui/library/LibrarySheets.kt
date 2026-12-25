package com.cobweb.browser.ui.library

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.db.BookmarkEntity
import com.cobweb.browser.data.db.HistoryEntity
import com.cobweb.browser.data.model.DownloadItem
import com.cobweb.browser.data.model.FolderPath
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.theme.CardShape
import com.cobweb.browser.ui.theme.ChipShape
import com.cobweb.browser.ui.theme.CobwebText
import com.cobweb.browser.ui.theme.SheetTopShape
import com.cobweb.browser.ui.theme.cobwebPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryContainer(
    state: UiState,
    viewModel: BrowserViewModel,
    initialTab: String = "bookmarks",
    onOpenDownload: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    var query by remember { mutableStateOf("") }
    val q = query.trim()
    val bookmarks = state.bookmarks.filter { q.isBlank() || it.title.contains(q, true) || it.url.contains(q, true) || it.folder.orEmpty().contains(q, true) }
    val history = state.history.filter { q.isBlank() || it.title.contains(q, true) || it.url.contains(q, true) }
    val downloads = state.downloads.filter { q.isBlank() || it.fileName.contains(q, true) }
    val offline = state.offlinePages.filter { q.isBlank() || it.title.contains(q, true) || it.url.contains(q, true) }
    val archived = state.archivedTabs.filter { q.isBlank() || it.title.contains(q, true) || it.url.contains(q, true) }
    var showArchived by remember { mutableStateOf(false) }
    var moveTarget by remember { mutableStateOf<BookmarkEntity?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SheetTopShape)
            .background(colors.surface)
            .padding(top = 4.dp)
    ) {
        Text(
            "Library",
            style = CobwebText.displayTitle,
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        // Segmented tabs: Bookmarks | History | Downloads
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .height(48.dp)
                .clip(ChipShape)
                .background(colors.surfaceElevated)
                .padding(3.dp)
        ) {
            listOf(
                "bookmarks" to "Bookmarks",
                "history" to "History",
                "downloads" to "Downloads"
            ).forEach { (key, label) ->
                val selected = tab == key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .height(42.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) colors.surface else Color.Transparent)
                        .combinedClickable {
                            tab = key
                            query = ""
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = CobwebText.rowTitle,
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        // Search bar directly beneath the tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .height(48.dp)
                .clip(ChipShape)
                .background(colors.surfaceElevated)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = colors.textMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = TextStyle(fontSize = 15.sp, color = colors.textPrimary),
                cursorBrush = SolidColor(colors.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(
                            when (tab) {
                                "history" -> "Search history"
                                "downloads" -> "Search downloads"
                                else -> "Search bookmarks"
                            },
                            style = CobwebText.rowTitle,
                            color = colors.textMuted
                        )
                    }
                    inner()
                }
            )
            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .combinedClickable(onClick = { query = "" }),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Clear search", tint = colors.textMuted, modifier = Modifier.size(16.dp))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(470.dp)
        ) {
            when (tab) {
                "bookmarks" -> {
                    if (bookmarks.isEmpty()) {
                        EmptyNote("No bookmarks yet. Long-press the address bar to bookmark a page.")
                    } else {
                        val grouped = bookmarks.groupBy { it.folder ?: "" }.toSortedMap()
                        LazyColumn(Modifier.fillMaxWidth()) {
                            grouped.forEach { (folder, items) ->
                                if (folder.isNotEmpty()) {
                                    item(key = "folder-$folder") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Folder, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                folder.replace("/", " / "),
                                                style = CobwebText.sectionLabel,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }
                                items(items, key = { it.id }) { bm ->
                                    BookmarkRow(
                                        bm,
                                        colors,
                                        onClick = { viewModel.setSheet(com.cobweb.browser.data.model.SheetState.None); viewModel.openUrl(bm.url) },
                                        onMove = { moveTarget = bm },
                                        onDelete = { viewModel.deleteBookmark(bm) }
                                    )
                                    LibraryDivider()
                                }
                            }
                        }
                    }
                }
                "history" -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            label = "All history",
                            selected = !showArchived,
                            onClick = { showArchived = false }
                        )
                        FilterChip(
                            label = "Archived Tabs (${state.archivedTabs.size})",
                            selected = showArchived,
                            onClick = { showArchived = true }
                        )
                        Spacer(Modifier.weight(1f))
                        if (showArchived) {
                            if (state.archivedTabs.isNotEmpty()) {
                                Text(
                                    "Clear",
                                    style = CobwebText.rowSubtitle,
                                    color = colors.danger,
                                    modifier = Modifier
                                        .clip(ChipShape)
                                        .combinedClickable(onClick = { viewModel.clearArchivedTabs() })
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        } else if (state.history.isNotEmpty()) {
                            Text(
                                "Clear all",
                                style = CobwebText.rowSubtitle,
                                color = colors.danger,
                                modifier = Modifier
                                    .clip(ChipShape)
                                    .combinedClickable(onClick = { viewModel.clearHistory() })
                                    .padding(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                    }
                    if (showArchived) {
                        if (archived.isEmpty()) {
                            EmptyNote("No archived tabs. Idle tabs are kept here for 30 days instead of closing.")
                        } else {
                            val formatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
                            LazyColumn(Modifier.fillMaxWidth()) {
                                items(archived, key = { it.id }) { archivedTab ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .combinedClickable(onClick = { viewModel.restoreArchivedTab(archivedTab) })
                                            .padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                archivedTab.title.ifBlank { UrlClassifier.displayDomain(archivedTab.url) },
                                                style = CobwebText.rowTitle,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${UrlClassifier.displayDomain(archivedTab.url)} · archived ${formatter.format(Date(archivedTab.archivedAt))}",
                                                style = CobwebText.rowSubtitle,
                                                color = colors.textSecondary,
                                                maxLines = 1
                                            )
                                        }
                                        IconButton(onClick = { viewModel.restoreArchivedTab(archivedTab) }) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Restore tab", tint = colors.textSecondary)
                                        }
                                        IconButton(onClick = { viewModel.deleteArchivedTab(archivedTab) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete archived tab", tint = colors.textSecondary)
                                        }
                                    }
                                    LibraryDivider()
                                }
                            }
                        }
                    } else if (history.isEmpty()) {
                        EmptyNote("No browsing history. Private tabs are never recorded.")
                    } else {
                        val formatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                        LazyColumn(Modifier.fillMaxWidth()) {
                            items(history, key = { it.id }) { entry ->
                                HistoryRow(entry, formatter.format(Date(entry.visitedAt)), colors, viewModel)
                                LibraryDivider()
                            }
                        }
                    }
                }
                else -> {
                    if (downloads.isEmpty() && offline.isEmpty()) {
                        EmptyNote("No downloads yet.")
                    } else {
                        LazyColumn(Modifier.fillMaxWidth()) {
                            if (downloads.isNotEmpty()) {
                                item { SectionLabel("Downloads") }
                                items(downloads, key = { it.id.toString() + "-" + it.status }) { item ->
                                    DownloadRow(item, viewModel, colors, onOpenDownload)
                                    LibraryDivider()
                                }
                            }
                            if (offline.isNotEmpty()) {
                                item { SectionLabel("Saved offline") }
                                items(offline, key = { it.id }) { page ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .combinedClickable(onClick = { viewModel.openOfflinePage(page) })
                                            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                page.title.ifBlank { UrlClassifier.displayDomain(page.url) },
                                                style = CobwebText.rowTitle,
                                                color = colors.textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                UrlClassifier.displayDomain(page.url).ifBlank { page.url },
                                                style = CobwebText.rowSubtitle,
                                                color = colors.textSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        IconButton(onClick = { viewModel.deleteOfflinePage(page) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete saved page", tint = colors.textSecondary)
                                        }
                                    }
                                    LibraryDivider()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    moveTarget?.let { bookmark ->
        var folderText by remember(bookmark.id) { mutableStateOf(bookmark.folder.orEmpty()) }
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            containerColor = colors.surface,
            title = { Text("Move bookmark", style = CobwebText.pageTitle, color = colors.textPrimary) },
            text = {
                Column {
                    Text(
                        "Folder path · up to ${FolderPath.MAX_DEPTH} levels (e.g. Work/Docs)",
                        style = CobwebText.rowSubtitle,
                        color = colors.textSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(ChipShape)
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
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setBookmarkFolder(bookmark, folderText)
                    moveTarget = null
                }) { Text("Move", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { moveTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = cobwebPalette
    Text(
        label,
        style = CobwebText.rowSubtitle,
        color = if (selected) colors.textPrimary else colors.textSecondary,
        modifier = Modifier
            .clip(ChipShape)
            .background(if (selected) colors.surfaceElevated else colors.surface)
            .border(1.dp, if (selected) colors.hairline else Color.Transparent, ChipShape)
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookmarkRow(
    bm: BookmarkEntity,
    colors: com.cobweb.browser.ui.theme.CobwebColors,
    onClick: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .combinedClickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                bm.title.ifBlank { UrlClassifier.displayDomain(bm.url) },
                style = CobwebText.rowTitle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                UrlClassifier.displayDomain(bm.url).ifBlank { bm.url },
                style = CobwebText.rowSubtitle,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onMove) {
            Icon(Icons.Default.Folder, contentDescription = "Move bookmark to folder", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Delete bookmark", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(
    entry: HistoryEntity,
    date: String,
    colors: com.cobweb.browser.ui.theme.CobwebColors,
    viewModel: BrowserViewModel
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .combinedClickable(onClick = {
                viewModel.setSheet(com.cobweb.browser.data.model.SheetState.None)
                viewModel.openUrl(entry.url)
            })
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                entry.title.ifBlank { UrlClassifier.displayDomain(entry.url) },
                style = CobwebText.rowTitle,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "${UrlClassifier.displayDomain(entry.url)} · $date",
                style = CobwebText.rowSubtitle,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
        IconButton(onClick = { viewModel.deleteHistory(entry) }) {
            Icon(Icons.Default.Close, contentDescription = "Remove history entry", tint = colors.textSecondary, modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadRow(
    item: DownloadItem,
    viewModel: BrowserViewModel,
    colors: com.cobweb.browser.ui.theme.CobwebColors,
    onOpenDownload: (String) -> Unit
) {
    val paused = item.status == -1
    val running = item.status == android.app.DownloadManager.STATUS_RUNNING || item.status == android.app.DownloadManager.STATUS_PENDING
    val successful = item.status == android.app.DownloadManager.STATUS_SUCCESSFUL
    val failed = item.status == android.app.DownloadManager.STATUS_FAILED
    val fraction = if (item.sizeBytes > 0) (item.bytesDownloaded.toFloat() / item.sizeBytes).coerceIn(0f, 1f) else 0f
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = {
                if (successful) item.localUri?.let(onOpenDownload)
            })
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Download, contentDescription = null, tint = colors.textSecondary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.fileName,
                    style = CobwebText.rowTitle,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    when {
                        paused -> "Paused"
                        successful -> if (item.sizeBytes > 0) "${item.sizeBytes / 1024} KB · Saved" else "Saved"
                        failed -> "Download failed"
                        running && item.sizeBytes > 0 -> "${(fraction * 100).toInt()}% · ${item.bytesDownloaded / 1024} / ${item.sizeBytes / 1024} KB"
                        running -> "Downloading…"
                        else -> "Pending"
                    },
                    style = CobwebText.rowSubtitle,
                    color = colors.textSecondary
                )
            }
            when {
                paused -> IconButton(onClick = { viewModel.resumeDownload(item) }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Resume download", tint = colors.textPrimary)
                }
                running -> IconButton(onClick = { viewModel.pauseDownload(item) }) {
                    Icon(Icons.Default.Pause, contentDescription = "Pause download", tint = colors.textSecondary)
                }
                failed -> IconButton(onClick = { viewModel.retryDownload(item) }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Retry download", tint = colors.textSecondary)
                }
            }
            IconButton(onClick = { viewModel.deleteDownload(item) }) {
                Icon(Icons.Default.Delete, contentDescription = "Delete download", tint = colors.danger)
            }
        }
        if (running) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { if (item.sizeBytes > 0) fraction else 0f },
                color = colors.accent,
                trackColor = colors.surfaceElevated,
                modifier = Modifier.fillMaxWidth().padding(end = 12.dp).height(2.dp)
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        style = CobwebText.sectionLabel,
        color = cobwebPalette.textSecondary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)
    )
}

@Composable
private fun LibraryDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp)
            .height(1.dp)
            .background(cobwebPalette.hairline)
    )
}

@Composable
private fun EmptyNote(text: String) {
    Text(
        text,
        style = CobwebText.rowSubtitle,
        color = cobwebPalette.textMuted,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 32.dp)
    )
}
