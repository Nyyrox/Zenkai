package android.os;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Handler {
    private static final ScheduledExecutorService EXEC = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "cs3-handler");
        t.setDaemon(true);
        return t;
    });

    public Handler() {}
    public Handler(Looper looper) {}

    public boolean post(Runnable r) {
        if (r == null) return false;
        EXEC.execute(r);
        return true;
    }

    public boolean postDelayed(Runnable r, long delayMillis) {
        if (r == null) return false;
        EXEC.schedule(r, Math.max(0L, delayMillis), TimeUnit.MILLISECONDS);
        return true;
    }
}
