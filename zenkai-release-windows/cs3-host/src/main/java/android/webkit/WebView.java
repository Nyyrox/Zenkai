package android.webkit;

import android.content.Context;
import android.view.View;
import java.util.Map;

public class WebView extends View {
    private final WebSettings settings = new WebSettings();
    private WebViewClient client = new WebViewClient();

    public WebView(Context context) { super(context); }
    public WebSettings getSettings() { return settings; }
    public void setWebViewClient(WebViewClient client) { this.client = client; }
    public void addJavascriptInterface(Object obj, String name) {}
    public void loadUrl(String url) {}
    public void loadUrl(String url, Map<String, String> additionalHttpHeaders) {}
    public void loadDataWithBaseURL(String baseUrl, String data, String mimeType, String encoding, String historyUrl) {}
    public void evaluateJavascript(String script, ValueCallback<String> callback) {
        if (callback != null) callback.onReceiveValue("null");
    }
    public void stopLoading() {}
    public void destroy() {}
}
