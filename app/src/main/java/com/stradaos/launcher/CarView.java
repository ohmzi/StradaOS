package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.SurfaceTexture;
import android.os.Handler;
import android.os.SystemClock;
import android.view.TextureView;
import android.view.animation.AnimationUtils;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * El carro en 3D del inicio «Todo sobre el mapa». En reposo no se ve ni gasta: el que se ve es el plano de {@link FlowView}.
 * Al abrirse una puerta aparece en la misma posición que el plano, gira hacia el lado de esa puerta y la abre; al cerrarse,
 * vuelve. La forma, los dibujos y los sombreadores salen de car3d/ (sedán: shape.py; SUV: suv.py) y están en assets/car; las
 * medidas de cada carro (ruedas, bisagras, luces), en su fit.json.
 */
final class CarView extends TextureView implements TextureView.SurfaceTextureListener {
    interface Listener { void onTurn(float shown, float turn); }

    // Lienzo del inicio: 840 × 720, el de FlowView flotante, con más sitio a la derecha para las puertas y la cajuela
    private final float canvasW, canvasH, fine;                     // fine: cuánto más grande se dibuja (y se achica) para tener bordes suaves
    /** Otro lo dirige cuadro a cuadro (ver {@link CarWelcome}); no sigue las puertas. */
    private final boolean directed;
    private final Handler gl;
    private Listener listener;
    /** Donde se dibuja, mientras hay superficie (ver {@link CarGl}). */
    private CarGl.Window window;

    private int doors, light, blink;
    private float litL, litR;
    private boolean night;
    private float[] color = {0.335f, 0.345f, 0.362f};
    private float shown, turn, yaw = 180, side = 38;                // shown: 0 el plano, 1 el 3D; turn: 0 desde arriba, 1 en tres cuartos
    private final float[] open = new float[6];
    private long last, closedAt, sentAt, restAt;
    private float veil = 1;                                         // cuánto lo deja ver otro (ver fade)
    private boolean seen;                                           // ya llegó a la pantalla el primer cuadro de esta vez
    private long firstAt;
    private boolean running, waiting;                               // waiting: quieto, hasta el próximo destello
    private volatile boolean busy;

    CarView(Context c) { this(c, 840, 720, 1.5f, false); }

    CarView(Context c, float canvasW, float canvasH, float fine, boolean directed) {
        super(c);
        this.canvasW = canvasW; this.canvasH = canvasH; this.fine = fine; this.directed = directed;
        gl = CarGl.thread();
        if (!directed) setAlpha(0);
        setOpaque(false);
        setSurfaceTextureListener(this);
    }

    /** Marca del emblema, "" = un aro liso (ver {@link Vehicle#brand}). La usan los carros que se armen después. */
    static volatile String brand = "";
    private final String mark = brand;
    /** La forma elegida en Ajustes → Tu vehículo: SUV o sedán. La usan los carros que se armen después. */
    static volatile boolean suv;
    private final String folder = suv ? "suv/" : "";

    void listen(Listener l) { listener = l; }

    void color(float r, float g, float b) { color = new float[]{r, g, b}; wake(); }

    /** Puertas como en {@link Mtc.Car#doors}: 1 conductor, 2 copiloto, 4 y 8 atrás, 16 cajuela, 32 capó. */
    void set(int doors, int lights, boolean night, int turn) {
        if (doors == this.doors && lights == light && night == this.night && turn == blink) return;
        blink = turn;
        int came = doors & ~this.doors;
        if (doors == 0 && this.doors != 0) closedAt = SystemClock.uptimeMillis();
        this.doors = doors; light = lights; this.night = night;
        int see = came != 0 ? came : doors;                         // mira hacia la última que se abrió
        if (see != 0) side = (see & 5) != 0 ? 38 : (see & 10) != 0 ? 322 : (see & 16) != 0 ? 142 : 38;
        wake();
    }

    /** ¿Hay algo abierto o todavía volviendo? */
    boolean active() { return doors != 0 || shown > 0.001f; }

    boolean ready() { return window != null && window.ready; }

    /** Cuánto lo deja ver la bienvenida o la llegada, 0 a 1. */
    void fade(float v) { veil = v; look(); }
    private void look() { float a = veil * (running ? Math.max(0.004f, shown) : shown); if (a != getAlpha()) setAlpha(a); }

    /** Un cuadro del carro dirigido, en píxeles del lienzo. false: el anterior no ha terminado (se puede saltar este). */
    boolean direct(float yaw, float pitch, float len, float cx, float cy, float light, float turn, float dim, float sweep, float night, float alpha, int doors, float open) {
        if (alpha != getAlpha()) setAlpha(alpha);
        if (alpha <= 0.003f) return true;
        if (!free() || !ready()) return false;
        CarGl.Pose p = new CarGl.Pose();
        p.yaw = yaw; p.pitch = pitch; p.len = len; p.cx = cx; p.cy = cy;
        p.light = light; p.tl = p.tr = turn; p.dim = dim; p.sweep = sweep; p.night = night; p.color = color;
        for (int i = 0; i < 6; i++) p.open[i] = (doors >> i & 1) != 0 ? open : 0;
        send(p);
        return true;
    }

    /** ¿Se puede mandar otro cuadro? Ver CarGl.Window#every. */
    private boolean free() { return window != null && !busy && AnimationUtils.currentAnimationTimeMillis() - sentAt >= window.every * 16.7f - 7; }

    private void send(final CarGl.Pose p) {
        final CarGl.Window w = window;
        busy = true; sentAt = AnimationUtils.currentAnimationTimeMillis(); p.at = SystemClock.uptimeMillis(); p.ui = p.at - sentAt;
        gl.post(new Runnable() { public void run() {
            try { CarGl.render(w, p); } catch (Throwable e) { Guard.log("Carro 3D: " + e); }
            busy = false;
        }});
    }

    private void wake() {
        if (waiting) { waiting = false; running = false; removeCallbacks(step); }
        if (directed || running || !active()) return;
        running = true; last = 0; look();
        postOnAnimation(step);
    }

    private static float near(float v, float goal, float dt, float ms) { float k = 1 - (float) Math.exp(-dt / ms); return Math.abs(goal - v) < 0.0008f ? goal : v + (goal - v) * k; }
    private static float ease(float t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    /** El mismo compás para el carro plano y el de 3D: 90 destellos por minuto. */
    static boolean beat(long now) { return now % 667 < 350; }
    /** Milisegundos hasta que la luz cambie. */
    static long untilBeat(long now) { long t = now % 667; return (t < 350 ? 350 : 667) - t + 2; }

    private float seat = 0;                                          // yaw de llegada, suavizado al cambiar de lado
    private final Runnable step = new Runnable() { public void run() {
        waiting = false;
        long now = AnimationUtils.currentAnimationTimeMillis();       // la hora del cuadro, no la de ahora: así avanza parejo
        // el carro y lo que se mueve con él, al mismo compás: repintar el inicio entre cuadro y cuadro le quita la tarjeta gráfica al carro
        if (last != 0 && window != null && now - last < 250 && (busy || now - last < window.every * 16.7f - 7)) { postOnAnimation(this); return; }
        float dt = last == 0 ? 16 : Math.max(0, Math.min(60, now - last));
        last = now;
        boolean any = false;
        for (float o : open) any |= o > 0.02f;
        boolean out = doors != 0 || any || now - closedAt < 1600;    // cerrada: se queda un momento, por si se abre otra
        if (shown <= 0 && !out) { }
        else if (out && !ready()) { }                                // todavía cargando: se queda el carro plano
        else if (shown <= 0 && !seen && (firstAt == 0 || now - firstAt < 400)) { }      // hasta que su primer cuadro esté en la pantalla, también
        else if (out) { shown = Math.min(1, shown + dt / 180); if (shown >= 1) turn = Math.min(1, turn + dt / 950); }
        else { turn = Math.max(0, turn - dt / 850); if (turn <= 0) shown = Math.max(0, shown - dt / 260); }
        if (turn <= 0) seat = side; else seat = near(seat, side, dt, 190);
        for (int i = 0; i < 6; i++) open[i] = near(open[i], (doors >> i & 1) != 0 && turn > 0.72f ? 1 : 0, dt, (doors >> i & 1) != 0 ? 230 : 130);
        boolean beat = beat(now);
        litL = near(litL, beat && (blink & 1) != 0 ? 1 : 0, dt, 45); litR = near(litR, beat && (blink & 2) != 0 ? 1 : 0, dt, 45);
        boolean still = doors == 0 ? shown <= 0 : shown >= 1 && turn >= 1 && Math.abs(seat - side) < 0.01f;
        for (int i = 0; still && i < 6; i++) still = open[i] == ((doors >> i & 1) != 0 ? 1 : 0);
        if (still && doors != 0) seat = side;
        // quieto y con la direccional puesta: un cuadro completo por cada cambio de la luz, y a esperar el que sigue
        boolean winks = still && doors != 0 && (blink != 0 || litL != 0 || litR != 0);
        if (winks) { litL = beat && (blink & 1) != 0 ? 1 : 0; litR = beat && (blink & 2) != 0 ? 1 : 0; }
        if (!still || doors == 0) restAt = 0;
        else {                                                       // el cuadro completo tarda: va cuando ya lleva un momento quieto
            if (restAt == 0) restAt = now;
            still = now - restAt >= 200;
        }
        boolean sent = still && doors == 0 || draw(still);           // ya no se ve: no hace falta dibujarlo
        if (sent && firstAt == 0 && ready()) firstAt = now;
        if (listener != null) listener.onTurn(shown, ease(turn));
        still &= sent && (ready() || doors == 0);
        if (still && winks && blink != 0) { waiting = true; last = 0; postDelayed(this, untilBeat(SystemClock.uptimeMillis())); }
        else if (still) running = false; else postOnAnimation(this);
        if (still && doors == 0) { seen = false; firstAt = 0; final CarGl.Window w = window; if (w != null) gl.post(new Runnable() { public void run() { CarGl.done(w); } }); }
        look();
    }};

    /** false: el cuadro anterior no ha terminado o aún no hay dónde dibujar; hay que volver a intentarlo. */
    private boolean draw(boolean still) {
        if (!free() || !ready() || !isShown()) return false;
        final CarGl.Pose p = new CarGl.Pose(); p.still = still; p.again = blink != 0;
        float t = ease(turn);
        p.yaw = 180 + (seat - 180) * t; p.pitch = 90 - 71 * t;
        // desde arriba mide y queda donde el plano; de tres cuartos, un poco más grande y a la derecha de la velocidad
        float len = 452 + (572 - 452) * t;
        p.len = len; p.cx = 372 + (456 - 372) * t; p.cy = 396 + (372 - 396) * t;
        p.light = light == 1 ? 1 : 0; p.night = night ? 1 : 0; p.color = color;
        p.tl = litL; p.tr = litR;
        System.arraycopy(open, 0, p.open, 0, 6);
        send(p);
        return true;
    }

    public void onSurfaceTextureAvailable(SurfaceTexture s, int width, int height) {
        final CarGl.Window w = window = new CarGl.Window(s, width, height, canvasW, canvasH, fine);     // más grande y achicado: bordes suaves
        busy = false; seen = false; firstAt = 0;
        final boolean big = folder.length() > 0;
        gl.post(new Runnable() { public void run() {
            try { CarGl.open(getContext(), w, big, mark); } catch (Throwable e) { Guard.log("Carro 3D: " + e); }
            post(new Runnable() { public void run() { wake(); } });
        }});
        wake();
    }
    public void onSurfaceTextureSizeChanged(SurfaceTexture s, int width, int height) { if (window != null) { window.viewW = width; window.viewH = height; } wake(); }
    public boolean onSurfaceTextureDestroyed(final SurfaceTexture s) {
        final CarGl.Window w = window;
        window = null; running = waiting = false; removeCallbacks(step);
        gl.post(new Runnable() { public void run() { if (w != null) CarGl.close(w); s.release(); } });
        return false;
    }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(step); running = waiting = false; }
    public void onSurfaceTextureUpdated(SurfaceTexture s) { if (firstAt != 0) seen = true; }

    private static byte[] read(Context c, String f) throws Exception {
        InputStream in = c.getAssets().open("car/" + f);
        try { ByteArrayOutputStream o = new ByteArrayOutputStream(Math.max(4096, in.available())); byte[] b = new byte[65536]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); return o.toByteArray(); } finally { in.close(); }
    }

    /** Lo que se lee de assets sirve para todas las vistas: al encender hay dos (la bienvenida y la del inicio). La memoria se recupera sola. */
    static final class Art { String id; byte[] mesh; String vert, frag; Fit fit; Bitmap[] art; }
    private static java.lang.ref.SoftReference<Art> shared;

    /** Las medidas de un carro, en metros: lo que escribe car3d/ en fit.json. */
    static final class Fit {
        final String shader;
        final float length;
        final float[] front, rear, hood, trunk;
        final float[][] wheels, halos;
        Fit(String s) throws org.json.JSONException {
            org.json.JSONObject o = new org.json.JSONObject(s);
            shader = o.getString("shader"); length = (float) o.getDouble("length");
            front = row(o.getJSONArray("front")); rear = row(o.getJSONArray("rear")); hood = row(o.getJSONArray("hood")); trunk = row(o.getJSONArray("trunk"));
            wheels = rows(o.getJSONArray("wheels")); halos = rows(o.getJSONArray("halos"));
        }
        private static float[] row(org.json.JSONArray a) throws org.json.JSONException { float[] r = new float[a.length()]; for (int i = 0; i < r.length; i++) r[i] = (float) a.getDouble(i); return r; }
        private static float[][] rows(org.json.JSONArray a) throws org.json.JSONException { float[][] r = new float[a.length()][]; for (int i = 0; i < r.length; i++) r[i] = row(a.getJSONArray(i)); return r; }
    }
    static final float[][] GLOW = {{1, 0.97f, 0.92f}, {1, 0.08f, 0.08f}, {1, 0.50f, 0.06f}};      // faro, stop, direccional

    /** Uno de los carros, leído de assets. mark: su emblema (ver {@link #brand}). Se puede pedir desde cualquier hilo. */
    static Art art(Context c, boolean suv, String mark) throws Exception {
        String folder = suv ? "suv/" : "";
        synchronized (CarView.class) {
            Art a = shared == null ? null : shared.get();
            if (a != null && a.id.equals(folder + mark)) return a;
            a = new Art(); a.id = folder + mark;
            a.mesh = read(c, folder + "car.bin"); a.vert = new String(read(c, "car.vert"), "UTF-8"); a.fit = new Fit(new String(read(c, folder + "fit.json"), "UTF-8"));
            a.frag = "#extension GL_OES_standard_derivatives : enable\n" + new String(read(c, "car.frag"), "UTF-8").replaceFirst("\n", "\n" + java.util.regex.Matcher.quoteReplacement(a.fit.shader));      // después de «precision»
            a.art = new Bitmap[a.fit.shader.contains("#define SUV") ? 3 : 2];             // el tercero: el relieve fino, lo que la malla no alcanza a dar
            for (int i = 0; i < a.art.length; i++) {
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inPreferredConfig = i < 2 ? Bitmap.Config.RGB_565 : Bitmap.Config.ARGB_8888; o.inScaled = false; o.inDither = false;
                String n = folder + (i == 0 ? "paint" : i == 1 ? "trim" : "relief");
                byte[] p;
                try { p = read(c, n + (mark.length() > 0 ? "-" + mark : "") + ".png"); } catch (java.io.IOException e) { p = read(c, n + ".png"); }      // marca sin dibujo: el aro liso
                a.art[i] = BitmapFactory.decodeByteArray(p, 0, p.length, o);
            }
            shared = new java.lang.ref.SoftReference<Art>(a);
            return a;
        }
    }
}
