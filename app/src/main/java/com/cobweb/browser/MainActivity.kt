package com.cobweb.browser

import com.cobweb.browser.data.model.activeTab
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.cobweb.browser.data.model.SheetState
import com.cobweb.browser.ui.browser.BrowserScreen
import com.cobweb.browser.ui.theme.CobwebTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private lateinit var viewModel: BrowserViewModel

    private val filePicker = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) viewModel.clearFileChooser() else viewModel.deliverFileChooserUris(uris.toTypedArray())
    }

    private val exportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportBackup(it) }
    }

    private val importPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importBackup(it) }
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = AppContainer(applicationContext)
        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = BrowserViewModel(container) as T
        })[BrowserViewModel::class.java]

        handleIntent(intent)
        requestNeededPermissions()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val s = viewModel.state.value
                when {
                    s.omniboxExpanded -> viewModel.setOmniboxExpanded(false)
                    s.sheet != SheetState.None -> viewModel.setSheet(SheetState.None)
                    s.readerArticle != null -> viewModel.exitReaderMode()
                    s.curtainActive -> viewModel.cancelCurtainPicker()
                    s.findOpen -> viewModel.setFindOpen(false)
                    s.sslErrorHost != null -> viewModel.onSslErrorDismiss()
                    s.httpFallbackPromptHost != null -> viewModel.dismissHttpFallback()
                    viewModel.fullscreenView != null -> viewModel.setFullscreenView(null)
                    viewModel.goBackIfPossible() -> Unit
                    else -> finish()
                }
            }
        })

        setContent {
            val state by viewModel.state.collectAsState()
            val privateSecure = state.activeTab()?.isPrivate == true && state.prefs.privateScreenshotProtection
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val flags = if (privateSecure) android.view.WindowManager.LayoutParams.FLAG_SECURE else 0
                window.setFlags(flags, android.view.WindowManager.LayoutParams.FLAG_SECURE)
            }
            CobwebTheme(
                themeMode = state.prefs.themeMode,
                private = state.activeTab()?.isPrivate == true
            ) {
                BrowserScreen(
                    state = state,
                    viewModel = viewModel,
                    onCopyUrl = ::copyCurrentUrl,
                    onShareUrl = ::shareCurrentUrl,
                    onExportBackup = { exportPicker.launch("cobweb-backup-${System.currentTimeMillis()}.json") },
                    onImportBackup = { importPicker.launch(arrayOf("application/json", "text/plain")) },
                    onOpenDownload = { uri -> runCatching { openPickedFile(Uri.parse(uri)) } },
                    onEnterPip = ::enterPip
                )
            }
        }

        lifecycleScope.launch {
            viewModel.fileChooserRequested.collect { filePicker.launch("*/*") }
        }
        startSleepingTabsLoop()
    }

    private fun handleIntent(intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data?.let { uri ->
                if (uri.scheme == "http" || uri.scheme == "https") viewModel.openUrl(uri.toString())
            }
            Intent.ACTION_SEND -> if (intent.type == "text/plain") {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { text -> viewModel.submitInput(text.trim()) }
            }
        }
    }

    private fun requestNeededPermissions() {
        val missing = listOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.ACCESS_FINE_LOCATION
        ).filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
    }

    private fun copyCurrentUrl() {
        val url = viewModel.state.value.activeTab()?.url ?: return
        val cm = getSystemService(android.content.ClipboardManager::class.java)
        cm.setPrimaryClip(android.content.ClipData.newPlainText("URL", url))
        viewModel.showMessage("URL copied")
    }

    private fun shareCurrentUrl() {
        val url = viewModel.state.value.activeTab()?.url ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, url)
        }
        runCatching { startActivity(Intent.createChooser(intent, "Share via Cobweb")) }
    }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                enterPictureInPictureMode(
                    android.app.PictureInPictureParams.Builder().build()
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (viewModel.state.value.fullscreenVideo) enterPip()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        container.webViewPool?.resumeAll()
    }

    override fun onPause() {
        super.onPause()
        container.webViewPool?.pauseAll()
    }

    override fun onStop() {
        super.onStop()
        container.webViewPool?.pauseAll()
    }

    override fun onDestroy() {
        super.onDestroy()
        container.webViewPool?.destroyAll()
    }

    private fun startSleepingTabsLoop() {
        lifecycleScope.launch {
            while (isActive) {
                delay(60_000)
                container.webViewPool?.evictExcept(
                    activeId = viewModel.state.value.activeTabId.orEmpty(),
                    keepAwakeIds = viewModel.state.value.tabs.filter { it.keepAwake }.map { it.id }.toSet()
                )
                val timeout = viewModel.state.value.prefs.sleepingTimeoutMinutes
                if (timeout > 0) {
                    val cutoff = System.currentTimeMillis() - timeout * 60_000L
                    val active = viewModel.state.value.activeTabId
                    val idle = viewModel.state.value.tabs.filter {
                        it.id != active && !it.keepAwake && it.lastAccessedAt < cutoff
                    }
                    idle.forEach { viewModel.sleepTab(it.id) }
                }
            }
        }
    }

    fun openPickedFile(uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, contentResolver.getType(uri) ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(intent) }
    }

    fun sharedFileUri(file: File): Uri =
        FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
}
