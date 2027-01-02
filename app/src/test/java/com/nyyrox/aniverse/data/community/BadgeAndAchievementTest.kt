package com.nyyrox.aniverse.data.community

import com.nyyrox.aniverse.data.LevelAndStreakSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class BadgeAndAchievementTest {

    private fun badge(
        id: String,
        owned: Boolean = true,
        equipped: Boolean = false,
        order: Int = 0,
        staffOnly: Boolean = false,
        selectable: Boolean = true,
        firstMonthOnly: Boolean = false
    ) = ZenkaiBadge(
        id = id,
        name = id.replaceFirstChar { it.uppercase() },
        description = "Test badge $id",
        category = if (staffOnly) "official" else "decorative",
        rarity = if (id == "owner") "Max" else if (staffOnly) "Official" else "Common",
        iconKey = "sparkles",
        colorHex = "#FFFFFF",
        isSelectable = selectable,
        isStaffOnly = staffOnly,
        firstMonthOnly = firstMonthOnly,
        owned = owned,
        eligible = true,
        isEquipped = equipped,
        equipOrder = order
    )

    @Test
    fun `1 user with no badges renders empty official and equipped lists`() {
        val pub = BadgeAndAchievementRepository.filterPublicDisplayBadges(emptyList())
        assertTrue(pub.officialBadges.isEmpty())
        assertTrue(pub.equippedBadges.isEmpty())
    }

    @Test
    fun `2 user with one equipped badge renders only that badge`() {
        val pub = BadgeAndAchievementRepository.filterPublicDisplayBadges(
            listOf(
                badge("otaku", owned = true, equipped = true, order = 1),
                badge("night_owl", owned = true, equipped = false)
            )
        )
        assertEquals(1, pub.equippedBadges.size)
        assertEquals("otaku", pub.equippedBadges.first().id)
    }

    @Test
    fun `3 and 4 user with five equipped badges cannot equip a sixth`() {
        val fiveEquipped = (1..6).map { idx ->
            badge("b$idx", owned = true, equipped = true, order = idx)
        }
        val pub = BadgeAndAchievementRepository.filterPublicDisplayBadges(fiveEquipped)
        assertEquals(5, pub.equippedBadges.size)
        assertFalse(BadgeAndAchievementRepository.canEquipMore(5))
        assertTrue(BadgeAndAchievementRepository.canEquipMore(4))
    }

    @Test
    fun `5 and 6 achievement states distinguish locked vs claimable vs claimed`() {
        val locked = ZenkaiAchievement(
            id = "ach_unstoppable",
            title = "Unstoppable",
            description = "Maintain a 30-day streak",
            howToUnlock = "Maintain a 30-day streak",
            category = "Activity Achievement",
            rarity = "Rare",
            iconKey = "flame",
            colorHex = "#F97316",
            targetValue = 30,
            unitLabel = "days",
            rewardBadgeId = "unstoppable",
            status = "locked",
            progressValue = 12
        )
        assertEquals(40, locked.progressPercent)
        assertEquals("locked", locked.status)

        val claimable = locked.copy(status = "claimable", progressValue = 30)
        assertEquals(100, claimable.progressPercent)
        assertEquals("claimable", claimable.status)

        val claimed = claimable.copy(status = "claimed", claimedAt = "2026-12-12T10:00:00Z")
        assertEquals("claimed", claimed.status)
    }

    @Test
    fun `9 unclaimed achievement badge is excluded from public display`() {
        val pub = BadgeAndAchievementRepository.filterPublicDisplayBadges(
            listOf(badge("unstoppable", owned = false, equipped = true, selectable = false))
        )
        assertTrue(pub.equippedBadges.isEmpty())
    }

    @Test
    fun `10 and 12 official owner and staff badges render independently from 5 decorative slots`() {
        val list = listOf(
            badge("owner", owned = true, equipped = true, staffOnly = true, selectable = false),
            badge("staff", owned = true, equipped = true, staffOnly = true, selectable = false)
        ) + (1..5).map { idx -> badge("b$idx", owned = true, equipped = true, order = idx) }

        val pub = BadgeAndAchievementRepository.filterPublicDisplayBadges(list)
        assertEquals(2, pub.officialBadges.size)
        assertEquals(5, pub.equippedBadges.size)
    }

    @Test
    fun `og first month gate accepts Nov 2026 and rejects post first month`() {
        assertTrue(BadgeAndAchievementRepository.isEligibleForFirstMonthOg("2026-11-15T10:00:00Z"))
        assertTrue(BadgeAndAchievementRepository.isEligibleForFirstMonthOg("2026-12-02T23:59:59Z"))
        assertFalse(BadgeAndAchievementRepository.isEligibleForFirstMonthOg("2026-12-10T08:00:00Z"))
        assertFalse(BadgeAndAchievementRepository.isEligibleForFirstMonthOg(null))
    }

    @Test
    fun `daily streak increments on consecutive day and preserves on same day`() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterday = sdf.format(cal.time)
        val today = sdf.format(Date())

        val nextDay = LevelAndStreakSystem.evaluateDailyStreak(yesterday, currentStreak = 1, longestStreak = 1)
        assertTrue(nextDay.isNewDay)
        assertEquals(2, nextDay.newStreak)

        val sameDay = LevelAndStreakSystem.evaluateDailyStreak(today, currentStreak = 2, longestStreak = 2)
        assertFalse(sameDay.isNewDay)
        assertEquals(2, sameDay.newStreak)
    }
}
