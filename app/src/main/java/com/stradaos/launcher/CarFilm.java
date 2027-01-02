package com.stradaos.launcher;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.graphics.SurfaceTexture;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.Surface;
import android.view.TextureView;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/**
 * La película de la llegada del carro (ver {@link CarArrival}). Dibujar el lugar en vivo le tomaba 10 segundos de preparación y hasta
 * 160 ms por cuadro a la pantalla del Accord; la película la mueve el decodificador de video, que toda pantalla trae, y aquí solo
 * se le pone el color del carro. Cada cuadro trae tres dibujos (ver car/arrive/film.js): el lugar con un carro gris, cuánto
 * agrega el color de la pintura en cada punto, y qué tan sólido es cada punto, para deshacerse sobre el inicio.
 */
final class CarFilm extends TextureView implements TextureView.SurfaceTextureListener {
    interface Listener {
        /** El primer cuadro está listo; failed: esta pantalla no puede con la película. Hilo principal. */
        void onReady(boolean failed);
    }

    /** Lo que hay que saber de una película sin abrirla: arrive/lot.bin y arrive/desert.bin. */
    static final class Reel {
        final String film;
        /** Cuánto dura, y desde cuándo se deshace el lugar. */
        final float seconds, fadeAt;
        /** Por cuadro, de 0 a 255: cuánto se corrió ya el carro a su sitio del inicio. Una pantalla más angosta ve el centro y termina a la izquierda. */
        private final byte[] home;
        private Reel(String film, byte[] b) {
            this.film = film;
            ByteBuffer f = ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN); seconds = f.getFloat(); fadeAt = f.getFloat();
            home = new byte[b.length - 8]; f.get(home);
        }
        static Reel load(Context c, boolean suv, String mark) {
            try {
                String n = "arrive/" + (suv ? "desert" : "lot"); InputStream in = c.getAssets().open(n + ".bin");
                try { byte[] b = new byte[in.available()]; int o = 0, k; while (o < b.length && (k = in.read(b, o, b.length - o)) > 0) o += k; return new Reel(n + mark + ".mp4", b); } finally { in.close(); }
            } catch (Throwable e) { Guard.log("Llegada: " + e); return null; }
        }
        private float home(long us) { return (home[(int) Math.max(0, Math.min(home.length - 1, (us * 30 + 500000) / 1000000))] & 255) / 255f; }
    }

    /** El gris con el que se filmó, y por cuánto se dividió lo que agrega la pintura (BASE y REACH en film.js). */
    private static final float[] BASE = {0.335f, 0.345f, 0.362f};
    private static final float REACH = 2;
    private static final String VERT = "attribute vec2 aPos; uniform vec4 uCrop; varying vec2 vQ; void main() { vQ = uCrop.xy + uCrop.zw * vec2(aPos.x * 0.5 + 0.5, 0.5 - aPos.y * 0.5); gl_Position = vec4(aPos, 0.0, 1.0); }";
    private static final String FRAG = "#extension GL_OES_EGL_image_external : require\n"
        + "#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\n"
        + "varying vec2 vQ; uniform samplerExternalOES uFilm; uniform mat4 uFix; uniform vec3 uPaint;\n"
        + "vec3 at(vec2 p) { return texture2D(uFilm, (uFix * vec4(p.x, 1.0 - p.y, 0.0, 1.0)).xy).rgb; }\n"
        + "void main() {\n"
        + "  vec2 h = clamp(vQ, vec2(0.0015, 0.003), vec2(0.9985, 0.997)) * vec2(0.5, 1.0 / 3.0) + vec2(0.0, 2.0 / 3.0);\n"      // los dos dibujos de abajo, a la mitad
        + "  vec3 c = at(vec2(vQ.x, min(vQ.y, 0.9985) * 2.0 / 3.0)), add = at(h) * uPaint; float a = clamp(at(h + vec2(0.5, 0.0)).g * 1.06 - 0.03, 0.0, 1.0);\n"
        + "  c = pow(max(pow(c, vec3(1.087)) + add, 0.0), vec3(0.92));\n"
        + "  gl_FragColor = vec4(c * step(0.004, a), a);\n"
        + "}\n";

    /** Solo pruebas: en el emulador el decodificador tarda muchísimo. */
    boolean patient;
    private final Reel reel;
    private final float[] color;
    private final Listener listener;
    private final HandlerThread thread;
    private final Handler gl;
    private volatile SurfaceTexture surface;
    private volatile int viewW, viewH;
    private volatile boolean busy, ready, gone;
    private volatile float want = -1;

    CarFilm(Context c, Reel reel, float[] color, Listener l) {
        super(c);
        this.reel = reel; this.color = color; listener = l;
        thread = new HandlerThread("llegada", android.os.Process.THREAD_PRIORITY_DISPLAY); thread.start(); gl = new Handler(thread.getLooper());
        setOpaque(false);
        setSurfaceTextureListener(this);
    }

    /** Que se vea el cuadro de ese momento, en segundos. Se llama en cada paso de la pantalla. */
    void show(float t) {
        want = t;
        if (!ready || busy) return;
        busy = true;
        gl.post(new Runnable() { public void run() { try { if (codec != null) turn(Math.round(want * 1e6)); } catch (Throwable e) { Guard.log("Llegada: " + e); } busy = false; } });
    }

    /** Para el registro. */
    String report() { return drawn + " cuadros, " + lost + " perdidos, el mayor hueco " + gap + " ms, hasta el " + sentAt / 1000 + ", hace " + (SystemClock.uptimeMillis() - lastAt) + " ms"; }

    public void onSurfaceTextureAvailable(SurfaceTexture s, int width, int height) {
        surface = s; viewW = width; viewH = height;
        gl.post(new Runnable() { public void run() {
            try { open(); } catch (Throwable e) { Guard.log("Llegada: " + e); android.util.Log.i("StradaLlegada", "no abre: " + e); close(); tell(true); }
        }});
    }
    public void onSurfaceTextureSizeChanged(SurfaceTexture s, int width, int height) { viewW = width; viewH = height; }
    public boolean onSurfaceTextureDestroyed(final SurfaceTexture s) {
        surface = null; ready = false;
        gl.post(new Runnable() { public void run() { close(); s.release(); if (gone) thread.quitSafely(); } });
        return false;
    }
    public void onSurfaceTextureUpdated(SurfaceTexture s) { }
    /** Android quita la superficie después de esto: el hilo sigue hasta soltar lo de la pantalla (arriba). */
    @Override protected void onDetachedFromWindow() { gone = true; if (surface == null) thread.quitSafely(); super.onDetachedFromWindow(); }

    private void tell(final boolean failed) { post(new Runnable() { public void run() { listener.onReady(failed); } }); }

    // ── hilo de dibujo ──
    private EGLDisplay dpy = EGL14.EGL_NO_DISPLAY;
    private EGLContext ctx = EGL14.EGL_NO_CONTEXT;
    private EGLSurface win = EGL14.EGL_NO_SURFACE;
    private SurfaceTexture film;
    private Surface into;
    private MediaExtractor tape;
    private MediaCodec codec;
    private final MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    private final float[] fix = new float[16];
    private int uCrop, uFix, uPaint, next = -1;
    private long nextAt, began; private volatile long sentAt, lastAt;
    private boolean allIn, allOut;
    private volatile int drawn, lost; private volatile long gap;

    private void open() throws Exception {
        SurfaceTexture s = surface; if (s == null) return;
        began = SystemClock.uptimeMillis();
        dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] v = new int[2], n = new int[1]; EGL14.eglInitialize(dpy, v, 0, v, 1);
        EGLConfig[] cf = new EGLConfig[1];
        EGL14.eglChooseConfig(dpy, new int[]{EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE}, 0, cf, 0, 1, n, 0);
        if (n[0] == 0) throw new RuntimeException("sin configuración EGL");
        ctx = EGL14.eglCreateContext(dpy, cf[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        win = EGL14.eglCreateWindowSurface(dpy, cf[0], s, new int[]{EGL14.EGL_NONE}, 0);
        if (!EGL14.eglMakeCurrent(dpy, win, win, ctx)) throw new RuntimeException("eglMakeCurrent " + EGL14.eglGetError());
        EGL14.eglSwapInterval(dpy, 0);

        int p = GLES20.glCreateProgram();
        for (int i = 0; i < 2; i++) {
            int sh = GLES20.glCreateShader(i == 0 ? GLES20.GL_VERTEX_SHADER : GLES20.GL_FRAGMENT_SHADER);
            GLES20.glShaderSource(sh, i == 0 ? VERT : FRAG); GLES20.glCompileShader(sh); GLES20.glGetShaderiv(sh, GLES20.GL_COMPILE_STATUS, n, 0);
            if (n[0] == 0) throw new RuntimeException(GLES20.glGetShaderInfoLog(sh));
            GLES20.glAttachShader(p, sh); GLES20.glDeleteShader(sh);
        }
        GLES20.glBindAttribLocation(p, 0, "aPos"); GLES20.glLinkProgram(p); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, n, 0);
        if (n[0] == 0) throw new RuntimeException(GLES20.glGetProgramInfoLog(p));
        GLES20.glUseProgram(p); uCrop = GLES20.glGetUniformLocation(p, "uCrop"); uFix = GLES20.glGetUniformLocation(p, "uFix"); uPaint = GLES20.glGetUniformLocation(p, "uPaint");
        FloatBuffer q = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer(); q.put(new float[]{-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
        GLES20.glGenBuffers(1, n, 0); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, n[0]); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, 32, q, GLES20.GL_STATIC_DRAW);      // en la tarjeta: aquí la memoria se recogería a media película
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, 0); GLES20.glEnableVertexAttribArray(0);

        int[] t = new int[1]; GLES20.glGenTextures(1, t, 0); GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, t[0]);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR); GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE); GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
        film = new SurfaceTexture(t[0]);
        film.setOnFrameAvailableListener(new SurfaceTexture.OnFrameAvailableListener() { public void onFrameAvailable(SurfaceTexture f) { try { if (f == film) arrived(); } catch (Throwable e) { Guard.log("Llegada: " + e); } } }, gl);
        into = new Surface(film);

        tape = new MediaExtractor();
        AssetFileDescriptor d = getContext().getAssets().openFd(reel.film);
        try { tape.setDataSource(d.getFileDescriptor(), d.getStartOffset(), d.getLength()); } finally { d.close(); }
        MediaFormat f = tape.getTrackFormat(0); tape.selectTrack(0);
        codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME)); codec.configure(f, into, null, 0); codec.start();
        for (long until = SystemClock.uptimeMillis() + (patient ? 60000 : 6000); next < 0; ) { feed(); take(10000); if (SystemClock.uptimeMillis() > until) throw new RuntimeException("el decodificador no entrega"); }
        turn(0);                                                     // el primer cuadro; cuando llega, está lista
    }

    private void feed() {
        while (!allIn) {
            int i = codec.dequeueInputBuffer(0); if (i < 0) return;
            int n = tape.readSampleData(codec.getInputBuffer(i), 0);
            if (n < 0) { allIn = true; codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); }
            else { codec.queueInputBuffer(i, 0, n, tape.getSampleTime(), 0); tape.advance(); }
        }
    }

    /** Recibe el siguiente cuadro ya decodificado, si hay. */
    private boolean take(long wait) {
        while (next < 0 && !allOut) {
            int i = codec.dequeueOutputBuffer(info, wait);
            if (i == MediaCodec.INFO_TRY_AGAIN_LATER) return false;
            if (i < 0) continue;
            if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) allOut = true;
            if (info.size == 0 && allOut) { codec.releaseOutputBuffer(i, false); return false; }
            next = i; nextAt = info.presentationTimeUs;
        }
        return next >= 0;
    }

    /** Manda a la pantalla el cuadro de ese momento; los que ya pasaron se saltan. */
    private void turn(long us) {
        int due = -1;
        feed();
        while (take(0) && nextAt <= us + 4000) {
            if (due >= 0) { codec.releaseOutputBuffer(due, false); lost++; }
            due = next; sentAt = nextAt; next = -1;
        }
        if (due >= 0) codec.releaseOutputBuffer(due, true);
        feed();
    }

    private void arrived() {
        if (win == EGL14.EGL_NO_SURFACE) return;
        film.updateTexImage(); film.getTransformMatrix(fix);
        int[] w = {viewW}, h = {viewH}; EGL14.eglQuerySurface(dpy, win, EGL14.EGL_WIDTH, w, 0); EGL14.eglQuerySurface(dpy, win, EGL14.EGL_HEIGHT, h, 0);
        // la película mide 1920 x 720. Más angosta la pantalla: se recorta a los lados, como si la cámara tuviera ese lienzo; más ancha: arriba y abajo
        float wide = 720f * w[0] / Math.max(1, h[0]), tall = 1; if (wide > 1920) { tall = 1920 / wide; wide = 1920; }
        GLES20.glViewport(0, 0, w[0], h[0]);
        GLES20.glUniform4f(uCrop, (960 - wide / 2) * (1 - reel.home(sentAt)) / 1920, (1 - tall) / 2, wide / 1920, tall);
        GLES20.glUniformMatrix4fv(uFix, 1, false, fix, 0);
        GLES20.glUniform3f(uPaint, (color[0] - BASE[0]) * REACH, (color[1] - BASE[1]) * REACH, (color[2] - BASE[2]) * REACH);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
        long now = SystemClock.uptimeMillis();
        if (!ready) {                                                // sin mostrarlo: todavía se ve el inicio
            GLES20.glFinish(); ready = true;
            android.util.Log.i("StradaLlegada", reel.film + " lista en " + (now - began) + " ms, " + codec.getName());
            tell(false);
            return;
        }
        EGL14.eglSwapBuffers(dpy, win);
        drawn++; if (lastAt != 0) gap = Math.max(gap, now - lastAt); lastAt = now;
    }

    private void close() {
        ready = false; next = -1;
        if (codec != null) { try { codec.stop(); } catch (Throwable ignored) { } codec.release(); codec = null; }
        if (tape != null) { tape.release(); tape = null; }
        if (into != null) { into.release(); into = null; }
        if (film != null) { film.release(); film = null; }
        if (dpy == EGL14.EGL_NO_DISPLAY) return;
        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        if (win != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(dpy, win);
        if (ctx != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(dpy, ctx);
        EGL14.eglReleaseThread();
        dpy = EGL14.EGL_NO_DISPLAY; ctx = EGL14.EGL_NO_CONTEXT; win = EGL14.EGL_NO_SURFACE;
    }
}
