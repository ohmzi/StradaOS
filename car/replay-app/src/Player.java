package replay;

import android.app.*;
import android.content.Intent;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.util.*;

/**
 * Sends the recorded frames as com.microntek.sync broadcasts, with the original timing.
 * Extras: speed (int, 1 = real time), from (HH:MM:SS, where to start), loop (boolean), frame ("33 0F ..." = send one and stop), stop,
 * forget (drop every listener and go on, like the real service did after the stereo went off and on).
 */
public class Player extends Service {
    private final Handler h = new Handler(Looper.getMainLooper());
    private final List<Object[]> rows = new ArrayList<Object[]>();   // {ms, kind, payload}
    private int at, speed = 1, start;
    private boolean loop;

    private final Runnable step = new Runnable() { public void run() {
        send((String) rows.get(at)[1], (String) rows.get(at)[2]);
        long t = (Long) rows.get(at)[0];
        if (++at >= rows.size()) {
            Log.i("CANREPLAY", "end");
            if (!loop) { stopSelf(); return; }
            at = start;
            h.postDelayed(this, 2000);
            return;
        }
        h.postDelayed(this, Math.min(3000, Math.max(0, (Long) rows.get(at)[0] - t)) / speed);   // long silences are cut to 3 s
    }};

    @Override public void onCreate() {
        startService(new Intent(this, android.microntek.canbus.CanBusServer.class));
        Notification.Builder n;
        if (Build.VERSION.SDK_INT >= 26) {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("r", "Replay", NotificationManager.IMPORTANCE_LOW));
            n = new Notification.Builder(this, "r");
        } else n = new Notification.Builder(this);
        startForeground(1, n.setContentTitle("CAN Replay").setSmallIcon(android.R.drawable.ic_media_play).build());
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("drive.txt")));
            for (String l; (l = r.readLine()) != null;) {
                String[] p = l.split(" ", 3);
                rows.add(new Object[]{ms(p[0]), p[1], p[2]});
            }
            r.close();
        } catch (IOException e) { throw new RuntimeException(e); }
    }

    private float kmh;
    private double lat = 40, lon = -100;
    private boolean gps;

    /** GPS once a second with the recorded speed, at an invented place. Needs: adb shell appops set android.microntek.canbus android:mock_location allow */
    private final Runnable fix = new Runnable() { public void run() {
        try {
            android.location.LocationManager lm = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
            if (!gps) {
                try { lm.removeTestProvider("gps"); } catch (Throwable ignored) { }
                lm.addTestProvider("gps", false, false, false, false, true, true, true, 1, 1);
                lm.setTestProviderEnabled("gps", true);
                gps = true;
            }
            lat += kmh / 3.6 / 111320;
            android.location.Location l = new android.location.Location("gps");
            l.setLatitude(lat); l.setLongitude(lon); l.setAltitude(300); l.setAccuracy(4); l.setBearing(0);
            l.setSpeed(kmh / 3.6f);
            l.setTime(System.currentTimeMillis());
            l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
            lm.setTestProviderLocation("gps", l);
        } catch (Throwable e) { Log.w("CANREPLAY", "no simulated GPS: " + e); return; }
        h.postDelayed(this, 1000 / speed);
    }};

    private static long ms(String t) {
        String[] p = t.split(":");
        return Integer.parseInt(p[0]) * 3600000L + Integer.parseInt(p[1]) * 60000L + Math.round(Double.parseDouble(p[2]) * 1000);
    }

    private void send(String kind, String v) {
        if ("FRAME".equals(kind)) {
            String[] p = v.trim().split(" ");
            byte[] b = new byte[p.length];
            for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(p[i], 16);
            android.microntek.canbus.CanBusServer.raw(b);
            int c = b[0] & 0xFF;
            if (c == 0x21 || c == 0x32 || c == 0x33 || c == 0xD0) sendBroadcast(new Intent("com.microntek.sync").putExtra("syncdata", b));
        } else if ("ANGLE".equals(kind) && v.startsWith("lfribackview")) {
            sendBroadcast(new Intent("com.microntek.canbusbackview").putExtra("lfribackview", Integer.parseInt(v.substring(v.indexOf('=') + 1).trim())));
        } else if ("SPEED".equals(kind)) kmh = Float.parseFloat(v);
        else Log.i("CANREPLAY", v);
    }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && i.hasExtra("lat")) { lat = Double.parseDouble(i.getStringExtra("lat")); lon = Double.parseDouble(i.getStringExtra("lon")); }
        if (i == null) return START_NOT_STICKY;
        if (i.hasExtra("forget")) { android.microntek.canbus.CanBusServer.forget(); return START_NOT_STICKY; }
        h.removeCallbacks(step);
        if (i.hasExtra("frame")) { send("FRAME", i.getStringExtra("frame")); return START_NOT_STICKY; }
        if (i.getBooleanExtra("stop", false)) { stopSelf(); return START_NOT_STICKY; }
        speed = Math.max(1, i.getIntExtra("speed", 1));
        loop = i.getBooleanExtra("loop", false);
        start = 0;
        if (i.hasExtra("from")) { long t = ms(i.getStringExtra("from")); while (start < rows.size() - 1 && (Long) rows.get(start)[0] < t) start++; }
        at = start;
        Log.i("CANREPLAY", "start x" + speed + " at row " + at + " of " + rows.size());
        h.removeCallbacks(fix);
        h.post(fix);
        h.post(step);
        return START_NOT_STICKY;
    }

    @Override public void onDestroy() { h.removeCallbacks(step); h.removeCallbacks(fix); }
    @Override public IBinder onBind(Intent i) { return null; }
}
