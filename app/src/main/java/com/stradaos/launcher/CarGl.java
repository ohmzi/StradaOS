package com.stradaos.launcher;

import android.content.Context;
import android.graphics.SurfaceTexture;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLES30;
import android.opengl.GLUtils;
import android.opengl.Matrix;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * Lo que dibuja el carro de {@link CarView}: un solo hilo, y una sola copia de la malla, los dibujos y los sombreadores para todas
 * las vistas. Al encender hay dos (la bienvenida y la del inicio) y antes cada una cargaba lo suyo, la segunda con la primera en
 * movimiento. Mide lo que tarda cada cuadro: si la pantalla no alcanza, mientras se mueve se dibuja más chico, y quieto, completo.
 */
final class CarGl {
    /** Lo que se dibuja en un cuadro. still: ya no se mueve, así que va al tamaño completo. */
    static final class Pose { float yaw, pitch, len, cx, cy, light, tl, tr, night, dim = 1, sweep; boolean still, again; long at, ui; final float[] open = new float[6]; float[] color; }

    /** Donde se dibuja una vista. Salvo ready y slow, solo lo toca el hilo de dibujo. */
    static final class Window {
        final float canvasW, canvasH, fine;
        final SurfaceTexture at;
        volatile int viewW, viewH;
        volatile boolean ready;
        volatile int every = 1;                                      // un cuadro cada tantos de la pantalla: 30 o 20 parejos se ven mejor que unos sí y otros no
        private CarGl car;
        private EGLSurface win = EGL14.EGL_NO_SURFACE;
        private int level, late; private float pace;
        private int frames, gaps; private long lastAt, worst; private float sum, most;      // para el registro
        Window(SurfaceTexture at, int viewW, int viewH, float canvasW, float canvasH, float fine) { this.at = at; this.viewW = viewW; this.viewH = viewH; this.canvasW = canvasW; this.canvasH = canvasH; this.fine = fine; }
    }

    private static final float D = 14, UPZ = 0.62f;
    private static final float[] SIZES = {1, 0.85f, 0.72f, 0.6f, 0.5f};
    /** Milisegundos por cuadro del carro. La misma tarjeta pinta además el inicio, unos 13 ms en la pantalla del Accord: a 30 por segundo quedan 18 o 20. */
    private static final float FAST = 6, GOOD = 18, SLOW = 24;

    private static Handler gl;
    static synchronized Handler thread() {
        if (gl == null) { HandlerThread t = new HandlerThread("carro3d", android.os.Process.THREAD_PRIORITY_DISPLAY); t.start(); gl = new Handler(t.getLooper()); }
        return gl;
    }

    // ── de aquí para abajo, solo el hilo de dibujo ──
    private static final HashMap<String, CarGl> cars = new HashMap<String, CarGl>();
    private static EGLSurface current = EGL14.EGL_NO_SURFACE;

    private final String id;
    private final ArrayList<Window> windows = new ArrayList<Window>();
    private EGLDisplay dpy = EGL14.EGL_NO_DISPLAY;
    private EGLConfig config;
    private EGLContext ctx = EGL14.EGL_NO_CONTEXT;
    private CarView.Fit fit;
    private final HashMap<String, int[]> parts = new HashMap<String, int[]>();
    /** [0] completo, [1] con menos triángulos, para cuando se mueve (car3d/lighter.py). */
    private final Piece[][] skins = new Piece[2][];
    private int lod;
    private Share[] shares;
    private float cost;                                              // milisegundos por millón de puntos
    private CarGl(String id) { this.id = id; }

    static void open(Context c, Window w, boolean suv, String mark) throws Exception {
        String id = (suv ? "suv/" : "") + mark;
        CarGl g = cars.get(id);
        if (g == null) { g = new CarGl(id); cars.put(id, g); }
        w.car = g; g.windows.add(w);
        try { g.attach(c, w, suv, mark); } catch (Exception e) { close(w); throw e; }
    }

    static void close(Window w) {
        w.ready = false;
        CarGl g = w.car; w.car = null;
        if (g == null) return;
        g.windows.remove(w);
        if (g.dpy == EGL14.EGL_NO_DISPLAY) { if (g.windows.isEmpty()) cars.remove(g.id); return; }
        EGL14.eglMakeCurrent(g.dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); current = EGL14.EGL_NO_SURFACE;
        if (w.win != EGL14.EGL_NO_SURFACE) { EGL14.eglDestroySurface(g.dpy, w.win); w.win = EGL14.EGL_NO_SURFACE; }
        if (!g.windows.isEmpty()) return;                            // la última suelta la memoria de la tarjeta gráfica
        if (g.ctx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(g.dpy, g.ctx);
        EGL14.eglReleaseThread();
        cars.remove(g.id);
    }

    private void attach(Context c, Window w, boolean suv, String mark) throws Exception {
        long t0 = SystemClock.uptimeMillis();
        CarView.Art a = shares == null ? CarView.art(c, suv, mark) : null;
        long t1 = SystemClock.uptimeMillis();
        if (dpy == EGL14.EGL_NO_DISPLAY) {
            EGLDisplay d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] v = new int[2], n = new int[1];
            EGL14.eglInitialize(d, v, 0, v, 1);
            dpy = d; three = three();
            EGLConfig[] cf = new EGLConfig[1];
            for (int ms = three ? 0 : 4; ms >= 0 && n[0] == 0; ms -= 4) EGL14.eglChooseConfig(d, config(ms, EGL14.EGL_WINDOW_BIT), 0, cf, 0, 1, n, 0);
            if (cf[0] == null) { dpy = EGL14.EGL_NO_DISPLAY; throw new RuntimeException("sin configuración EGL"); }
            config = cf[0];
            ctx = EGL14.eglCreateContext(dpy, config, EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        }
        size(w, 1);
        w.win = EGL14.eglCreateWindowSurface(dpy, config, w.at, new int[]{EGL14.EGL_NONE}, 0);
        make(w);
        EGL14.eglSwapInterval(dpy, 0);                               // no espera a que lo recojan: una vista tapada detendría a las demás. El ritmo lo pone quien manda los cuadros
        boolean first = shares == null;
        if (first) load(a);
        long t2 = SystemClock.uptimeMillis();
        float full = w.viewW * w.fine * w.viewH * w.fine / 1e6f;
        if (first) {                                                 // unos cuadros sin mostrarlos: los primeros siempre tardan más, y se ve qué tamaño aguanta
            Pose p = new Pose(); p.yaw = 60; p.pitch = 30; p.len = w.canvasW * 0.62f; p.cx = w.canvasW / 2; p.cy = w.canvasH / 2; p.light = 1; p.color = new float[]{0.3f, 0.3f, 0.3f}; p.open[0] = 1;
            int[] s = three ? dots(w, SIZES[SIZES.length - 1]) : actual(w); paint(w, p, s[0], s[1]); GLES20.glFinish();
            long b = SystemClock.uptimeMillis(); for (int i = 0; i < 2; i++) paint(w, p, s[0], s[1]); GLES20.glFinish();
            cost = (SystemClock.uptimeMillis() - b) / 2f / Math.max(0.01f, s[0] * s[1] / 1e6f);
        }
        while (w.level < SIZES.length - 1 && cost * full * SIZES[w.level] * SIZES[w.level] > GOOD * 0.8f) w.level++;
        every(w, cost * full * SIZES[w.level] * SIZES[w.level]);
        size(w, SIZES[w.level]);                                     // se entrega uno vacío (la vista aún no se ve): el lienzo de la prueba es el completo y el primer cuadro saldría lentísimo
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT); EGL14.eglSwapBuffers(dpy, w.win);
        if (first && android.util.Log.isLoggable("StradaCar3D", android.util.Log.DEBUG)) detail(w);
        if (three) { int[] d = dots(w, SIZES[w.level]); spot(d[0], d[1]); }      // que no falte al empezar a moverse
        w.ready = true;
        android.util.Log.i("StradaCar3D", "listo: leer " + (t1 - t0) + " ms, preparar " + (t2 - t1) + " ms, " + Math.round(cost) + " ms por millón de puntos, tamaño " + SIZES[w.level] + (three ? ", ES 3" : ", ES 2"));
    }

    private static int[] config(int ms, int surface) {
        return new int[]{EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, surface, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_SAMPLE_BUFFERS, ms > 0 ? 1 : 0, EGL14.EGL_SAMPLES, ms, EGL14.EGL_NONE};
    }

    // ── el lienzo de la pantalla siempre del mismo tamaño ──
    // Cambiarle el tamaño al empezar y al terminar de moverse obliga a pedir memoria nueva, y eso se ve como un tirón de 100 a 200 ms.
    // Con OpenGL ES 3 el carro se pinta aparte, en el tamaño que toque, y de ahí se pasa a la pantalla. Con ES 2, como antes.
    private boolean three;
    private int blit;
    private final ArrayList<int[]> spots = new ArrayList<int[]>();   // ancho, alto, lienzo con bordes suaves, color, fondo, lienzo ya alisado, su dibujo

    /** ¿La tarjeta da OpenGL ES 3 al pedir 2, como casi todas? */
    private boolean three() {
        if (android.os.Build.VERSION.SDK_INT < 18) return false;
        EGLConfig[] cf = new EGLConfig[1]; int[] n = new int[1]; boolean r = false;
        EGL14.eglChooseConfig(dpy, config(0, EGL14.EGL_PBUFFER_BIT), 0, cf, 0, 1, n, 0);
        if (n[0] == 0 || cf[0] == null) return false;
        EGLContext c = EGL14.eglCreateContext(dpy, cf[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        EGLSurface s = EGL14.eglCreatePbufferSurface(dpy, cf[0], new int[]{EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE}, 0);
        if (EGL14.eglMakeCurrent(dpy, s, s, c)) { String v = GLES20.glGetString(GLES20.GL_VERSION); r = v != null && v.startsWith("OpenGL ES 3"); }
        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT); current = EGL14.EGL_NO_SURFACE;
        EGL14.eglDestroySurface(dpy, s); EGL14.eglDestroyContext(dpy, c);
        return r;
    }

    private int[] spot(int w, int h) {
        for (int[] s : spots) if (s[0] == w && s[1] == h) return s;
        while (spots.size() > 3) drop(spots.get(0));
        int[] s = {w, h, 0, 0, 0, 0, 0}, max = new int[1];
        GLES20.glGetIntegerv(GLES30.GL_MAX_SAMPLES, max, 0); int soft = Math.min(4, max[0]);
        GLES20.glGenFramebuffers(1, s, 2); GLES20.glGenRenderbuffers(2, s, 3); GLES20.glGenFramebuffers(1, s, 5); GLES20.glGenTextures(1, s, 6);
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, s[3]); GLES30.glRenderbufferStorageMultisample(GLES20.GL_RENDERBUFFER, soft, GLES30.GL_RGBA8, w, h);
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, s[4]); GLES30.glRenderbufferStorageMultisample(GLES20.GL_RENDERBUFFER, soft, GLES30.GL_DEPTH_COMPONENT24, w, h);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, s[2]);
        GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_RENDERBUFFER, s[3]); GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, s[4]);
        int bad = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, s[6]); GLES30.glTexStorage2D(GLES20.GL_TEXTURE_2D, 1, GLES30.GL_RGBA8, w, h);
        for (int k : new int[]{GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER}) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, k, GLES20.GL_LINEAR);
        for (int k : new int[]{GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T}) GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, k, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, s[5]); GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, s[6], 0);
        spots.add(s);
        if (bad != GLES20.GL_FRAMEBUFFER_COMPLETE || GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) != GLES20.GL_FRAMEBUFFER_COMPLETE) { drop(s); throw new RuntimeException("lienzo " + bad); }
        return s;
    }
    private void drop(int[] s) {
        spots.remove(s); GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
        GLES20.glDeleteFramebuffers(1, s, 2); GLES20.glDeleteRenderbuffers(2, s, 3); GLES20.glDeleteFramebuffers(1, s, 5); GLES20.glDeleteTextures(1, s, 6);
    }

    private static final int[] DEPTH = {GLES20.GL_DEPTH_ATTACHMENT}, COLOR = {GLES20.GL_COLOR_ATTACHMENT0};
    /** Un cuadro de width × height puntos en el lienzo de la pantalla. */
    private void paint(Window w, Pose p, int width, int height) {
        int[] at = actual(w);
        if (!three) { draw(w, p, width, height); return; }
        int[] s = spot(width, height);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, s[2]); draw(w, p, width, height);
        GLES30.glInvalidateFramebuffer(GLES20.GL_FRAMEBUFFER, 1, DEPTH, 0);
        GLES20.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, s[5]);
        GLES30.glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GLES20.GL_COLOR_BUFFER_BIT, GLES20.GL_NEAREST);
        GLES30.glInvalidateFramebuffer(GLES30.GL_READ_FRAMEBUFFER, 1, COLOR, 0);
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0); GLES20.glViewport(0, 0, at[0], at[1]);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        if (blit == 0) blit = sheet();
        GLES20.glActiveTexture(GLES20.GL_TEXTURE3); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, s[6]);
        GLES20.glUseProgram(blit); GLES20.glDisable(GLES20.GL_BLEND); GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
    }
    private static int sheet() {
        int pr = GLES20.glCreateProgram(); int[] n = new int[1];
        String[] src = {"#version 300 es\nout vec2 at; void main() { at = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)); gl_Position = vec4(at * 2.0 - 1.0, 0.0, 1.0); }",
            "#version 300 es\nprecision mediump float; in highp vec2 at; uniform sampler2D uIt; out vec4 c; void main() { c = texture(uIt, at); }"};
        for (int i = 0; i < 2; i++) { int sh = GLES20.glCreateShader(i == 0 ? GLES20.GL_VERTEX_SHADER : GLES20.GL_FRAGMENT_SHADER); GLES20.glShaderSource(sh, src[i]); GLES20.glCompileShader(sh); GLES20.glAttachShader(pr, sh); GLES20.glDeleteShader(sh); }
        GLES20.glLinkProgram(pr); GLES20.glGetProgramiv(pr, GLES20.GL_LINK_STATUS, n, 0); if (n[0] == 0) throw new RuntimeException(GLES20.glGetProgramInfoLog(pr));
        GLES20.glUseProgram(pr); GLES20.glUniform1i(GLES20.glGetUniformLocation(pr, "uIt"), 3);
        return pr;
    }

    private void make(Window w) {
        if (current == w.win) return;
        if (!EGL14.eglMakeCurrent(dpy, w.win, w.win, ctx)) { current = EGL14.EGL_NO_SURFACE; throw new RuntimeException("eglMakeCurrent " + EGL14.eglGetError()); }
        current = w.win;
    }

    /** TextureView pone por su cuenta el tamaño de la vista; por eso el nuestro se pide en cada cuadro. Vale desde el siguiente. */
    private int[] size(Window w, float k) {
        int[] s = three ? new int[]{Math.max(16, w.viewW), Math.max(16, w.viewH)} : dots(w, k);
        w.at.setDefaultBufferSize(s[0], s[1]);
        return s;
    }

    /** Los puntos del carro: los de la vista, más grandes para tener bordes suaves, por k. */
    private static int[] dots(Window w, float k) { return new int[]{Math.max(16, Math.round(w.viewW * w.fine * k)), Math.max(16, Math.round(w.viewH * w.fine * k))}; }

    /** El tamaño que de verdad tiene este cuadro. Dibujar para otro lo deja grande y cortado. */
    private int[] actual(Window w) {
        int[] s = new int[2];
        EGL14.eglQuerySurface(dpy, w.win, EGL14.EGL_WIDTH, s, 0); EGL14.eglQuerySurface(dpy, w.win, EGL14.EGL_HEIGHT, s, 1);
        if (s[0] <= 0 || s[1] <= 0) { s[0] = w.viewW; s[1] = w.viewH; }
        return s;
    }

    static void render(Window w, Pose p) { if (w.ready && w.car != null) w.car.frame(w, p); }

    private void frame(Window w, Pose p) {
        make(w);
        for (int i = 0; i < 3; i++) {
            float k = p.still ? 1 : SIZES[w.level];
            long a = SystemClock.uptimeMillis();
            int[] want = size(w, k), s = actual(w), d = three ? dots(w, k) : s;
            paint(w, p, d[0], d[1]);
            GLES20.glFinish();                                       // se entrega terminado: si no, el que espera es el resto de la pantalla
            float ms = SystemClock.uptimeMillis() - a;
            if (p.still && s[0] == want[0] && s[1] == want[1]) size(w, SIZES[w.level]);      // el próximo ya será de los de moverse
            if (!EGL14.eglSwapBuffers(dpy, w.win)) throw new RuntimeException("eglSwapBuffers " + EGL14.eglGetError());
            if (!p.still) { pace(w, ms); note(w, p, a, ms); return; }
            done(w);
            if (three && w.level > 0 && !p.again) drop(spot(d[0], d[1]));        // el completo ocupa 40 MB y se usa una vez
            if (s[0] == want[0] && s[1] == want[1]) {                // quieto y completo: de paso se ve si aguantaría moverse más grande
                if (w.level > 0 && ms * SIZES[w.level - 1] * SIZES[w.level - 1] < GOOD * 0.7f) { w.level--; w.pace = 0; }
                return;
            }
        }
    }

    private void pace(Window w, float ms) {
        w.pace = w.pace == 0 ? ms : w.pace * 0.85f + ms * 0.15f;
        w.late = ms > GOOD ? w.late + 1 : Math.max(0, w.late - 1);
        if (w.late >= 5 && w.level < SIZES.length - 1) { w.level++; w.late = -4; w.pace = 0; android.util.Log.i("StradaCar3D", "más chico: " + SIZES[w.level] + ", " + ms + " ms"); }
        every(w, w.pace);
    }

    private static void every(Window w, float ms) {
        if (ms <= 0) return;
        float e = w.every == 1 ? FAST : FAST * 0.8f, t = w.every == 3 ? SLOW * 0.85f : SLOW;
        w.every = ms <= e ? 1 : ms <= t || w.level < SIZES.length - 1 ? 2 : 3;
    }

    // ── el registro: adb logcat -s StradaCar3D ──
    /** Cada cuadro que llega tarde, con lo que lo atrasó: pantalla (el hilo principal), cola (este hilo ocupado) o dibujo. */
    private static void note(Window w, Pose p, long began, float ms) {
        long now = SystemClock.uptimeMillis(), gap = w.lastAt == 0 ? 0 : now - w.lastAt;
        if (gap > 400) { done(w); gap = 0; }
        w.lastAt = now; w.frames++; w.sum += ms; w.most = Math.max(w.most, ms); w.worst = Math.max(w.worst, gap);
        if (gap > w.every * 25) { w.gaps++; android.util.Log.i("StradaCar3D", "tarde: " + gap + " ms entre cuadros, pantalla " + p.ui + ", cola " + (began - p.at) + ", dibujo " + Math.round(ms)); }
    }
    static void done(Window w) {
        if (w.frames > 0) android.util.Log.i("StradaCar3D", "movimiento: " + w.frames + " cuadros, tarde " + w.gaps + ", el peor " + w.worst + " ms; dibujo " + Math.round(w.sum / w.frames) + " ms, máximo " + Math.round(w.most) + "; tamaño " + SIZES[w.level] + ", uno de cada " + w.every);
        w.frames = w.gaps = 0; w.lastAt = w.worst = 0; w.sum = w.most = 0;
    }

    private int only = 15;                                           // los sombreadores que se dibujan; menos solo para medir
    /** Qué parte del carro cuesta: con adb shell setprop log.tag.StradaCar3D DEBUG antes de abrir. */
    private void detail(Window w) {
        int[] full = three ? dots(w, 1) : actual(w); int W = Math.round(w.viewW * w.fine), H = Math.round(w.viewH * w.fine);
        for (int d = 0; d < 3; d++) {                                  // el último, con todos los triángulos
            Pose p = new Pose(); p.yaw = 38; p.pitch = 19; p.len = w.canvasW * 0.68f; p.cx = w.canvasW * 0.54f; p.cy = w.canvasH * 0.52f; p.light = 1; p.color = new float[]{0.335f, 0.345f, 0.362f}; p.open[0] = Math.min(1, d); p.still = d == 2;
            StringBuilder t = new StringBuilder(d == 0 ? "cerrado" : d == 1 ? "puerta abierta" : "puerta abierta, completo");
            float k0 = Math.min(1, full[0] / (float) W);
            for (float k : new float[]{1, 0.75f, 0.5f, 0.02f}) t.append(", a ").append(k * k0).append(": ").append(time(w, p, W * k * k0, H * k * k0));
            for (only = 1; only <= 8; only *= 2) t.append(only == 1 ? "; pintura " : only == 2 ? ", bordes " : only == 4 ? ", luces " : ", resto ").append(time(w, p, W * k0, H * k0));
            only = 0; t.append(", nada ").append(time(w, p, W * k0, H * k0)); only = 15;
            android.util.Log.i("StradaCar3D", "detalle " + t);
        }
    }
    private float time(Window w, Pose p, float width, float height) {
        int a = Math.max(8, Math.round(width)), b = Math.max(8, Math.round(height));
        paint(w, p, a, b); GLES20.glFinish();
        long t = System.nanoTime(); for (int i = 0; i < 4; i++) { paint(w, p, a, b); GLES20.glFinish(); }
        return Math.round((System.nanoTime() - t) / 4e5f) / 10f;
    }

    // ── los sombreadores ──
    /** car.frag se compila en cuatro partes, para que cada punto pague solo lo que puede haber ahí (ver car3d/split.py). */
    static final int PLAIN = 0, CUT = 1, LAMP = 2, REST = 3;
    static final String[] SHARES = {"PLAIN", "CUT", "", "REST"};
    static String share(String frag, int k) { return SHARES[k].length() == 0 ? frag : frag.replaceFirst("\n", "\n#define " + SHARES[k] + "\n"); }

    /** Los grupos de un pedazo de la carrocería. plain: {panel, cuál dibujo, desde, cuántos}. */
    static final class Piece { final ArrayList<int[]> plain = new ArrayList<int[]>(); int[] edge, lamp; }
    /** body, front, rear, hood, trunk. */
    static final int BODY = 0, FRONT = 1, REAR = 2, HOOD = 3, TRUNK = 4;
    static Piece[] pieces(Map<String, int[]> parts) { return pieces(parts, '+'); }
    /** sign: '+' los completos, '-' los ligeros. */
    static Piece[] pieces(Map<String, int[]> parts, char sign) {
        Piece[] r = new Piece[5]; for (int i = 0; i < 5; i++) r[i] = new Piece();
        for (Map.Entry<String, int[]> e : parts.entrySet()) {
            String n = e.getKey(); if (n.charAt(0) != sign || parts.containsKey(n.substring(1))) continue;
            int[] q = e.getValue(); Piece p = r["bfrht".indexOf(n.charAt(1))]; char k = n.charAt(2);
            if (k == 'E') p.edge = q; else if (k == 'L') p.lamp = q; else p.plain.add(new int[]{k - '0', "stab".indexOf(n.charAt(3)), q[0], q[1]});
        }
        return r;
    }

    private static final String[] NAMES = {"uVP", "uModel", "uShrink", "uFlip", "uPaint", "uTrim", "uRelief", "uEye", "uCol", "uDoors", "uLids", "uKind", "uPart", "uLight", "uBrake", "uNight", "uAlpha", "uGlow", "uTurn", "uDim", "uSweep", "uDrawn"};
    private static final class Share {
        final int prog; private final HashMap<String, Integer> uni = new HashMap<String, Integer>();
        Share(String vert, String frag) {
            prog = GLES20.glCreateProgram(); int[] n = new int[1];
            for (int i = 0; i < 2; i++) {
                int sh = GLES20.glCreateShader(i == 0 ? GLES20.GL_VERTEX_SHADER : GLES20.GL_FRAGMENT_SHADER);
                GLES20.glShaderSource(sh, i == 0 ? vert : frag); GLES20.glCompileShader(sh); GLES20.glGetShaderiv(sh, GLES20.GL_COMPILE_STATUS, n, 0);
                if (n[0] == 0) throw new RuntimeException(GLES20.glGetShaderInfoLog(sh));
                GLES20.glAttachShader(prog, sh); GLES20.glDeleteShader(sh);
            }
            GLES20.glBindAttribLocation(prog, 0, "aPos"); GLES20.glBindAttribLocation(prog, 1, "aSec"); GLES20.glBindAttribLocation(prog, 2, "aNor");
            GLES20.glLinkProgram(prog); GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, n, 0);
            if (n[0] == 0) throw new RuntimeException(GLES20.glGetProgramInfoLog(prog));
            GLES20.glUseProgram(prog);
            for (String s : NAMES) uni.put(s, GLES20.glGetUniformLocation(prog, s));
            GLES20.glUniform1i(uni.get("uPaint"), 0); GLES20.glUniform1i(uni.get("uTrim"), 1); GLES20.glUniform1i(uni.get("uRelief"), 2);
        }
    }

    private void load(CarView.Art a) {
        fit = a.fit;
        ByteBuffer mesh = ByteBuffer.allocateDirect(a.mesh.length).order(ByteOrder.LITTLE_ENDIAN); mesh.put(a.mesh).position(0);
        Share[] l = new Share[4]; for (int i = 0; i < 4; i++) l[i] = new Share(a.vert, share(a.frag, i));
        int np = mesh.getInt(0), vertices = mesh.getInt(4), indices = mesh.getInt(8), o = 12;
        for (int i = 0; i < np; i++, o += 16) {
            StringBuilder nm = new StringBuilder();
            for (int k = 0; k < 8 && mesh.get(o + k) != 0; k++) nm.append((char) mesh.get(o + k));
            parts.put(nm.toString(), new int[]{mesh.getInt(o + 8), mesh.getInt(o + 12)});
        }
        skins[0] = pieces(parts, '+'); skins[1] = parts.containsKey("-bE") ? pieces(parts, '-') : skins[0];
        int[] buf = new int[2]; GLES20.glGenBuffers(2, buf, 0);
        mesh.position(o); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buf[0]); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, vertices * 16, mesh, GLES20.GL_STATIC_DRAW);
        mesh.position(o + vertices * 16); GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, buf[1]); GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, indices * 2, mesh, GLES20.GL_STATIC_DRAW);
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_SHORT, true, 16, 0); GLES20.glVertexAttribPointer(1, 1, GLES20.GL_SHORT, true, 16, 6); GLES20.glVertexAttribPointer(2, 4, GLES20.GL_SHORT, true, 16, 8);
        for (int i = 0; i < 3; i++) GLES20.glEnableVertexAttribArray(i);
        int[] tex = new int[a.art.length]; GLES20.glGenTextures(tex.length, tex, 0);
        for (int i = 0; i < tex.length; i++) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + i); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[i]);
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, a.art[i], 0); GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        }
        GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA);
        GLES20.glClearColor(0, 0, 0, 0);
        shares = l;
    }

    // ── un cuadro ──
    private Share now;
    private final float[] vp = new float[16], view = new float[16], proj = new float[16], m = new float[16], id4 = new float[16], eye = new float[3];
    private final float[][] hinges = new float[6][16];               // adelante izq. y der., atrás izq. y der., capó, cajuela

    private int u(String n) { return now.uni.get(n); }

    private void use(int k, Pose p) {
        now = shares[k]; GLES20.glUseProgram(now.prog);
        float[] o = p.open;
        GLES20.glUniformMatrix4fv(u("uVP"), 1, false, vp, 0); GLES20.glUniform3f(u("uEye"), eye[0], eye[1], eye[2]); GLES20.glUniform3f(u("uCol"), p.color[0], p.color[1], p.color[2]);
        GLES20.glUniform1f(u("uAlpha"), 1); GLES20.glUniform1f(u("uLight"), p.light); GLES20.glUniform1f(u("uBrake"), 0); GLES20.glUniform1f(u("uNight"), p.night); GLES20.glUniform1f(u("uDim"), p.dim); GLES20.glUniform1f(u("uSweep"), p.sweep); GLES20.glUniform3f(u("uGlow"), 0, 0, 0);
        GLES20.glUniform4f(u("uDoors"), o[0], o[1], o[2], o[3]); GLES20.glUniform3f(u("uLids"), o[5], o[4], 0); GLES20.glUniform2f(u("uTurn"), p.tl, p.tr);
    }

    private void go(int from, int count, float kind, float[] model, float shrink, float panel, float flip) {
        GLES20.glUniform1f(u("uKind"), kind); GLES20.glUniform1f(u("uShrink"), shrink); GLES20.glUniform1f(u("uPart"), panel); GLES20.glUniform1f(u("uFlip"), flip);
        GLES20.glUniformMatrix4fv(u("uModel"), 1, false, model, 0);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, count, GLES20.GL_UNSIGNED_SHORT, from * 2);
    }
    private void go(String part, float kind, float[] model, float flip) { int[] r = lod == 0 ? null : parts.get("-" + part); if (r == null) r = parts.get(part); go(r[0], r[1], kind, model, 0, 0, flip); }

    /** Un pedazo de la carrocería, lo que le toca a este sombreador. panel 0: fijo; si no, abierto, con su grosor por dentro. */
    private void skin(int share, int piece, int panel, float[] model, float flip, float[] o) {
        Piece q = skins[lod][piece]; float kind = panel == 0 ? 0 : 1;
        if (share == PLAIN) {
            for (int[] g : q.plain) {
                if (panel == 0 && away(g[0], flip, o)) continue;
                GLES20.glUniform4f(u("uDrawn"), g[1] == 0 ? 1 : 0, g[1] == 1 ? 1 : 0, g[1] == 2 ? 1 : 0, g[1] == 3 ? 1 : 0);
                go(g[2], g[3], kind, model, 0, panel, flip);
            }
            return;
        }
        if (share == LAMP) { if (q.lamp != null) go(q.lamp[0], q.lamp[1], kind, model, 0, panel, flip); return; }
        if (panel != 0) {                                            // el grosor solo se ve en el borde: las capas de en medio no llevan el resto
            for (int[] g : q.plain) go(g[2], g[3], 2, model, 0.048f, panel, flip);
            for (int i = 1; i <= 8; i++) { if (q.edge != null) go(q.edge[0], q.edge[1], 2, model, 0.006f * i, panel, flip); if (q.lamp != null) go(q.lamp[0], q.lamp[1], 2, model, 0.006f * i, panel, flip); }
        }
        if (q.edge != null) go(q.edge[0], q.edge[1], kind, model, 0, panel, flip);
    }

    /** ¿Ese panel está abierto? Entonces lo dibuja su propio pedazo. */
    private static boolean away(int panel, float flip, float[] o) { int i = panel == 0 ? -1 : panel < 5 ? panel - 1 + (flip > 0 ? 0 : 1) : panel == 5 ? 5 : 4; return i >= 0 && o[i] > 0.002f; }

    private static void hinge(float[] m, float x, float y, float z, float ax, float ay, float az, float deg) {
        Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, x, y, z); Matrix.rotateM(m, 0, deg, ax, ay, az); Matrix.translateM(m, 0, -x, -y, -z);
    }

    private void halo(float[] f, float[] r, float[] up, float x, float y, float z, float dx, float dy, float size, float[] c, float a) {
        a *= Math.min(1, 2.5f * Math.max(0, (f[0] * dx + f[1] * dy) / (float) Math.hypot(dx, dy)));
        if (a < 0.01f) return;
        GLES20.glUniform3f(u("uGlow"), c[0] * a, c[1] * a, c[2] * a);
        for (int i = 0; i < 3; i++) { m[i] = f[i] * size; m[4 + i] = r[i] * size; m[8 + i] = up[i] * size; }
        m[3] = m[7] = m[11] = 0; m[12] = x + f[0] * 0.12f; m[13] = y + f[1] * 0.12f; m[14] = z + f[2] * 0.12f; m[15] = 1;
        go("halo", 8, m, 1);
    }

    private void draw(Window w, Pose p, int width, int height) {
        lod = p.still ? 0 : 1;
        GLES20.glViewport(0, 0, width, height);
        GLES20.glDepthMask(true);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        double ya = Math.toRadians(p.yaw), pi = Math.toRadians(p.pitch);
        float cp = (float) Math.cos(pi), sp = (float) Math.sin(pi), cy = (float) Math.cos(ya), sy = (float) Math.sin(ya);
        float[] f = {cp * cy, cp * sy, sp}, r = {-sy, cy, 0}, up = {-sp * cy, -sp * sy, cp}, e = eye;
        e[0] = f[0] * D; e[1] = f[1] * D; e[2] = UPZ + f[2] * D;
        float[] ax = {r[0], up[0], f[0], 0, r[1], up[1], f[1], 0, r[2], up[2], f[2], 0, 0, 0, 0, 1};
        System.arraycopy(ax, 0, view, 0, 16);
        view[12] = -(r[0] * e[0] + r[1] * e[1] + r[2] * e[2]); view[13] = -(up[0] * e[0] + up[1] * e[1] + up[2] * e[2]); view[14] = -(f[0] * e[0] + f[1] * e[1] + f[2] * e[2]);
        float n = D - 4, q = D + 4, zoom = 2 * D * p.len / (fit.length * w.canvasW);
        java.util.Arrays.fill(proj, 0);
        proj[0] = zoom; proj[5] = zoom * w.canvasW / w.canvasH; proj[10] = -(q + n) / (q - n); proj[11] = -1; proj[14] = -2 * q * n / (q - n);
        proj[8] = -(p.cx / w.canvasW * 2 - 1); proj[9] = -(1 - p.cy / w.canvasH * 2);      // dónde queda en el lienzo
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
        Matrix.setIdentityM(id4, 0);
        float[] o = p.open;
        for (int i = 0; i < 2; i++) {
            float s = i == 0 ? 1 : -1;
            hinge(hinges[i], fit.front[0], fit.front[1] * s, fit.front[2], -0.03f, 0, 1, -s * 66 * o[i]);
            hinge(hinges[2 + i], fit.rear[0], fit.rear[1] * s, fit.rear[2], -0.03f, 0, 1, -s * 66 * o[2 + i]);
        }
        hinge(hinges[4], fit.hood[0], 0, fit.hood[1], 0, 1, 0, fit.hood[2] * o[5]); hinge(hinges[5], fit.trunk[0], 0, fit.trunk[1], 0, 1, 0, fit.trunk[2] * o[4]);

        GLES20.glDisable(GLES20.GL_BLEND);                           // nada de esto es transparente: lo tapado ni se pinta
        for (int k = PLAIN; k <= LAMP; k++) {
            if ((only >> k & 1) == 0) continue;
            use(k, p);
            for (int i = 0; i < 2; i++) {
                float s = i == 0 ? 1 : -1;
                skin(k, BODY, 0, id4, s, o);
                if (o[i] > 0.002f) skin(k, FRONT, 1 + i, hinges[i], s, o);
                if (o[2 + i] > 0.002f) skin(k, REAR, 3 + i, hinges[2 + i], s, o);
                if (o[5] > 0.002f) skin(k, HOOD, 5, hinges[4], s, o);
                if (o[4] > 0.002f) skin(k, TRUNK, 6, hinges[5], s, o);
            }
        }
        if ((only & 8) == 0) return;
        use(REST, p);
        go("mirror", 5, hinges[0], 1); go("mirror", 5, hinges[1], -1);
        go("seats", 4, id4, 1); go("cabin", 4, id4, 1); go("wells", 4, id4, 1);
        if (o[5] > 0.002f) go("bay", 4, id4, 1);
        if (o[4] > 0.002f) go("boot", 4, id4, 1);
        go("steer", 4, id4, 1);
        if (parts.containsKey("rails")) go("rails", 3, id4, 1);      // barras del techo
        for (int i = 0; i < 4; i++) {
            boolean left = i % 2 == 0;
            Matrix.setIdentityM(m, 0); float[] at = fit.wheels[i / 2]; Matrix.translateM(m, 0, at[0], at[1] * (left ? 1 : -1), at[2]);
            if (!left) Matrix.rotateM(m, 0, 180, 0, 0, 1);
            go("wheel", 3, m, 1);
        }
        GLES20.glEnable(GLES20.GL_BLEND); GLES20.glDepthMask(false);
        go("ground", 6, id4, 1); go("ground", 6, id4, -1);
        if (p.light > 0) { Matrix.setIdentityM(m, 0); Matrix.scaleM(m, 0, 3, 3, 1); go("beam", 7, m, 1); go("beam", 7, m, -1); }      // la luz en el piso
        for (int s = -1; s <= 1; s += 2) {                           // el resplandor de cada luz: cuadros que miran a la cámara
            for (float[] g : fit.halos) {                            // x, y, z, hacia dónde mira, tamaño, fuerza y de qué luz es
                int k = (int) g[7];
                halo(f, r, up, g[0], g[1] * s, g[2], g[3], g[4] * s, g[5], CarView.GLOW[k], g[6] * (k < 2 ? p.light : s > 0 ? p.tl : p.tr));
            }
        }
        GLES20.glDepthMask(true);
    }
}
