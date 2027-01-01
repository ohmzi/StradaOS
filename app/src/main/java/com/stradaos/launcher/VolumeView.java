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

/**
 * El volumen, con el mismo aire que el aviso del clima ({@link ClimaView}): parlante, barra y número. Solo muestra, no se toca.
 * El fondo es opaco y llena la vista, porque a veces hay que tapar con ella el aviso de fábrica.
 */
final class VolumeView extends View {
    interface Host { void gone(); }

    static final float W = 760, H = 148;
    /** Cuánto se queda sin cambios (StradaOS Prueba la alarga para las capturas). */
    static long stay = 1800;
    private static final long IN = 180, OUT = 200;
    private static final int INK = 0xFFF4F6FA, SOFT = 0xFF8D96A5, TRACK = 0xFF2B313B, BLUE = 0xFF2F8FFF, ICE = 0xFF8FD0FF;

    private final Host host;
    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path cone = new Path();
    private final Shader bar = new LinearGradient(150, 0, 590, 0, BLUE, ICE, Shader.TileMode.CLAMP);
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private Shader fill;
    private int fillH;

    private int now = -1, max = 1;
    private boolean mute, closed;
    private float aPart = -1, aMute;
    private long bornAt, newsAt, last;
    /** El aviso de fábrica sigue abajo: no irse antes que él. */
    private boolean hold;
    /** Tapando: sale de una vez, sin aparecer de a poco, para que no se vea lo de abajo. */
    private final boolean cover;

    VolumeView(Context c, float unitPx, boolean cover, Host h) {
        super(c);
        u = unitPx; host = h; this.cover = cover;
        s.setStyle(Paint.Style.STROKE); s.setStrokeCap(Paint.Cap.ROUND); s.setStrokeJoin(Paint.Join.ROUND);
        cone.moveTo(-25, -9); cone.lineTo(-14, -9); cone.lineTo(0, -22); cone.lineTo(0, 22); cone.lineTo(-14, 9); cone.lineTo(-25, 9); cone.close();
    }

    static int widthPx(float u) { return Math.round(W * u); }
    static int heightPx(float u) { return Math.round(H * u); }

    void show(VolumeLevel l) {
        long at = SystemClock.uptimeMillis();
        now = l.now; max = l.max; mute = l.mute;
        if (aPart < 0) { aPart = part(); aMute = mute ? 1 : 0; }
        if (bornAt == 0) bornAt = at;
        newsAt = at; closed = false;
        setContentDescription(I18n.t("Volumen") + " " + (mute ? I18n.t("Silencio") : String.valueOf(now)));
        invalidate();
    }

    void hold(boolean h) {
        if (hold && !h) newsAt = Math.max(newsAt, SystemClock.uptimeMillis() - stay + 150);      // lo de abajo todavía se está yendo
        hold = h;
        invalidate();
    }

    private float part() { return Math.max(0, Math.min(1, now / (float) max)); }

    private static int mix(int a, int b, float q) {
        int c = 0;
        for (int i = 0; i < 32; i += 8) { int x = a >>> i & 255, y = b >>> i & 255; c |= Math.round(x + (y - x) * q) << i; }
        return c;
    }

    @Override protected void onDraw(Canvas c) {
        long at = SystemClock.uptimeMillis();
        float dt = last == 0 ? 16 : Math.min(100, at - last);
        last = at;
        float in = cover ? 1 : Math.min(1, (at - bornAt) / (float) IN), out = hold ? 0 : Math.max(0, at - newsAt - stay) / (float) OUT;
        if (out >= 1) {
            if (!closed) { closed = true; post(new Runnable() { public void run() { if (closed) host.gone(); } }); }
            return;
        }
        float q = 1 - (float) Math.exp(-dt / 70), goal = part(), dim = mute ? 1 : 0;
        aPart += (goal - aPart) * q; aMute += (dim - aMute) * q;
        boolean still = Math.abs(goal - aPart) < 0.001f && Math.abs(dim - aMute) < 0.01f;
        if (still) { aPart = goal; aMute = dim; }

        float w = getWidth(), h = getHeight(), show = in * (1 - out);
        int all = Math.round(255 * show);
        if (all < 255) c.saveLayerAlpha(0, 0, w, h, all, Canvas.ALL_SAVE_FLAG);
        if (fill == null || fillH != getHeight()) { fillH = getHeight(); fill = new LinearGradient(0, 0, 0, h, new int[]{0xFF1B1F26, 0xFF13161B, 0xFF0F1114}, null, Shader.TileMode.CLAMP); }
        float round = Math.min(h / 2, 44 * u);
        if (cover) round = Math.min(round, 14 * u);          // en las esquinas se vería lo de abajo
        r.set(0.75f * u, 0.75f * u, w - 0.75f * u, h - 0.75f * u);
        p.setShader(fill); c.drawRoundRect(r, round, round, p); p.setShader(null);
        s.setStrokeWidth(1.5f * u); s.setColor(0x26FFFFFF); c.drawRoundRect(r, round, round, s);

        c.save();
        c.translate((w - W * u) / 2, (h - H * u) / 2 - (1 - in) * 14 * u);
        c.scale(u, u);
        speaker(c, 82, H / 2);
        r.set(150, H / 2 - 9, 590, H / 2 + 9);
        p.setColor(TRACK); c.drawRoundRect(r, 9, 9, p);
        if (aPart > 0.001f) {
            r.right = 150 + Math.max(18, 440 * aPart);
            if (aMute < 1) { p.setColor(0xFF000000); p.setShader(bar); c.drawRoundRect(r, 9, 9, p); p.setShader(null); }
            if (aMute > 0) { p.setColor(mix(0x00525A67, 0xFF525A67, aMute)); c.drawRoundRect(r, 9, 9, p); }
            p.setColor(mix(INK, SOFT, aMute)); c.drawCircle(r.right - 9, H / 2, 15, p);
        }
        t.setTextAlign(Paint.Align.CENTER);
        if (mute) text(c, I18n.t("Silencio"), 30, medium, SOFT, 11);
        else text(c, now < 0 ? "–" : I18n.integer(now), 74, light, INK, 26);
        c.restore();
        if (all < 255) c.restore();

        if (!still || in < 1 || out > 0) postInvalidateDelayed(16);
        else if (!hold) postInvalidateDelayed(Math.max(16, newsAt + stay + 1 - at));
    }

    private void text(Canvas c, String v, float size, Typeface f, int color, float drop) {
        t.setTypeface(f); t.setColor(color); t.setTextSize(size);
        float m = t.measureText(v);
        if (m > 124) t.setTextSize(size * 124 / m);
        c.drawText(v, 672, H / 2 + drop, t);
    }

    /** Las ondas salen con el volumen; en silencio, una cruz. */
    private void speaker(Canvas c, float x, float y) {
        c.save();
        c.translate(x, y);
        p.setColor(mix(INK, SOFT, aMute)); c.drawPath(cone, p);
        s.setStrokeWidth(4.5f);
        for (int i = 0; i < 3; i++) {
            float a = Math.max(0, Math.min(1, (aPart - (i == 0 ? 0 : i == 1 ? 0.33f : 0.66f)) * 12)) * (1 - aMute);
            s.setColor(mix(0x00F4F6FA, INK, a));
            float d = 10 + i * 9;
            r.set(4 - d, -d, 4 + d, d);
            if (a > 0.01f) c.drawArc(r, -42, 84, false, s);
        }
        if (aMute > 0.01f) { s.setColor(mix(0x00F4F6FA, INK, aMute)); c.drawLine(11, -9, 29, 9, s); c.drawLine(29, -9, 11, 9, s); }
        c.restore();
    }
}
