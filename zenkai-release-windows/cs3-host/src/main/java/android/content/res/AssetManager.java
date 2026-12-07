package android.content.res;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

public class AssetManager {
    public InputStream open(String fileName) {
        return new ByteArrayInputStream(new byte[0]);
    }
    public String[] list(String path) { return new String[0]; }
}
