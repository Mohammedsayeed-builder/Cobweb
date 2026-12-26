package com.cobweb.browser

import com.cobweb.browser.engine.WebPermissionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebPermissionPolicyTest {
    @Test fun acceptsOnlyCameraAndMicrophoneResources() {
        assertEquals(
            listOf(WebPermissionPolicy.RESOURCE_VIDEO, WebPermissionPolicy.RESOURCE_AUDIO),
            WebPermissionPolicy.mediaResources(
                listOf(WebPermissionPolicy.RESOURCE_VIDEO, WebPermissionPolicy.RESOURCE_AUDIO, WebPermissionPolicy.RESOURCE_VIDEO)
            )
        )
        // Unsupported or privileged resources deny the whole request.
        assertEquals(emptyList<String>(), WebPermissionPolicy.mediaResources(emptyList()))
        assertEquals(
            emptyList<String>(),
            WebPermissionPolicy.mediaResources(
                listOf(WebPermissionPolicy.RESOURCE_VIDEO, "android.webkit.resource.MIDI_SYSEX")
            )
        )
    }

    @Test fun mapsResourcesToOsPermissions() {
        assertEquals(WebPermissionPolicy.PERM_CAMERA, WebPermissionPolicy.osPermissionForResource(WebPermissionPolicy.RESOURCE_VIDEO))
        assertEquals(WebPermissionPolicy.PERM_MIC, WebPermissionPolicy.osPermissionForResource(WebPermissionPolicy.RESOURCE_AUDIO))
        assertNull(WebPermissionPolicy.osPermissionForResource("android.webkit.resource.MIDI_SYSEX"))
        assertEquals(
            listOf(WebPermissionPolicy.PERM_CAMERA, WebPermissionPolicy.PERM_MIC),
            WebPermissionPolicy.osPermissionsFor(
                listOf(WebPermissionPolicy.RESOURCE_VIDEO, WebPermissionPolicy.RESOURCE_AUDIO)
            )
        )
    }

    @Test fun grantsOnlyResourcesWithFreshOrExistingOsApproval() {
        val resources = listOf(WebPermissionPolicy.RESOURCE_VIDEO, WebPermissionPolicy.RESOURCE_AUDIO)
        // Fresh result wins over an older OS check.
        assertEquals(
            listOf(WebPermissionPolicy.RESOURCE_AUDIO),
            WebPermissionPolicy.grantedResources(
                resources,
                mapOf(
                    WebPermissionPolicy.PERM_CAMERA to false,
                    WebPermissionPolicy.PERM_MIC to true
                )
            ) { true }
        )
        // Without a fresh result, fall back to OS state.
        assertEquals(
            listOf(WebPermissionPolicy.RESOURCE_VIDEO),
            WebPermissionPolicy.grantedResources(resources, emptyMap()) { it == WebPermissionPolicy.PERM_CAMERA }
        )
        assertEquals(emptyList<String>(), WebPermissionPolicy.grantedResources(resources, emptyMap()) { false })
    }

    @Test fun locationAllowsFineOrCoarseApproval() {
        assertEquals(
            listOf(WebPermissionPolicy.PERM_FINE_LOCATION, WebPermissionPolicy.PERM_COARSE_LOCATION),
            WebPermissionPolicy.locationPermissions()
        )
        assertTrue(
            WebPermissionPolicy.locationAllowed(
                mapOf(
                    WebPermissionPolicy.PERM_FINE_LOCATION to false,
                    WebPermissionPolicy.PERM_COARSE_LOCATION to true
                )
            ) { false }
        )
        assertFalse(
            WebPermissionPolicy.locationAllowed(
                mapOf(
                    WebPermissionPolicy.PERM_FINE_LOCATION to false,
                    WebPermissionPolicy.PERM_COARSE_LOCATION to false
                )
            ) { true }
        )
        assertTrue(WebPermissionPolicy.locationAllowed(emptyMap()) { it == WebPermissionPolicy.PERM_COARSE_LOCATION })
    }
}
