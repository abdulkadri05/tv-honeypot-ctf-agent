package tv.tripwire;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class SentryService extends Service {
    static final String ACTION_STOP = "tv.tripwire.STOP";
    private static final String CHANNEL = "sentry";
    private static volatile boolean running;

    private final List<Traps.Trap> traps = new ArrayList<>();

    static boolean isRunning() { return running; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (running) return START_STICKY;
        startForeground(1, notification());
        Store store = Store.get(this);
        for (Traps.Kind kind : Traps.Kind.values()) {
            Traps.Trap trap = new Traps.Trap(kind, store);
            try {
                trap.start();
                traps.add(trap);
            } catch (IOException e) {
                store.report("127.0.0.1", kind.name, "Could not open port " + kind.port + " (in use?)",
                    Mitre.RECON, 1);
            }
        }
        running = true;
        return START_STICKY;
    }

    private Notification notification() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL) == null) {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Tripwire", NotificationManager.IMPORTANCE_LOW));
        }
        return new Notification.Builder(this, CHANNEL)
            .setContentTitle("Tripwire is watching")
            .setContentText("Decoy services are listening on this network")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .build();
    }

    @Override
    public void onDestroy() {
        for (Traps.Trap t : traps) t.stop();
        for (Traps.Trap t : traps) t.awaitPool();
        traps.clear();
        running = false;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    static void start(Context c) {
        Intent i = new Intent(c, SentryService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) c.startForegroundService(i); else c.startService(i);
    }

    static void stop(Context c) {
        c.startService(new Intent(c, SentryService.class).setAction(ACTION_STOP));
    }
}
