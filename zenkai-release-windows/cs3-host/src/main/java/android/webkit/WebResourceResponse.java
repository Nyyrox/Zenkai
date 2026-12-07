package android.webkit;

import java.io.InputStream;
import java.util.Map;

public class WebResourceResponse {
    private final String mimeType;
    private final String encoding;
    private final InputStream data;
    private Map<String, String> responseHeaders;
    private int statusCode = 200;

    public WebResourceResponse(String mimeType, String encoding, InputStream data) {
        this.mimeType = mimeType;
        this.encoding = encoding;
        this.data = data;
    }

    public WebResourceResponse(
        String mimeType,
        String encoding,
        int statusCode,
        String reasonPhrase,
        Map<String, String> responseHeaders,
        InputStream data
    ) {
        this.mimeType = mimeType;
        this.encoding = encoding;
        this.statusCode = statusCode;
        this.responseHeaders = responseHeaders;
        this.data = data;
    }

    public String getMimeType() { return mimeType; }
    public String getEncoding() { return encoding; }
    public InputStream getData() { return data; }
    public int getStatusCode() { return statusCode; }
    public Map<String, String> getResponseHeaders() { return responseHeaders; }
}
