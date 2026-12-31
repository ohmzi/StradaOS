package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;

/**
 * Piezas del inicio «Todo sobre el mapa»: el mapa va de borde a borde y encima flotan, sin cuadros, el carro a la izquierda y
 * la música a la derecha. Aquí están el velo que hace legibles los textos, las barras de la música y la fuente de sonido
 * de las pantallas Microntek. Lo arma Main.buildFloat.
 */
final class Floating {
    private Floating() { }

    /** Una bienvenida al encender: la del logo ({@link Welcome}) o la del carro ({@link CarWelcome}). */
    interface Greeting { void skip(); long remaining(); }

    static int alpha(int c, float a) { return (c & 0x00FFFFFF) | Math.round(255 * Math.max(0, Math.min(1, a))) << 24; }

    /** Sombras suaves del color del fondo: arriba, abajo y detrás del carro (left) o de la música. No recibe toques. */
    static final class Veil extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int base;
        private final boolean left;
        private int glow;
        private Shader top, bottom, side, tint;

        Veil(Context c, int base, boolean left) { super(c); this.base = base; this.left = left; }

        /** Resplandor del color de la carátula (0 = ninguno). */
        void glow(int color) { if (color != glow) { glow = color; tint = null; invalidate(); } }

        private Shader round(float x, float y, float rx, float ry, int color, float a) {
            RadialGradient g = new RadialGradient(0, 0, 1, new int[]{alpha(color, a), alpha(color, a * 0.86f), alpha(color, a * 0.34f), alpha(color, 0)}, new float[]{0, 0.45f, 0.75f, 1}, Shader.TileMode.CLAMP);
            Matrix m = new Matrix(); m.setScale(rx, ry); m.postTranslate(x, y); g.setLocalMatrix(m);
            return g;
        }

        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { top = null; }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), u = h / 720f;
            if (top == null) {
                top = new LinearGradient(0, 0, 0, 170 * u, new int[]{alpha(base, 0.96f), alpha(base, 0.62f), alpha(base, 0)}, null, Shader.TileMode.CLAMP);
                bottom = new LinearGradient(0, h - 190 * u, 0, h, new int[]{alpha(base, 0), alpha(base, 0.74f), alpha(base, 0.97f)}, null, Shader.TileMode.CLAMP);
                side = left ? round(250 * u, 380 * u, 540 * u, 540 * u, base, 0.95f) : round(w - 220 * u, 370 * u, 500 * u, 530 * u, base, 0.95f);
                tint = null;
            }
            p.setColor(0xFF000000);
            if (left) {
                p.setShader(top); c.drawRect(0, 0, w, 170 * u, p);
                p.setShader(bottom); c.drawRect(0, h - 190 * u, w, h, p);
                p.setShader(side); c.drawRect(0, 0, 800 * u, h, p);
            } else {
                p.setShader(side); c.drawRect(w - 730 * u, 0, w, h, p);
                if (glow != 0) {
                    if (tint == null) tint = round(w - 226 * u, 270 * u, 420 * u, 360 * u, glow, 0.24f);
                    p.setShader(tint); c.drawRect(w - 650 * u, 0, w, 640 * u, p);
                }
            }
            p.setShader(null);
        }
    }

    /** Barras que se mueven mientras suena algo. Son un adorno: no miden el sonido. */
    static final class Wave extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final float[] v = new float[24];
        private boolean on;
        private float t;
        private long last;

        Wave(Context c, int color) { super(c); p.setColor(color); }

        void set(boolean playing, int color) {
            p.setColor(color);
            if (playing != on) { on = playing; last = 0; invalidate(); }
        }

        @Override protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            float dt = last == 0 ? 16 : Math.min(100, now - last), w = getWidth() / (float) v.length, h = getHeight(), move = 0;
            last = now;
            t += on ? dt / 1000 : 0;
            for (int i = 0; i < v.length; i++) {
                float goal = on ? 0.20f + 0.76f * (float) Math.abs(Math.sin(t * (2.1 + i * 0.37) + i * 1.7) * Math.sin(t * 3.1 + i)) : 0.10f;
                float d = (goal - v[i]) * (1 - (float) Math.exp(-dt / 110));
                v[i] += d; move += Math.abs(d);
                float b = Math.max(w * 0.5f, v[i] * h);
                r.set(i * w + w * 0.25f, (h - b) / 2, i * w + w * 0.75f, (h + b) / 2);
                c.drawRoundRect(r, w * 0.25f, w * 0.25f, p);
            }
            if (on || move > 0.01f) postInvalidateDelayed(45);
        }
    }

    /**
     * Suena algo pero quien lo toca no dice qué: en vez de un nombre inventado, tres cintas de luz que ondean y cambian de color
     * despacio. Al pausar se aquietan.
     */
    static final class Ribbon extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path q = new android.graphics.Path();
        private boolean on;
        private float t, amp = 0.15f;
        private long last;
        int tone = 0xFF8FA6C8;

        Ribbon(Context c) { super(c); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); }

        void play(boolean v) { if (v != on) { on = v; last = 0; invalidate(); } }

        private int hue(float h) { return Color.HSVToColor(new float[]{((h % 360) + 360) % 360, Main.LIGHT ? 0.72f : 0.55f, Main.LIGHT ? 0.80f : 1f}); }

        @Override protected void onDraw(Canvas c) {
            long now = SystemClock.uptimeMillis();
            float dt = last == 0 ? 16 : Math.min(100, now - last), w = getWidth(), h = getHeight(), k = h / 240f;
            last = now;
            t += dt / 1000 * (0.25f + amp * 0.75f);
            amp += ((on ? 1 : 0.12f) - amp) * (1 - (float) Math.exp(-dt / 500));
            float base = 205 + 60 * (float) Math.sin(t * 0.10f);                 // del azul al violeta y vuelta
            tone = hue(base);
            for (int i = 0; i < 3; i++) {
                int a = hue(base + i * 34), b = hue(base + i * 34 + 46);
                for (int pass = 0; pass < 2; pass++) {
                    p.setStrokeWidth((pass == 0 ? 15 - i * 3 : 4.2f - i * 0.8f) * k);
                    float s = pass == 0 ? 0.20f : 0.95f - i * 0.2f;
                    p.setShader(new LinearGradient(0, 0, w, 0, new int[]{alpha(a, 0), alpha(a, s), alpha(b, s), alpha(b, 0)}, new float[]{0, 0.22f, 0.78f, 1}, Shader.TileMode.CLAMP));
                    q.rewind();
                    for (int j = 0; j <= 48; j++) {
                        float x = j / 48f, env = (float) Math.sin(Math.PI * x);
                        float y = (float) (Math.sin(x * (5.2 + i * 1.3) + t * (1.5 + i * 0.35) + i * 1.9) * 0.62 + Math.sin(x * (11 + i * 2) - t * (2.3 - i * 0.3)) * 0.26 + Math.sin(t * 2.9 + i) * 0.12);
                        float yy = h / 2 + y * env * env * amp * h * (0.40f - i * 0.05f);
                        if (j == 0) q.moveTo(0, yy); else q.lineTo(x * w, yy);
                    }
                    c.drawPath(q, p);
                }
            }
            if (on || amp > 0.14f) postInvalidateDelayed(33);
        }
    }

    /** Asiento con calefacción: aparece al encenderlo, con una a tres ondas que suben según el nivel. */
    static final class Seat extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path back = new android.graphics.Path(), wave = new android.graphics.Path();
        private final int ink;
        private final boolean flip;
        private int level;
        private float shown;

        Seat(Context c, int ink, boolean flip) {
            super(c); this.ink = ink; this.flip = flip;
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            back.moveTo(8, 7); back.cubicTo(6, 7, 5, 9, 5.6f, 11); back.lineTo(10.5f, 30); back.cubicTo(11, 32, 12.5f, 33, 14.5f, 33); back.lineTo(29, 33); back.cubicTo(32.5f, 33, 32.5f, 28, 29, 28);
            back.lineTo(18.5f, 28); back.cubicTo(16.6f, 28, 15.8f, 27, 15.3f, 25.2f); back.lineTo(11, 9.4f); back.cubicTo(10.6f, 7.8f, 9.6f, 7, 8, 7); back.close();
        }

        void set(int v) { if (v != level) { level = v; invalidate(); } }

        @Override protected void onDraw(Canvas c) {
            float goal = level > 0 ? 1 : 0;
            shown += (goal - shown) * 0.2f;
            if (Math.abs(goal - shown) < 0.01f) shown = goal;
            if (shown <= 0) return;
            float k = getHeight() / 40f, t = SystemClock.uptimeMillis() % 4000 / 4000f;
            c.save(); c.scale(k, k);
            if (flip) c.scale(-1, 1, 20, 20);
            p.setStrokeWidth(2.4f); p.setColor(alpha(ink, 0.92f * shown)); c.drawPath(back, p);
            for (int i = 0; i < 3; i++) {
                boolean lit = i < level;
                float x = 19 + i * 5.6f, d = (float) Math.sin((t * 2 - i * 0.18f) * Math.PI * 2);
                wave.rewind(); wave.moveTo(x, 23); wave.cubicTo(x - 3.4f - d, 19, x + 3.4f + d, 15, x, 10.5f);
                p.setColor(alpha(lit ? 0xFFFF7A2F : ink, (lit ? 0.80f + 0.20f * d : 0.20f) * shown)); c.drawPath(wave, p);
            }
            c.restore();
            if (level > 0 || shown > 0) postInvalidateDelayed(level > 0 && shown == 1 ? 60 : 16);
        }
    }

    /** El color que más se nota de una carátula, avivado; 0 sin carátula. */
    static int accent(Bitmap b) {
        if (b == null || b.isRecycled()) return 0;
        try {
            Bitmap q = Bitmap.createScaledBitmap(b, 12, 12, true);
            float[] hsv = new float[3];
            double x = 0, y = 0, n = 0, sat = 0;
            for (int i = 0; i < 12; i++) for (int j = 0; j < 12; j++) {
                Color.colorToHSV(q.getPixel(i, j), hsv);
                double k = hsv[1] * hsv[2];
                x += Math.cos(Math.toRadians(hsv[0])) * k; y += Math.sin(Math.toRadians(hsv[0])) * k; n += k; sat += hsv[1] * k;
            }
            if (q != b) q.recycle();
            if (n < 4) return 0xFFA9B4C6;           // en blanco y negro
            float hue = (float) ((Math.toDegrees(Math.atan2(y, x)) + 360) % 360);
            return Color.HSVToColor(new float[]{hue, (float) Math.min(0.75, Math.max(0.45, sat / n)), 1f});
        } catch (Throwable e) { return 0; }
    }

    private static Object car;
    private static java.lang.reflect.Method state;
    private static boolean tried;

    /**
     * Qué suena en una pantalla Microntek / HCT: «sys» = Android; otra cosa («fm», «line»…) = la radio u otra entrada, que
     * suenan por fuera de Android y {@code AudioManager} no las ve. Solo se consulta; "" si no se sabe. No llamar en el hilo principal.
     */
    static String channel() {
        try {
            if (!tried) {
                tried = true;
                Class<?> k = Class.forName("android.microntek.CarManager");
                state = k.getMethod("getStringState", String.class);
                car = k.newInstance();
            }
            Object v = state == null || car == null ? null : state.invoke(car, "av_channel");
            return v == null ? "" : v.toString().trim().toLowerCase(java.util.Locale.US);
        } catch (Throwable e) { state = null; return ""; }
    }

    /** ¿Es una fuente de música que suena por fuera de Android? Una llamada no cuenta. */
    static boolean outside(String ch) {
        return ch.length() > 0 && !ch.equals("sys") && !ch.equals("none") && !ch.equals("null") && !ch.contains("gsm") && !ch.contains("phone") && !ch.contains("call");
    }

    static boolean radio(String ch) { return ch.contains("fm") || ch.contains("radio") || ch.equals("am"); }
}
