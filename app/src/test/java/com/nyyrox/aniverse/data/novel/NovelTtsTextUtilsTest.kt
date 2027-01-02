package com.nyyrox.aniverse.data.novel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelTtsTextUtilsTest {

    @Test
    fun `image markers and scene dividers are skipped for speech`() {
        assertTrue(NovelTtsTextUtils.isImageParagraph("[img]https://cdn.example.com/art1.png[/img]"))
        assertFalse(NovelTtsTextUtils.isSpeakableParagraph("[img]https://cdn.example.com/art1.png[/img]"))
        assertFalse(NovelTtsTextUtils.isSpeakableParagraph("***"))
        assertFalse(NovelTtsTextUtils.isSpeakableParagraph("--- === ---"))
        assertFalse(NovelTtsTextUtils.isSpeakableParagraph("◇ ◇ ◇"))
        assertFalse(NovelTtsTextUtils.isSpeakableParagraph("   "))

        assertEquals(
            "He drew his blade quietly.",
            NovelTtsTextUtils.sanitizeSpeakableText("  He  [img]https://x/y.jpg[/img] drew   his blade quietly.  ")
        )
    }

    @Test
    fun `speakable paragraph navigation skips non-speakable items`() {
        val paragraphs = listOf(
            "[img]https://example.com/cover.jpg[/img]",
            "First spoken line.",
            "* * *",
            "Second spoken line.",
            "[img]https://example.com/scene.png[/img]",
            "Final spoken line."
        )

        assertEquals(1, NovelTtsTextUtils.firstSpeakableIndex(paragraphs, startIndex = 0))
        assertEquals(3, NovelTtsTextUtils.nextSpeakableIndex(paragraphs, afterIndex = 1))
        assertEquals(5, NovelTtsTextUtils.nextSpeakableIndex(paragraphs, afterIndex = 3))
        assertNull(NovelTtsTextUtils.nextSpeakableIndex(paragraphs, afterIndex = 5))

        assertEquals(3, NovelTtsTextUtils.prevSpeakableIndex(paragraphs, beforeIndex = 5))
        assertEquals(1, NovelTtsTextUtils.prevSpeakableIndex(paragraphs, beforeIndex = 3))
        assertNull(NovelTtsTextUtils.prevSpeakableIndex(paragraphs, beforeIndex = 1))
    }

    @Test
    fun `long paragraph splits cleanly on sentence boundaries within limit`() {
        val sentence1 = "The wind howled across the ruined citadel as dusk settled over the valley."
        val sentence2 = "Caelum checked his mana reserves and steadied his breathing before advancing."
        val sentence3 = "Beyond the shattered gate waited the sovereign of ash."
        val longText = "$sentence1 $sentence2 $sentence3"

        val chunks = NovelTtsTextUtils.splitForTtsUtterance(longText, maxChars = 150)

        assertTrue("Expected multiple chunks for ${longText.length} chars", chunks.size >= 2)
        assertTrue(chunks.all { it.isNotEmpty() && it.length <= 150 })
        assertTrue(chunks.first().endsWith("."))
        assertEquals(longText, chunks.joinToString(" "))
    }

    @Test
    fun `latin script heuristic detects english light novels accurately`() {
        assertTrue(NovelTtsTextUtils.isPredominantlyLatin("Chapter 42: The Return of the Archmage."))
        assertFalse(NovelTtsTextUtils.isPredominantlyLatin("第42話 大魔導師の帰還"))
    }

    @Test
    fun `novel reader settings default tts preferences remain balanced`() {
        val defaults = NovelReaderSettings()
        assertEquals(1.0f, defaults.ttsSpeed, 0.001f)
        assertEquals(1.0f, defaults.ttsPitch, 0.001f)
        assertNull(defaults.ttsVoiceName)
        assertTrue(defaults.ttsAutoNextChapter)
        assertTrue(defaults.ttsSpeakChapterTitle)
    }
}
