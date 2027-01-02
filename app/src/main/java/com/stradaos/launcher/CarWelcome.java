package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;

/**
 * Bienvenida con tu carro: a oscuras parpadea como al abrirlo, una luz recorre la silueta, prende las luces y te saluda; después
 * va a su sitio del inicio y queda siendo el carro de siempre. Unos 6 segundos. Tocarla, Atrás o empezar a andar la salta.
 */
final class CarWelcome extends FrameLayout implements Floating.Greeting {
    interface Host {
        /** Datos para debajo del saludo (autonomía, temperatura…); "" si no hay. */
        String facts();
        /** ¿El inicio tiene el carro a la izquierda? Si no, la bienvenida se desvanece donde está. */
        boolean carHome();
        int doors();
        boolean lights();
        /** Cuánto se ve el carro del inicio: 0 mientras el de la bienvenida no ha llegado. */
        void homeCar(float v);
        /** false: el inicio está tapado del todo y no hace falta dibujarlo. */
        void homeDrawn(boolean yes);
        /** Empieza (k = 0) y cada guiño de las luces (1 y 2), para el sonido. */
        void wink(int k);
        /** Suena el saludo. */
        void impact();
        void end();
    }

    static final float ON = 1750, HOLD = 4300, MOVE = 1300, OUT = 350;
    private static final float LOAD_MAX = 6000, WALL_MAX = 25000, VOICE_MAX = 3000;
    private final CarView car;
    private final Host host;
    private final Welcome.Voice voice;
    private final String hello, name;
    private final View back, words;
    private final long made = SystemClock.uptimeMillis();
    /** Va por cuadros, no por reloj: al encender la pantalla está ocupada, y si se atrasa la animación se alarga en vez de saltarse partes. */
    private float clock = -1;
    private long seen;
    private float hold = HOLD;          // cuándo empieza a irse: espera a la voz
    private int winks;
    private boolean noCar, impacted, ended, quick;
    private float u = 1, lit = -1;
    /** Solo pruebas: quieta en ese instante (ms). */
    long freeze = -1;

    CarWelcome(Context c, String greet, float[] color, Welcome.Voice voice, Host host) {
        super(c);
        this.host = host; this.voice = voice;
        int k = greet.indexOf(", ");
        hello = k < 0 ? greet : greet.substring(0, k + 1); name = k < 0 ? "" : greet.substring(k + 2);
        setContentDescription(greet);
        back = new Back(c);
        addView(back, new LayoutParams(-1, -1));
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        car = new CarView(c, canvasW(m.widthPixels, m.heightPixels), 720, 1.15f, true);
        car.color(color[0], color[1], color[2]);
        addView(car, new LayoutParams(-1, -1));
        words = new Words(c);
        addView(words, new LayoutParams(-1, -1));
    }

    private static float canvasW(float w, float h) { return 720f * w / Math.max(1, h); }

    static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    static float ramp(float t, float a, float b) { float v = clamp((t - a) / (b - a)); return v * v * (3 - 2 * v); }
    static float mix(float a, float b, float t) { return a + (b - a) * t; }

    /** Los dos guiños de las direccionales, como al abrir el carro con el control. */
    static float wink(float t) { return Math.max(ramp(t, 250, 310) - ramp(t, 520, 640), ramp(t, 800, 860) - ramp(t, 1070, 1190)); }

    /** Los faros: titubean y quedan encendidos. */
    static float lamps(float t) { return t < ON - 250 ? 0 : t < ON - 90 ? 0.55f * ramp(t, ON - 250, ON - 150) : t < ON ? 0.22f : mix(0.22f, 1, ramp(t, ON, ON + 220)); }

    private float time() { return freeze >= 0 ? freeze : Math.max(0, clock); }

    /** Avanza un cuadro; false cuando terminó. */
    private boolean frame() {
        long now = AnimationUtils.currentAnimationTimeMillis();      // la hora del cuadro: avanza parejo
        if (clock < 0) {
            if (car.ready()) clock = 0;
            else if (now - made > LOAD_MAX) { noCar = true; clock = ON - 200; }      // sin 3D: solo el saludo
            else return true;
        } else clock += Math.max(0, Math.min(34, now - seen));
        seen = now;
        if (now - made > WALL_MAX && freeze < 0) skip();
        float t = time();
        if (freeze < 0 && !quick && !noCar && winks < 3 && t >= (winks == 0 ? 0 : winks == 1 ? 250 : 800)) host.wink(winks++);
        if (t >= ON && !impacted) { impacted = true; host.impact(); }
        if (freeze < 0 && !quick && t >= hold && t < HOLD + VOICE_MAX && voice != null && voice.busy()) hold = t + 1;
        host.homeDrawn(quick || t > HOLD - 1000);                    // un poco antes de verse, para que el mapa ya esté
        boolean home = host.carHome() && !noCar && !quick;
        float m = home ? ramp(t, hold, hold + MOVE) : 0, a = home ? 1 - ramp(t, hold + MOVE - 60, hold + MOVE + OUT - 60) : 1 - ramp(t, hold, hold + OUT * 1.6f);
        float cw = getWidth() / u, orbit = ramp(t, 0, HOLD);
        int doors = host.doors();
        boolean ajar = doors != 0;                                  // hay algo abierto: el inicio ya lo muestra en 3D, y ahí llega
        float yaw = mix(16, 37, orbit), pitch = mix(3.5f, 9, orbit), len = Math.min(1080, cw * 0.62f), cx = cw * 0.655f, cy = 415;
        float to = (doors & 5) != 0 || !ajar ? 38 : (doors & 10) != 0 ? 322 : (doors & 16) != 0 ? 142 : 38;
        yaw = mix(yaw, ajar ? to : 180, m); pitch = mix(pitch, ajar ? 19 : 90, m); len = mix(len, ajar ? 572 : 452, m); cx = mix(cx, ajar ? 456 : 372, m); cy = mix(cy, ajar ? 372 : 396, m);
        float light = mix(lamps(t), host.lights() ? 1 : 0, ramp(m, 0.6f, 1));
        car.direct(yaw, pitch, len, cx, cy, light, wink(t), mix(0.035f, 1, ramp(t, ON - 60, ON + 1100)), mix(3.6f, -3.8f, clamp((t - 350) / 1500)), mix(1, Main.LIGHT ? 0 : 1, m), noCar ? 0 : a, doors, ramp(m, 0.5f, 1));
        host.homeCar(home ? 1 - a : 1);
        back.setAlpha(home ? 1 - ramp(t, hold + 120, hold + MOVE * 0.85f) : a);
        words.setAlpha(home ? 1 - ramp(t, hold, hold + 350) : a);
        if (freeze < 0 && t >= hold + (home ? MOVE + OUT - 60 : OUT * 1.6f)) { if (!ended) { ended = true; post(new Runnable() { public void run() { host.end(); } }); } return false; }
        return true;
    }

    /** Se va ya, desvaneciéndose. */
    public void skip() {
        float t = time();
        if (quick || ended) return;
        freeze = -1;
        if (clock < 0) { clock = 0; seen = AnimationUtils.currentAnimationTimeMillis(); }
        if (t >= hold) return;
        impacted = true; quick = true; hold = t;
        words.invalidate();
    }

    public long remaining() {
        if (ended) return 0;
        return (long) Math.max(0, (clock < 0 ? 1500 : 0) + hold + MOVE + OUT - time());
    }

    @Override public boolean onTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_UP) skip(); return true; }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); u = h / 720f; }

    /** El escenario: negro, con un piso que apenas se ve. */
    private final class Back extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private Shader floor, halo;
        Back(Context c) { super(c); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            floor = new LinearGradient(0, h * 0.50f, 0, h, new int[]{0xFF08090C, 0xFF14171D, 0xFF0A0B0F}, new float[]{0, 0.45f, 1}, Shader.TileMode.CLAMP);
            halo = new RadialGradient(w * 0.655f, h * 0.55f, h * 1.05f, new int[]{0x2E6E8BB8, 0x126E8BB8, 0}, new float[]{0, 0.5f, 1}, Shader.TileMode.CLAMP);
        }
        @Override protected void onDraw(Canvas c) {
            c.drawColor(0xFF08090C);
            p.setColor(0xFF000000);
            float a = ramp(time(), ON - 60, ON + 1100);
            p.setShader(floor); p.setAlpha(Math.round(255 * a)); c.drawRect(0, getHeight() * 0.5f, getWidth(), getHeight(), p);
            p.setShader(halo); c.drawRect(0, 0, getWidth(), getHeight(), p);
            p.setShader(null);
        }
    }

    /** El saludo; también lleva el ritmo. */
    private final class Words extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), regular = Typeface.create("sans-serif", Typeface.NORMAL);
        Words(Context c) { super(c); }

        private void line(Canvas c, String s, float x, float y, float size, float room, int color, Typeface f, float a) {
            if (s.length() == 0 || a <= 0) return;
            p.setTypeface(f); p.setTextSize(size);
            float w = p.measureText(s);
            if (w > room) p.setTextSize(size * room / w);
            p.setColor(Floating.alpha(color, a));
            c.drawText(s, x, y + 16 * (1 - a), p);
        }

        @Override protected void onDraw(Canvas c) {
            boolean go = frame();
            float t = time();
            float dawn = ramp(t, ON - 60, ON + 1100);
            if (dawn != lit) { lit = dawn; back.invalidate(); }      // el fondo solo cambia mientras aclara
            c.save();
            c.scale(u, u);
            float room = Math.max(300, getWidth() / u * 0.30f), x = 110;
            float a1 = ramp(t, ON + 50, ON + 650), a2 = ramp(t, ON + 250, ON + 850), a3 = ramp(t, ON + 550, ON + 1150);
            if (name.length() == 0) line(c, hello, x, 372, 72, room, 0xFFF2F5FA, light, a1);
            else { line(c, hello, x, 316, 40, room, 0xFFAEB8C8, light, a1); line(c, name, x, 392, 80, room, 0xFFF2F5FA, light, a2); }
            line(c, host.facts(), x, 446, 25, room, 0xFFAEB8C8, regular, a3);
            c.restore();
            if (go && freeze < 0) postInvalidateOnAnimation(); else if (go) postInvalidateDelayed(200);
        }
    }
}
