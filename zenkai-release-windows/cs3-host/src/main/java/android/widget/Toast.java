package android.widget;

import android.content.Context;

public class Toast {
    public static final int LENGTH_SHORT = 0;
    public static final int LENGTH_LONG = 1;
    private final String text;

    private Toast(String text) { this.text = text; }

    public static Toast makeText(Context context, CharSequence text, int duration) {
        return new Toast(text == null ? "" : text.toString());
    }

    public void show() {
        if (!text.isEmpty()) {
            System.err.println("[CS3Toast] " + text);
        }
    }
}
