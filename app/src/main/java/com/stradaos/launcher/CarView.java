package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.TextureView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashMap;

/**
 * El carro en 3D del inicio «Todo sobre el mapa». En reposo no se ve ni gasta: el que se ve es el plano de {@link FlowView}.
 * Al abrirse una puerta aparece en la misma posición que el plano, gira hacia el lado de esa puerta y la abre; al cerrarse,
 * vuelve. La forma, los dibujos y los sombreadores salen de car3d/ (sedán: shape.py; SUV: suv.py) y están en assets/car; las
 * medidas de cada carro (ruedas, bisagras, luces), en su fit.json.
 */
final class CarView extends TextureView implements TextureView.SurfaceTextureListener {
    /** Lo que se dibuja en un cuadro. */
    private static final class Pose { float yaw, pitch, len, cx, cy, light, alpha, tl, tr, night, dim = 1, sweep; final float[] open = new float[6]; float[] color; }

    interface Listener { void onTurn(float shown, float turn); }

    // Lienzo del inicio: 840 × 720, el de FlowView flotante, con más sitio a la derecha para las puertas y la cajuela
    private final float canvasW, canvasH, fine;                     // fine: cuánto más grande se dibuja (y se achica) para tener bordes suaves
    /** Otro lo dirige cuadro a cuadro (ver {@link CarWelcome}); no sigue las puertas. */
    private final boolean directed;
    private static final float D = 14, UPZ = 0.62f;
    private final Handler gl;
    private final HandlerThread thread;
    private Listener listener;
    private SurfaceTexture surface;
    private int w, h;

    private int doors, light, blink;
    private float litL, litR;
    private boolean night;
    private float[] color = {0.335f, 0.345f, 0.362f};
    private float shown, turn, yaw = 180, side = 38;                // shown: 0 el plano, 1 el 3D; turn: 0 desde arriba, 1 en tres cuartos
    private final float[] open = new float[6];
    private long last, closedAt;
    private boolean running;
    private volatile boolean busy;

    CarView(Context c) { this(c, 840, 720, 1.5f, false); }

    CarView(Context c, float canvasW, float canvasH, float fine, boolean directed) {
        super(c);
        this.canvasW = canvasW; this.canvasH = canvasH; this.fine = fine; this.directed = directed;
        thread = new HandlerThread("carro3d");
        thread.start();
        gl = new Handler(thread.getLooper());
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

    boolean ready() { return ready; }

    /** Un cuadro del carro dirigido, en píxeles del lienzo. false: el anterior no ha terminado (se puede saltar este). */
    boolean direct(float yaw, float pitch, float len, float cx, float cy, float light, float turn, float dim, float sweep, float night, float alpha, int doors, float open) {
        if (surface == null || busy || !ready) return false;
        Pose p = new Pose();
        p.yaw = yaw; p.pitch = pitch; p.len = len; p.cx = cx; p.cy = cy;
        p.light = light; p.tl = p.tr = turn; p.dim = dim; p.sweep = sweep; p.night = night; p.alpha = alpha; p.color = color;
        for (int i = 0; i < 6; i++) p.open[i] = (doors >> i & 1) != 0 ? open : 0;
        send(p);
        return true;
    }

    private void send(final Pose p) {
        busy = true;
        gl.post(new Runnable() { public void run() {
            try { render(p); } catch (Throwable e) { Guard.log("Carro 3D: " + e); }
            busy = false;
        }});
    }

    private void wake() {
        if (directed || running || !active()) return;
        running = true; last = 0;
        postOnAnimation(step);
    }

    private static float near(float v, float goal, float dt, float ms) { float k = 1 - (float) Math.exp(-dt / ms); return Math.abs(goal - v) < 0.0008f ? goal : v + (goal - v) * k; }
    private static float ease(float t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    /** El mismo compás para el carro plano y el de 3D: 90 destellos por minuto. */
    static boolean beat(long now) { return now % 667 < 350; }

    private float seat = 0;                                          // yaw de llegada, suavizado al cambiar de lado
    private final Runnable step = new Runnable() { public void run() {
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 16 : Math.min(50, now - last);
        last = now;
        boolean any = false;
        for (float o : open) any |= o > 0.02f;
        boolean out = doors != 0 || any || now - closedAt < 1600;    // cerrada: se queda un momento, por si se abre otra
        if (out && !ready) { }                                       // todavía cargando: se queda el carro plano
        else if (out) { shown = Math.min(1, shown + dt / 180); if (shown >= 1) turn = Math.min(1, turn + dt / 950); }
        else { turn = Math.max(0, turn - dt / 850); if (turn <= 0) shown = Math.max(0, shown - dt / 260); }
        if (turn <= 0) seat = side; else seat = near(seat, side, dt, 190);
        for (int i = 0; i < 6; i++) open[i] = near(open[i], (doors >> i & 1) != 0 && turn > 0.72f ? 1 : 0, dt, (doors >> i & 1) != 0 ? 230 : 130);
        boolean beat = beat(now);
        litL = near(litL, beat && (blink & 1) != 0 ? 1 : 0, dt, 45); litR = near(litR, beat && (blink & 2) != 0 ? 1 : 0, dt, 45);
        boolean sent = draw();
        if (listener != null) listener.onTurn(shown, ease(turn));
        boolean still = doors == 0 ? shown <= 0 : shown >= 1 && turn >= 1 && Math.abs(seat - side) < 0.01f;
        still &= sent && (ready || doors == 0) && blink == 0 && litL == 0 && litR == 0;
        for (int i = 0; still && i < 6; i++) still = open[i] == ((doors >> i & 1) != 0 ? 1 : 0);
        if (still) running = false; else postOnAnimation(this);
    }};

    /** false: el cuadro anterior no ha terminado o aún no hay dónde dibujar; hay que volver a intentarlo. */
    private boolean draw() {
        if (surface == null || busy) return false;
        final Pose p = new Pose();
        float t = ease(turn);
        p.yaw = 180 + (seat - 180) * t; p.pitch = 90 - 71 * t;
        // desde arriba mide y queda donde el plano; de tres cuartos, un poco más grande y a la derecha de la velocidad
        float len = 452 + (572 - 452) * t;
        p.len = len; p.cx = 372 + (456 - 372) * t; p.cy = 396 + (372 - 396) * t;
        p.light = light == 1 ? 1 : 0; p.alpha = shown; p.night = night ? 1 : 0; p.color = color;
        p.tl = litL; p.tr = litR;
        System.arraycopy(open, 0, p.open, 0, 6);
        send(p);
        return true;
    }

    public void onSurfaceTextureAvailable(SurfaceTexture s, int width, int height) {
        surface = s; w = Math.round(width * fine); h = Math.round(height * fine);     // más grande y achicado: bordes suaves
        s.setDefaultBufferSize(w, h);
        final SurfaceTexture st = s;
        gl.post(new Runnable() { public void run() { try { attach(st); } catch (Throwable e) { Guard.log("Carro 3D: " + e); } } });
        wake();
    }
    public void onSurfaceTextureSizeChanged(SurfaceTexture s, int width, int height) { w = Math.round(width * fine); h = Math.round(height * fine); s.setDefaultBufferSize(w, h); if (!directed) draw(); }
    public boolean onSurfaceTextureDestroyed(final SurfaceTexture s) {
        surface = null; running = false; removeCallbacks(step);
        gl.post(new Runnable() { public void run() { close(); s.release(); if (gone) thread.quitSafely(); } });
        return false;
    }
    private volatile boolean gone;
    /** Android quita la superficie después de esto: el hilo sigue hasta soltar lo de la pantalla (arriba). */
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(step); running = false; gone = true; if (surface == null) thread.quitSafely(); }
    public void onSurfaceTextureUpdated(SurfaceTexture s) { }

    // ── hilo de dibujo ──
    private EGLDisplay dpy = EGL14.EGL_NO_DISPLAY;
    private EGLContext ctx = EGL14.EGL_NO_CONTEXT;
    private EGLSurface win = EGL14.EGL_NO_SURFACE;
    private ByteBuffer mesh;
    private Bitmap[] art;
    private String vert, frag;
    private final HashMap<String, int[]> parts = new HashMap<String, int[]>();
    private final HashMap<String, Integer> uni = new HashMap<String, Integer>();
    private int prog, vertices, indices;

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
    private Fit fit;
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

    private void load() {
        try {
            Art a = art(getContext(), folder.length() > 0, mark);
            mesh = ByteBuffer.allocateDirect(a.mesh.length).order(ByteOrder.LITTLE_ENDIAN); mesh.put(a.mesh).position(0);
            vert = a.vert; frag = a.frag; art = a.art; fit = a.fit;
        } catch (Throwable e) { mesh = null; Guard.log("Carro 3D: " + e); }
    }

    private void attach(SurfaceTexture st) {
        long t0 = SystemClock.uptimeMillis();
        if (mesh == null) load();                                    // al volver de otra app hay que cargarlo de nuevo
        if (mesh == null) return;
        long t1 = SystemClock.uptimeMillis();
        dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] v = new int[2], n = new int[1];
        EGL14.eglInitialize(dpy, v, 0, v, 1);
        EGLConfig[] cf = new EGLConfig[1];
        for (int ms = 4; ms >= 0 && n[0] == 0; ms -= 4)
            EGL14.eglChooseConfig(dpy, new int[]{EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_SAMPLE_BUFFERS, ms > 0 ? 1 : 0, EGL14.EGL_SAMPLES, ms, EGL14.EGL_NONE}, 0, cf, 0, 1, n, 0);
        if (cf[0] == null) throw new RuntimeException("sin configuración EGL");
        ctx = EGL14.eglCreateContext(dpy, cf[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        win = EGL14.eglCreateWindowSurface(dpy, cf[0], st, new int[]{EGL14.EGL_NONE}, 0);
        if (!EGL14.eglMakeCurrent(dpy, win, win, ctx)) throw new RuntimeException("eglMakeCurrent " + EGL14.eglGetError());
        prog = GLES20.glCreateProgram();
        for (int i = 0; i < 2; i++) {
            int sh = GLES20.glCreateShader(i == 0 ? GLES20.GL_VERTEX_SHADER : GLES20.GL_FRAGMENT_SHADER);
            GLES20.glShaderSource(sh, i == 0 ? vert : frag); GLES20.glCompileShader(sh); GLES20.glGetShaderiv(sh, GLES20.GL_COMPILE_STATUS, n, 0);
            if (n[0] == 0) throw new RuntimeException(GLES20.glGetShaderInfoLog(sh));
            GLES20.glAttachShader(prog, sh);
        }
        GLES20.glBindAttribLocation(prog, 0, "aPos"); GLES20.glBindAttribLocation(prog, 1, "aSec"); GLES20.glBindAttribLocation(prog, 2, "aNor");
        GLES20.glLinkProgram(prog); GLES20.glUseProgram(prog);
        for (String s : new String[]{"uVP", "uModel", "uShrink", "uFlip", "uPaint", "uTrim", "uRelief", "uEye", "uCol", "uDoors", "uLids", "uKind", "uPart", "uLight", "uBrake", "uNight", "uAlpha", "uGlow", "uTurn", "uDim", "uSweep"}) uni.put(s, GLES20.glGetUniformLocation(prog, s));
        int np = mesh.getInt(0); vertices = mesh.getInt(4); indices = mesh.getInt(8);
        int o = 12;
        for (int i = 0; i < np; i++, o += 16) {
            StringBuilder nm = new StringBuilder();
            for (int k = 0; k < 8 && mesh.get(o + k) != 0; k++) nm.append((char) mesh.get(o + k));
            parts.put(nm.toString(), new int[]{mesh.getInt(o + 8), mesh.getInt(o + 12)});
        }
        int[] buf = new int[2]; GLES20.glGenBuffers(2, buf, 0);
        mesh.position(o); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buf[0]); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices * 16, mesh, GLES20.GL_STATIC_DRAW);
        mesh.position(o + vertices * 16); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, buf[1]); GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indices * 2, mesh, GLES20.GL_STATIC_DRAW);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_SHORT, true, 16, 0); GLES20.glVertexAttribPointer(1, 1, GLES20.GL_SHORT, true, 16, 6); GLES20.glVertexAttribPointer(2, 4, GLES20.GL_SHORT, true, 16, 8);
        int[] tex = new int[art.length]; GLES20.glGenTextures(tex.length, tex, 0);
        for (int i = 0; i < 3; i++) GLES20.glEnableVertexAttribArray(i);
        for (int i = 0; i < tex.length; i++) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + i); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[i]);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, art[i], 0); GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        }
        mesh = null; art = null;                                     // ya está en la tarjeta gráfica
        GLES20.glUniform1i(u("uPaint"), 0); GLES20.glUniform1i(u("uTrim"), 1); GLES20.glUniform1i(u("uRelief"), 2);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glClearColor(0, 0, 0, 0);
        ready = true;
        android.util.Log.i("StradaCar3D", "listo: leer " + (t1 - t0) + " ms, preparar " + (SystemClock.uptimeMillis() - t1) + " ms");
        post(new Runnable() { public void run() { wake(); } });
    }

    private volatile boolean ready;
    private int u(String n) { return uni.get(n); }

    private void close() {
        ready = false;
        if (dpy == EGL14.EGL_NO_DISPLAY) return;
        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        if (win != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(dpy, win);
        if (ctx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(dpy, ctx);
        EGL14.eglReleaseThread();
        dpy = EGL14.EGL_NO_DISPLAY; ctx = EGL14.EGL_NO_CONTEXT; win = EGL14.EGL_NO_SURFACE;
    }

    private final float[] vp = new float[16], view = new float[16], proj = new float[16], m = new float[16], id = new float[16];

    private void go(String part, float kind, float[] model, float shrink, float panel, float flip) {
        int[] r = parts.get(part);
        GLES20.glUniform1f(u("uKind"), kind); GLES20.glUniform1f(u("uShrink"), shrink); GLES20.glUniform1f(u("uPart"), panel); GLES20.glUniform1f(u("uFlip"), flip);
        GLES20.glUniformMatrix4fv(u("uModel"), 1, false, model, 0);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, r[1], GLES20.GL_UNSIGNED_SHORT, r[0] * 2);
    }

    private void panel(String part, float n, float flip) {
        for (int i = 1; i <= 8; i++) go(part, 2, m, 0.006f * i, n, flip);      // el grosor de la puerta
        go(part, 1, m, 0, n, flip);
    }

    private void halo(float[] f, float[] r, float[] up, float x, float y, float z, float dx, float dy, float size, float cr, float cg, float cb, float a) {
        a *= Math.min(1, 2.5f * Math.max(0, (f[0] * dx + f[1] * dy) / (float) Math.hypot(dx, dy)));
        if (a < 0.01f) return;
        GLES20.glUniform3f(u("uGlow"), cr * a, cg * a, cb * a);
        for (int i = 0; i < 3; i++) { m[i] = f[i] * size; m[4 + i] = r[i] * size; m[8 + i] = up[i] * size; }
        m[3] = m[7] = m[11] = 0; m[12] = x + f[0] * 0.12f; m[13] = y + f[1] * 0.12f; m[14] = z + f[2] * 0.12f; m[15] = 1;
        go("halo", 8, m, 0, 0, 1);
    }

    private void hinge(float x, float y, float z, float ax, float ay, float az, float deg) {
        Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, x, y, z); Matrix.rotateM(m, 0, deg, ax, ay, az); Matrix.translateM(m, 0, -x, -y, -z);
    }

    private void render(Pose p) {
        if (!ready) return;
        GLES20.glViewport(0, 0, w, h);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (p.alpha > 0.003f) {
            double ya = Math.toRadians(p.yaw), pi = Math.toRadians(p.pitch);
            float cp = (float) Math.cos(pi), sp = (float) Math.sin(pi), cy = (float) Math.cos(ya), sy = (float) Math.sin(ya);
            float[] f = {cp * cy, cp * sy, sp}, r = {-sy, cy, 0}, up = {-sp * cy, -sp * sy, cp}, e = {f[0] * D, f[1] * D, UPZ + f[2] * D};
            float[] ax = {r[0], up[0], f[0], 0, r[1], up[1], f[1], 0, r[2], up[2], f[2], 0, 0, 0, 0, 1};
            System.arraycopy(ax, 0, view, 0, 16);
            view[12] = -(r[0] * e[0] + r[1] * e[1] + r[2] * e[2]); view[13] = -(up[0] * e[0] + up[1] * e[1] + up[2] * e[2]); view[14] = -(f[0] * e[0] + f[1] * e[1] + f[2] * e[2]);
            float n = D - 4, q = D + 4, zoom = 2 * D * p.len / (fit.length * canvasW);
            java.util.Arrays.fill(proj, 0);
            proj[0] = zoom; proj[5] = zoom * canvasW / canvasH; proj[10] = -(q + n) / (q - n); proj[11] = -1; proj[14] = -2 * q * n / (q - n);
            proj[8] = -(p.cx / canvasW * 2 - 1); proj[9] = -(1 - p.cy / canvasH * 2);      // dónde queda en el lienzo
            Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
            Matrix.setIdentityM(id, 0);
            GLES20.glUniformMatrix4fv(u("uVP"), 1, false, vp, 0); GLES20.glUniform3f(u("uEye"), e[0], e[1], e[2]); GLES20.glUniform3f(u("uCol"), p.color[0], p.color[1], p.color[2]);
            GLES20.glUniform1f(u("uAlpha"), p.alpha); GLES20.glUniform1f(u("uLight"), p.light); GLES20.glUniform1f(u("uBrake"), 0); GLES20.glUniform1f(u("uNight"), p.night); GLES20.glUniform1f(u("uDim"), p.dim); GLES20.glUniform1f(u("uSweep"), p.sweep); GLES20.glUniform3f(u("uGlow"), 0, 0, 0);
            float[] o = p.open;
            GLES20.glUniform4f(u("uDoors"), o[0], o[1], o[2], o[3]); GLES20.glUniform3f(u("uLids"), o[5], o[4], 0);
            GLES20.glUniform2f(u("uTurn"), p.tl, p.tr);
            GLES20.glDepthMask(false); go("ground", 6, id, 0, 0, 1); go("ground", 6, id, 0, 0, -1);
            Matrix.setIdentityM(m, 0); Matrix.scaleM(m, 0, 3, 3, 1); go("beam", 7, m, 0, 0, 1); go("beam", 7, m, 0, 0, -1);      // la luz en el piso
            GLES20.glDepthMask(true);
            go("body", 0, id, 0, 0, 1); go("body", 0, id, 0, 0, -1);
            go("seats", 4, id, 0, 0, 1); go("cabin", 4, id, 0, 0, 1); go("wells", 4, id, 0, 0, 1);
            if (o[5] > 0.002f) go("bay", 4, id, 0, 0, 1);
            if (o[4] > 0.002f) go("boot", 4, id, 0, 0, 1); go("steer", 4, id, 0, 0, 1);
            if (parts.containsKey("rails")) go("rails", 3, id, 0, 0, 1);      // barras del techo
            for (int i = 0; i < 4; i++) {
                boolean left = i % 2 == 0;
                Matrix.setIdentityM(m, 0); float[] at = fit.wheels[i / 2]; Matrix.translateM(m, 0, at[0], at[1] * (left ? 1 : -1), at[2]);
                if (!left) Matrix.rotateM(m, 0, 180, 0, 0, 1);
                go("wheel", 3, m, 0, 0, 1);
            }
            for (int i = 0; i < 2; i++) {
                float s = i == 0 ? 1 : -1;
                hinge(fit.front[0], fit.front[1] * s, fit.front[2], -0.03f, 0, 1, -s * 66 * o[i]);
                if (o[i] > 0.002f) panel("front", 1 + i, s);
                go("mirror", 5, m, 0, 0, s);
                if (o[2 + i] > 0.002f) { hinge(fit.rear[0], fit.rear[1] * s, fit.rear[2], -0.03f, 0, 1, -s * 66 * o[2 + i]); panel("rear", 3 + i, s); }
                if (o[5] > 0.002f) { hinge(fit.hood[0], 0, fit.hood[1], 0, 1, 0, fit.hood[2] * o[5]); panel("hood", 5, s); }
                if (o[4] > 0.002f) { hinge(fit.trunk[0], 0, fit.trunk[1], 0, 1, 0, fit.trunk[2] * o[4]); panel("trunk", 6, s); }
            }
            GLES20.glDepthMask(false);                               // el resplandor de cada luz: cuadros que miran a la cámara
            for (int s = -1; s <= 1; s += 2) {
                for (float[] g : fit.halos) {                        // x, y, z, hacia dónde mira, tamaño, fuerza y de qué luz es
                    int k = (int) g[7];
                    halo(f, r, up, g[0], g[1] * s, g[2], g[3], g[4] * s, g[5], GLOW[k][0], GLOW[k][1], GLOW[k][2], g[6] * (k < 2 ? p.light : s > 0 ? p.tl : p.tr));
                }
            }
            GLES20.glDepthMask(true);
        }
        EGL14.eglSwapBuffers(dpy, win);
    }
}
