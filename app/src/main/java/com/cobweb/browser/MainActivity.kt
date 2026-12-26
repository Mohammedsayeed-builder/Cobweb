package com.cobweb.browser

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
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
import com.cobweb.browser.data.model.activeTab
import com.cobweb.browser.ui.browser.BrowserScreen
import com.cobweb.browser.ui.theme.CobwebTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var container: AppContainer
    private lateinit var viewModel: BrowserViewModel
    private var pendingWebPermissionKind: String? = null

    private val filePicker = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) viewModel.clearFileChooser() else viewModel.deliverFileChooserUris(uris.toTypedArray())
    }

    private val exportPicker = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportBackup(it) }
    }

    private val importPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importBackup(it) }
    }

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.setSyncFolder(uri)
        }
    }

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    private val webPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
        val kind = pendingWebPermissionKind
        pendingWebPermissionKind = null
        if (kind != null) viewModel.onWebPermissionResult(kind, results)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        container = AppContainer(applicationContext)
        viewModel = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = BrowserViewModel(container) as T
        })[BrowserViewModel::class.java]

        handleIntent(intent)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val s = viewModel.state.value
                when {
                    s.fullscreenVideo -> viewModel.exitFullscreen()
                    s.peekLink != null -> viewModel.dismissPeek()
                    s.omniboxExpanded -> viewModel.setOmniboxExpanded(false)
                    s.sheet != SheetState.None -> viewModel.setSheet(SheetState.None)
                    s.readerArticle != null -> viewModel.exitReaderMode()
                    s.curtainActive -> viewModel.cancelCurtainPicker()
                    s.findOpen -> viewModel.setFindOpen(false)
                    s.sslErrorHost != null -> viewModel.onSslErrorDismiss()
                    s.httpFallbackPromptHost != null -> viewModel.dismissHttpFallback()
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
                private = state.activeTab()?.isPrivate == true,
                dynamicColor = state.prefs.dynamicColor,
                reduceMotion = state.prefs.reduceMotion
            ) {
                BrowserScreen(
                    state = state,
                    viewModel = viewModel,
                    onCopyUrl = ::copyCurrentUrl,
                    onShareUrl = ::shareCurrentUrl,
                    onExportBackup = { exportPicker.launch("cobweb-backup-${System.currentTimeMillis()}.json") },
                    onImportBackup = { importPicker.launch(arrayOf("application/json", "text/plain")) },
                    onPickSyncFolder = { folderPicker.launch(null) },
                    onOpenDownload = { uri -> runCatching { openPickedFile(Uri.parse(uri)) } },
                    onEnterPip = ::enterPip
                )
            }
        }

        lifecycleScope.launch {
            viewModel.fileChooserRequested.collect { filePicker.launch("*/*") }
        }
        lifecycleScope.launch {
            // Notifications are requested only when a download actually starts.
            viewModel.permissionRequests.collect { requestNotificationPermissionIfNeeded() }
        }
        lifecycleScope.launch {
            // Camera, microphone and location are requested only when a site asks for them.
            viewModel.webPermissionRequests.collect { prompt ->
                pendingWebPermissionKind = prompt.kind
                webPermissionLauncher.launch(prompt.permissions.toTypedArray())
            }
        }
        startMaintenanceLoop()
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

    /** Only POST_NOTIFICATIONS (on Android 13+) is requested, and only on demand. */
    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        permissionLauncher.launch(arrayOf(Manifest.permission.POST_NOTIFICATIONS))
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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val s = viewModel.state.value
        val activePlaying = s.activeTabId != null && s.activeTabId in s.playingTabs
        if (s.fullscreenVideo || (s.prefs.autoPip && activePlaying)) enterPip()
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
        if (isFinishing) {
            viewModel.onAppClosing()
            container.webViewPool?.destroyAll()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (::viewModel.isInitialized) viewModel.onTrimMemory(level)
    }

    private fun startMaintenanceLoop() {
        lifecycleScope.launch {
            while (isActive) {
                delay(60_000)
                viewModel.maintenanceTick()
            }
        }
    }

    fun openPickedFile(uri: Uri) {
        val contentUri = if (uri.scheme == "file") {
            val path = uri.path ?: return
            runCatching { FileProvider.getUriForFile(this, "$packageName.fileprovider", File(path)) }.getOrNull() ?: return
        } else uri
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, contentResolver.getType(contentUri) ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { startActivity(intent) }
    }

    fun sharedFileUri(file: File): Uri =
        FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
}
