package com.nyyrox.aniverse

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.appcompat.app.AppCompatActivity
import com.getcapacitor.BridgeActivity
import com.getcapacitor.PluginHandle
import com.nyyrox.aniverse.data.supabase.SupabaseManager
import io.github.jan.supabase.auth.Auth
import org.json.JSONObject

class ProfileActivity : BridgeActivity() {

    companion object {
        const val EXTRA_ACCESS_TOKEN = "access_token"
        const val EXTRA_REFRESH_TOKEN = "refresh_token"
        const val EXTRA_EXPIRES_AT = "expires_at"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Get tokens from intent BEFORE calling super.onCreate()
        // BridgeActivity will load the WebView, we need tokens ready for JS bridge
        val accessToken = intent.getStringExtra(EXTRA_ACCESS_TOKEN)
        val refreshToken = intent.getStringExtra(EXTRA_REFRESH_TOKEN)
        val expiresAt = intent.getLongExtra(EXTRA_EXPIRES_AT, 0)

        Log.d("ProfileActivity", "Received tokens - Access: ${if (accessToken != null) "present" else "null"}, Refresh: ${if (refreshToken != null) "present" else "null"}")

        super.onCreate(savedInstanceState)

        // Store tokens for JS bridge access
        if (accessToken != null && refreshToken != null) {
            // Store in a way the JS bridge can access
            val prefs = getSharedPreferences("zenkai_capacitor", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("access_token", accessToken)
                .putString("refresh_token", refreshToken)
                .putLong("expires_at", expiresAt)
                .apply()

            Log.d("ProfileActivity", "Tokens stored for JS bridge")
        }

        // Ensure WebView background is dark to prevent white flash
        window.decorView.setBackgroundColor(android.graphics.Color.parseColor("#0a0a0c"))

        // Add JavaScript interface for token access
        getBridge().getWebView()?.addJavascriptInterface(AndroidBridgeInterface(), "AndroidBridge")

        // Navigate to #/profile after WebView loads
        getBridge().getWebView()?.webViewClient = object : android.webkit.WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (url != null && url.contains("index.html")) {
                    // Navigate to profile route using hash routing
                    view?.loadUrl("javascript:window.location.hash = '#/profile';")
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)

        // Handle new intent with updated tokens
        val accessToken = intent.getStringExtra(EXTRA_ACCESS_TOKEN)
        val refreshToken = intent.getStringExtra(EXTRA_REFRESH_TOKEN)
        val expiresAt = intent.getLongExtra(EXTRA_EXPIRES_AT, 0)

        if (accessToken != null && refreshToken != null) {
            val prefs = getSharedPreferences("zenkai_capacitor", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("access_token", accessToken)
                .putString("refresh_token", refreshToken)
                .putLong("expires_at", expiresAt)
                .apply()

            // Notify WebView of new tokens
            getBridge().getWebView()?.evaluateJavascript(
                "window.__ZENKAI_TOKENS__ = { access_token: '$accessToken', refresh_token: '$refreshToken', expires_at: $expiresAt }; " +
                "if (window.AndroidBridge?.onSessionReady) window.AndroidBridge.onSessionReady();"
            ) { _ -> }
        }
    }

    override fun onResume() {
        super.onResume()
        // Ensure WebView is dark
        window.decorView.setBackgroundColor(android.graphics.Color.parseColor("#0a0a0c"))
    }

    inner class AndroidBridgeInterface {
        @JavascriptInterface
        fun getTokens(): String {
            val prefs = getSharedPreferences("zenkai_capacitor", Context.MODE_PRIVATE)
            val accessToken = prefs.getString("access_token", "")
            val refreshToken = prefs.getString("refresh_token", "")
            val expiresAt = prefs.getLong("expires_at", 0)

            val json = JSONObject().apply {
                put("access_token", accessToken)
                put("refresh_token", refreshToken)
                if (expiresAt > 0) put("expires_at", expiresAt)
            }
            return json.toString()
        }

        @JavascriptInterface
        fun onSessionReady() {
            Log.d("ProfileActivity", "Session ready notified from WebView")
        }
    }
}