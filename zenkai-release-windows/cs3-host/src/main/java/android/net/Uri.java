package android.net;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

public class Uri {
    private final String raw;
    private Uri(String raw) { this.raw = raw == null ? "" : raw; }

    public static Uri parse(String uriString) { return new Uri(uriString); }
    public static String encode(String s) {
        return s == null ? "" : URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    public String getScheme() { try { return URI.create(raw).getScheme(); } catch (Exception e) { return null; } }
    public String getHost() { try { return URI.create(raw).getHost(); } catch (Exception e) { return null; } }
    public String getPath() { try { return URI.create(raw).getPath(); } catch (Exception e) { return null; } }
    public String getQuery() { try { return URI.create(raw).getRawQuery(); } catch (Exception e) { return null; } }
    public String getQueryParameter(String key) {
        String q = getQuery();
        if (q == null || key == null) return null;
        for (String pair : q.split("&")) {
            int eq = pair.indexOf('=');
            String k = eq >= 0 ? pair.substring(0, eq) : pair;
            if (key.equals(java.net.URLDecoder.decode(k, StandardCharsets.UTF_8))) {
                return eq >= 0 ? java.net.URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8) : "";
            }
        }
        return null;
    }

    @Override public String toString() { return raw; }
}
