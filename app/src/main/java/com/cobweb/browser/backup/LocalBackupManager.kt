package com.cobweb.browser.backup

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.cobweb.browser.data.prefs.BrowserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val spaces: List<JSONObject> = emptyList(),
    val tabs: List<JSONObject> = emptyList(),
    val bookmarks: List<JSONObject> = emptyList(),
    val hiddenElements: List<JSONObject> = emptyList(),
    val siteSettings: List<JSONObject> = emptyList(),
    val pinnedTabs: List<JSONObject> = emptyList(),
    val preferences: JSONObject? = null
)

/**
 * Versioned, portable local JSON backup + optional SAF folder sync.
 * Zero servers, zero accounts, zero telemetry.
 */
object LocalBackupManager {
    const val VERSION = 2
    const val SYNC_FILE_NAME = "cobweb-backup.json"

    fun serialize(data: BackupData): String {
        val root = JSONObject()
        root.put("app", "Cobweb")
        root.put("version", VERSION)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("spaces", JSONArray(data.spaces.map { JSONObject(it.toString()) }))
        root.put("tabs", JSONArray(data.tabs.map { JSONObject(it.toString()) }))
        root.put("bookmarks", JSONArray(data.bookmarks.map { JSONObject(it.toString()) }))
        root.put("hiddenElements", JSONArray(data.hiddenElements.map { JSONObject(it.toString()) }))
        root.put("siteSettings", JSONArray(data.siteSettings.map { JSONObject(it.toString()) }))
        root.put("pinnedTabs", JSONArray(data.pinnedTabs.map { JSONObject(it.toString()) }))
        data.preferences?.let { root.put("preferences", JSONObject(it.toString())) }
        return root.toString(2)
    }

    fun parse(json: String): BackupData {
        val root = JSONObject(json)
        fun array(key: String): List<JSONObject> {
            val arr = root.optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        }
        return BackupData(
            spaces = array("spaces"),
            tabs = array("tabs"),
            bookmarks = array("bookmarks"),
            hiddenElements = array("hiddenElements"),
            siteSettings = array("siteSettings"),
            pinnedTabs = array("pinnedTabs"),
            preferences = root.optJSONObject("preferences")
        )
    }

    fun preferencesToJson(p: BrowserPreferences): JSONObject = JSONObject().apply {
        put("searchEngine", p.searchEngine)
        put("customSearchTemplate", p.customSearchTemplate)
        put("suggestionsEnabled", p.suggestionsEnabled)
        put("httpsFirst", p.httpsFirst)
        put("shieldDefault", p.shieldDefault)
        put("blockThirdPartyCookies", p.blockThirdPartyCookies)
        put("themeMode", p.themeMode)
        put("darkenPages", p.darkenPages)
        put("pullToRefresh", p.pullToRefresh)
        put("tabViewMode", p.tabViewMode)
        put("sleepingTimeoutMinutes", p.sleepingTimeoutMinutes)
        put("autoCloseDays", p.autoCloseDays)
        put("newTabBackdrop", p.newTabBackdrop)
        put("privateScreenshotProtection", p.privateScreenshotProtection)
        put("autoPip", p.autoPip)
        put("dynamicColor", p.dynamicColor)
        put("reduceMotion", p.reduceMotion)
        put("downloadLocation", p.downloadLocation)
    }

    fun preferencesFromJson(json: JSONObject?, base: BrowserPreferences): BrowserPreferences {
        if (json == null) return base
        return base.copy(
            searchEngine = json.optString("searchEngine", base.searchEngine),
            customSearchTemplate = json.optString("customSearchTemplate", base.customSearchTemplate),
            suggestionsEnabled = json.optBoolean("suggestionsEnabled", base.suggestionsEnabled),
            httpsFirst = json.optBoolean("httpsFirst", base.httpsFirst),
            shieldDefault = json.optBoolean("shieldDefault", base.shieldDefault),
            blockThirdPartyCookies = json.optBoolean("blockThirdPartyCookies", base.blockThirdPartyCookies),
            themeMode = json.optString("themeMode", base.themeMode),
            darkenPages = json.optBoolean("darkenPages", base.darkenPages),
            pullToRefresh = json.optBoolean("pullToRefresh", base.pullToRefresh),
            tabViewMode = json.optString("tabViewMode", base.tabViewMode),
            sleepingTimeoutMinutes = json.optInt("sleepingTimeoutMinutes", base.sleepingTimeoutMinutes),
            autoCloseDays = json.optInt("autoCloseDays", base.autoCloseDays),
            newTabBackdrop = json.optString("newTabBackdrop", base.newTabBackdrop),
            privateScreenshotProtection = json.optBoolean("privateScreenshotProtection", base.privateScreenshotProtection),
            autoPip = json.optBoolean("autoPip", base.autoPip),
            dynamicColor = json.optBoolean("dynamicColor", base.dynamicColor),
            reduceMotion = json.optBoolean("reduceMotion", base.reduceMotion),
            downloadLocation = json.optString("downloadLocation", base.downloadLocation)
                .takeIf { it == "downloads" || it == "app" } ?: base.downloadLocation
        )
    }

    suspend fun write(context: Context, uri: Uri, data: BackupData) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
            out.write(serialize(data).toByteArray(Charsets.UTF_8))
        } ?: error("Could not open destination for export")
    }

    suspend fun read(context: Context, uri: Uri): BackupData = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Could not open backup file")
        parse(text)
    }

    /** Writes cobweb-backup.json into a user-picked SAF tree (folder sync). */
    suspend fun writeToTree(context: Context, treeUri: Uri, data: BackupData): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val existing = findSyncDocument(context, treeUri)
            val target = existing ?: DocumentsContract.createDocument(
                resolver,
                DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri)),
                "application/json",
                SYNC_FILE_NAME
            ) ?: error("Could not create sync file")
            resolver.openOutputStream(target, "wt")?.use { out ->
                out.write(serialize(data).toByteArray(Charsets.UTF_8))
            } ?: error("Could not open sync file")
        }
    }

    suspend fun readFromTree(context: Context, treeUri: Uri): Result<BackupData> = withContext(Dispatchers.IO) {
        runCatching {
            val doc = findSyncDocument(context, treeUri) ?: error("No $SYNC_FILE_NAME in sync folder")
            val text = context.contentResolver.openInputStream(doc)?.use { it.bufferedReader(Charsets.UTF_8).readText() }
                ?: error("Could not read sync file")
            parse(text)
        }
    }

    private fun findSyncDocument(context: Context, treeUri: Uri): Uri? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
            treeUri, DocumentsContract.getTreeDocumentId(treeUri)
        )
        context.contentResolver.query(
            childrenUri,
            arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1)
                if (name == SYNC_FILE_NAME) {
                    return DocumentsContract.buildDocumentUriUsingTree(treeUri, cursor.getString(0))
                }
            }
        }
        return null
    }

    /** Human-friendly folder label from a persisted tree URI. */
    fun syncFolderLabel(treeUri: String): String {
        if (treeUri.isBlank()) return "Off"
        return runCatching {
            val uri = Uri.parse(treeUri)
            val id = DocumentsContract.getTreeDocumentId(uri)
            id.substringAfterLast(':').ifBlank { id }.substringAfterLast('/')
        }.getOrDefault("Selected folder")
    }
}
