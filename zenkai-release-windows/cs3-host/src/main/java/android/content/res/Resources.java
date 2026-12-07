package android.content.res;

import android.util.DisplayMetrics;
import java.io.ByteArrayInputStream;
import java.io.InputStream;

public class Resources {
    private static final Resources SYSTEM = new Resources();
    private final DisplayMetrics metrics = new DisplayMetrics();
    private final AssetManager assets = new AssetManager();

    public static Resources getSystem() { return SYSTEM; }
    public DisplayMetrics getDisplayMetrics() { return metrics; }
    public AssetManager getAssets() { return assets; }
    public String getString(int id) { return ""; }
    public String getString(int id, Object... args) { return ""; }
    public int getIdentifier(String name, String defType, String defPackage) { return 0; }
    public InputStream openRawResource(int id) { return new ByteArrayInputStream(new byte[0]); }
}
