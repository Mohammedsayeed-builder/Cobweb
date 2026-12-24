package com.cobweb.browser.ui.browser

import com.cobweb.browser.ui.theme.cobwebPalette
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.model.UiState

@Composable
fun FindOnPageBar(state: UiState, viewModel: BrowserViewModel, modifier: Modifier = Modifier) {
    if (!state.findOpen) return
    val colors = cobwebPalette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .height(52.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        BasicTextField(
            value = state.findQuery,
            onValueChange = viewModel::onFindQuery,
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 8.dp),
            textStyle = TextStyle(fontSize = 15.sp, color = colors.textPrimary),
            decorationBox = { inner ->
                if (state.findQuery.isEmpty()) Text("Find on page", color = colors.textSecondary, fontSize = 15.sp)
                inner()
            }
        )
        Text(
            text = if (state.findTotal > 0) "${state.findActive + 1} of ${state.findTotal}" else state.findQuery.takeIf { it.isNotBlank() }?.let { "0 of 0" } ?: "",
            fontSize = 12.sp,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        IconButton(onClick = { viewModel.findNext(reverse = true) }, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Previous match")
        }
        IconButton(onClick = { viewModel.findNext(reverse = false) }, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Next match")
        }
        IconButton(onClick = { viewModel.setFindOpen(false) }, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Default.Close, contentDescription = "Close find")
        }
    }
}
