package com.cobweb.browser.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cobwebDataStore: DataStore<Preferences> by preferencesDataStore(name = "cobweb_preferences")

data class BrowserPreferences(
    val searchEngine: String = "duckduckgo",
    val customSearchTemplate: String = "",
    val suggestionsEnabled: Boolean = false,
    val httpsFirst: Boolean = true,
    val shieldDefault: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val themeMode: String = "system",
    val darkenPages: Boolean = false,
    val pullToRefresh: Boolean = true,
    val tabViewMode: String = "grid",
    val sleepingTimeoutMinutes: Int = 30,
    val autoCloseDays: Int = 7,
    val newTabBackdrop: String = "solid",
    val privateScreenshotProtection: Boolean = true,
    val autoPip: Boolean = true,
    val dynamicColor: Boolean = false,
    val reduceMotion: Boolean = false,
    val downloadLocation: String = "downloads",
    val activeSpaceId: String = "personal",
    val syncFolderUri: String = "",
    val lastSyncAt: Long = 0L,
    val shieldLastUpdated: Long = 0L,
    val shieldFilterUrl: String = DEFAULT_SHIELD_URL
) {
    companion object {
        const val DEFAULT_SHIELD_URL =
            "https://raw.githubusercontent.com/Mohammedsayeed-builder/Cobweb/main/app/src/main/assets/shield/blocklist_domains.txt"
    }
}

private object Keys {
    val SEARCH_ENGINE = stringPreferencesKey("search_engine")
    val CUSTOM_SEARCH = stringPreferencesKey("custom_search_template")
    val SUGGESTIONS = booleanPreferencesKey("suggestions_enabled")
    val HTTPS_FIRST = booleanPreferencesKey("https_first")
    val SHIELD_DEFAULT = booleanPreferencesKey("shield_default")
    val BLOCK_THIRD_PARTY = booleanPreferencesKey("block_third_party_cookies")
    val THEME = stringPreferencesKey("theme_mode")
    val DARKEN_PAGES = booleanPreferencesKey("darken_pages")
    val PULL_REFRESH = booleanPreferencesKey("pull_to_refresh")
    val TAB_VIEW = stringPreferencesKey("tab_view_mode")
    val SLEEP_MINUTES = intPreferencesKey("sleeping_timeout_minutes")
    val AUTO_CLOSE_DAYS = intPreferencesKey("auto_close_days")
    val BACKDROP = stringPreferencesKey("new_tab_backdrop")
    val PRIVATE_SECURE = booleanPreferencesKey("private_screenshot_protection")
    val AUTO_PIP = booleanPreferencesKey("auto_pip")
    val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
    val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
    val DOWNLOAD_LOCATION = stringPreferencesKey("download_location")
    val ACTIVE_SPACE = stringPreferencesKey("active_space_id")
    val SYNC_FOLDER = stringPreferencesKey("sync_folder_uri")
    val LAST_SYNC = longPreferencesKey("last_sync_at")
    val SHIELD_UPDATED = longPreferencesKey("shield_last_updated")
    val SHIELD_URL = stringPreferencesKey("shield_filter_url")
}

private fun Preferences.decode(): BrowserPreferences = BrowserPreferences(
    searchEngine = this[Keys.SEARCH_ENGINE] ?: "duckduckgo",
    customSearchTemplate = this[Keys.CUSTOM_SEARCH] ?: "",
    suggestionsEnabled = this[Keys.SUGGESTIONS] ?: false,
    httpsFirst = this[Keys.HTTPS_FIRST] ?: true,
    shieldDefault = this[Keys.SHIELD_DEFAULT] ?: true,
    blockThirdPartyCookies = this[Keys.BLOCK_THIRD_PARTY] ?: true,
    themeMode = this[Keys.THEME] ?: "system",
    darkenPages = this[Keys.DARKEN_PAGES] ?: false,
    pullToRefresh = this[Keys.PULL_REFRESH] ?: true,
    tabViewMode = this[Keys.TAB_VIEW] ?: "grid",
    sleepingTimeoutMinutes = this[Keys.SLEEP_MINUTES] ?: 30,
    autoCloseDays = this[Keys.AUTO_CLOSE_DAYS] ?: 7,
    newTabBackdrop = this[Keys.BACKDROP] ?: "solid",
    privateScreenshotProtection = this[Keys.PRIVATE_SECURE] ?: true,
    autoPip = this[Keys.AUTO_PIP] ?: true,
    dynamicColor = this[Keys.DYNAMIC_COLOR] ?: false,
    reduceMotion = this[Keys.REDUCE_MOTION] ?: false,
    downloadLocation = this[Keys.DOWNLOAD_LOCATION] ?: "downloads",
    activeSpaceId = this[Keys.ACTIVE_SPACE] ?: "personal",
    syncFolderUri = this[Keys.SYNC_FOLDER] ?: "",
    lastSyncAt = this[Keys.LAST_SYNC] ?: 0L,
    shieldLastUpdated = this[Keys.SHIELD_UPDATED] ?: 0L,
    shieldFilterUrl = this[Keys.SHIELD_URL] ?: BrowserPreferences.DEFAULT_SHIELD_URL
)

class PreferencesRepository(private val context: Context) {
    val flow: Flow<BrowserPreferences> = context.cobwebDataStore.data.map { it.decode() }

    suspend fun update(transform: (BrowserPreferences) -> BrowserPreferences) {
        context.cobwebDataStore.edit { prefs ->
            val next = transform(prefs.decode())
            prefs[Keys.SEARCH_ENGINE] = next.searchEngine
            prefs[Keys.CUSTOM_SEARCH] = next.customSearchTemplate
            prefs[Keys.SUGGESTIONS] = next.suggestionsEnabled
            prefs[Keys.HTTPS_FIRST] = next.httpsFirst
            prefs[Keys.SHIELD_DEFAULT] = next.shieldDefault
            prefs[Keys.BLOCK_THIRD_PARTY] = next.blockThirdPartyCookies
            prefs[Keys.THEME] = next.themeMode
            prefs[Keys.DARKEN_PAGES] = next.darkenPages
            prefs[Keys.PULL_REFRESH] = next.pullToRefresh
            prefs[Keys.TAB_VIEW] = next.tabViewMode
            prefs[Keys.SLEEP_MINUTES] = next.sleepingTimeoutMinutes
            prefs[Keys.AUTO_CLOSE_DAYS] = next.autoCloseDays
            prefs[Keys.BACKDROP] = next.newTabBackdrop
            prefs[Keys.PRIVATE_SECURE] = next.privateScreenshotProtection
            prefs[Keys.AUTO_PIP] = next.autoPip
            prefs[Keys.DYNAMIC_COLOR] = next.dynamicColor
            prefs[Keys.REDUCE_MOTION] = next.reduceMotion
            prefs[Keys.DOWNLOAD_LOCATION] = next.downloadLocation
            prefs[Keys.ACTIVE_SPACE] = next.activeSpaceId
            prefs[Keys.SYNC_FOLDER] = next.syncFolderUri
            prefs[Keys.LAST_SYNC] = next.lastSyncAt
            prefs[Keys.SHIELD_UPDATED] = next.shieldLastUpdated
            prefs[Keys.SHIELD_URL] = next.shieldFilterUrl
        }
    }
}
