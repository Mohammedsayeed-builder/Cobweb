package com.cobweb.browser.data.prefs

/**
 * Resets browsing preferences while keeping the user's data connections:
 * the active Space, sync folder binding and Shield filter timestamp survive.
 */
object PreferencesDefaults {
    fun reset(current: BrowserPreferences): BrowserPreferences =
        BrowserPreferences().copy(
            activeSpaceId = current.activeSpaceId,
            syncFolderUri = current.syncFolderUri,
            lastSyncAt = current.lastSyncAt,
            shieldLastUpdated = current.shieldLastUpdated
        )
}
