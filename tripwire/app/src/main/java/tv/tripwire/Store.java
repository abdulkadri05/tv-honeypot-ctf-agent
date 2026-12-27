package tv.tripwire;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class Store {
    interface Listener { void onAttack(Attack a); }

    private static final int KEEP = 200;
    private static final long SCAN_WINDOW_MS = 10_000;
    private static final int SCAN_SERVICES = 3;

    private static Store instance;

    static synchronized Store get(Context c) {
        if (instance == null) instance = new Store(c.getApplicationContext());
        return instance;
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private final Deque<Attack> recent = new ArrayDeque<>();
    private final List<Listener> listeners = new ArrayList<>();
    private final Map<String, Long> firstSeen = new HashMap<>();
    private final Map<String, java.util.Set<String>> servicesBySource = new HashMap<>();
    private final File log;
    private int total;
    private final java.util.Set<String> sources = new java.util.HashSet<>();

    private Store(Context c) {
        log = new File(c.getFilesDir(), "attacks.jsonl");
    }

    synchronized int total() { return total; }
    synchronized int uniqueSources() { return sources.size(); }

    synchronized List<Attack> snapshot() {
        return new ArrayList<>(recent);
    }

    void register(Listener l) { synchronized (this) { listeners.add(l); } }
    void unregister(Listener l) { synchronized (this) { listeners.remove(l); } }

    void report(String source, String service, String detail, String[] attck, int severity) {
        Attack a = new Attack(System.currentTimeMillis(), source, service, detail, attck[0], attck[1], severity);
        List<Listener> copy;
        Attack scan = null;
        synchronized (this) {
            long now = a.time;
            java.util.Set<String> svc = servicesBySource.get(source);
            if (svc == null) { svc = new java.util.HashSet<>(); servicesBySource.put(source, svc); firstSeen.put(source, now); }
            boolean wasBelow = svc.size() < SCAN_SERVICES;
            svc.add(service);
            Long first = firstSeen.get(source);
            if (wasBelow && svc.size() >= SCAN_SERVICES && first != null && now - first <= SCAN_WINDOW_MS) {
                scan = new Attack(now, source, "SCAN", "Touched " + svc.size() + " services in seconds",
                    Mitre.SCAN[0], Mitre.SCAN[1], 3);
            }
            add(a);
            if (scan != null) add(scan);
            copy = new ArrayList<>(listeners);
        }
        append(a);
        if (scan != null) append(scan);
        final Attack fScan = scan;
        main.post(() -> {
            for (Listener l : copy) {
                l.onAttack(a);
                if (fScan != null) l.onAttack(fScan);
            }
        });
    }

    private void add(Attack a) {
        recent.addFirst(a);
        while (recent.size() > KEEP) recent.removeLast();
        total++;
        sources.add(a.source);
    }

    private synchronized void append(Attack a) {
        try (FileOutputStream out = new FileOutputStream(log, true)) {
            out.write((a.toJson() + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) {

        }
    }

    synchronized void clear() {
        recent.clear();
        firstSeen.clear();
        servicesBySource.clear();
        sources.clear();
        total = 0;
        log.delete();
    }
}
