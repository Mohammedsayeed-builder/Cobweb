package com.cobweb.browser.ui.browser

import android.view.View
import android.webkit.WebView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.db.TabEntity

@Composable
fun WebViewHost(
    tab: TabEntity,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            val web = viewModel.obtainWebView(tab) ?: WebView(context)
            web.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                viewModel.onScrollChanged(scrollY, scrollY > oldScrollY)
            }
            web
        },
        update = { _ -> }
    )
}

@Composable
fun FullscreenVideoOverlay(
    view: View?,
    onPictureInPicture: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (view == null) return
    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        FloatingActionButton(
            onClick = onPictureInPicture,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(Icons.Default.PictureInPicture, contentDescription = "Picture in picture")
        }
    }
}
