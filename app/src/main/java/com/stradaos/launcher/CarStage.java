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
import java.nio.FloatBuffer;
import java.util.HashMap;

/**
 * Dibuja la llegada del carro (ver {@link CarArrival}): el sedán en un estacionamiento de noche, la SUV en el desierto. Los lugares,
 * el recorrido y los sombreadores salen de car/arrive/ y están en assets/arrive; el carro es el de {@link CarView}. Da los
 * mismos pasos que car/arrive/stage.js, donde se puede ver en un navegador.
 */
final class CarStage extends TextureView implements TextureView.SurfaceTextureListener {
    interface Listener {
        /** Todo cargado y probado; slow: esta pantalla no alcanza a moverlo. Hilo principal. */
        void onReady(boolean slow);
    }

    // las columnas de track.bin, 60 filas por segundo (ver COLS en car/arrive/track.py)
    private static final int PX = 0, PY = 1, PZ = 2, HEADING = 3, PITCH = 4, ROLL = 5, HEAVE = 6, TRAVEL = 7, STEER = 11, SPIN = 12, LIGHT = 16, BRAKE = 17, LEFT = 18, RIGHT = 19,
        TX = 20, TY = 21, TZ = 22, YAW = 23, CPITCH = 24, DIST = 25, HOME = 26, WORLD = 27, FADE = 28, AMB = 29, KEY = 32, KEYCOL = 35, COLS = 38;
    static final int HZ = 60;
    /** Donde queda el carro del inicio, en el lienzo de 720 de alto (ver {@link CarView}). */
    private static final float LEN = 452, CX = 372, CY = 396;

    /** Un lugar: sus archivos, sus sombreadores y sus luces. */
    private static final class Place {
        final String dir, light; final String[][] programs; final String[] pictures; final float[] floor, span, wind, sun; final float edge;
        Place(String dir, String light, String[][] programs, String[] pictures, float[] floor, float top, float foot, float[] wind, float[] sun, float edge) {
            this.dir = dir; this.light = light; this.programs = programs; this.pictures = pictures; this.floor = floor; this.wind = wind; this.sun = sun; this.edge = edge;
            span = new float[]{0, (float) Math.PI / 3, (float) Math.toRadians(top), (float) Math.toRadians(foot)};
        }
    }
    private static final Place LOT = new Place("lot", "light.glsl", new String[][]{{"floor", "stage.vert", "floor.frag"}, {"wall", "stage.vert", "wall.frag"}, {"thing", "stage.vert", "thing.frag"}, {"puff", "puff.vert", "puff.frag"}, {"mark", "mark.vert", "mark.frag"}},
        new String[]{"tile", "wide", "soft", "light", "shops", "far", "room"}, new float[]{0.055f, 0.048f, 0.045f}, 15, -1, new float[3], null, 0.55f);
    private static final Place DESERT = new Place("desert", "sun.glsl", new String[][]{{"land", "sun.vert", "land.frag"}, {"stuff", "sun.vert", "stuff.frag"}, {"chip", "chip.vert", "stuff.frag"}, {"puff", "puff.vert", "dust.frag"}, {"mark", "mark.vert", "track.frag"}},
        new String[]{"tile", "rock", "soft", "far", "room"}, new float[]{0.42f, 0.22f, 0.12f}, 16, -2, new float[]{0.10f, 0.04f, 0.05f}, new float[]{-0.7011f, -0.5609f, 0.4407f}, 0.34f);
    private static final String[][] ALWAYS = {{"far", "far.vert", "far.frag"}, {"glow", "glow.vert", "glow.frag"}, {"veil", "veil.vert", "veil.frag"}, {"shade", "shade.vert", "shade.frag"}};
    /** Faroles del estacionamiento. */
    private static final float[][] POLES = {{-11, 2.7f}, {19, 2.7f}, {-26, 20.4f}, {4, 20.4f}, {34, 20.4f}};
    private static final String FINE = "#extension GL_OES_standard_derivatives : enable\n";

    /** Lo que se lee de assets; se puede ir leyendo antes, en cualquier hilo. */
    static final class Kit {
        final boolean suv; final Place place; final CarView.Art car;
        final HashMap<String, String> text = new HashMap<String, String>(); final HashMap<String, Bitmap> art = new HashMap<String, Bitmap>();
        final ByteBuffer scene; final float[] track; final int frames;

        private Kit(Context c, boolean suv, String mark) throws Exception {
            this.suv = suv; place = suv ? DESERT : LOT;
            car = CarView.art(c, suv, mark);
            byte[] b = read(c, place.dir + "/scene.bin"); scene = ByteBuffer.allocateDirect(b.length).order(ByteOrder.LITTLE_ENDIAN); scene.put(b).position(0);
            b = read(c, place.dir + "/track.bin"); track = new float[b.length / 4]; ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(track); frames = track.length / COLS;
            text.put(place.light, new String(read(c, "gl/" + place.light), "UTF-8"));
            for (String[][] l : new String[][][]{ALWAYS, place.programs}) for (String[] p : l) for (int i = 1; i < 3; i++) if (!text.containsKey(p[i])) text.put(p[i], new String(read(c, "gl/" + p[i]), "UTF-8"));
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inScaled = false; o.inPreferredConfig = Bitmap.Config.ARGB_8888;
            for (String n : place.pictures) { b = read(c, place.dir + "/" + n + ".jpg"); art.put(n, BitmapFactory.decodeByteArray(b, 0, b.length, o)); }
        }

        static Kit load(Context c, boolean suv, String mark) { try { return new Kit(c, suv, mark); } catch (Throwable e) { Guard.log("Llegada: " + e); return null; } }

        private static byte[] read(Context c, String f) throws Exception {
            InputStream in = c.getAssets().open("arrive/" + f);
            try { ByteArrayOutputStream o = new ByteArrayOutputStream(Math.max(4096, in.available())); byte[] b = new byte[65536]; int n; while ((n = in.read(b)) > 0) o.write(b, 0, n); return o.toByteArray(); } finally { in.close(); }
        }

        float seconds() { return (frames - 1f) / HZ; }

        /** Una columna del recorrido en ese momento. */
        float at(float t, int col) { float f = Math.max(0, Math.min(frames - 1.001f, t * HZ)); int i = (int) f; float a = track[i * COLS + col]; return a + (track[(i + 1) * COLS + col] - a) * (f - i); }
        float fade(float t) { return at(t, FADE); }
    }

    private static final class Program { int id; final HashMap<String, Integer> u = new HashMap<String, Integer>(); int u(String n) { Integer v = u.get(n); return v == null ? -1 : v; } }

    private final Kit kit;
    private final Listener listener;
    private final HandlerThread thread;
    private final Handler gl;
    private final float[] color;
    private SurfaceTexture surface;
    private int viewW, viewH, w, h;
    private volatile boolean busy, ready;

    /** Cuánto se achica el dibujo si la pantalla no alcanza; se queda donde funcionó. */
    private static final float[] SIZES = {1, 0.8f, 0.64f, 0.5f};
    private static int size;
    /** Milisegundos por cuadro: más de good(), se achica, al último tamaño solo si no llega ni a 30 por segundo; más de BAD ya en lo más chico, no se muestra. */
    private static final float BAD = 85;
    private static float good() { return size < SIZES.length - 2 ? 15 : 30; }
    /** El tamaño que de verdad tiene el cuadro: TextureView pone el suyo por su cuenta, y dibujar para otro lo deja grande y cortado. */
    private int dw, dh;
    private long sentAt;
    private int late;
    /** Solo pruebas: del tamaño completo, sin medir nada. */
    boolean still;
    private volatile float paceMs;

    CarStage(Context c, Kit kit, float[] color, Listener l) {
        super(c);
        this.kit = kit; this.color = color; listener = l;
        thread = new HandlerThread("llegada"); thread.start(); gl = new Handler(thread.getLooper());
        setOpaque(false);
        setSurfaceTextureListener(this);
    }

    boolean ready() { return ready; }

    /** Un cuadro. t: segundos; lights y night: cómo está el carro de verdad, que es como termina. false: el anterior no ha terminado. */
    boolean show(final float t, final float lights, final boolean night) {
        long at = android.view.animation.AnimationUtils.currentAnimationTimeMillis();
        if (surface == null || busy || !ready || paceMs > 15 && at - sentAt < 28) return false;      // si no alcanza a 60 por segundo, 30 parejos
        busy = true; sentAt = at;
        gl.post(new Runnable() { public void run() {
            try { if (ready) { real(); long a = SystemClock.uptimeMillis(); render(t, lights, night); GLES20.glFinish(); a = SystemClock.uptimeMillis() - a; EGL14.eglSwapBuffers(dpy, win); pace(a); } } catch (Throwable e) { Guard.log("Llegada: " + e); }
            busy = false;
        }});
        return true;
    }

    /** Si va atrasada varios cuadros seguidos, los siguientes se dibujan más chicos. */
    private void pace(long ms) {
        paceMs = paceMs == 0 ? ms : paceMs * 0.85f + ms * 0.15f;
        late = ms > good() ? late + 1 : Math.max(0, late - 1);
        if (late >= 8 && !still && size < SIZES.length - 1) { size++; late = -6; fit(); android.util.Log.i("StradaLlegada", "más chico: " + w + " x " + h); }
    }
    float pace() { return paceMs; }

    private void real() {
        SurfaceTexture s = surface; if (s != null) s.setDefaultBufferSize(w, h);      // vale desde el siguiente
        int[] n = new int[1]; EGL14.eglQuerySurface(dpy, win, EGL14.EGL_WIDTH, n, 0); dw = n[0]; EGL14.eglQuerySurface(dpy, win, EGL14.EGL_HEIGHT, n, 0); dh = n[0];
        if (dw <= 0 || dh <= 0) { dw = w; dh = h; }
    }

    private void fit() {
        w = Math.max(16, Math.round(viewW * SIZES[size])); h = Math.max(16, Math.round(viewH * SIZES[size]));
        SurfaceTexture s = surface; if (s != null) s.setDefaultBufferSize(w, h);
    }

    public void onSurfaceTextureAvailable(SurfaceTexture s, int width, int height) {
        surface = s; viewW = width; viewH = height; fit();
        gl.post(new Runnable() { public void run() {
            boolean slow = true;
            try { attach(); slow = warm(); } catch (Throwable e) { Guard.log("Llegada: " + e); close(); }
            final boolean bad = slow;
            post(new Runnable() { public void run() { listener.onReady(bad); } });
        }});
    }
    public void onSurfaceTextureSizeChanged(SurfaceTexture s, int width, int height) { viewW = width; viewH = height; fit(); }
    public boolean onSurfaceTextureDestroyed(final SurfaceTexture s) { surface = null; ready = false; gl.post(new Runnable() { public void run() { close(); s.release(); if (gone) thread.quitSafely(); } }); return false; }
    public void onSurfaceTextureUpdated(SurfaceTexture s) { }
    private volatile boolean gone;
    /** Android quita la superficie después de esto: el hilo sigue hasta soltar lo de la pantalla (arriba). */
    @Override protected void onDetachedFromWindow() { gone = true; if (surface == null) thread.quitSafely(); super.onDetachedFromWindow(); }

    // ── hilo de dibujo ──
    private EGLDisplay dpy = EGL14.EGL_NO_DISPLAY;
    private EGLContext ctx = EGL14.EGL_NO_CONTEXT;
    private EGLSurface win = EGL14.EGL_NO_SURFACE;
    private final HashMap<String, Program> programs = new HashMap<String, Program>();
    private final HashMap<String, Integer> tex = new HashMap<String, Integer>();
    private final HashMap<String, int[]> parts = new HashMap<String, int[]>(), carParts = new HashMap<String, int[]>();
    private final Program[] car = new Program[4];                    // ver CarGl.SHARES
    private CarGl.Piece skin;
    private int[] carTex;
    private int sceneV, sceneI, carV, carI, quad, mirrorF, mirrorT, mirrorW, mirrorH, shadeF, shadeT;

    private void attach() {
        long t0 = SystemClock.uptimeMillis();
        dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] v = new int[2], n = new int[1]; EGL14.eglInitialize(dpy, v, 0, v, 1);
        EGLConfig[] cf = new EGLConfig[1];
        for (int k = 0; k < 4 && n[0] == 0; k++) {                   // bordes suaves y profundidad fina, si los hay
            int ms = k < 2 ? 4 : 0;
            EGL14.eglChooseConfig(dpy, new int[]{EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, k % 2 == 0 ? 24 : 16, EGL14.EGL_SAMPLE_BUFFERS, ms > 0 ? 1 : 0, EGL14.EGL_SAMPLES, ms, EGL14.EGL_NONE}, 0, cf, 0, 1, n, 0);
        }
        if (cf[0] == null) throw new RuntimeException("sin configuración EGL");
        ctx = EGL14.eglCreateContext(dpy, cf[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        win = EGL14.eglCreateWindowSurface(dpy, cf[0], surface, new int[]{EGL14.EGL_NONE}, 0);
        if (!EGL14.eglMakeCurrent(dpy, win, win, ctx)) throw new RuntimeException("eglMakeCurrent " + EGL14.eglGetError());
        EGL14.eglSwapInterval(dpy, 0);                               // el ritmo lo pone quien manda los cuadros

        for (String[] p : ALWAYS) programs.put(p[0], program(kit.text.get(p[1]), kit.text.get(p[2]), "aPos", "aNor", "aCol"));
        for (String[] p : kit.place.programs) programs.put(p[0], program(kit.text.get(p[1]), FINE + kit.text.get(kit.place.light) + kit.text.get(p[2]), "aPos", "aNor", "aCol"));
        for (int i = 0; i < 4; i++) car[i] = program(kit.car.vert, CarGl.share(kit.car.frag.replaceFirst("\n", "\n#define WORLD\n"), i), "aPos", "aSec", "aNor");       // el sombreador del carro, con el lugar alrededor

        int[] b = new int[5]; GLES20.glGenBuffers(5, b, 0); sceneV = b[0]; sceneI = b[1]; carV = b[2]; carI = b[3]; quad = b[4];
        ByteBuffer s = kit.scene; upload(s, 24, 4, sceneV, sceneI, parts);
        ByteBuffer c = ByteBuffer.allocateDirect(kit.car.mesh.length).order(ByteOrder.LITTLE_ENDIAN); c.put(kit.car.mesh).position(0); upload(c, 16, 2, carV, carI, carParts); skin = CarGl.pieces(carParts)[CarGl.BODY];
        FloatBuffer q = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer(); q.put(new float[]{-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quad); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, 32, q, GLES20.GL_STATIC_DRAW);

        for (String k : kit.place.pictures) tex.put(k, texture(kit.art.get(k), k.equals("tile") || k.equals("rock") || k.equals("wide") || k.equals("soft")));
        carTex = new int[kit.car.art.length]; for (int i = 0; i < carTex.length; i++) carTex[i] = texture(kit.car.art[i], false);
        if (kit.place == LOT) { mirrorW = Math.max(16, viewW / 2); mirrorH = Math.max(16, viewH / 2); int[] t = target(mirrorW, mirrorH, true); mirrorF = t[0]; mirrorT = t[1]; }
        if (kit.place.sun != null) { int[] t = target(512, 512, false); shadeF = t[0]; shadeT = t[1]; }
        for (int i = 0; i < 3; i++) GLES20.glEnableVertexAttribArray(i);
        GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA); GLES20.glClearColor(0, 0, 0, 0);
        kit.art.clear();                                             // ya están en la tarjeta gráfica
        ready = true;
        android.util.Log.i("StradaLlegada", kit.place.dir + " preparado en " + (SystemClock.uptimeMillis() - t0) + " ms, " + GLES20.glGetString(GLES20.GL_RENDERER));
    }

    /** Dibuja unos momentos sin mostrarlos: la tarjeta gráfica termina de prepararse y se ve qué tamaño aguanta. true: no alcanza. */
    private boolean warm() {
        dw = w; dh = h;
        if (still) { size = 0; fit(); return false; }
        float end = kit.seconds(); render(0.3f * end, 1, true); render(0.85f * end, 1, true); GLES20.glFinish();
        while (true) {
            long a = SystemClock.uptimeMillis(); for (int i = 0; i < 3; i++) render((0.15f + 0.2f * i) * end, 1, true); GLES20.glFinish(); float ms = (SystemClock.uptimeMillis() - a) / 3f;
            android.util.Log.i("StradaLlegada", "tamaño " + SIZES[size] + ": " + ms + " ms por cuadro");
            if (ms <= good() * 0.8f) return false;
            if (size == SIZES.length - 1) return ms > BAD;
            size++; fit(); dw = w; dh = h;                            // la ventana cambia en el siguiente eglSwapBuffers; para medir basta con el área que se pinta
        }
    }

    private static Program program(String vs, String fs, String... at) {
        Program p = new Program(); p.id = GLES20.glCreateProgram(); int[] n = new int[3];
        for (int i = 0; i < 2; i++) {
            int sh = GLES20.glCreateShader(i == 0 ? GLES20.GL_VERTEX_SHADER : GLES20.GL_FRAGMENT_SHADER);
            GLES20.glShaderSource(sh, i == 0 ? vs : fs); GLES20.glCompileShader(sh); GLES20.glGetShaderiv(sh, GLES20.GL_COMPILE_STATUS, n, 0);
            if (n[0] == 0) throw new RuntimeException(GLES20.glGetShaderInfoLog(sh));
            GLES20.glAttachShader(p.id, sh); GLES20.glDeleteShader(sh);
        }
        for (int i = 0; i < at.length; i++) GLES20.glBindAttribLocation(p.id, i, at[i]);
        GLES20.glLinkProgram(p.id); GLES20.glGetProgramiv(p.id, GLES20.GL_LINK_STATUS, n, 0);
        if (n[0] == 0) throw new RuntimeException(GLES20.glGetProgramInfoLog(p.id));
        GLES20.glGetProgramiv(p.id, GLES20.GL_ACTIVE_UNIFORMS, n, 0); int c = n[0];
        for (int i = 0; i < c; i++) { String k = GLES20.glGetActiveUniform(p.id, i, n, 1, n, 2).replace("[0]", ""); p.u.put(k, GLES20.glGetUniformLocation(p.id, k)); }
        return p;
    }

    /** Una malla: [partes][vértices][índices], el nombre y los números de cada parte, los vértices (16 bytes) y los índices. */
    private static void upload(ByteBuffer b, int row, int nums, int v, int i, HashMap<String, int[]> parts) {
        int np = b.getInt(0), nv = b.getInt(4), ni = b.getInt(8), o = 12;
        for (int k = 0; k < np; k++, o += row) {
            StringBuilder s = new StringBuilder(); for (int c = 0; c < 8 && b.get(o + c) != 0; c++) s.append((char) b.get(o + c));
            int[] r = new int[nums]; for (int c = 0; c < nums; c++) r[c] = b.getInt(o + 8 + 4 * c);
            parts.put(s.toString(), r);
        }
        b.position(o); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, v); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, nv * 16, b, GLES20.GL_STATIC_DRAW);
        b.position(o + nv * 16); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, i); GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, ni * 2, b, GLES20.GL_STATIC_DRAW);
        b.position(0);
    }

    private static int texture(Bitmap a, boolean repeat) {
        int[] t = new int[1]; GLES20.glGenTextures(1, t, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]); GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, a, 0);
        boolean small = a.getHeight() == 1740 || (a.getWidth() & a.getWidth() - 1) == 0 && (a.getHeight() & a.getHeight() - 1) == 0;      // las de los carros se achican igual que en CarView
        if (small) GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
        int wrap = repeat ? GLES20.GL_REPEAT : GLES20.GL_CLAMP_TO_EDGE;
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, small ? GLES20.GL_LINEAR_MIPMAP_LINEAR : GLES20.GL_LINEAR); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, wrap); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, wrap);
        return t[0];
    }

    /** Un lienzo aparte: {lienzo, su dibujo}. */
    private static int[] target(int w, int h, boolean depth) {
        int[] t = new int[1], f = new int[1], r = new int[1];
        GLES20.glGenTextures(1, t, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t[0]); GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glGenFramebuffers(1, f, 0); GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, f[0]); GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, t[0], 0);
        if (depth) { GLES20.glGenRenderbuffers(1, r, 0); GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, r[0]); GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, w, h); GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, r[0]); }
        int ok = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER); GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        if (ok != GLES20.GL_FRAMEBUFFER_COMPLETE) throw new RuntimeException("lienzo " + ok);
        return new int[]{f[0], t[0]};
    }

    private void close() {
        ready = false;
        if (dpy == EGL14.EGL_NO_DISPLAY) return;
        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        if (win != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(dpy, win);
        if (ctx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(dpy, ctx);
        EGL14.eglReleaseThread();
        dpy = EGL14.EGL_NO_DISPLAY; ctx = EGL14.EGL_NO_CONTEXT; win = EGL14.EGL_NO_SURFACE;
    }

    // ── un cuadro ──
    private final float[] p = new float[COLS];
    private final float[] view = new float[16], proj = new float[16], vp = new float[16], vpDown = new float[16], body = new float[16], back = new float[16], sunward = new float[16], m = new float[16], m2 = new float[16], id = new float[16];
    private final float[] eye = new float[3], f = new float[3], r = new float[3], up = new float[3], lens = new float[4];
    private float time, zoom;
    private Program now;

    private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    private static float dot(float[] a, float[] b) { return a[0] * b[0] + a[1] * b[1] + a[2] * b[2]; }
    private void f1(String n, float a) { int u = now.u(n); if (u >= 0) GLES20.glUniform1f(u, a); }
    private void f2(String n, float a, float b) { int u = now.u(n); if (u >= 0) GLES20.glUniform2f(u, a, b); }
    private void f3(String n, float a, float b, float c) { int u = now.u(n); if (u >= 0) GLES20.glUniform3f(u, a, b, c); }
    private void f4(String n, float a, float b, float c, float d) { int u = now.u(n); if (u >= 0) GLES20.glUniform4f(u, a, b, c, d); }
    private void mat(String n, float[] v) { int u = now.u(n); if (u >= 0) GLES20.glUniformMatrix4fv(u, 1, false, v, 0); }
    private void bind(int unit, int t, String n) { int u = now.u(n); if (u < 0) return; GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t); GLES20.glUniform1i(u, unit); }

    /** Empieza a pintar con uno de los sombreadores del lugar. */
    private void use(String name) {
        now = programs.get(name); GLES20.glUseProgram(now.id);
        int i = 0;
        for (String k : kit.place.pictures) { String n = "u" + Character.toUpperCase(k.charAt(0)) + k.substring(1); if (now.u(n) >= 0) bind(i++, tex.get(k), n); }
        if (now.u("uMirror") >= 0) bind(i++, mirrorT, "uMirror");
        if (now.u("uShade") >= 0) bind(i++, shadeT, "uShade");
        mat("uVP", vp); mat("uSunward", sunward); f3("uEye", eye[0], eye[1], eye[2]);
        f4("uCar", p[PX], p[PY], (float) Math.cos(p[HEADING]), (float) Math.sin(p[HEADING]));
        f4("uLamps", p[LIGHT], Math.max(p[LIGHT] * 0.38f, p[BRAKE] * 1.25f), p[LEFT], p[RIGHT]);
        f4("uFade", p[PX], p[PY], p[FADE], Math.min(7, 0.8f + p[FADE] * 0.55f));
        f2("uScreen", dw, dh); f1("uTime", time); f3("uRight", r[0], r[1], r[2]); f3("uUp", up[0], up[1], up[2]); f3("uToEye", f[0], f[1], f[2]);
        float[] d = kit.place.wind, s = kit.place.span; f4("uWind", d[0], d[1], d[2], 0); f1("uAlpha", 1);
        f2("uView", (float) Math.atan2(-f[0], -f[1]), -p[CPITCH]); f4("uLens", lens[0], lens[1], lens[2], lens[3]); f4("uSpan", s[0], s[1], s[2], s[3]);
    }

    private void part(String name) {
        int[] q = parts.get(name); int o = q[0] * 16;
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, sceneV); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, sceneI);
        GLES20.glVertexAttribPointer(0, 4, GLES20.GL_SHORT, true, 16, o); GLES20.glVertexAttribPointer(1, 4, GLES20.GL_BYTE, true, 16, o + 8); GLES20.glVertexAttribPointer(2, 4, GLES20.GL_UNSIGNED_BYTE, true, 16, o + 12);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, q[3], GLES20.GL_UNSIGNED_SHORT, q[2] * 2);
    }

    private void flat() {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, quad); GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0);
        GLES20.glDisableVertexAttribArray(1); GLES20.glDisableVertexAttribArray(2); GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4); GLES20.glEnableVertexAttribArray(1); GLES20.glEnableVertexAttribArray(2);
    }

    private void glow(float x, float y, float z, float wide, float tall, float cr, float cg, float cb, float kind) {
        use("glow"); f3("uAt", x, y, z); f2("uSize", wide, tall); f3("uGlow", cr, cg, cb); f1("uKind", kind); flat();
    }

    private void marks() { GLES20.glDepthMask(false); use("mark"); part("marks"); GLES20.glDepthMask(true); }

    private void render(float t, float lights, boolean night) {
        time = t;
        float k = Math.max(0, Math.min(kit.frames - 1.001f, t * HZ)); int i0 = (int) k; k -= i0;
        for (int i = 0; i < COLS; i++) { float a = kit.track[i0 * COLS + i]; p[i] = a + (kit.track[(i0 + 1) * COLS + i] - a) * k; }
        p[LIGHT] = lights + (p[LIGHT] - lights) * p[WORLD];          // termina con las luces como las tenga el carro
        // la cámara: el mismo lente del carro del inicio, para llegar justo a su sitio
        float wide = 720f * viewW / Math.max(1, viewH), cp = (float) Math.cos(p[CPITCH]), sp = (float) Math.sin(p[CPITCH]), cy = (float) Math.cos(p[YAW]), sy = (float) Math.sin(p[YAW]);
        f[0] = cp * cy; f[1] = cp * sy; f[2] = sp; r[0] = -sy; r[1] = cy; r[2] = 0; up[0] = -sp * cy; up[1] = -sp * sy; up[2] = cp;
        for (int i = 0; i < 3; i++) eye[i] = p[TX + i] + f[i] * p[DIST];
        for (int i = 0; i < 3; i++) { view[i * 4] = r[i]; view[i * 4 + 1] = up[i]; view[i * 4 + 2] = f[i]; view[i * 4 + 3] = 0; }
        view[12] = -dot(r, eye); view[13] = -dot(up, eye); view[14] = -dot(f, eye); view[15] = 1;
        float n = 2, q = 300, ox = p[HOME] * (2 * CX / wide - 1), oy = p[HOME] * (1 - 2 * CY / 720); zoom = 28 * LEN / (kit.car.fit.length * 720);
        java.util.Arrays.fill(proj, 0); proj[0] = zoom * 720 / wide; proj[5] = zoom; proj[8] = -ox; proj[9] = -oy; proj[10] = -(q + n) / (q - n); proj[11] = -1; proj[14] = -2 * q * n / (q - n);
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0); lens[0] = wide / 720 / zoom; lens[1] = 1 / zoom; lens[2] = ox; lens[3] = oy; Matrix.setIdentityM(id, 0);
        // el carro
        Matrix.setIdentityM(body, 0); Matrix.translateM(body, 0, p[PX], p[PY], p[PZ] + p[HEAVE]); turn(body, p[HEADING], 0, 0, 1); Matrix.translateM(body, 0, 0, 0, 0.4f); turn(body, -p[PITCH], 0, 1, 0); turn(body, p[ROLL], 1, 0, 0); Matrix.translateM(body, 0, 0, 0, -0.4f);
        for (int i = 0; i < 3; i++) { for (int j = 0; j < 3; j++) back[j * 4 + i] = body[i * 4 + j]; back[i * 4 + 3] = 0; back[12 + i] = -(body[i * 4] * body[12] + body[i * 4 + 1] * body[13] + body[i * 4 + 2] * body[14]); } back[15] = 1;      // el camino de vuelta

        boolean world = p[FADE] > 0.1f;
        if (world && shadeF != 0) shade();
        if (world && mirrorF != 0 && size < SIZES.length - 1) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, mirrorF); GLES20.glViewport(0, 0, mirrorW, mirrorH); GLES20.glDepthMask(true); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT); GLES20.glEnable(GLES20.GL_DEPTH_TEST);
            Matrix.scaleM(vpDown, 0, vp, 0, 1, 1, -1); eye[2] = -eye[2]; f[2] = -f[2]; drawCar(vpDown, true, night); eye[2] = -eye[2]; f[2] = -f[2];
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        }
        GLES20.glViewport(0, 0, dw, dh); GLES20.glDepthMask(true); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (p[CPITCH] < 1.2f && world) { GLES20.glDisable(GLES20.GL_DEPTH_TEST); use("far"); flat(); }
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        if (p[FADE] > 0.01f) {
            if (kit.place == LOT) { use("wall"); part("shops"); GLES20.glDepthMask(false); use("floor"); part("floor"); marks(); use("thing"); part("things"); part("cars"); }
            else { use("land"); part("wide"); part("near"); use("stuff"); part("things"); part("plants"); use("chip"); part("chips"); marks(); }
        }
        drawCar(vp, false, night);
        if (p[FADE] > 0.01f) {
            GLES20.glDepthMask(false);
            if (kit.place == LOT) {
                for (int s = -1; s <= 1; s += 2) {                   // el destello de los faros cuando miran a la cámara
                    float x = body[0] * 2.26f + body[4] * 0.70f * s + body[8] * 0.66f + body[12], y = body[1] * 2.26f + body[5] * 0.70f * s + body[9] * 0.66f + body[13], z = body[2] * 2.26f + body[6] * 0.70f * s + body[10] * 0.66f + body[14];
                    float ex = eye[0] - x, ey = eye[1] - y, ez = eye[2] - z, l = (float) Math.sqrt(ex * ex + ey * ey + ez * ez), a = p[LIGHT] * p[WORLD] * (float) Math.pow(Math.max(0, (ex * body[0] + ey * body[1] + ez * body[2]) / l), 3.5);
                    if (a < 0.01f) continue;
                    x += ex / l * 0.35f; y += ey / l * 0.35f; z += ez / l * 0.35f; glow(x, y, z, 1.5f, 1.5f, 0.62f * a, 0.60f * a, 0.56f * a, 0); glow(x, y, z, 4.6f, 0.9f, 0.20f * a, 0.26f * a, 0.36f * a, 1);
                }
                float a = p[WORLD] * Math.min(1, p[FADE] / 20);
                for (float[] o : POLES) for (int s = -1; s <= 1; s += 2) glow(o[0] + s, o[1], 8.1f, 1.7f, 1.7f, 0.95f * a, 0.66f * a, 0.36f * a, 0);
            }
            use("puff"); part("smoke"); GLES20.glDepthMask(true);
        }
        GLES20.glDisable(GLES20.GL_DEPTH_TEST); use("veil"); f1("uDark", Math.max(0, 1 - t / 0.45f)); f1("uEdge", kit.place.edge * clamp((p[FADE] - 6) / 40)); flat();
    }

    private static void turn(float[] m, float rad, float x, float y, float z) { Matrix.rotateM(m, 0, (float) Math.toDegrees(rad), x, y, z); }

    /** La rueda i (adelante izq., der., atrás izq., der.) en m: doblada, girando y en su sitio. */
    private void wheel(int i) {
        float[] at = kit.car.fit.wheels[i / 2]; int s = i % 2 == 0 ? 1 : -1;
        Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, at[0], at[1] * s, at[2] + p[TRAVEL + i]); turn(m, (i < 2 ? p[STEER] : 0) + (s < 0 ? (float) Math.PI : 0), 0, 0, 1); turn(m, s * (p[SPIN + i] % 6.2831853f), 0, 1, 0);
    }

    /** La silueta del carro como la ve el sol: de ahí sale su sombra en la arena. */
    private void shade() {
        float[] s = kit.place.sun; double a = Math.atan2(s[1], s[0]), e = Math.asin(s[2]); float k = 1 / 3.3f;
        float[] F = {(float) (Math.cos(e) * Math.cos(a)), (float) (Math.cos(e) * Math.sin(a)), (float) Math.sin(e)}, R = {(float) -Math.sin(a), (float) Math.cos(a), 0}, Q = {(float) (-Math.sin(e) * Math.cos(a)), (float) (-Math.sin(e) * Math.sin(a)), (float) Math.cos(e)}, at = {p[PX], p[PY], p[PZ] + 0.6f};
        for (int i = 0; i < 3; i++) { sunward[i * 4] = R[i] * k; sunward[i * 4 + 1] = Q[i] * k; sunward[i * 4 + 2] = -F[i] * 0.05f; sunward[i * 4 + 3] = 0; }
        sunward[12] = -dot(R, at) * k; sunward[13] = -dot(Q, at) * k; sunward[14] = dot(F, at) * 0.05f; sunward[15] = 1;
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadeF); GLES20.glViewport(0, 0, 512, 512); GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT); GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDisable(GLES20.GL_BLEND);
        now = programs.get("shade"); GLES20.glUseProgram(now.id); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, carV); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, carI);
        GLES20.glDisableVertexAttribArray(1); GLES20.glDisableVertexAttribArray(2); GLES20.glVertexAttribPointer(0, 3, GLES20.GL_SHORT, true, 16, 0);
        cast("body", null, 1); cast("body", null, -1); cast("mirror", null, 1); cast("mirror", null, -1); if (carParts.containsKey("rails")) cast("rails", null, 1);
        for (int i = 0; i < 4; i++) { wheel(i); cast("wheel", m, 1); }
        GLES20.glEnableVertexAttribArray(1); GLES20.glEnableVertexAttribArray(2); GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    }
    private void cast(String part, float[] at, float flip) {
        float[] b = body; if (at != null) { Matrix.multiplyMM(m2, 0, body, 0, at, 0); b = m2; }
        float[] o = new float[16]; Matrix.multiplyMM(o, 0, sunward, 0, b, 0); f1("uFlip", flip); mat("uVP", o); int[] q = carParts.get(part); GLES20.glDrawElements(GLES20.GL_TRIANGLES, q[1], GLES20.GL_UNSIGNED_SHORT, q[0] * 2);
    }

    private void go(String part, float kind, float[] model, float flip) {
        int[] q = carParts.get(part); go(q[0], q[1], kind, model, flip);
    }
    private void go(int from, int count, float kind, float[] model, float flip) {
        f1("uFlip", flip); f1("uKind", kind); f1("uPart", 0); f1("uShrink", 0); mat("uModel", model);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, count, GLES20.GL_UNSIGNED_SHORT, from * 2);
    }

    /** El carro de {@link CarView}, con el lugar reflejado y su luz. down: de cabeza, para el piso mojado. */
    private void drawCar(float[] vp, boolean down, boolean night) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, carV); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, carI);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_SHORT, true, 16, 0); GLES20.glVertexAttribPointer(1, 1, GLES20.GL_SHORT, true, 16, 6); GLES20.glVertexAttribPointer(2, 4, GLES20.GL_SHORT, true, 16, 8);
        float[] v4 = {eye[0], eye[1], eye[2], 1}, e = new float[4], sun = {p[KEY], p[KEY + 1], p[KEY + 2], 0}, ks = new float[4], all = new float[16]; Matrix.multiplyMV(e, 0, back, 0, v4, 0); Matrix.multiplyMV(ks, 0, back, 0, sun, 0); Matrix.multiplyMM(all, 0, vp, 0, body, 0);
        GLES20.glFrontFace(down ? GLES20.GL_CW : GLES20.GL_CCW);
        float[] fl = kit.place.floor;
        GLES20.glDisable(GLES20.GL_BLEND);                           // nada de la carrocería es transparente
        for (int k = CarGl.PLAIN; k <= CarGl.REST; k++) {            // primero la pintura, luego los bordes y las luces, al final lo demás
        now = car[k]; GLES20.glUseProgram(now.id);
        bind(0, carTex[0], "uPaint"); bind(1, carTex[1], "uTrim"); if (carTex.length > 2) bind(2, carTex[2], "uRelief"); bind(3, tex.get("room"), "uRoom");
        mat("uVP", all); f3("uEye", e[0], e[1], e[2]); f3("uCol", color[0], color[1], color[2]); f3("uGlow", 0, 0, 0); f1("uAlpha", 1); f1("uDim", 1); f1("uSweep", 0); f4("uDoors", 0, 0, 0, 0); f3("uLids", 0, 0, 0);
        f1("uLight", p[LIGHT]); f1("uBrake", p[BRAKE]); f1("uNight", night ? 1 : p[WORLD]); f2("uTurn", p[LEFT], p[RIGHT]);
        f1("uWorld", p[WORLD]); mat("uToWorld", body); f3("uAmb", p[AMB], p[AMB + 1], p[AMB + 2]); f3("uKey", ks[0], ks[1], ks[2]); f3("uKeyCol", p[KEYCOL], p[KEYCOL + 1], p[KEYCOL + 2]); f3("uFloor", fl[0], fl[1], fl[2]);
        for (int s = 1; s >= -1; s -= 2) {
            if (k == CarGl.PLAIN) for (int[] g : skin.plain) { f4("uDrawn", g[1] == 0 ? 1 : 0, g[1] == 1 ? 1 : 0, g[1] == 2 ? 1 : 0, g[1] == 3 ? 1 : 0); go(g[2], g[3], 0, id, s); }
            else if (k == CarGl.CUT && skin.edge != null) go(skin.edge[0], skin.edge[1], 0, id, s);
            else if (k == CarGl.LAMP && skin.lamp != null) go(skin.lamp[0], skin.lamp[1], 0, id, s);
        }
        }
        go("seats", 4, id, 1); go("cabin", 4, id, 1); go("wells", 4, id, 1); go("steer", 4, id, 1);
        if (carParts.containsKey("rails")) go("rails", 3, id, 1);
        go("mirror", 5, id, 1); go("mirror", 5, id, -1);
        for (int i = 0; i < 4; i++) { wheel(i); go("wheel", 3, m, 1); }
        GLES20.glEnable(GLES20.GL_BLEND); GLES20.glDepthMask(false);  // el resplandor de cada luz
        float l = (float) Math.sqrt(e[0] * e[0] + e[1] * e[1] + e[2] * e[2]), fx = e[0] / l, fy = e[1] / l, fz = e[2] / l, rl = (float) Math.hypot(fx, fy), rx = rl > 1e-3f ? -fy / rl : 0, ry = rl > 1e-3f ? fx / rl : 1;
        for (int s = -1; s <= 1; s += 2) for (float[] g : kit.car.fit.halos) {
            int k = (int) g[7]; float a = g[6] * (k == 0 ? p[LIGHT] : k == 1 ? Math.max(p[LIGHT], 1.7f * p[BRAKE]) : s > 0 ? p[LEFT] : p[RIGHT]), face = Math.max(0, (fx * g[3] + fy * g[4] * s) / (float) Math.hypot(g[3], g[4]));
            a *= Math.min(1, 2.5f * face); if (a < 0.01f) continue;
            float z = g[5] * (k < 2 ? 1 + 0.9f * face * p[WORLD] : 1); float[] c = CarView.GLOW[k]; f3("uGlow", c[0] * a, c[1] * a, c[2] * a);
            m[0] = fx * z; m[1] = fy * z; m[2] = fz * z; m[4] = rx * z; m[5] = ry * z; m[6] = 0; m[8] = -fz * ry * z; m[9] = fz * rx * z; m[10] = (fx * ry - fy * rx) * z; m[3] = m[7] = m[11] = 0;
            m[12] = g[0] + fx * 0.12f; m[13] = g[1] * s + fy * 0.12f; m[14] = g[2] + fz * 0.12f; m[15] = 1; go("halo", 8, m, 1);
        }
        GLES20.glDepthMask(true); GLES20.glFrontFace(GLES20.GL_CCW);
    }
}
