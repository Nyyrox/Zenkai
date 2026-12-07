package android.webkit;

import java.util.concurrent.ConcurrentHashMap;

public class CookieManager {
    private static final CookieManager INSTANCE = new CookieManager();
    private final ConcurrentHashMap<String, String> cookies = new ConcurrentHashMap<>();

    public static CookieManager getInstance() { return INSTANCE; }

    public String getCookie(String url) {
        if (url == null) return null;
        try {
            String host = java.net.URI.create(url).getHost();
            return host == null ? null : cookies.get(host);
        } catch (Exception e) {
            return null;
        }
    }

    public void setCookie(String url, String value) {
        if (url == null || value == null) return;
        try {
            String host = java.net.URI.create(url).getHost();
            if (host != null) cookies.put(host, value);
        } catch (Exception ignored) {}
    }

    public void setAcceptCookie(boolean accept) {}
    public void setAcceptThirdPartyCookies(WebView webview, boolean accept) {}
    public void flush() {}
}
