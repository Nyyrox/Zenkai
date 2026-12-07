package com.nyyrox.aniverse.data.discord

object DiscordConfig {
    val APP_ID: String get() = com.nyyrox.aniverse.BuildConfig.DISCORD_APP_ID
    val PUBLIC_KEY: String get() = com.nyyrox.aniverse.BuildConfig.DISCORD_PUBLIC_KEY

    @Volatile
    var CLIENT_ID: String = com.nyyrox.aniverse.BuildConfig.DISCORD_CLIENT_ID

    @Volatile
    var CLIENT_SECRET: String = com.nyyrox.aniverse.BuildConfig.DISCORD_CLIENT_SECRET

    @Volatile
    var BOT_TOKEN: String = com.nyyrox.aniverse.BuildConfig.DISCORD_BOT_TOKEN

    val INVITE_CODE: String get() = com.nyyrox.aniverse.BuildConfig.DISCORD_INVITE_CODE
    val DISCORD_COMMUNITY_URL: String
        get() = if (INVITE_CODE.isNotBlank()) "https://discord.gg/$INVITE_CODE" else ""
    val GUILD_ID: String get() = com.nyyrox.aniverse.BuildConfig.DISCORD_GUILD_ID
    val MAIN_CHANNEL_ID: String get() = com.nyyrox.aniverse.BuildConfig.DISCORD_CHANNEL_ID

    @Volatile
    var REDIRECT_URI: String = com.nyyrox.aniverse.BuildConfig.SUPABASE_URL.trimEnd('/')
        .let { base -> if (base.isNotBlank()) "$base/auth/v1/callback" else "" }

    const val OAUTH_AUTHORIZE_URL: String = "https://discord.com/oauth2/authorize"
    const val OAUTH_TOKEN_URL: String = "https://discord.com/api/v10/oauth2/token"
    const val USER_ME_URL: String = "https://discord.com/api/v10/users/@me"
    const val GATEWAY_URL: String = "wss://gateway.discord.gg/?v=10&encoding=json"

    fun getAuthorizeUrl(clientId: String = CLIENT_ID, redirectUri: String = REDIRECT_URI): String {
        // Use Supabase as OAuth middleman (configured in Supabase Dashboard with Discord Provider)
        val encodedRedirect = java.net.URLEncoder.encode("aniverse://login-callback", "UTF-8")
        val sbBase = com.nyyrox.aniverse.BuildConfig.SUPABASE_URL.trimEnd('/')
        if (sbBase.isBlank()) return ""
        return "$sbBase/auth/v1/authorize?provider=discord&redirect_to=$encodedRedirect&scopes=identify%20email"
    }

    fun getDirectDiscordAuthorizeUrl(clientId: String = CLIENT_ID, redirectUri: String = REDIRECT_URI): String {
        val encodedRedirect = java.net.URLEncoder.encode(redirectUri, "UTF-8")
        return "$OAUTH_AUTHORIZE_URL?client_id=$clientId&response_type=code&redirect_uri=$encodedRedirect&scope=identify%20email"
    }

    fun launchDiscordInvite(context: android.content.Context, inviteCode: String = INVITE_CODE) {
        try {
            val appIntent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("discord://discord.com/invite/$inviteCode")
            ).apply {
                setPackage("com.discord")
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(appIntent)
        } catch (_: Exception) {
            try {
                val webIntent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://discord.gg/$inviteCode")
                ).apply {
                    addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(webIntent)
            } catch (_: Exception) {}
        }
    }

    fun launchDiscordChannel(context: android.content.Context, guildId: String = GUILD_ID, channelId: String = MAIN_CHANNEL_ID) {
        try {
            val appIntent = android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("discord://discord.com/channels/$guildId/$channelId")
            ).apply {
                setPackage("com.discord")
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(appIntent)
        } catch (_: Exception) {
            launchDiscordInvite(context)
        }
    }
}

