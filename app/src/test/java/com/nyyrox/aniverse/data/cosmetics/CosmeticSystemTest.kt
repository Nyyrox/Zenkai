package com.nyyrox.aniverse.data.cosmetics

import com.nyyrox.aniverse.ui.components.decorations.resolveThreadFrameStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CosmeticSystemTest {

    @Test
    fun missingOrUnavailableDecoration_fallsBackToNull() {
        assertNull(resolveThreadFrameStyle(null))
        assertNull(resolveThreadFrameStyle(""))
        assertNull(resolveThreadFrameStyle("none"))
        assertNull(resolveThreadFrameStyle("deleted_unknown_frame"))
    }

    @Test
    fun knownThreadFrames_resolveNonNullStyle() {
        listOf(
            "tf_obsidian_edge",
            "tf_crimson_sigil",
            "tf_shonen_ink",
            "tf_ember_crest",
            "tf_sovereign_gilt",
            "tf_trusted_seal",
            "tf_architect_obsidian"
        ).forEach { id ->
            assertNotNull("Expected style for $id", resolveThreadFrameStyle(id))
        }
    }

    @Test
    fun userCustomization_equippedForCategory_mapsCorrectly() {
        val custom = UserCustomization(
            userId = "u1",
            profileFrameId = "pf_crimson_line",
            avatarFrameId = "af_silver_ring",
            profileBackgroundId = "pb_oled_carbon",
            nameplateId = "np_monochrome",
            defaultThreadFrameId = "tf_sovereign_gilt"
        )
        assertEquals("pf_crimson_line", custom.equippedFor(CosmeticCategory.PROFILE_FRAME.key))
        assertEquals("af_silver_ring", custom.equippedFor(CosmeticCategory.AVATAR_FRAME.key))
        assertEquals("pb_oled_carbon", custom.equippedFor(CosmeticCategory.PROFILE_BACKGROUND.key))
        assertEquals("np_monochrome", custom.equippedFor(CosmeticCategory.NAMEPLATE.key))
        assertEquals("tf_sovereign_gilt", custom.equippedFor(CosmeticCategory.THREAD_FRAME.key))
        assertNull(custom.equippedFor("unknown"))
    }
}
