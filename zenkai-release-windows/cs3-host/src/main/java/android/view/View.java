package android.view;

import android.content.Context;
import android.os.IBinder;

public class View {
    private final Context context;
    public View() { this.context = new Context(); }
    public View(Context context) { this.context = context != null ? context : new Context(); }
    public Context getContext() { return context; }
    public IBinder getWindowToken() { return null; }
    public ViewGroup.LayoutParams getLayoutParams() { return new ViewGroup.LayoutParams(-1, -1); }
    public void setLayoutParams(ViewGroup.LayoutParams params) {}
    public void setVisibility(int visibility) {}
    public void setBackgroundColor(int color) {}
}
