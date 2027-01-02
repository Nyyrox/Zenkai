package com.nyyrox.aniverse.data.repository

/** How a thread theme is earned. */
sealed interface ThemeUnlock {
    data object Free : ThemeUnlock
    data object SignIn : ThemeUnlock
    data class Streak(val days: Int) : ThemeUnlock
    data class Coins(val price: Int) : ThemeUnlock
}

/**
 * Shop order and unlock rules: free first, then login rewards, then coin themes ranked best first.
 * This only drives the UI. The server must verify sign-in, streak and purchases itself.
 */
object ThreadThemeCatalog {
    val items: List<Pair<String, ThemeUnlock>> = listOf(
        "sunset-torii" to ThemeUnlock.Free,
        "cloud-sea" to ThemeUnlock.Free,
        "moon-meadow" to ThemeUnlock.Free,
        "first-light" to ThemeUnlock.SignIn,
        "ember-camp" to ThemeUnlock.Streak(7),
        "starfall-summit" to ThemeUnlock.Streak(30),
        "royal-sovereign" to ThemeUnlock.Coins(1000),
        "blood-moon" to ThemeUnlock.Coins(500),
        "golden-dragon" to ThemeUnlock.Coins(500),
        "celestial-astra" to ThemeUnlock.Coins(500),
        "sakura-moon" to ThemeUnlock.Coins(300),
        "zenkai-cyber" to ThemeUnlock.Coins(300),
        "violet-nebula" to ThemeUnlock.Coins(300),
        "lantern-night" to ThemeUnlock.Coins(300),
        "aurora-peaks" to ThemeUnlock.Coins(300),
        "winter-frost" to ThemeUnlock.Coins(250),
        "crimson-christmas" to ThemeUnlock.Coins(250),
        "deep-tide" to ThemeUnlock.Coins(250),
        "storm-ridge" to ThemeUnlock.Coins(250),
        "firefly-grove" to ThemeUnlock.Coins(100)
    )

    fun unlockFor(id: String): ThemeUnlock? = items.firstOrNull { it.first == id }?.second

    fun isUnlocked(id: String, signedIn: Boolean, streakDays: Int, owned: Set<String>): Boolean {
        if (id in owned) return true
        return when (val unlock = unlockFor(id)) {
            ThemeUnlock.Free -> true
            ThemeUnlock.SignIn -> signedIn
            is ThemeUnlock.Streak -> signedIn && streakDays >= unlock.days
            is ThemeUnlock.Coins, null -> false
        }
    }
}
