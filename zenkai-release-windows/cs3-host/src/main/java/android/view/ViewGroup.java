package android.view;

import android.content.Context;

public class ViewGroup extends View {
    public static class LayoutParams {
        public static final int MATCH_PARENT = -1;
        public static final int WRAP_CONTENT = -2;
        public int width;
        public int height;
        public LayoutParams() {}
        public LayoutParams(int width, int height) {
            this.width = width;
            this.height = height;
        }
    }

    public ViewGroup() { super(); }
    public ViewGroup(Context context) { super(context); }
    public void addView(View child) {}
    public void addView(View child, int index) {}
    public void addView(View child, LayoutParams params) {}
    public void addView(View child, int index, LayoutParams params) {}
    public void removeView(View view) {}
    public void removeAllViews() {}
}
