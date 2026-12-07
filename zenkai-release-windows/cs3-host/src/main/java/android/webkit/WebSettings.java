package android.webkit;

import android.content.Context;

public class WebSettings {
    public static final int LOAD_DEFAULT = -1;
    private String userAgent =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36";

    public static String getDefaultUserAgent(Context context) {
        return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36";
    }

    public void setJavaScriptEnabled(boolean flag) {}
    public void setDomStorageEnabled(boolean flag) {}
    public void setDatabaseEnabled(boolean flag) {}
    public void setCacheMode(int mode) {}
    public void setUserAgentString(String ua) { if (ua != null) userAgent = ua; }
    public String getUserAgentString() { return userAgent; }
    public void setMediaPlaybackRequiresUserGesture(boolean require) {}
    public void setMixedContentMode(int mode) {}
}
