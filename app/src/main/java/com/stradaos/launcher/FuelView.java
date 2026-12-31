package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

import java.util.List;

/** La ruta como una línea: hasta dónde llega la gasolina y dónde cargar (ver {@link FuelPlan}). Lienzo de 960 × 132. */
final class FuelView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path q = new Path();
    private final Typeface regular = Typeface.create("sans-serif", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final FuelPlan f;
    private final List<FuelPlan.Station> all;
    private final int ink, soft, base;
    private final float u;
    private long from;
    static final int AMBER = 0xFFFFB02E;

    FuelView(Context c, float u, FuelPlan f, List<FuelPlan.Station> all, int ink, int soft, int base) { super(c); this.u = u; this.f = f; this.all = all; this.ink = ink; this.soft = soft; this.base = base; }

    private static float ease(float v) { v = Math.max(0, Math.min(1, v)); return 1 - (1 - v) * (1 - v) * (1 - v); }
    private float x(double km) { return 30 + 890 * (float) Math.max(0, Math.min(1, km / f.route)); }

    private void text(Canvas c, String s, float x, float y, int color, Typeface t, float a, Paint.Align al) { p.setTypeface(t); p.setTextSize(20); p.setTextAlign(al); p.setColor(Floating.alpha(color, a)); c.drawText(s, x, y, p); }

    /** Un surtidor, de unos 24 de alto. */
    private void pump(Canvas c, float x, float y, float k, int color) {
        c.save(); c.translate(x, y); c.scale(k, k); p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        q.rewind(); q.moveTo(-7, 9); q.lineTo(-7, -7); q.lineTo(2, -7); q.lineTo(2, 9); q.moveTo(-9, 9); q.lineTo(4, 9); q.moveTo(-4.5f, -3.5f); q.lineTo(-0.5f, -3.5f);
        q.moveTo(2, 0); q.lineTo(5, 0); q.lineTo(5, 5); q.quadTo(5, 7, 7, 7); q.quadTo(9, 7, 9, 5); q.lineTo(9, -3); q.lineTo(6, -6);
        c.drawPath(q, p); p.setStyle(Paint.Style.FILL); c.restore();
    }

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        if (from == 0) from = now;
        float t = now - from, grow = ease(t / 1300), y = 62;
        c.save(); c.scale(u, u);
        float end = x(f.range), lx = x(f.route);
        boolean amber = f.range < f.route;
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(12);
        p.setColor(Floating.alpha(ink, 0.18f));
        for (float x = end + 24; x < lx; x += 22) c.drawCircle(x, y, 5.5f, p);
        float to = 30 + (end - 30) * grow;
        p.setColor(0xFF000000);                       // la transparencia de antes también afecta al degradado
        p.setShader(new LinearGradient(30, 0, end, 0, new int[]{ink, ink, amber ? AMBER : ink}, new float[]{0, 0.66f, 1}, Shader.TileMode.CLAMP));
        c.drawLine(30, y, Math.max(31, to), y, p); p.setShader(null);
        if (all != null) for (FuelPlan.Station s : all) {
            if (s == f.stop || f.stop != null && Math.abs(x(s.at) - x(f.stop.at)) < 54 || s.at > f.range) continue;
            p.setColor(FlowView.mix(base, ink, 0.28f)); c.drawCircle(x(s.at), y, 17, p); pump(c, x(s.at), y, 0.9f, ink);
        }
        p.setColor(0xFFFE3211); c.drawCircle(30, y, 11, p);
        p.setColor(FlowView.mix(base, ink, 0.28f)); c.drawCircle(lx, y, 20, p);
        p.setColor(ink); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.4f); q.rewind(); q.moveTo(lx - 5, y + 10); q.lineTo(lx - 5, y - 9); q.lineTo(lx + 8, y - 9); q.lineTo(lx + 5, y - 4); q.lineTo(lx + 8, y + 1); q.lineTo(lx - 5, y + 1); c.drawPath(q, p); p.setStyle(Paint.Style.FILL);
        text(c, I18n.t("Ahora"), 18, y + 56, soft, regular, 1, Paint.Align.LEFT);
        if (f.stop != null) {
            float x = x(f.stop.at), a = ease((t - 700) / 500);
            p.setColor(Floating.alpha(ink, a)); c.drawCircle(x, y, 28 * (0.7f + 0.3f * a), p); pump(c, x, y, 1.5f * a, base | 0xFF000000);
            boolean near = lx - x < 110;
            text(c, TripsPanel.dist(f.stop.at), x, y + 60, ink, medium, a, Paint.Align.CENTER);
            if (!near) text(c, TripsPanel.dist(f.route), 942, y + 56, soft, regular, 1, Paint.Align.RIGHT);
        } else text(c, TripsPanel.dist(f.route), 942, y + 56, soft, regular, 1, Paint.Align.RIGHT);
        if (amber) { String s = I18n.t("Se acaba a los") + " " + TripsPanel.dist(f.range); p.setTextSize(20); p.setTypeface(medium); float w = p.measureText(s); text(c, s, Math.max(20 + w / 2, Math.min(942 - w / 2, end)), 20, AMBER, medium, ease((t - 900) / 500), Paint.Align.CENTER); }
        c.restore();
        if (t < 1500) postInvalidateOnAnimation();
    }
}
