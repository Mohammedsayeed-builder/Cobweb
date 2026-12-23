package com.cobweb.browser.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
    val themeMode: String = "system",
    val darkenPages: Boolean = false,
    val tabViewMode: String = "grid",
    val sleepingTimeoutMinutes: Int = 30,
    val autoCloseDays: Int = 0,
    val newTabBackdrop: String = "solid",
    val privateScreenshotProtection: Boolean = true,
    val activeSpaceId: String = "personal"
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val CUSTOM_SEARCH = stringPreferencesKey("custom_search_template")
        val SUGGESTIONS = booleanPreferencesKey("suggestions_enabled")
        val HTTPS_FIRST = booleanPreferencesKey("https_first")
        val SHIELD_DEFAULT = booleanPreferencesKey("shield_default")
        val THEME = stringPreferencesKey("theme_mode")
        val DARKEN_PAGES = booleanPreferencesKey("darken_pages")
        val TAB_VIEW = stringPreferencesKey("tab_view_mode")
        val SLEEP_MINUTES = intPreferencesKey("sleeping_timeout_minutes")
        val AUTO_CLOSE_DAYS = intPreferencesKey("auto_close_days")
        val BACKDROP = stringPreferencesKey("new_tab_backdrop")
        val PRIVATE_SECURE = booleanPreferencesKey("private_screenshot_protection")
        val ACTIVE_SPACE = stringPreferencesKey("active_space_id")
    }

    val flow: Flow<BrowserPreferences> = context.cobwebDataStore.data.map { p ->
        BrowserPreferences(
            searchEngine = p[Keys.SEARCH_ENGINE] ?: "duckduckgo",
            customSearchTemplate = p[Keys.CUSTOM_SEARCH] ?: "",
            suggestionsEnabled = p[Keys.SUGGESTIONS] ?: false,
            httpsFirst = p[Keys.HTTPS_FIRST] ?: true,
            shieldDefault = p[Keys.SHIELD_DEFAULT] ?: true,
            themeMode = p[Keys.THEME] ?: "system",
            darkenPages = p[Keys.DARKEN_PAGES] ?: false,
            tabViewMode = p[Keys.TAB_VIEW] ?: "grid",
            sleepingTimeoutMinutes = p[Keys.SLEEP_MINUTES] ?: 30,
            autoCloseDays = p[Keys.AUTO_CLOSE_DAYS] ?: 0,
            newTabBackdrop = p[Keys.BACKDROP] ?: "solid",
            privateScreenshotProtection = p[Keys.PRIVATE_SECURE] ?: true,
            activeSpaceId = p[Keys.ACTIVE_SPACE] ?: "personal"
        )
    }

    suspend fun update(transform: (BrowserPreferences) -> BrowserPreferences) {
        context.cobwebDataStore.edit { prefs ->
            val current = BrowserPreferences(
                searchEngine = prefs[Keys.SEARCH_ENGINE] ?: "duckduckgo",
                customSearchTemplate = prefs[Keys.CUSTOM_SEARCH] ?: "",
                suggestionsEnabled = prefs[Keys.SUGGESTIONS] ?: false,
                httpsFirst = prefs[Keys.HTTPS_FIRST] ?: true,
                shieldDefault = prefs[Keys.SHIELD_DEFAULT] ?: true,
                themeMode = prefs[Keys.THEME] ?: "system",
                darkenPages = prefs[Keys.DARKEN_PAGES] ?: false,
                tabViewMode = prefs[Keys.TAB_VIEW] ?: "grid",
                sleepingTimeoutMinutes = prefs[Keys.SLEEP_MINUTES] ?: 30,
                autoCloseDays = prefs[Keys.AUTO_CLOSE_DAYS] ?: 0,
                newTabBackdrop = prefs[Keys.BACKDROP] ?: "solid",
                privateScreenshotProtection = prefs[Keys.PRIVATE_SECURE] ?: true,
                activeSpaceId = prefs[Keys.ACTIVE_SPACE] ?: "personal"
            )
            val next = transform(current)
            prefs[Keys.SEARCH_ENGINE] = next.searchEngine
            prefs[Keys.CUSTOM_SEARCH] = next.customSearchTemplate
            prefs[Keys.SUGGESTIONS] = next.suggestionsEnabled
            prefs[Keys.HTTPS_FIRST] = next.httpsFirst
            prefs[Keys.SHIELD_DEFAULT] = next.shieldDefault
            prefs[Keys.THEME] = next.themeMode
            prefs[Keys.DARKEN_PAGES] = next.darkenPages
            prefs[Keys.TAB_VIEW] = next.tabViewMode
            prefs[Keys.SLEEP_MINUTES] = next.sleepingTimeoutMinutes
            prefs[Keys.AUTO_CLOSE_DAYS] = next.autoCloseDays
            prefs[Keys.BACKDROP] = next.newTabBackdrop
            prefs[Keys.PRIVATE_SECURE] = next.privateScreenshotProtection
            prefs[Keys.ACTIVE_SPACE] = next.activeSpaceId
        }
    }
}
