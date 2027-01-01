package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.View;

/**
 * El volumen, hermano del aviso del clima ({@link ClimaView}): la misma cabina, con el aire que de verdad está saliendo ({@link Air}) y el
 * sonido encima. El sonido es violeta, para que no parezca frío ni calor; gris en silencio. Solo muestra. El fondo es opaco y llena la vista, porque a veces hay que tapar con ella el aviso de fábrica.
 */
final class VolumeView extends View {
    interface Host { void gone(); }

    static final float W = ClimaView.W, H = ClimaView.H;
    /** Cuánto se queda sin cambios (StradaOS Prueba la alarga para las capturas). */
    static long stay = 2200;
    private static final long IN = 320, OUT = 240, PULSE = 420;
    private static final float CX = ClimaView.CX;
    private static final int INK = ClimaView.INK, SOFT = ClimaView.SOFT, OFF = ClimaView.OFF, WHITE = 0xFFFFFFFF, SOUND = 0xFFA98BFF;
    private static final int BARS = 20;

    private final Host host;
    private final float u;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), s = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final Path cone = new Path(), sky = new Path();
    private final Air wind = new Air();
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private Shader fill;
    private int fillH;
    private float round;

    private int now = -1, max = 1, old = -1;
    private boolean mute, closed;
    private float aPart = -1, aMute, aScene, aClima = -1, wave;
    private long bornAt, newsAt, rollAt, last, asked;
    private float busy;
    /** El aviso de fábrica sigue abajo: no irse antes que él. */
    private boolean hold;
    /** Tapando: sale de una vez, sin aparecer de a poco, para que no se vea lo de abajo. */
    private final boolean cover;

    VolumeView(Context c, float unitPx, Wheel wheel, boolean cover, Host h) {
        super(c);
        u = unitPx; host = h; this.cover = cover; round = 40 * u;
        s.setStyle(Paint.Style.STROKE); s.setStrokeCap(Paint.Cap.ROUND); s.setStrokeJoin(Paint.Join.ROUND);
        cone.moveTo(-20, -7); cone.lineTo(-11, -7); cone.lineTo(1, -17); cone.lineTo(1, 17); cone.lineTo(-11, 7); cone.lineTo(-20, 7); cone.close();
        sky.moveTo(CX, 0); sky.lineTo(W, 0);        // lo que queda por encima del tablero, en el lado derecho
        for (float x = W; x >= CX; x -= 20) sky.lineTo(x, ClimaView.bow(x, 182, 158) - 1);
        sky.close();
        ClimaView.prepareAny(c, u, wheel);
        setOnClickListener(new OnClickListener() { public void onClick(View v) { if (!hold) { newsAt = Math.min(newsAt, SystemClock.uptimeMillis() - stay); invalidate(); } } });
    }

    static int widthPx(float u) { return Math.round(W * u); }
    static int heightPx(float u) { return Math.round(H * u); }
    /** El tamaño del aviso del clima en esta pantalla. */
    static float unit(int w, int h) { return Math.min(Math.min(w / 1024f, h / 600f), Math.min(w * 0.94f / W, h * 0.80f / H)); }

    void show(VolumeLevel l) {
        long at = SystemClock.uptimeMillis();
        if (l.now != now) { old = now; rollAt = at; }
        now = l.now; max = l.max; mute = l.mute;
        if (aPart < 0) { aPart = part(); aMute = mute ? 1 : 0; aScene = ready() ? 1 : 0; }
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

    /** Esquinas, en píxeles. */
    void round(float px) { if (px != round) { round = px; invalidate(); } }

    private float part() { return Math.max(0, Math.min(1, now / (float) max)); }
    private static boolean ready() { return ClimaView.back != null && ClimaView.front != null; }

    @Override protected void onDraw(Canvas c) {
        long at = SystemClock.uptimeMillis();
        float dt = last == 0 ? 16 : Math.min(100, at - last);
        last = at;
        float in = cover ? 1 : Math.min(1, (at - bornAt) / (float) IN), out = hold ? 0 : Math.max(0, at - newsAt - stay) / (float) OUT;
        if (out >= 1) {
            if (!closed) { closed = true; post(new Runnable() { public void run() { if (closed) host.gone(); } }); }
            return;
        }
        float x = in - 1, ease = 1 + 2.2f * x * x * x + 1.2f * x * x;       // entra pasándose un poquito, como el del clima
        setAlpha(Math.max(0.02f, Math.min(1, in * 1.6f) * (1 - out)));
        aPart = ClimaView.to(aPart, part(), dt, 90);
        aMute = ClimaView.to(aMute, mute ? 1 : 0, dt, 110);
        aScene = ClimaView.to(aScene, ready() ? 1 : 0, dt, 140);
        wave = (wave + dt * (0.003f + 0.006f * aPart)) % (float) (Math.PI * 200);
        Mtc.Car car = Mtc.live;
        if (car != null && car.clima < 0) car = null;
        wind.step(car, dt);
        aClima = aClima < 0 ? car != null && car.clima == 1 ? 1 : 0 : ClimaView.to(aClima, car != null && car.clima == 1 ? 1 : 0, dt, 200);
        int cl = ClimaView.tint(wind.left), cr = ClimaView.tint(wind.right);
        float warm = aClima * Math.min(1, wind.fan * 4);
        float on = 1 - aMute;
        int hue = ClimaView.mix(SOUND, OFF, aMute), ink = ClimaView.mix(ClimaView.mix(hue, WHITE, 0.62f), OFF, aMute);

        float w = getWidth(), h = getHeight();
        c.save();
        float z = cover ? 1 : 0.94f + 0.06f * ease - 0.03f * out;
        if (!cover) c.translate(0, ((1 - ease) * 46 + out * 14) * u);
        c.scale(z, z, w / 2, h / 2);
        if (fill == null || fillH != getHeight()) { fillH = getHeight(); fill = ClimaView.grad(0, 0, 0, h, 0xFF1B1F26, 0xFF13161B, 0xFF0F1114); }
        r.set(u, u, w - u, h - u);
        if (cover) r.set(0, 0, w, h);
        p.setColor(0xFF000000); p.setShader(fill); c.drawRoundRect(r, round, round, p); p.setShader(null);
        r.set(u, u, w - u, h - u);
        s.setStrokeWidth(1.5f * u); s.setColor(0x26FFFFFF); c.drawRoundRect(r, round, round, s);

        c.translate((w - W * u) / 2, (h - H * u) / 2);
        c.scale(u, u);
        blob(c, 400, 210, 330, 210, cl, 0.13f * warm);
        blob(c, 840, 210, 330, 210, cr, 0.13f * warm);
        layer(c, ClimaView.back, 1);
        wind.blow(c, p, s, aScene);
        if (on > 0.02f) sound(c, hue, on * aScene);
        layer(c, ClimaView.front, 1);
        screen(c, cl, cr, warm * aScene, hue, on * aScene);
        level(c, hue, ink, on, at);
        state(c, hue, ink, on, at);
        bars(c, hue, on);
        if (car != null) fan(c, car);
        c.restore();

        // como mucho la mitad del tiempo dibujando, igual que el del clima
        long late = asked == 0 ? 0 : Math.max(0, at - asked);
        busy = busy * 0.8f + Math.max(late, SystemClock.uptimeMillis() - at) * 0.2f;
        long wait = Math.round(Math.min(200, 16 + 2 * busy));
        asked = SystemClock.uptimeMillis() + wait;
        postInvalidateDelayed(wait);
    }

    private void layer(Canvas c, Bitmap b, float a) {
        if (b == null) return;
        p.setColor(0xFF000000); p.setAlpha(Math.round(255 * a * aScene));
        r.set(0, 0, W, H); c.drawBitmap(b, null, r, p); p.setAlpha(255);
    }

    private void blob(Canvas c, float x, float y, float rx, float ry, int color, float a) {
        Bitmap b = ClimaView.blob;
        if (a < 0.01f || b == null) return;
        p.setColorFilter(new PorterDuffColorFilter(color | 0xFF000000, PorterDuff.Mode.SRC_IN));
        p.setAlpha(Math.round(255 * Math.min(1, a)));
        r.set(x - rx, y - ry, x + rx, y + ry);
        c.drawBitmap(b, null, r, p);
        p.setColorFilter(null); p.setAlpha(255);
    }

    /** Ondas que nacen en los parlantes del tablero y se abren sobre el vidrio. El lado izquierdo es el espejo del derecho. */
    private void sound(Canvas c, int hue, float a) {
        if (aPart < 0.004f) return;
        int lit = ClimaView.mix(hue, WHITE, 0.45f);
        float n = 1 + aPart * 4, go = wave / 3 % 1;
        for (int side = 0; side < 2; side++) {
            c.save();
            if (side == 0) c.scale(-1, 1, CX, 0);
            c.clipPath(sky);
            blob(c, CX + 270, 168, 90 + 130 * aPart, 50 + 90 * aPart, hue, (0.16f + 0.24f * aPart) * (0.8f + 0.2f * dance(side)) * a);
            for (int i = 0; i < 6; i++) {
                float q = i + go, k = a * 0.9f * Math.min(1, q * 2) * Math.max(0, Math.min(1, (n - q) / Math.min(n, 2.5f)));
                if (k < 0.01f) continue;
                r.set(CX + 270 - 20 - q * 27, 172 - 14 - q * 20, CX + 270 + 20 + q * 27, 172 + 14 + q * 20);
                s.setStrokeWidth(8 + 5 * aPart); s.setColor(ClimaView.alpha(hue, 0.25f * k)); c.drawArc(r, 180, 180, false, s);
                s.setStrokeWidth(2 + 1.2f * aPart); s.setColor(ClimaView.alpha(lit, k)); c.drawArc(r, 180, 180, false, s);
            }
            c.restore();
        }
    }

    /** Un vaivén de 0 a 1 que no se repite a simple vista. */
    private float dance(int i) { return (float) Math.abs(Math.sin(i * 1.7 + wave * 1.3) * 0.6 + Math.sin(i * 2.9 - wave * 2.1) * 0.4); }

    /** La pantalla de la cabina: refleja el aire de cada lado y muestra la música, más alta con más volumen. */
    private void screen(Canvas c, int cl, int cr, float air, int hue, float a) {
        c.save(); c.clipRect(543, 175, 697, 267);
        blob(c, 566, 262, 92, 74, cl, 0.55f * air); blob(c, 674, 262, 92, 74, cr, 0.55f * air);
        if (a > 0.02f) {
            blob(c, CX, 216, 80, 46, hue, 0.30f * a);
            p.setColor(ClimaView.alpha(ClimaView.mix(hue, WHITE, 0.45f), a));
            for (int i = 0; i < 11; i++) {
                float n = 2 + (aPart < 0.004f ? 0 : (3 + 27 * aPart) * (0.25f + 0.75f * dance(i))), x = CX + (i - 5) * 10.5f;
                r.set(x - 2.5f, 216 - n, x + 2.5f, 216 + n); c.drawRoundRect(r, 2.5f, 2.5f, p);
            }
        }
        c.restore();
    }

    /** El ventilador del carro, a la velocidad que va. Solo si el carro la dice. */
    private void fan(Canvas c, Mtc.Car car) {
        float y = 380;
        int hue = ClimaView.tint((wind.left + wind.right) / 2);
        s.setStrokeWidth(1.5f); s.setColor(0x24FFFFFF); c.drawLine(980, y - 20, 980, y + 20, s);
        wind.wheel(c, p, 1016, y, 0.32f);
        if (!car.blows()) { text(c, I18n.t("Apagado"), 1088, y + 8, 22, OFF, medium, 100); return; }
        for (int i = 0; i < 7; i++) {
            float q = Math.max(0, Math.min(1, wind.fan * 7 - i)), n = 3 + q * (3 + i * 1.5f);
            p.setColor(ClimaView.mix(0xFF2E343E, ClimaView.mix(hue, WHITE, 0.25f), q));
            r.set(1048 + i * 13, y - n, 1056 + i * 13, y + n); c.drawRoundRect(r, Math.min(n, 4), Math.min(n, 4), p);
        }
    }

    /** El número, como la temperatura: el viejo se va hacia arriba si sube, hacia abajo si baja. */
    private void level(Canvas c, int hue, int ink, float on, long at) {
        float q = old < 0 ? 1 : Math.min(1, (at - rollAt) / 180f), x = 122, hop = now >= old ? 46 : -46;
        q = 1 - (1 - q) * (1 - q);
        blob(c, x, 178, 150, 120, hue, 0.20f * on);
        if (q < 1) text(c, I18n.integer(old), x, 212 - hop * q, 104, ClimaView.alpha(ink, 1 - q), light, 190);
        text(c, now < 0 ? "–" : I18n.integer(now), x, 212 + hop * (1 - q), 104, ClimaView.alpha(ink, q), light, 190);
        text(c, I18n.t("Volumen"), x, 256, 21, SOFT, medium, 180);
        for (int i = 0; i < 24; i++) {
            float a = (i + 0.5f) / 24, near = Math.max(0, 1 - Math.abs(a - aPart) * 7) * on;
            p.setColor(ClimaView.alpha(ClimaView.mix(OFF, hue, on), 0.30f + 0.70f * near));
            r.set(62 + a * 120 - 1.6f, 281 - 7 * near, 62 + a * 120 + 1.6f, 287 + 7 * near);
            c.drawRoundRect(r, 1.6f, 1.6f, p);
        }
    }

    private void state(Canvas c, int hue, int ink, float on, long at) {
        float q = Math.min(1, (at - newsAt) / (float) PULSE), beat = (float) Math.sin(Math.PI * Math.sqrt(q)), x = W - 122;
        blob(c, x, 178, 150, 120, hue, 0.20f * on);
        speaker(c, x - 4, 178, 2.15f * (1 + 0.05f * beat), ClimaView.mix(ink, INK, aMute), 5);
        text(c, I18n.t(mute ? "Silencio" : "Con sonido"), x, 256, 21, ClimaView.mix(SOFT, INK, aMute), medium, 180);
    }

    /** La fila de abajo: barras que suben, como las del ventilador. */
    private void bars(Canvas c, int hue, float on) {
        float y = 380;
        speaker(c, 300, y, 0.95f, ClimaView.mix(INK, OFF, aMute), 2.8f);
        blob(c, 360 + 230 * aPart, y, 120 + 230 * aPart, 44, hue, 0.26f * on * Math.min(1, aPart * 8));
        int lit = ClimaView.mix(hue, WHITE, 0.25f);
        for (int i = 0; i < BARS; i++) {
            float q = Math.max(0, Math.min(1, aPart * BARS - i)) * on, n = 3 + q * (5 + i * 0.72f) * (1 + 0.16f * (float) Math.sin(wave - i * 0.9f));
            p.setColor(ClimaView.mix(0xFF2E343E, lit, q));
            r.set(350 + i * 24, y - n, 363 + i * 24, y + n); c.drawRoundRect(r, Math.min(n, 6.5f), Math.min(n, 6.5f), p);
        }
        s.setStrokeWidth(1.5f); s.setColor(0x24FFFFFF); c.drawLine(850, y - 20, 850, y + 20, s);
        text(c, I18n.t("máx").toUpperCase(java.util.Locale.ROOT) + " " + I18n.integer(max), 915, y + 8, 22, OFF, medium, 120);
    }

    /** Las ondas salen con el volumen; en silencio, una cruz. */
    private void speaker(Canvas c, float x, float y, float size, int ink, float w) {
        c.save();
        c.translate(x, y); c.scale(size, size);
        s.setStrokeWidth(w / size); s.setColor(ink); c.drawPath(cone, s);
        for (int i = 0; i < 3; i++) {
            float q = Math.max(0, Math.min(1, i == 0 ? aPart * 40 : (aPart - (i == 1 ? 0.33f : 0.66f)) * 20)), d = 9 + i * 7.5f;
            s.setColor(ClimaView.alpha(ClimaView.mix(OFF, ink, q), (0.45f + 0.55f * q) * (1 - aMute)));
            r.set(2 - d, -d, 2 + d, d);
            c.drawArc(r, -48, 96, false, s);
        }
        if (aMute > 0.01f) { s.setColor(ClimaView.alpha(ink, aMute)); c.drawLine(10, -7, 24, 7, s); c.drawLine(24, -7, 10, 7, s); }
        c.restore();
    }

    private void text(Canvas c, String v, float x, float y, float size, int color, Typeface f, float most) {
        t.setTypeface(f); t.setTextSize(size); t.setColor(color); t.setTextAlign(Paint.Align.CENTER);
        float m = t.measureText(v);
        if (m > most) t.setTextSize(size * most / m);
        c.drawText(v, x, y, t);
    }
}
