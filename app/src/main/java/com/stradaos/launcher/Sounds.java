package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.util.HashMap;
import java.util.Map;

/**
 * Los sonidos de StradaOS Car: puertas, bienvenida, toques, resumen y giros. Son los mismos de la demostración en la web: los
 * escribe car/showcase/tools/sounds.js a partir de su código, en assets/sound.
 *
 * <p>Salen como los pitidos de {@link Beep}: se pide el audio un momento (la música baja y vuelve) y se espera a que la pantalla
 * cambie de canal. Los toques no: van por el canal de los toques de Android, para no bajar la música ni pasar por música.</p>
 */
final class Sounds {
    private Sounds() { }

    /** Volumen de cada uno; los archivos vienen todos igual de altos. Los avisos de puerta, como los pitidos de siempre. */
    private static final Object[][] LIST = {
        {"door_open", 0.55f}, {"door_close", 0.55f}, {"trunk_open", 0.45f}, {"trunk_close", 0.55f},
        {"unlock", 0.40f}, {"welcome", 0.50f}, {"summary", 0.45f}, {"closed", 0.50f},
        {"door_warn", 0.70f}, {"door_alarm", 0.85f}, {"turn_ahead", 0.45f}, {"turn_now", 0.55f}};
    /** Los de la llegada del carro: unos 10 segundos cada uno. Se cargan cuando van a hacer falta y se sueltan después (car/arrive/sound.py). */
    private static final Object[][] SCENES = {{"arrive_lot", 0.60f}, {"arrive_desert", 0.60f}};
    /** Lo que dura el más largo de los otros, con su espera: después se devuelve el audio. */
    private static final long LONGEST = 2100;

    /** ¿Es el diseño del carro? En la versión original no suena nada de esto. Lo fija Main. */
    static boolean car;

    private static final Handler UI = new Handler(Looper.getMainLooper());
    private static final Map<String, Integer> ids = new HashMap<String, Integer>();
    private static final Map<String, Float> level = new HashMap<String, Float>();
    private static final java.util.Set<Integer> ready = new java.util.HashSet<Integer>();
    private static SoundPool cues, taps;
    private static int cuesRoute = -1, tapId;
    private static boolean tapReady;
    private static Context app;
    private static AudioManager am;
    private static boolean focused;
    /** Desde cuándo se puede sonar sin que la pantalla se coma el principio, y hasta cuándo se tiene el audio (uptimeMillis). */
    private static long openAt, until;

    private static final AudioManager.OnAudioFocusChangeListener FOCUS = new AudioManager.OnAudioFocusChangeListener() { public void onAudioFocusChange(int f) { } };
    @SuppressWarnings("deprecation")
    private static final Runnable DONE = new Runnable() { public void run() {
        if (focused && am != null) try { am.abandonAudioFocus(FOCUS); } catch (Throwable ignored) { }
        focused = false;
    }};

    private static SharedPreferences prefs() { return app.getSharedPreferences("launcher", 0); }

    /** 0 apagados, 1 suaves, 2 normales. */
    static int volume() { return app == null ? 0 : prefs().getInt("snd", 2); }

    /** key: snd_doors, snd_welcome, snd_arrive, snd_tap, snd_summary o snd_turn. */
    static boolean on(String key) { return car && volume() > 0 && prefs().getBoolean(key, true); }

    /** Deja los sonidos cargados. Se puede llamar otra vez: solo hace algo si cambió por dónde suenan los pitidos. */
    static void load(Context c) {
        if (app == null) { app = c.getApplicationContext(); am = (AudioManager) app.getSystemService(Context.AUDIO_SERVICE); }
        try {
            if (taps == null) {
                taps = pool(2, 2);
                taps.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() { public void onLoadComplete(SoundPool p, int id, int st) { tapReady = st == 0; } });
                tapId = file(taps, "tap");
            }
            int route = prefs().getInt("beep_route", 0);
            if (route == cuesRoute) return;
            if (cues != null) cues.release();
            ids.clear(); ready.clear();
            cuesRoute = route;
            cues = pool(6, route);
            cues.setOnLoadCompleteListener(new SoundPool.OnLoadCompleteListener() { public void onLoadComplete(SoundPool p, int id, int st) { if (p == cues && st == 0) ready.add(id); } });
            for (Object[] x : LIST) { level.put((String) x[0], (Float) x[1]); ids.put((String) x[0], file(cues, (String) x[0])); }
        } catch (Throwable e) { Guard.log("Sonidos: " + e); }
    }

    @SuppressWarnings("deprecation")
    private static SoundPool pool(int voices, int route) {
        return Build.VERSION.SDK_INT >= 21 ? BeepModern.pool(voices, route)
            : new SoundPool(voices, route == 2 ? AudioManager.STREAM_SYSTEM : route == 1 ? AudioManager.STREAM_NOTIFICATION : AudioManager.STREAM_MUSIC, 0);
    }

    private static int file(SoundPool p, String name) throws java.io.IOException {
        AssetFileDescriptor f = app.getAssets().openFd("sound/" + name + ".wav");
        try { return p.load(f, 1); } finally { f.close(); }
    }

    /** Pide el audio ya, por ms milisegundos: lo que suene en ese rato sale sin espera. */
    @SuppressWarnings("deprecation")
    static void open(long ms) {
        long now = SystemClock.uptimeMillis();
        boolean fyt = FytSound.hold(ms, null);
        Beep.until = Math.max(Beep.until, SystemClock.elapsedRealtime() + ms + 300);      // no es música
        if (cuesRoute == 1) { openAt = now; return; }
        if (now >= until) openAt = now + (fyt ? 500 : 260);
        until = Math.max(until, now + ms);
        if (!focused && !fyt) try {
            focused = am.requestAudioFocus(FOCUS, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
        } catch (Throwable ignored) { }
        UI.removeCallbacks(DONE);
        UI.postAtTime(DONE, until);
    }

    static void play(String name) { play(name, 0, 1); }

    /** side: -1 izquierda, 1 derecha. loud: 1, o menos para más suave. Siempre desde el hilo principal. */
    static void play(final String name, final float side, final float loud) {
        if (app == null) return;
        final boolean alert = name.equals("door_warn") || name.equals("door_alarm");
        try { if (!alert && am.getMode() != AudioManager.MODE_NORMAL) return; } catch (Throwable ignored) { }      // en una llamada, solo los avisos
        load(app);
        open(LONGEST);
        // el aviso de puerta abierta no lo apagan ni lo bajan los ajustes de los demás: tiene el suyo
        final float v = loud * (alert || volume() != 1 ? 1 : 0.5f);
        UI.postAtTime(new Runnable() { int tries;
            public void run() {
                Integer id = ids.get(name);
                if (id == null || cues == null) { lost(); return; }
                if (!ready.contains(id)) { if (++tries < 20) UI.postDelayed(this, 50); else lost(); return; }       // recién abierta la app, todavía cargando
                double a = (side + 1) * Math.PI / 4, l = Math.cos(a), r = Math.sin(a), k = level.get(name) * v / Math.max(l, r);
                int s = cues.play(id, (float) (l * k), (float) (r * k), alert ? 2 : 1, 0, 1);
                android.util.Log.i("StradaSound", name + (s == 0 ? " no sonó" : ""));
                if (s == 0) lost();
            }
            /** El aviso de puerta abierta suena siempre: si su archivo no se pudo, el pitido. */
            private void lost() { if (alert) Beep.play(app, name.equals("door_alarm") ? Beep.TWO : Beep.UP, 260); }
        }, Math.max(openAt, SystemClock.uptimeMillis()));
    }

    // ── La llegada del carro ──
    private static int sceneVoice;

    /** Carga uno de los largos, y suelta el otro. */
    static void prepare(Context c, String name) {
        load(c);
        if (cues == null) return;
        for (Object[] x : SCENES) {
            Integer id = ids.get(x[0]);
            if (!x[0].equals(name)) { if (id != null) { ids.remove(x[0]); ready.remove(id); cues.unload(id); } }
            else if (id == null) try { level.put(name, (Float) x[1]); ids.put(name, file(cues, name)); } catch (Throwable e) { Guard.log("Sonidos: " + e); }
        }
    }
    static boolean prepared(String name) { Integer id = ids.get(name); return id != null && ready.contains(id); }

    /** Suena uno de los largos, ya cargado. Devuelve cuándo empieza a oírse (uptimeMillis): la imagen va a la par. */
    static long scene(final String name, long ms) {
        long now = SystemClock.uptimeMillis();
        final Integer id = ids.get(name);
        if (id == null || !ready.contains(id)) return now;
        try { if (am.getMode() != AudioManager.MODE_NORMAL) return now; } catch (Throwable ignored) { }
        open(ms);
        final float v = level.get(name) * (volume() == 1 ? 0.5f : 1);
        long at = Math.max(openAt, now);
        UI.postAtTime(new Runnable() { public void run() {
            sceneVoice = cues.play(id, v, v, 1, 0, 1);
            android.util.Log.i("StradaSound", name + (sceneVoice == 0 ? " no sonó" : ""));
        }}, SCENES, at);
        return at;
    }

    /** La saltaron: se apaga en un momento y devuelve el audio. */
    static void hush() {
        UI.removeCallbacksAndMessages(SCENES);
        final int voice = sceneVoice; final SoundPool pool = cues; final float v = volume() == 1 ? 0.3f : 0.6f;
        sceneVoice = 0;
        if (voice != 0) for (int i = 1; i <= 8; i++) { final int k = i; UI.postDelayed(new Runnable() { public void run() {
            try { if (k < 8) pool.setVolume(voice, v * (8 - k) / 8, v * (8 - k) / 8); else pool.stop(voice); } catch (Throwable ignored) { }
        }}, 35 * i); }
        long end = SystemClock.uptimeMillis() + 400;
        if (until > end) { until = end; UI.removeCallbacks(DONE); UI.postAtTime(DONE, until); }
    }

    /** Las puertas que cambiaron, cada una de su lado. */
    static void doors(Cues.Doors d) {
        for (int i = 0; i < 6; i++) {
            boolean up = (d.opened >> i & 1) != 0;
            if (!up && (d.closed >> i & 1) == 0) continue;
            play((i > 3 ? "trunk_" : "door_") + (up ? "open" : "close"), i > 3 ? 0 : (i % 2 == 0 ? -1 : 1) * (i < 2 ? 0.55f : 0.7f), 1);
        }
    }

    /** Aviso de giro. Devuelve cuánto debe esperar la voz para no hablarle encima; 0 si no suena. */
    static long turn(boolean now) {
        if (!on("snd_turn")) return 0;
        play(now ? "turn_now" : "turn_ahead");
        return Math.max(0, openAt - SystemClock.uptimeMillis()) + 600;
    }

    // ── Toques ──
    private static float downX, downY;
    private static boolean tapping;

    /** Cada toque de una ventana, después de repartirlo. used: alguien lo atendió. */
    static void touch(View root, MotionEvent e, boolean used) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { tapping = used; downX = e.getX(); downY = e.getY(); }
        else if (a == MotionEvent.ACTION_POINTER_DOWN || a == MotionEvent.ACTION_CANCEL) tapping = false;
        else if (a == MotionEvent.ACTION_UP && tapping) {
            tapping = false;
            float slop = android.view.ViewConfiguration.get(root.getContext()).getScaledTouchSlop();
            if (Math.abs(e.getX() - downX) < slop && Math.abs(e.getY() - downY) < slop && e.getEventTime() - e.getDownTime() < 500) tap();
        }
    }

    private static void tap() {
        // en las FYT cualquier sonido corta la radio (ver FytSound): ahí, con la radio puesta, los toques no suenan
        if (!on("snd_tap") || !tapReady || FytSound.analogNow()) return;
        try { if (am.getMode() != AudioManager.MODE_NORMAL) return; } catch (Throwable ignored) { }
        float v = volume() == 1 ? 0.15f : 0.3f;
        int s = taps.play(tapId, v, v, 1, 0, 1);
        android.util.Log.i("StradaSound", "tap" + (s == 0 ? " no sonó" : ""));
    }

    /** Antes de repartir el primer toque: lo que está debajo del dedo no hace además el clic de Android. */
    static void quiet(View v, float x, float y) {
        v.setSoundEffectsEnabled(!on("snd_tap"));
        if (!(v instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) v;
        for (int i = g.getChildCount() - 1; i >= 0; i--) {
            View k = g.getChildAt(i);
            float kx = x + g.getScrollX() - k.getLeft() - k.getTranslationX(), ky = y + g.getScrollY() - k.getTop() - k.getTranslationY();
            if (k.getVisibility() == View.VISIBLE && kx >= 0 && ky >= 0 && kx < k.getWidth() && ky < k.getHeight()) quiet(k, kx, ky);
        }
    }
}
