package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;

/**
 * El volumen de la pantalla, para mostrarlo con {@link VolumeView} en vez del aviso de fábrica. Solo StradaOS Car.
 *
 * <p>Microntek / HCT: la perilla la atiende la pantalla, no Android, y su servicio avisa con {@code com.microntek.VOLUME_CHANGED}
 * (volume, curvolume, volumemax; visto en una Dasaita con Android 13). Ahí solo se escucha: el volumen no se toca. En las demás,
 * las teclas de volumen se atienden aquí y Android no llega a mostrar su aviso.</p>
 */
final class Volume {
    private Volume() { }

    static final String PREF = "vol_card";
    static final String MTC = "com.microntek.VOLUME_CHANGED";
    private static final String BACK_ON = "com.microntek.backviewstart", BACK_OFF = "com.microntek.backviewend", ANDROID = "android.media.VOLUME_CHANGED_ACTION";

    interface Host { void volume(VolumeLevel l); void hide(); }

    static final VolumeLevel level = new VolumeLevel();
    /** El servicio de accesibilidad: muestra encima de todo y tapa el aviso de fábrica. */
    static Host over;
    /** El inicio, si está a la vista. */
    static Host home;
    /** Marcha atrás según la caja CAN. */
    static boolean reverse;
    private static boolean camera;

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static Context app;
    private static AudioManager am;
    private static boolean mtc;

    static boolean on(Context c) { return Updates.fork(c) && c.getSharedPreferences("launcher", 0).getBoolean(PREF, true); }

    static void start(Context c) {
        if (app != null || !Updates.fork(c)) return;
        app = c.getApplicationContext();
        am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
        mtc = Mtc.detect(app);
        if (!mtc) read();
        IntentFilter f = new IntentFilter(mtc ? MTC : ANDROID);
        if (mtc) { f.addAction(BACK_ON); f.addAction(BACK_OFF); }
        BroadcastReceiver r = new BroadcastReceiver() { public void onReceive(Context x, Intent i) {
            try { heard(i); } catch (Throwable e) { Guard.log("Volumen: " + e); }
        } };
        try {
            if (Build.VERSION.SDK_INT >= 33) app.registerReceiver(r, f, Context.RECEIVER_EXPORTED);
            else app.registerReceiver(r, f);
        } catch (Throwable e) { Guard.log("Volumen: " + e); }
    }

    private static void heard(Intent i) {
        String a = i.getAction();
        if (BACK_ON.equals(a)) { camera = true; gone(); }
        else if (BACK_OFF.equals(a)) camera = false;
        else if (MTC.equals(a)) { if (level.mtc(i.getIntExtra("volume", -1), i.getIntExtra("curvolume", -1), i.getIntExtra("volumemax", -1))) show(); }
        else if (i.getIntExtra("android.media.EXTRA_VOLUME_STREAM_TYPE", -1) == AudioManager.STREAM_MUSIC && read()) show();
    }

    /** Lee el volumen de Android. @return si cambió */
    static boolean read() {
        if (app == null || mtc) return false;
        int n = am.getStreamVolume(AudioManager.STREAM_MUSIC);
        boolean m = Build.VERSION.SDK_INT >= 23 && am.isStreamMute(AudioManager.STREAM_MUSIC);
        return level.set(m && level.now > 0 ? level.now : n, am.getStreamMaxVolume(AudioManager.STREAM_MUSIC), m);
    }

    /** Con la cámara de reversa no sale nada encima. */
    static boolean blocked() { return camera || reverse; }

    private static void show() {
        if (!on(app) || blocked()) return;
        if (over != null) over.volume(level);
        // en Microntek el aviso de fábrica sale igual: sin el servicio que lo tapa serían dos a la vez
        else if (!mtc && home != null) home.volume(level);
    }

    static void gone() {
        if (over != null) over.hide();
        if (home != null) home.hide();
    }

    // ── las teclas, donde las maneja Android ──

    private static int held;
    private static long heldAt;
    private static final Runnable AGAIN = new Runnable() { public void run() {
        if (held == 0 || SystemClock.uptimeMillis() - heldAt > 6000) { held = 0; return; }
        step(held);
        UI.postDelayed(this, 140);
    }};

    /**
     * Sube, baja o silencia la música sin el aviso de Android. En una llamada, con el volumen fijo o en Microntek se deja a la pantalla.
     * repeats: Android ya repite la tecla si se deja oprimida.
     */
    static boolean key(Context c, KeyEvent e, boolean repeats) {
        final int k = e.getKeyCode();
        if (k != KeyEvent.KEYCODE_VOLUME_UP && k != KeyEvent.KEYCODE_VOLUME_DOWN && k != KeyEvent.KEYCODE_VOLUME_MUTE) return false;
        start(c);
        if (e.getAction() == KeyEvent.ACTION_UP) {
            boolean ours = held == k;
            if (ours) { held = 0; UI.removeCallbacks(AGAIN); }
            return ours;
        }
        if (app == null || mtc || !on(c) || am.getMode() != AudioManager.MODE_NORMAL || Build.VERSION.SDK_INT >= 21 && am.isVolumeFixed()) return false;
        if (k == KeyEvent.KEYCODE_VOLUME_MUTE && (Build.VERSION.SDK_INT < 23 || e.getRepeatCount() > 0)) return Build.VERSION.SDK_INT >= 23;
        held = k; heldAt = SystemClock.uptimeMillis();
        UI.removeCallbacks(AGAIN);
        // Android espera medio segundo la respuesta: si tarda, la tecla le llega a él y sale su aviso. Por eso se contesta ya
        UI.post(new Runnable() { public void run() { step(k); } });
        if (!repeats && k != KeyEvent.KEYCODE_VOLUME_MUTE) UI.postDelayed(AGAIN, 600);
        return true;
    }

    private static void step(int k) {
        try {
            int was = level.now, top = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, k == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE : k == KeyEvent.KEYCODE_VOLUME_DOWN ? AudioManager.ADJUST_LOWER : AudioManager.ADJUST_TOGGLE_MUTE, 0);
            read();
            // Android no dejó subir (el límite para audífonos): que lo explique él
            if (k == KeyEvent.KEYCODE_VOLUME_UP && level.now == was && was < top && !level.mute) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI);
            else show();
        } catch (Throwable e) { Guard.log("Volumen: " + e); }
    }
}
