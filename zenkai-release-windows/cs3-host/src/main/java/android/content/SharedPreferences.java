package android.content;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public interface SharedPreferences {
    interface OnSharedPreferenceChangeListener {
        void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key);
    }

    interface Editor {
        Editor putString(String key, String value);
        Editor putStringSet(String key, Set<String> values);
        Editor putInt(String key, int value);
        Editor putLong(String key, long value);
        Editor putFloat(String key, float value);
        Editor putBoolean(String key, boolean value);
        Editor remove(String key);
        Editor clear();
        boolean commit();
        void apply();
    }

    Map<String, ?> getAll();
    String getString(String key, String defValue);
    Set<String> getStringSet(String key, Set<String> defValues);
    int getInt(String key, int defValue);
    long getLong(String key, long defValue);
    float getFloat(String key, float defValue);
    boolean getBoolean(String key, boolean defValue);
    boolean contains(String key);
    Editor edit();
    void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener);
    void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener listener);

    final class InMemory implements SharedPreferences {
        private final ConcurrentHashMap<String, Object> store = new ConcurrentHashMap<>();

        @Override public Map<String, ?> getAll() { return Collections.unmodifiableMap(store); }
        @Override public String getString(String key, String defValue) { Object v = store.get(key); return v instanceof String ? (String) v : defValue; }
        @SuppressWarnings("unchecked")
        @Override public Set<String> getStringSet(String key, Set<String> defValues) { Object v = store.get(key); return v instanceof Set ? (Set<String>) v : defValues; }
        @Override public int getInt(String key, int defValue) { Object v = store.get(key); return v instanceof Number ? ((Number) v).intValue() : defValue; }
        @Override public long getLong(String key, long defValue) { Object v = store.get(key); return v instanceof Number ? ((Number) v).longValue() : defValue; }
        @Override public float getFloat(String key, float defValue) { Object v = store.get(key); return v instanceof Number ? ((Number) v).floatValue() : defValue; }
        @Override public boolean getBoolean(String key, boolean defValue) { Object v = store.get(key); return v instanceof Boolean ? (Boolean) v : defValue; }
        @Override public boolean contains(String key) { return store.containsKey(key); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) {}

        @Override
        public Editor edit() {
            return new Editor() {
                private final ConcurrentHashMap<String, Object> pending = new ConcurrentHashMap<>();
                private volatile boolean clearFirst = false;

                private Editor put(String k, Object v) {
                    if (k != null) {
                        if (v == null) pending.put(k, NULL_SENTINEL);
                        else pending.put(k, v);
                    }
                    return this;
                }

                @Override public Editor putString(String k, String v) { return put(k, v); }
                @Override public Editor putStringSet(String k, Set<String> v) { return put(k, v); }
                @Override public Editor putInt(String k, int v) { return put(k, v); }
                @Override public Editor putLong(String k, long v) { return put(k, v); }
                @Override public Editor putFloat(String k, float v) { return put(k, v); }
                @Override public Editor putBoolean(String k, boolean v) { return put(k, v); }
                @Override public Editor remove(String k) { return put(k, null); }
                @Override public Editor clear() { clearFirst = true; pending.clear(); return this; }
                @Override public boolean commit() { apply(); return true; }
                @Override public void apply() {
                    if (clearFirst) store.clear();
                    for (Map.Entry<String, Object> e : pending.entrySet()) {
                        if (e.getValue() == NULL_SENTINEL) store.remove(e.getKey());
                        else store.put(e.getKey(), e.getValue());
                    }
                }
            };
        }

        private static final Object NULL_SENTINEL = new Object();
    }
}
