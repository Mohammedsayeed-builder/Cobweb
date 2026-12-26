package com.cobweb.browser.ui.browser

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.cobweb.browser.BrowserViewModel
import com.cobweb.browser.data.db.TabEntity
import com.cobweb.browser.ui.theme.CobwebText

@Composable
fun WebViewHost(
    tab: TabEntity,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier,
    rendererEpoch: Int = 0
) {
    // Bumping the epoch after a renderer crash re-creates the AndroidView host so a
    // fresh WebView is attached; normal tab switches reuse the container.
    key(rendererEpoch) {
        AndroidView(
            modifier = modifier.fillMaxSize(),
            factory = { context ->
                FrameLayout(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { container ->
                // Swap the pooled WebView for the current tab without recreating the container.
                val web = viewModel.obtainWebView(tab)
                if (web != null && web.parent !== container) {
                    (web.parent as? ViewGroup)?.removeView(web)
                    container.removeAllViews()
                    web.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                        viewModel.onScrollChanged(scrollY, scrollY > oldScrollY)
                    }
                    container.addView(
                        web,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
            },
            onRelease = { container -> container.removeAllViews() }
        )
    }
}

@Composable
fun FullscreenVideoOverlay(
    view: View?,
    hint: Boolean,
    onPictureInPicture: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (view == null) return
    var dragY by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        dragY += dragAmount
                    },
                    onDragEnd = {
                        if (dragY > 80f) onExit()
                        dragY = 0f
                    },
                    onDragCancel = { dragY = 0f }
                )
            }
    ) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        if (hint) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 24.dp, end = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xCC18181B))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(
                    "Swipe down or press Back to exit fullscreen",
                    style = CobwebText.rowSubtitle,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
            }
        }
        IconButton(
            onClick = onPictureInPicture,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xAA18181B))
        ) {
            Icon(Icons.Default.PictureInPicture, contentDescription = "Picture in picture", tint = Color.White)
        }
    }
}
