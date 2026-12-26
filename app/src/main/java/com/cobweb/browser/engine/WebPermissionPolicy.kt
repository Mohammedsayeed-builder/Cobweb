package com.cobweb.browser.engine

/**
 * Pure permission policy shared by WebChromeClient and JVM unit tests.
 * Uses literal Android permission / WebView resource strings so it is safe off-device.
 */
object WebPermissionPolicy {
    const val KIND_MEDIA = "media"
    const val KIND_LOCATION = "location"

    const val RESOURCE_VIDEO = "android.webkit.resource.VIDEO_CAPTURE"
    const val RESOURCE_AUDIO = "android.webkit.resource.AUDIO_CAPTURE"

    const val PERM_CAMERA = "android.permission.CAMERA"
    const val PERM_MIC = "android.permission.RECORD_AUDIO"
    const val PERM_FINE_LOCATION = "android.permission.ACCESS_FINE_LOCATION"
    const val PERM_COARSE_LOCATION = "android.permission.ACCESS_COARSE_LOCATION"

    /**
     * Returns the resources Cobweb is willing to consider, or an empty list when the
     * request contains an unsupported resource (e.g. MIDI sysex) and must be denied.
     */
    fun mediaResources(resources: List<String>): List<String> {
        val distinct = resources.distinct()
        if (distinct.isEmpty()) return emptyList()
        val allowed = distinct.filter { it == RESOURCE_VIDEO || it == RESOURCE_AUDIO }
        return if (allowed.size == distinct.size) allowed else emptyList()
    }

    fun osPermissionForResource(resource: String): String? = when (resource) {
        RESOURCE_VIDEO -> PERM_CAMERA
        RESOURCE_AUDIO -> PERM_MIC
        else -> null
    }

    fun osPermissionsFor(resources: List<String>): List<String> =
        resources.mapNotNull(::osPermissionForResource).distinct()

    /** Grant only resources whose OS permission is granted (using fresh Activity results when present). */
    fun grantedResources(
        resources: List<String>,
        results: Map<String, Boolean>,
        osGranted: (String) -> Boolean
    ): List<String> = resources.filter { resource ->
        val permission = osPermissionForResource(resource) ?: return@filter false
        results[permission] ?: osGranted(permission)
    }

    fun locationPermissions(): List<String> = listOf(PERM_FINE_LOCATION, PERM_COARSE_LOCATION)

    fun locationAllowed(results: Map<String, Boolean>, osGranted: (String) -> Boolean): Boolean =
        if (results.isNotEmpty()) {
            results[PERM_FINE_LOCATION] == true || results[PERM_COARSE_LOCATION] == true
        } else {
            osGranted(PERM_FINE_LOCATION) || osGranted(PERM_COARSE_LOCATION)
        }
}
