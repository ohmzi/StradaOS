package com.stradaos.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.SystemClock;

/**
 * El volumen dentro de la cabina ({@link CabinView}), con el aire que de verdad está saliendo ({@link Air}) y el sonido encima.
 * El sonido es violeta, para que no parezca frío ni calor; gris en silencio. Solo muestra.
 */
final class VolumeFace {
    static final float W = ClimaFace.W;
    /** Cuánto se queda sin cambios (StradaOS Prueba la alarga para las capturas). */
    static long stay = 2200;
    private static final long PULSE = 420;
    private static final float CX = ClimaFace.CX;
    private static final int INK = ClimaFace.INK, SOFT = ClimaFace.SOFT, OFF = ClimaFace.OFF, WHITE = 0xFFFFFFFF, SOUND = 0xFFA98BFF;
    private static final int BARS = 20;

    private final Ink p = new Ink(), s = new Ink(), t = new Ink();
    private final RectF r = new RectF();
    private final Path cone = new Path(), sky = new Path();
    private final Air wind;
    private final Typeface light = Typeface.create("sans-serif-light", Typeface.NORMAL), medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private int now = -1, max = 1, old = -1;
    private boolean mute;
    private float aPart = -1, aMute, wave;
    /** Qué tanto está encendido el clima, de 0 a 1. */
    float aClima = -1;
    private int hue, ink;
    private long newsAt, rollAt;

    VolumeFace(Air wind) {
        this.wind = wind;
        s.setStyle(Paint.Style.STROKE); s.setStrokeCap(Paint.Cap.ROUND); s.setStrokeJoin(Paint.Join.ROUND);
        cone.moveTo(-20, -7); cone.lineTo(-11, -7); cone.lineTo(1, -17); cone.lineTo(1, 17); cone.lineTo(-11, 7); cone.lineTo(-20, 7); cone.close();
        sky.moveTo(CX, 0); sky.lineTo(W, 0);        // lo que queda por encima del tablero, en el lado derecho
        for (float x = W; x >= CX; x -= 20) sky.lineTo(x, ClimaFace.bow(x, 182, 158) - 1);
        sky.close();
    }

    void show(VolumeLevel l) {
        long at = SystemClock.uptimeMillis();
        if (l.now != now) { old = now; rollAt = at; }
        now = l.now; max = l.max; mute = l.mute;
        if (aPart < 0) { aPart = part(); aMute = mute ? 1 : 0; }
        newsAt = at;
    }

    String says() { return I18n.t("Volumen") + " " + (mute ? I18n.t("Silencio") : String.valueOf(now)); }

    private float part() { return Math.max(0, Math.min(1, now / (float) max)); }

    void step(float dt, Mtc.Car car) {
        if (now < 0) return;
        aPart = ClimaFace.to(aPart, part(), dt, 90);
        aMute = ClimaFace.to(aMute, mute ? 1 : 0, dt, 110);
        wave = (wave + dt * (0.003f + 0.006f * aPart)) % (float) (Math.PI * 200);
        float on = car != null && car.clima == 1 ? 1 : 0;
        aClima = aClima < 0 ? on : ClimaFace.to(aClima, on, dt, 200);
        hue = ClimaFace.mix(SOUND, OFF, aMute); ink = ClimaFace.mix(ClimaFace.mix(hue, WHITE, 0.62f), OFF, aMute);
    }

    /** a: qué tanto se ve. */
    void fade(float a) { p.fade = s.fade = t.fade = a; }

    /** Las ondas sobre el vidrio, detrás del volante. */
    void waves(Canvas c, float scene) { if (aMute < 0.98f) sound(c, hue, (1 - aMute) * scene); }

    void draw(Canvas c, float scene, Mtc.Car car, long at) {
        float on = 1 - aMute;
        screen(c, hue, on * scene);
        level(c, hue, ink, on, at);
        state(c, hue, ink, on, at);
        bars(c, hue, on);
        if (car != null) fan(c, car);
    }

    private void blob(Canvas c, float x, float y, float rx, float ry, int color, float a) {
        Bitmap b = ClimaFace.blob;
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
        int lit = ClimaFace.mix(hue, WHITE, 0.45f);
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
                s.setStrokeWidth(8 + 5 * aPart); s.setColor(ClimaFace.alpha(hue, 0.25f * k)); c.drawArc(r, 180, 180, false, s);
                s.setStrokeWidth(2 + 1.2f * aPart); s.setColor(ClimaFace.alpha(lit, k)); c.drawArc(r, 180, 180, false, s);
            }
            c.restore();
        }
    }

    /** Un vaivén de 0 a 1 que no se repite a simple vista. */
    private float dance(int i) { return (float) Math.abs(Math.sin(i * 1.7 + wave * 1.3) * 0.6 + Math.sin(i * 2.9 - wave * 2.1) * 0.4); }

    /** La pantalla de la cabina muestra la música, más alta con más volumen. */
    private void screen(Canvas c, int hue, float a) {
        c.save(); c.clipRect(543, 175, 697, 267);
        if (a > 0.02f) {
            blob(c, CX, 216, 80, 46, hue, 0.30f * a);
            p.setColor(ClimaFace.alpha(ClimaFace.mix(hue, WHITE, 0.45f), a));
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
        int hue = ClimaFace.tint((wind.left + wind.right) / 2);
        s.setStrokeWidth(1.5f); s.setColor(0x24FFFFFF); c.drawLine(980, y - 20, 980, y + 20, s);
        wind.wheel(c, p, 1016, y, 0.32f);
        if (!car.blows()) { text(c, I18n.t("Apagado"), 1088, y + 8, 22, OFF, medium, 100); return; }
        for (int i = 0; i < 7; i++) {
            float q = Math.max(0, Math.min(1, wind.fan * 7 - i)), n = 3 + q * (3 + i * 1.5f);
            p.setColor(ClimaFace.mix(0xFF2E343E, ClimaFace.mix(hue, WHITE, 0.25f), q));
            r.set(1048 + i * 13, y - n, 1056 + i * 13, y + n); c.drawRoundRect(r, Math.min(n, 4), Math.min(n, 4), p);
        }
    }

    /** El número, como la temperatura: el viejo se va hacia arriba si sube, hacia abajo si baja. */
    private void level(Canvas c, int hue, int ink, float on, long at) {
        float q = old < 0 ? 1 : Math.min(1, (at - rollAt) / 180f), x = 122, hop = now >= old ? 46 : -46;
        q = 1 - (1 - q) * (1 - q);
        blob(c, x, 178, 150, 120, hue, 0.20f * on);
        if (q < 1) text(c, I18n.integer(old), x, 212 - hop * q, 104, ClimaFace.alpha(ink, 1 - q), light, 190);
        text(c, now < 0 ? "–" : I18n.integer(now), x, 212 + hop * (1 - q), 104, ClimaFace.alpha(ink, q), light, 190);
        text(c, I18n.t("Volumen"), x, 256, 21, SOFT, medium, 180);
        for (int i = 0; i < 24; i++) {
            float a = (i + 0.5f) / 24, near = Math.max(0, 1 - Math.abs(a - aPart) * 7) * on;
            p.setColor(ClimaFace.alpha(ClimaFace.mix(OFF, hue, on), 0.30f + 0.70f * near));
            r.set(62 + a * 120 - 1.6f, 281 - 7 * near, 62 + a * 120 + 1.6f, 287 + 7 * near);
            c.drawRoundRect(r, 1.6f, 1.6f, p);
        }
    }

    private void state(Canvas c, int hue, int ink, float on, long at) {
        float q = Math.min(1, (at - newsAt) / (float) PULSE), beat = (float) Math.sin(Math.PI * Math.sqrt(q)), x = W - 122;
        blob(c, x, 178, 150, 120, hue, 0.20f * on);
        speaker(c, x - 4, 178, 2.15f * (1 + 0.05f * beat), ClimaFace.mix(ink, INK, aMute), 5);
        text(c, I18n.t(mute ? "Silencio" : "Con sonido"), x, 256, 21, ClimaFace.mix(SOFT, INK, aMute), medium, 180);
    }

    /** La fila de abajo: barras que suben, como las del ventilador. */
    private void bars(Canvas c, int hue, float on) {
        float y = 380;
        speaker(c, 300, y, 0.95f, ClimaFace.mix(INK, OFF, aMute), 2.8f);
        blob(c, 360 + 230 * aPart, y, 120 + 230 * aPart, 44, hue, 0.26f * on * Math.min(1, aPart * 8));
        int lit = ClimaFace.mix(hue, WHITE, 0.25f);
        for (int i = 0; i < BARS; i++) {
            float q = Math.max(0, Math.min(1, aPart * BARS - i)) * on, n = 3 + q * (5 + i * 0.72f) * (1 + 0.16f * (float) Math.sin(wave - i * 0.9f));
            p.setColor(ClimaFace.mix(0xFF2E343E, lit, q));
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
            s.setColor(ClimaFace.alpha(ClimaFace.mix(OFF, ink, q), (0.45f + 0.55f * q) * (1 - aMute)));
            r.set(2 - d, -d, 2 + d, d);
            c.drawArc(r, -48, 96, false, s);
        }
        if (aMute > 0.01f) { s.setColor(ClimaFace.alpha(ink, aMute)); c.drawLine(10, -7, 24, 7, s); c.drawLine(24, -7, 10, 7, s); }
        c.restore();
    }

    private void text(Canvas c, String v, float x, float y, float size, int color, Typeface f, float most) {
        t.setTypeface(f); t.setTextSize(size); t.setColor(color); t.setTextAlign(Paint.Align.CENTER);
        float m = t.measureText(v);
        if (m > most) t.setTextSize(size * most / m);
        c.drawText(v, x, y, t);
    }
}
