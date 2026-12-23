package com.cobweb.browser.backup

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val spaces: List<JSONObject> = emptyList(),
    val bookmarks: List<JSONObject> = emptyList(),
    val hiddenElements: List<JSONObject> = emptyList(),
    val siteSettings: List<JSONObject> = emptyList(),
    val pinnedTabs: List<JSONObject> = emptyList()
)

/** Portable local JSON backup; no server, no account, no sync. */
object LocalBackupManager {
    const val VERSION = 1

    fun serialize(data: BackupData): String {
        val root = JSONObject()
        root.put("app", "Cobweb")
        root.put("version", VERSION)
        root.put("spaces", JSONArray(data.spaces.map { JSONObject(it.toString()) }))
        root.put("bookmarks", JSONArray(data.bookmarks.map { JSONObject(it.toString()) }))
        root.put("hiddenElements", JSONArray(data.hiddenElements.map { JSONObject(it.toString()) }))
        root.put("siteSettings", JSONArray(data.siteSettings.map { JSONObject(it.toString()) }))
        root.put("pinnedTabs", JSONArray(data.pinnedTabs.map { JSONObject(it.toString()) }))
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
            bookmarks = array("bookmarks"),
            hiddenElements = array("hiddenElements"),
            siteSettings = array("siteSettings"),
            pinnedTabs = array("pinnedTabs")
        )
    }

    suspend fun write(context: Context, uri: Uri, data: BackupData) = withContext(Dispatchers.IO) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(serialize(data).toByteArray(Charsets.UTF_8))
        } ?: error("Could not open destination for export")
    }

    suspend fun read(context: Context, uri: Uri): BackupData = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { input ->
            input.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("Could not open backup file")
        parse(text)
    }
}
