package android.content;

import android.content.res.AssetManager;
import android.content.res.Resources;
import java.io.File;
import java.util.concurrent.ConcurrentHashMap;

public class Context {
    public static final int MODE_PRIVATE = 0;
    public static final String INPUT_METHOD_SERVICE = "input_method";

    private final File baseDir;
    private final ConcurrentHashMap<String, SharedPreferences> prefsMap = new ConcurrentHashMap<>();
    private final Resources resources = new Resources();

    public Context() {
        this(new File(System.getProperty("java.io.tmpdir"), "zenkai_cs3_host"));
    }

    public Context(File baseDir) {
        this.baseDir = baseDir;
        this.baseDir.mkdirs();
    }

    public Context getApplicationContext() { return this; }
    public ClassLoader getClassLoader() { return getClass().getClassLoader(); }
    public File getFilesDir() { File d = new File(baseDir, "files"); d.mkdirs(); return d; }
    public File getCacheDir() { File d = new File(baseDir, "cache"); d.mkdirs(); return d; }
    public Resources getResources() { return resources; }
    public AssetManager getAssets() { return resources.getAssets(); }
    public String getPackageName() { return "com.nyyrox.aniverse"; }
    public String getString(int resId) { return ""; }
    public String getString(int resId, Object... formatArgs) { return ""; }
    public Object getSystemService(String name) { return null; }

    public SharedPreferences getSharedPreferences(String name, int mode) {
        return prefsMap.computeIfAbsent(name == null ? "default" : name, k -> new SharedPreferences.InMemory());
    }
}
