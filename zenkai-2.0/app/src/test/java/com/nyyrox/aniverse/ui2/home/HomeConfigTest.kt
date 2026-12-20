package com.nyyrox.aniverse.ui2.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeConfigTest {

    @Test
    fun defaultConfigHasExpectedSectionsAndFlagsIncludingHub() {
        val cfg = HomeConfig.default()
        assertEquals(Media.entries, cfg.media)
        assertEquals(2 + Media.entries.size * 2, cfg.sections.size)

        val first = cfg.sections[0]
        assertEquals("continue", first.id)
        assertEquals(SectionKind.CONTINUE, first.kind)
        assertNull(first.media)
        assertTrue(first.on)

        val second = cfg.sections[1]
        assertEquals("hub", second.id)
        assertEquals(SectionKind.HUB, second.kind)
        assertNull(second.media)
        assertTrue(second.on)

        val trending = cfg.sections.filter { it.kind == SectionKind.TRENDING }
        assertEquals(Media.entries.size, trending.size)
        assertTrue(trending.all { it.on && it.media != null })

        val newSections = cfg.sections.filter { it.kind == SectionKind.NEW }
        assertEquals(Media.entries.size, newSections.size)
        assertTrue(newSections.all { !it.on && it.media != null })
    }

    @Test
    fun reorderSectionsMovesItemAndKeepsIdsUnique() {
        val cfg = HomeConfig.default()
        val movedId = cfg.sections[1].id
        val reordered = cfg.withReorderedSections(fromIndex = 1, toIndex = 4)

        assertEquals(cfg.sections.size, reordered.sections.size)
        assertEquals(movedId, reordered.sections[4].id)
        assertEquals(cfg.sections.map { it.id }.toSet().size, reordered.sections.map { it.id }.toSet().size)
    }

    @Test
    fun loadMergeAppendsMissingSectionsAndMediaWithoutTouchingExisting() {
        val saved = HomeConfig(
            media = listOf(Media.MUSIC, Media.ANIME),
            sections = listOf(
                Section(id = "trending_music", kind = SectionKind.TRENDING, media = Media.MUSIC, on = false),
                Section(id = "continue", kind = SectionKind.CONTINUE, media = null, on = false),
            ),
        )

        val merged = saved.mergeWithDefaults()

        // Existing order and on/off flags preserved
        assertEquals("trending_music", merged.sections[0].id)
        assertFalse(merged.sections[0].on)
        assertEquals("continue", merged.sections[1].id)
        assertFalse(merged.sections[1].on)

        // Missing defaults appended (including hub)
        assertTrue(merged.sections.any { it.id == "hub" && it.kind == SectionKind.HUB && it.on })
        assertEquals(HomeConfig.defaultSections().size, merged.sections.size)
        assertEquals(merged.sections.size, merged.sections.map { it.id }.toSet().size)

        // Existing media order preserved and missing media appended
        assertEquals(Media.MUSIC, merged.media[0])
        assertEquals(Media.ANIME, merged.media[1])
        assertEquals(Media.entries.toSet(), merged.media.toSet())
    }

    @Test
    fun activeSectionsHidesDisabledMediaSectionsButKeepsNullMedia() {
        val cfg = HomeConfig.default().copy(
            media = listOf(Media.ANIME, Media.MUSIC),
        )
        val active = cfg.activeSections()

        assertTrue(active.any { it.id == "continue" })
        assertTrue(active.any { it.id == "hub" })
        assertTrue(active.any { it.id == "trending_anime" })
        assertTrue(active.any { it.id == "trending_music" })
        assertFalse(active.any { it.id == "trending_manga" })
        assertFalse(active.any { it.id == "trending_movies" })
        assertFalse(active.any { it.id == "trending_series" })
        assertFalse(active.any { it.id == "trending_novels" })
        assertFalse(active.any { it.kind == SectionKind.NEW })
    }
}
