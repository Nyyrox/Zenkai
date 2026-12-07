package android.util;

public class TypedValue {
    public static final int COMPLEX_UNIT_DIP = 1;
    public static final int COMPLEX_UNIT_SP = 2;

    public static float applyDimension(int unit, float value, DisplayMetrics metrics) {
        if (metrics == null) return value;
        if (unit == COMPLEX_UNIT_DIP) return value * metrics.density;
        if (unit == COMPLEX_UNIT_SP) return value * metrics.scaledDensity;
        return value;
    }
}
