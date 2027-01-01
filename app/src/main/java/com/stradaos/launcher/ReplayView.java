package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/**
 * Volver a ver un recorrido (ver {@link Track}): el camino se dibuja solo sobre el mapa descargado, del color de lo que movía el
 * carro. Abajo, la velocidad en el tiempo: se arrastra para saltar. Se abre a mano, desde el resumen o la lista de Viajes.
 */
final class ReplayView extends View {
    interface Host { void close(); }

    private static final int BASE = 0xFF14161B, INK = 0xFFF4F6FA, SOFT = 0xFF98A2B2, GREY = 0xFF6F7886, N = 640;
    private static final float YB = 664, HH = 88;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final RectF r = new RectF();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), regular = Typeface.create("sans-serif", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Track.Points t;
    private final OfflineMap file;
    private final Trips.Sum sum;
    private final double[] share;
    private final String title, when, from, to, bestText;
    private final int[] best;
    private final java.text.DateFormat hm;
    private final Host host;
    private final float[] v = new float[N + 1];
    private final byte[] st = new byte[N + 1];
    private final float dur, play;
    private float top, scale = 1;
    private float u = 1, W = 1920, x0, x1, pos, fin;
    private float[] px, py;
    private Bitmap map, road;
    private Canvas roadC;
    private float drawn = -1, dir;
    private boolean playing = true, drag;
    private long last, opened;
    private volatile boolean gone;

    ReplayView(Context c, OfflineMap file, Track.Points t, Trips.Sum sum, String title, String when, String from, String to, java.text.DateFormat hm, Host host) {
        super(c);
        this.t = t; this.file = file; this.sum = sum; this.title = title; this.when = when; this.from = from; this.to = to; this.hm = hm; this.host = host;
        share = sum.share();
        dur = t.ds[t.n - 1] - t.ds[0];
        play = Math.max(9000, Math.min(20000, dur / 10 * 8));       // 20 minutos o más: 20 s
        for (int i = 0; i <= N; i++) {
            float k = Track.at(t, t.ds[0] + dur * i / N); int a = (int) k, b = Math.min(t.n - 1, a + 1);
            boolean gap = t.ds[b] - t.ds[a] > 300 && t.km[b] - t.km[a] < 0.05;       // detenido: no se guardan puntos
            boolean lost = lost(t, a, b);
            v[i] = gap ? 0 : lost ? (float) ((t.km[b] - t.km[a]) / (t.ds[b] - t.ds[a]) * 36000) : t.kmh[a] + (t.kmh[b] - t.kmh[a]) * (k - a);
            if (v[i] < 2) v[i] = 0;
            st[i] = v[i] == 0 ? Flow.STOPPED : lost ? Flow.UNKNOWN : t.st[a];
            top = Math.max(top, v[i]);
        }
        best = Track.best(t);
        bestText = best == null ? "" : TripsPanel.dist(t.km[best[1]] - t.km[best[0]]) + " " + I18n.t("con batería");
        setContentDescription(title);
        setClickable(true);
    }

    /** Sin GPS más de medio minuto pero andando: se sabe el promedio, no el camino ni qué movía el carro. */
    private static boolean lost(Track.Points t, int a, int b) { return t.ds[b] - t.ds[a] > 300 && t.km[b] - t.km[a] >= 0.05; }

    private static int tint(int s) { return s == Flow.BATTERY ? FlowView.BLUE : s == Flow.HYBRID || s == Flow.ENGINE || s == Flow.ENGINE_CHARGE ? FlowView.AMBER : s == Flow.CHARGING ? FlowView.GREEN : GREY; }
    private static String name(int s) { return I18n.t(s == Flow.BATTERY ? "Batería" : s == Flow.HYBRID ? "Motor y batería" : s == Flow.ENGINE ? "Motor" : s == Flow.ENGINE_CHARGE ? "El motor mueve y carga" : s == Flow.CHARGING ? "Frenar carga la batería" : s == Flow.UNKNOWN ? "Sin señal GPS" : s == Flow.COAST ? "Sin acelerar" : s == Flow.MOVING ? "Va andando" : "Detenido"); }
    private static float ramp(float v, float a, float b) { v = Math.max(0, Math.min(1, (v - a) / (b - a))); return v * v * (3 - 2 * v); }
    private static double mx(double lo) { return (lo + 180) / 360; }
    private static double my(double la) { double s = Math.sin(Math.toRadians(la)); return 0.5 - Math.log((1 + s) / (1 - s)) / (4 * Math.PI); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        u = h / 720f; W = w / u; x0 = 150; x1 = W - 140;
        double a = 9, b = -9, c = 9, d = -9;
        for (int i = 0; i < t.n; i++) { double x = mx(t.lo[i]), y = my(t.la[i]); a = Math.min(a, x); b = Math.max(b, x); c = Math.min(c, y); d = Math.max(d, y); }
        // el recorrido cabe entre los textos de la izquierda y la gráfica de abajo
        float l = Math.min(600, W * 0.34f), rw = W - l - 170, rh = 400;
        final double k = Math.min(Math.min(rw / Math.max(1e-9, b - a), rh / Math.max(1e-9, d - c)), 256 * 65536.0);       // px de lienzo por mundo; no más cerca que zoom 16
        final double ox = l + 40 + rw / 2 - (a + b) / 2 * k, oy = 300 - (c + d) / 2 * k;
        px = new float[t.n]; py = new float[t.n];
        for (int i = 0; i < t.n; i++) { px[i] = (float) (mx(t.lo[i]) * k + ox); py[i] = (float) (my(t.la[i]) * k + oy); }
        road = Bitmap.createBitmap(Math.max(1, w), Math.max(1, Math.round(560 * u)), Bitmap.Config.ARGB_8888);
        roadC = new Canvas(road); roadC.scale(u, u); drawn = -1;
        map = null;
        if (file != null) draw(w, Math.round(560 * u), k * u, ox * u, oy * u);
    }

    /** El mapa del recorrido, por partes y aparte: la pantalla no espera. */
    private void draw(final int w, final int h, final double k, final double ox, final double oy) {
        final Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
        out.eraseColor(BASE);
        map = out;
        new Thread(new Runnable() { public void run() {
            int z = Math.max(1, Math.min(16, (int) Math.floor(Math.log(k / 256) / Math.log(2))));
            double n = 1L << z, size = k / n;
            Canvas c = new Canvas(out);
            Paint q = new Paint(Paint.FILTER_BITMAP_FLAG);
            Matrix m = new Matrix();
            int tx0 = (int) Math.floor(-ox / size), tx1 = (int) Math.floor((w - ox) / size), ty0 = (int) Math.floor(-oy / size), ty1 = (int) Math.floor((h - oy) / size), px = (int) Math.min(512, Math.ceil(size));
            for (int y = ty0; y <= ty1; y++) for (int x = tx0; x <= tx1; x++) {
                if (gone || map != out) return;
                if (x < 0 || y < 0 || x >= n || y >= n) continue;
                try {
                    Bitmap b = file.render(z, x, y, px, false, 1);
                    if (b == null) continue;
                    m.setScale((float) (size / px), (float) (size / px)); m.postTranslate((float) (ox + x * size), (float) (oy + y * size));
                    synchronized (out) { c.drawBitmap(b, m, q); }
                    b.recycle();
                    postInvalidate();
                } catch (Throwable e) { /* fuera del mapa descargado */ }
            }
        }}, "StradaReplay").start();
    }

    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); gone = true; }

    private float text(Canvas c, String s, float x, float y, float size, int color, Typeface f, float a, Paint.Align al) {
        p.setTypeface(f); p.setTextSize(size); p.setTextAlign(al); p.setColor(Floating.alpha(color, a));
        c.drawText(s, x, y, p);
        return p.measureText(s);
    }

    private void fade(Canvas c, float l, float t, float rr, float b, boolean side, float... a) {
        int[] q = new int[a.length];
        for (int i = 0; i < a.length; i++) q[i] = Floating.alpha(BASE, a[i]);
        p.setColor(0xFF000000); p.setShader(new LinearGradient(l, t, side ? rr : l, side ? t : b, q, null, Shader.TileMode.CLAMP)); c.drawRect(l, t, rr, b, p); p.setShader(null);
    }

    /** El camino ya andado se pinta una vez en su propia imagen; al volver atrás se empieza de nuevo. */
    private void path(float k) {
        if (k < drawn || drawn < 0) {
            road.eraseColor(0);
            Path q = new Path();
            for (int i = 0; i < t.n; i++) if (i == 0) q.moveTo(px[0], py[0]); else q.lineTo(px[i], py[i]);
            p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(15); p.setColor(0xCC0A0C10); roadC.drawPath(q, p);
            p.setStrokeWidth(6); p.setColor(0x8098A2B2); roadC.drawPath(q, p);
            drawn = 0;
        }
        p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(9);
        while (drawn < k) {
            int a = (int) drawn; float e = Math.min(k, a + 1), f = drawn - a, g = e - a;
            if (a + 1 >= t.n) break;
            int s = t.st[a] == Flow.STOPPED ? t.st[a + 1] : t.st[a];
            if (tint(s) != GREY && !lost(t, a, a + 1)) { p.setColor(tint(s)); roadC.drawLine(px[a] + (px[a + 1] - px[a]) * f, py[a] + (py[a + 1] - py[a]) * f, px[a] + (px[a + 1] - px[a]) * g, py[a] + (py[a + 1] - py[a]) * g, p); }
            drawn = e;
        }
        p.setStyle(Paint.Style.FILL);
    }

    @Override protected void onDraw(Canvas c) {
        if (px == null) return;
        long now = SystemClock.uptimeMillis();
        float dt = last == 0 ? 0 : Math.min(60, now - last);
        last = now;
        if (opened == 0) opened = now;
        float in = ramp(now - opened, 0, 450);
        if (playing && !drag && now - opened > 700) pos = Math.min(1, pos + dt / play);
        if (pos >= 1) playing = false;
        fin = Math.max(0, Math.min(1, fin + (pos >= 1 && !drag ? dt : -dt) / 700));
        float k = Track.at(t, t.ds[0] + dur * pos); int a = Math.min(t.n - 2, (int) k); float f = Math.min(1, k - a);
        int i = Math.round(pos * N), s = st[i], col = tint(s);
        path(k);

        c.drawColor(Floating.alpha(BASE, in));
        if (map != null) { p.setAlpha(Math.round(255 * in)); synchronized (map) { c.drawBitmap(map, 0, 0, p); } }
        c.save(); c.scale(u, u);
        p.setColor(Floating.alpha(BASE, 0.30f)); c.drawRect(0, 0, W, 560, p);
        fade(c, 0, 0, 640, 720, true, 1, 0.94f, 0); fade(c, 0, 430, W, 562, false, 0, 1); fade(c, 0, 0, W, 110, false, 0.95f, 0);
        p.setColor(BASE); c.drawRect(0, 560, W, 720, p);
        c.restore();
        p.setColor(0xFF000000); p.setAlpha(Math.round(255 * in)); c.drawBitmap(road, 0, 0, p); p.setAlpha(255);
        c.save(); c.scale(u, u);
        p.setColor(INK); c.drawCircle(px[0], py[0], 8, p); c.drawCircle(px[t.n - 1], py[t.n - 1], 8, p);
        p.setShadowLayer(8, 0, 0, BASE);
        if (from.length() > 0) text(c, from, px[0] + 18, py[0] + 30, 20, INK, medium, 1, Paint.Align.LEFT);
        if (to.length() > 0) text(c, to, px[t.n - 1] + 18, py[t.n - 1] - 14, 20, INK, medium, 1, Paint.Align.LEFT);
        if (best != null && k > best[1]) {
            int m = (best[0] + best[1]) / 2; float q = ramp(k - best[1], 0, t.n * 0.02f + 1);
            boolean left = px[m] > W - 420;
            text(c, I18n.t("Tramo más largo"), px[m] + (left ? -22 : 22), py[m] - 22, 17, SOFT, regular, q, left ? Paint.Align.RIGHT : Paint.Align.LEFT);
            text(c, bestText, px[m] + (left ? -22 : 22), py[m] + 3, 21, FlowView.mix(FlowView.BLUE, 0xFFFFFFFF, 0.4f), medium, q, left ? Paint.Align.RIGHT : Paint.Align.LEFT);
        }
        p.clearShadowLayer();
        float cx = px[a] + (px[a + 1] - px[a]) * f, cy = py[a] + (py[a + 1] - py[a]) * f;
        int j = Math.max(0, a - 2), g = Math.min(t.n - 1, a + 3);
        if (Math.hypot(px[g] - px[j], py[g] - py[j]) > 2) dir = (float) Math.toDegrees(Math.atan2(px[g] - px[j], py[j] - py[g]));
        p.setColor(Floating.alpha(col, 0.28f)); c.drawCircle(cx, cy, 30, p);
        c.save(); c.translate(cx, cy); c.rotate(dir);
        Path w = new Path(); w.moveTo(0, -19); w.lineTo(13, 14); w.lineTo(0, 7); w.lineTo(-13, 14); w.close();
        p.setColor(0xFFFFFFFF); c.drawPath(w, p); c.restore();

        // izquierda: ese momento y, al terminar, todo el recorrido
        text(c, title, 42, 66, 34, INK, regular, in, Paint.Align.LEFT); text(c, when, 42, 98, 20, SOFT, regular, in, Paint.Align.LEFT);
        float m = 1 - fin;
        if (m > 0.01f) {
            text(c, I18n.integer(Math.round(Units.to("km/h", v[i]))), 36, 290, 148, INK, light, m, Paint.Align.LEFT); text(c, Units.unit("km/h"), 42, 324, 28, SOFT, regular, m, Paint.Align.LEFT);
            p.setColor(Floating.alpha(col, m)); c.drawCircle(50, 374, 7, p);
            text(c, name(s), 70, 383, 27, FlowView.mix(col, 0xFFFFFFFF, 0.45f), medium, m, Paint.Align.LEFT);
            double way = t.km[t.n - 1] <= 0 ? 0 : (t.km[a] + (t.km[a + 1] - t.km[a]) * f) / t.km[t.n - 1] * sum.km;       // en la distancia del carro, no en la del GPS
            text(c, TripsPanel.dist(way), 42, 450, 28, INK, medium, m, Paint.Align.LEFT); text(c, I18n.t("Hasta aquí"), 42, 476, 19, SOFT, regular, m, Paint.Align.LEFT);
        }
        if (fin > 0.01f) {
            String all = TripsPanel.dist(sum.km); int sp = all.lastIndexOf(' ');
            float q = text(c, all.substring(0, sp), 38, 236, 104, INK, light, fin, Paint.Align.LEFT); text(c, all.substring(sp + 1), 50 + q, 236, 30, SOFT, regular, fin, Paint.Align.LEFT);
            text(c, TripsPanel.time(sum.sec) + "  ·  " + TripsPanel.avg(sum), 42, 276, 23, SOFT, regular, fin, Paint.Align.LEFT);
            if (share != null) {
                int[] pc = ArrivalView.percents(share), cc = {FlowView.BLUE, FlowView.AMBER, FlowView.GREEN}; String[] nm = {"Batería", "Motor", "Cargando"};
                for (int b = 0; b < 3; b++) { float y = 346 + b * 50; p.setColor(Floating.alpha(cc[b], fin)); c.drawCircle(50, y - 10, 7, p); text(c, pc[b] + "%", 72, y, 31, INK, medium, fin, Paint.Align.LEFT); text(c, I18n.t(nm[b]), 150, y, 23, SOFT, regular, fin, Paint.Align.LEFT); }
            }
        }
        // abajo: la velocidad, con los mismos colores
        float hv = Math.max(30, top);
        for (int b = 0; b < N; b++) {
            float l = Math.round(x0 + (x1 - x0) * b / N), e = Math.round(x0 + (x1 - x0) * (b + 1) / N), y = YB - 3 - HH * v[b] / hv; boolean on = b <= i;
            p.setColor(Floating.alpha(on ? tint(st[b]) : SOFT, (on ? 0.34f : 0.13f) * in)); c.drawRect(l, y, e, YB, p);
            p.setColor(Floating.alpha(on ? tint(st[b]) : SOFT, (on ? 1 : 0.4f) * in)); c.drawRect(l, y - 1.5f, e, y + 2, p);
        }
        float hx = x0 + (x1 - x0) * pos;
        p.setColor(0xFFFFFFFF); c.drawRect(hx - 1.5f, YB - HH - 14, hx + 1.5f, YB + 2, p); c.drawCircle(hx, YB - HH - 14, drag ? 12 : 8, p);
        text(c, clock(pos), Math.max(x0 + 40, Math.min(x1 - 40, hx)), YB + 34, 20, INK, medium, in, Paint.Align.CENTER);
        if (pos > 0.1f) text(c, clock(0), x0, YB + 34, 18, SOFT, regular, in, Paint.Align.LEFT);
        if (pos < 0.9f) text(c, clock(1), x1, YB + 34, 18, SOFT, regular, in, Paint.Align.RIGHT);
        text(c, I18n.t("Máxima"), x1 + 26, YB - 60, 18, SOFT, regular, in, Paint.Align.LEFT); text(c, I18n.integer(Math.round(Units.to("km/h", top))) + " " + Units.unit("km/h"), x1 + 26, YB - 34, 20, INK, medium, in, Paint.Align.LEFT);
        p.setColor(INK); c.drawCircle(84, YB - 44, 34, p); p.setColor(BASE);
        if (playing) { c.drawRect(73, YB - 58, 81, YB - 30, p); c.drawRect(87, YB - 58, 95, YB - 30, p); }
        else { Path q = new Path(); q.moveTo(75, YB - 60); q.lineTo(75, YB - 28); q.lineTo(100, YB - 44); q.close(); c.drawPath(q, p); }
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.2f); p.setStrokeCap(Paint.Cap.ROUND); p.setColor(INK);
        c.drawLine(W - 66, 38, W - 42, 62, p); c.drawLine(W - 42, 38, W - 66, 62, p); p.setStyle(Paint.Style.FILL);
        c.restore();
        if (playing || drag || in < 1 || fin > 0 && fin < 1 || fin == 0 && pos >= 1) postInvalidateOnAnimation(); else last = 0;
    }

    private String clock(float q) { return hm.format(new java.util.Date(t.t0 + (long) ((t.ds[0] + dur * q) * 100))); }

    /** Para las capturas: quieto en ese punto (0 a 1). */
    void hold(float q) { pos = q; playing = false; last = 0; invalidate(); }

    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX() / u, y = e.getY() / u;
        int k = e.getActionMasked();
        if (k == MotionEvent.ACTION_DOWN) { drag = y > YB - HH - 50 && x > x0 - 20; if (drag) seek(x); return true; }
        if (k == MotionEvent.ACTION_MOVE && drag) { seek(x); return true; }
        if (k == MotionEvent.ACTION_CANCEL) { drag = false; return true; }
        if (k == MotionEvent.ACTION_UP) {
            if (drag) { drag = false; last = 0; invalidate(); return true; }
            if (x > W - 120 && y < 110) { host.close(); return true; }
            if (x < 140 && y > YB - 110) { if (pos >= 1) pos = 0; playing = !playing; last = 0; invalidate(); }
        }
        return true;
    }

    private void seek(float x) { pos = Math.max(0, Math.min(1, (x - x0) / (x1 - x0))); fin = 0; invalidate(); }
}
