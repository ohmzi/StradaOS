package com.canprobe;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;

/**
 * Listens only. It never sends a broadcast, never calls the head unit's car service and never writes to the CAN box.
 * Two sources: the broadcasts (what the unit's CAN app chooses to repeat) and {@link Raw} (every valid box frame).
 * It lives in the Application so it keeps listening while another app (such as Vehicle Info) is in front.
 */
public class App extends Application {
    static final String TAG = "CANPROBE";
    private static final long MAX_LOG = 20L * 1024 * 1024;
    /** com.microntek.sync is the one known to carry CAN data; the rest are other names seen or likely on these units. */
    private static final String[] ACTIONS = {
        "com.microntek.sync", "com.microntek.canbus", "com.microntek.canbusdisplay", "com.microntek.canbus.send",
        "com.microntek.canbus.report", "com.microntek.carstatechange", "com.microntek.light", "com.microntek.airdisplay",
        "com.microntek.active", "com.microntek.irkeyDown", "com.microntek.VOLUME_CHANGED", "com.microntek.backlight",
        "com.microntek.obd", "com.microntek.canbusdoor", "com.microntek.canbusbackview", "com.microntek.canbus.rpm",
        "com.microntek.canbus.speed", "com.canbus.temperature", "com.microntek.prompt", "com.hct.sync", "com.hct.canbus"
    };

    final TreeMap<String, Frames.Row> rows = new TreeMap<String, Frames.Row>();
    final TreeMap<String, String> other = new TreeMap<String, String>();
    final List<String> info = new ArrayList<String>();
    private final Set<String> registered = new HashSet<String>();
    long total;
    File file;
    private Writer out;
    private long written;
    private Handler worker;
    private final SimpleDateFormat time = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US);

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            try { handle(i); } catch (Throwable e) { log("ERROR " + i.getAction() + ": " + e); }
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        HandlerThread t = new HandlerThread("probe");
        t.start();
        worker = new Handler(t.getLooper());
        try {
            // private folder: always there; the app is debuggable, so adb reads it with run-as
            file = new File(getFilesDir(), "canprobe-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt");
            out = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
        } catch (Throwable e) { Log.e(TAG, "no log file: " + e); }
        info("Unit: " + Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + ", " + Build.DISPLAY);
        info("Packages: " + packages());
        info("Car service class: " + (exists("android.microntek.CarManager") ? "android.microntek.CarManager found" : "not visible to apps"));
        for (String a : ACTIONS) listen(a);
        raw = new Raw(this, worker);
        raw.start();
        speed();
        worker.postDelayed(beat, 30000);
    }

    private static boolean exists(String cls) {
        try { Class.forName(cls); return true; } catch (Throwable e) { return false; }
    }

    private String packages() {
        StringBuilder b = new StringBuilder();
        try {
            for (PackageInfo p : getPackageManager().getInstalledPackages(0)) {
                String n = p.packageName.toLowerCase(Locale.US);
                if (n.contains("microntek") || n.contains("hct") || n.contains("canbus") || n.contains("com.syu"))
                    b.append(b.length() > 0 ? ", " : "").append(p.packageName).append(" ").append(p.versionName);
            }
        } catch (Throwable e) { return "error " + e; }
        return b.length() == 0 ? "none with microntek / hct / canbus / syu in the name" : b.toString();
    }

    /** Also used for extra action names passed over adb (--es actions a,b,c). */
    void listen(String action) {
        action = action.trim();
        if (action.length() == 0 || !registered.add(action)) return;
        IntentFilter f = new IntentFilter(action);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, null, worker, Context.RECEIVER_EXPORTED);
        else registerReceiver(receiver, f, null, worker);
        log("LISTEN " + action);
    }

    Raw raw;
    /** GPS speed in km/h, or -1. */
    volatile float kmh = -1;
    private float loggedKmh = -9;
    private boolean speedOn;

    /** GPS speed only: the position in the same object is never touched. Called again once the permission is given. */
    void speed() {
        if (speedOn) return;
        try {
            android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
            lm.requestLocationUpdates("gps", 500, 0, new android.location.LocationListener() {
                @Override public void onLocationChanged(android.location.Location l) {
                    if (!l.hasSpeed()) return;
                    kmh = l.getSpeed() * 3.6f;
                    if (Math.abs(kmh - loggedKmh) >= 0.5f) { loggedKmh = kmh; log("SPEED " + String.format(Locale.US, "%.1f", kmh)); }
                }
                @Override public void onStatusChanged(String p, int st, Bundle b) { }
                @Override public void onProviderEnabled(String p) { }
                @Override public void onProviderDisabled(String p) { log("SPEED gps off"); }
            }, worker.getLooper());
            speedOn = true;
            log("SPEED listening");
        } catch (Throwable e) { log("SPEED not available: " + e.getClass().getSimpleName()); }
    }

    /** Every 30 s: how many frames of each kind came, so repeats that did not change are still counted. */
    private final Runnable beat = new Runnable() { public void run() {
        StringBuilder b = new StringBuilder("COUNT");
        synchronized (App.this) { for (Frames.Row r : rows.values()) b.append(" [").append(r.key).append(" x").append(r.count).append("]"); }
        log(b.toString());
        worker.postDelayed(this, 30000);
    }};

    /** A whole box frame, straight from the callback: 2E, command, length, data, checksum. */
    synchronized void rawFrame(byte[] b) {
        total++;
        String key = Frames.rawKey(b);
        Frames.Row r = rows.get(key);
        if (r == null) rows.put(key, r = new Frames.Row(key));
        guide.frame(key, b);
        if (r.add(b, System.currentTimeMillis())) log(key.replace(' ', '_') + " " + Frames.hex(b));
    }

    private void info(String s) { synchronized (this) { info.add(s); } log("INFO " + s); }

    /** Copies this and earlier logs into one file in Downloads, to attach by hand from the browser. Returns its name. */
    String export() throws java.io.IOException {
        String name = "canprobe-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt";
        java.io.OutputStream o;
        if (Build.VERSION.SDK_INT >= 29) {
            android.content.ContentValues v = new android.content.ContentValues();
            v.put("_display_name", name);
            v.put("mime_type", "text/plain");
            v.put("relative_path", "Download/");
            android.net.Uri u = getContentResolver().insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (u == null) throw new java.io.IOException("no Downloads folder");
            o = getContentResolver().openOutputStream(u);
        } else o = new FileOutputStream(new File(getExternalFilesDir(null), name));
        if (o == null) throw new java.io.IOException("cannot write");
        try {
            File[] all = getFilesDir().listFiles();
            java.util.Arrays.sort(all);
            byte[] b = new byte[65536];
            for (File f : all) {
                if (!f.getName().endsWith(".txt")) continue;
                o.write(("FILE " + f.getName() + "\n").getBytes("UTF-8"));
                java.io.FileInputStream in = new java.io.FileInputStream(f);
                try { for (int n; (n = in.read(b)) > 0;) o.write(b, 0, n); } finally { in.close(); }
            }
        } finally { o.close(); }
        return name;
    }

    /** The guided test lives here, so it goes on while another app (the car's own climate screen) is in front. */
    final Guide guide = new Guide();
    final List<Guide.Step> steps = Guide.steps();
    int step, phase = -1;              // phase: -1 waiting for Start
    long phaseAt, phaseMs;
    String saved = "";
    private android.media.ToneGenerator tone;
    private final Handler ui = new Handler(android.os.Looper.getMainLooper());

    private void beep(boolean on) {
        try {
            if (tone == null) tone = new android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 90);
            tone.startTone(on ? android.media.ToneGenerator.TONE_PROP_BEEP2 : android.media.ToneGenerator.TONE_PROP_BEEP, 200);
        } catch (Throwable e) { log("no sound: " + e); }
    }

    void start() {
        if (step >= steps.size() || phase >= 0) return;
        Guide.Step s = steps.get(step);
        log("STEP ===== " + s.name + " =====");
        guide.begin();
        guide.quiet(step == 0);
        phase = -1;
        nextPhase.run();
    }

    private final Runnable nextPhase = new Runnable() { public void run() {
        Guide.Step s = steps.get(step);
        phase++;
        if (phase < s.phases.length) {
            Guide.Phase p = s.phases[phase];
            guide.phase(p.on);
            log("PHASE " + s.name + " " + (phase + 1) + "/" + s.phases.length + " " + (p.on ? "ON" : "OFF") + " | " + p.say);
            beep(p.on);
            phaseAt = android.os.SystemClock.elapsedRealtime(); phaseMs = p.sec * 1000L;
            ui.postDelayed(this, phaseMs);
            return;
        }
        guide.end();
        int want = 0;
        for (Guide.Phase p : s.phases) if (p.on) want++;
        String r = step == 0 ? "" : guide.result(want);
        s.result = step == 0 ? "done" : r.length() == 0 ? "nothing changed" : r;
        log("RESULT " + s.name + " | " + s.result.replace("\n", " ; "));
        phase = -1;
        step++;
        if (step == steps.size() || step < steps.size() && steps.get(step).extra && !steps.get(step - 1).extra) save();
    }};

    /** To the step before or after; stops the one that was going. */
    void go(int to) { ui.removeCallbacks(nextPhase); guide.end(); if (phase >= 0) log("STEP stopped"); phase = -1; step = Math.max(0, Math.min(steps.size(), to)); if (step == steps.size()) save(); }

    void save() {
        try { saved = export(); } catch (Throwable e) { saved = "NOT SAVED: " + e; }
        log("EXPORT " + saved);
    }

    void mark(String label) { log("MARK ===== " + label + " ====="); }

    synchronized void clear() { rows.clear(); other.clear(); total = 0; log("MARK ===== cleared ====="); }

    private void handle(Intent i) {
        long now = System.currentTimeMillis();
        String a = i.getAction();
        Bundle x = i.getExtras();
        synchronized (this) {
            total++;
            if (x == null || x.isEmpty()) { note(a, "(no extras)"); return; }
            for (String k : x.keySet()) {
                Object v = x.get(k);
                if (v instanceof byte[]) {
                    byte[] b = (byte[]) v;
                    String key = Frames.key(a, k, b);
                    Frames.Row r = rows.get(key);
                    if (r == null) rows.put(key, r = new Frames.Row(key));
                    guide.frame(key, b);
                    if (r.add(b, now)) {
                        String g = Frames.guess(b);
                        log("FRAME " + key + " | " + Frames.hex(b) + (g != null ? " | " + g : ""));
                    }
                } else if (v instanceof int[]) note(a + " / " + k, java.util.Arrays.toString((int[]) v));
                else if (v instanceof Object[]) note(a + " / " + k, java.util.Arrays.toString((Object[]) v));
                else note(a + " / " + k, String.valueOf(v));
            }
        }
    }

    private void note(String key, String v) {
        if (v.equals(other.put(key, v))) return;
        log("EXTRA " + key + " = " + v);
    }

    synchronized void log(String s) {
        Log.i(TAG, s);
        if (out == null || written > MAX_LOG) return;
        try {
            String line = time.format(new Date()) + " " + s + "\n";
            out.write(line);
            out.flush();
            written += line.length();
        } catch (Throwable e) { out = null; Log.e(TAG, "log file: " + e); }
    }
}
