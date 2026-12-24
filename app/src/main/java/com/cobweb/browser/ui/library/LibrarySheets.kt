package com.cobweb.browser.ui.library

import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.db.HistoryEntity
import com.cobweb.browser.data.model.UiState
import com.cobweb.browser.search.UrlClassifier
import com.cobweb.browser.ui.theme.SheetTopShape
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BookmarksSheet(state: UiState, viewModel: BrowserViewModel, modifier: Modifier = Modifier) {
    val colors = cobwebPalette
    var query by remember { mutableStateOf("") }
    val items = state.bookmarks.filter { query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true) }
    LibraryContainer("Bookmarks", modifier) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            placeholder = { Text("Search bookmarks", fontSize = 13.sp) },
            singleLine = true, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        if (items.isEmpty()) EmptyNote("No bookmarks yet. Long-press the address bar to bookmark a page.")
        LazyColumn(modifier = Modifier.height(340.dp)) {
            items(items, key = { it.id }) { bm ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .combinedClickable(onClick = { viewModel.openUrl(bm.url) }),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(bm.title.ifBlank { UrlClassifier.displayDomain(bm.url) }, fontSize = 15.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(UrlClassifier.displayDomain(bm.url), fontSize = 12.sp, color = colors.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = { viewModel.deleteBookmark(bm) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete bookmark", tint = colors.textSecondary)
                    }
                }
                HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HistorySheet(state: UiState, viewModel: BrowserViewModel, modifier: Modifier = Modifier) {
    val colors = cobwebPalette
    var query by remember { mutableStateOf("") }
    val formatter = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
    val items = state.history.filter { query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true) }
    LibraryContainer("History", modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Search history", fontSize = 13.sp) },
                singleLine = true, modifier = Modifier.weight(1f).padding(bottom = 8.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Clear all", fontSize = 13.sp, color = colors.danger,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .combinedClickable(onClick = { viewModel.clearHistory() })
                    .padding(12.dp)
            )
        }
        if (items.isEmpty()) EmptyNote("No browsing history. Private tabs are never recorded.")
        LazyColumn(modifier = Modifier.height(340.dp)) {
            items(items, key = { it.id }) { entry ->
                HistoryRow(entry, formatter.format(Date(entry.visitedAt)), viewModel)
                HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryRow(entry: HistoryEntity, date: String, viewModel: BrowserViewModel) {
    val colors = cobwebPalette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .combinedClickable(onClick = { viewModel.openUrl(entry.url) }),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(entry.title.ifBlank { UrlClassifier.displayDomain(entry.url) }, fontSize = 15.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${UrlClassifier.displayDomain(entry.url)} · $date", fontSize = 12.sp, color = colors.textSecondary, maxLines = 1)
        }
        IconButton(onClick = { viewModel.deleteHistory(entry) }) {
            Icon(Icons.Default.Close, contentDescription = "Remove entry", tint = colors.textSecondary)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DownloadsSheet(
    state: UiState,
    viewModel: BrowserViewModel,
    onOpenDownload: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = cobwebPalette
    LibraryContainer("Downloads", modifier) {
        if (state.downloads.isEmpty()) EmptyNote("No downloads yet.")
        LazyColumn(modifier = Modifier.height(340.dp)) {
            items(state.downloads, key = { it.id }) { item ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, tint = colors.textSecondary)
                    Spacer(Modifier.width(12.dp))
                    Column(
                        Modifier
                            .weight(1f)
                            .combinedClickable(onClick = { item.uriString?.let(onOpenDownload) })
                    ) {
                        Text(item.fileName, fontSize = 15.sp, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (item.sizeBytes > 0) "${item.sizeBytes / 1024} KB" else "Downloading…",
                            fontSize = 12.sp, color = colors.textSecondary
                        )
                    }
                    IconButton(onClick = { viewModel.deleteDownload(item) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete download", tint = colors.danger)
                    }
                }
                HorizontalDivider(color = colors.hairline, thickness = 0.5.dp)
            }
        }
    }
}

@Composable
private fun LibraryContainer(title: String, modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    val colors = cobwebPalette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SheetTopShape)
            .background(colors.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(title, fontSize = 20.sp, color = colors.textPrimary)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun EmptyNote(text: String) {
    Text(text, fontSize = 13.sp, color = cobwebPalette.textSecondary, modifier = Modifier.padding(vertical = 28.dp))
}
