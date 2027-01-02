package com.stradaos.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;

/**
 * El aire que sale de verdad en el carro, para {@link ClimaFace} y {@link VolumeFace}: por dónde, con qué fuerza y de qué color a
 * cada lado, y el ventilador girando a su velocidad. Apagado, o sin datos, no hay aire y el ventilador está quieto.
 */
final class Air {
    private static final float CX = ClimaFace.CX;
    private static final int FRAMES = 24, COLS = 6;

    /** Lo ya hecho en assets/clima (clima-air/bake.py). */
    static volatile Jet[] jets;

    /** De 0 a 1: ventilador y cada salida. */
    float fan, up, mid, down;
    /** De -1 (frío) a 1 (caliente), lo que sopla a cada lado. */
    float left, right;
    float phase;
    private float spin, pace;
    private boolean seen;
    private final RectF r = new RectF();
    private final Path blade = new Path(), slot = new Path();

    Air() {
        for (int i = 0; i <= 12; i++) { float x = CX + 92 + 280 * i / 12f, y = ClimaFace.bow(x, 210, 193); if (i == 0) slot.moveTo(x, y); else slot.lineTo(x, y); }
        blade.moveTo(-5, -10);
        blade.cubicTo(-22, -20, -28, -46, -12, -60);
        blade.cubicTo(-2, -68, 14, -62, 13, -48);
        blade.cubicTo(12, -34, 3, -24, 6, -10);
        blade.close();
    }

    static void load(android.content.res.AssetManager as) throws java.io.IOException {
        jets = new Jet[]{new Jet(as, 0, 60, 360, -128), new Jet(as, 1, 92, 372, 142), new Jet(as, 2, 120, 330, 92)};
    }

    /** Avanza hacia lo que dice el carro; la primera vez, ya está ahí. */
    void step(Mtc.Car c, float dt) {
        boolean blow = c != null && c.blows();
        float f = blow ? Math.min(7, c.fan) / 7f : 0, l = c == null ? 0 : c.air(c.tempL), q = c == null ? 0 : c.air(c.tempR);
        if (!seen) {
            seen = true; fan = f; left = l; right = q; pace = rate(f);
            up = blow && c.up ? 1 : 0; mid = blow && c.mid ? 1 : 0; down = blow && c.down ? 1 : 0;
        }
        pace = ClimaFace.to(pace, rate(f), dt, f > fan ? 700 : 1100);      // con inercia: arranca y frena de a poco
        fan = ClimaFace.to(fan, f, dt, 380);
        up = ClimaFace.to(up, blow && c.up ? 1 : 0, dt, 220); mid = ClimaFace.to(mid, blow && c.mid ? 1 : 0, dt, 220); down = ClimaFace.to(down, blow && c.down ? 1 : 0, dt, 220);
        if (blow) { left = ClimaFace.to(left, l, dt, 160); right = ClimaFace.to(right, q, dt, 160); }      // al apagar se va con el color que tenía
        spin = (spin + dt * pace) % 360;
        phase = (phase + dt * (0.00022f + 0.00090f * fan)) % 1;
    }

    /** Grados por milisegundo. */
    private static float rate(float f) { return f <= 0 ? 0 : 0.10f + 0.80f * f; }

    /** El aire de los dos lados y la rejilla encendida. El conductor va a la izquierda: el mismo dibujo en espejo. */
    void blow(Canvas c, Paint p, Paint s, float a) {
        Jet[] k = jets;
        if (k == null || fan < 0.005f) return;
        float force = a * (0.35f + 0.65f * fan);
        for (int d = 0; d < 2; d++) {
            c.save();
            if (d == 0) c.scale(-1, 1, CX, 0);
            int hue = ClimaFace.tint(d == 0 ? left : right);
            jet(c, p, k[0], hue, up * force * 0.75f, d);
            jet(c, p, k[2], hue, down * force, d);
            jet(c, p, k[1], hue, mid * force, d);
            if (mid > 0.02f) { s.setColor(ClimaFace.alpha(ClimaFace.mix(hue, 0xFFFFFFFF, 0.55f), Math.min(1, mid * force))); s.setStrokeWidth(3); c.drawPath(slot, s); }
            c.restore();
        }
    }

    /** Un chorro: el cuadro de ahora mezclado con el siguiente. */
    private void jet(Canvas c, Paint p, Jet k, int color, float a, int side) {
        if (a < 0.02f) return;
        float at = (phase + side * 0.37f) % 1 * FRAMES;
        int i = (int) at % FRAMES, j = (i + 1) % FRAMES;
        float q = at - (int) at, len = 0.80f + 0.20f * fan;
        blob(c, p, (k.x0 + k.x1) / 2, k.base + k.reach * 0.42f, (k.x1 - k.x0) * 0.62f, Math.abs(k.reach) * 0.80f, color, 0.20f * a);
        c.save();
        c.scale(1, len, 0, k.base);
        a = Math.min(1, a);
        p.setColor(ClimaFace.alpha(color, a * (1 - q))); k.draw(c, k.body, i, p);
        p.setColor(ClimaFace.alpha(color, a * q)); k.draw(c, k.body, j, p);
        int lit = ClimaFace.mix(color, 0xFFFFFFFF, 0.45f);
        p.setColor(ClimaFace.alpha(lit, a * (1 - q))); k.draw(c, k.thread, i, p);
        p.setColor(ClimaFace.alpha(lit, a * q)); k.draw(c, k.thread, j, p);
        c.restore();
        p.setAlpha(255);
    }

    private void blob(Canvas c, Paint p, float x, float y, float rx, float ry, int color, float a) {
        Bitmap b = ClimaFace.blob;
        if (a < 0.01f || b == null) return;
        p.setColorFilter(new PorterDuffColorFilter(color | 0xFF000000, PorterDuff.Mode.SRC_IN));
        p.setAlpha(Math.round(255 * Math.min(1, a)));
        r.set(x - rx, y - ry, x + rx, y + ry);
        c.drawBitmap(b, null, r, p);
        p.setColorFilter(null); p.setAlpha(255);
    }

    /** El ventilador, con estela cuando va rápido. */
    void wheel(Canvas c, Paint p, float x, float y, float size) {
        c.save();
        c.translate(x, y);
        c.scale(size, size);
        int ghosts = fan > 0.15f ? 4 : 1, metal = ClimaFace.mix(ClimaFace.OFF, ClimaFace.INK, Math.min(1, fan * 5));
        for (int g = ghosts - 1; g >= 0; g--) {
            c.save();
            c.rotate(spin - g * (3 + 7 * fan));
            p.setColor(ClimaFace.alpha(metal, g == 0 ? 1 - 0.2f * fan : 0.26f - 0.06f * g));
            for (int i = 0; i < 5; i++) { c.drawPath(blade, p); c.rotate(72); }
            c.restore();
        }
        p.setColor(0xFF13161B); c.drawCircle(0, 0, 13, p);
        c.restore();
    }

    /**
     * Un chorro del lado derecho (el izquierdo es su espejo), en un ciclo sin saltos: el cuerpo, borroso, y los hilos con sus
     * crestas de luz. Son láminas de solo transparencia, que se pintan del color que toque. Las medidas son las de bake.py.
     */
    static final class Jet {
        final RectF box = new RectF();
        final Bitmap body, thread;
        final float base, x0, x1, reach;
        private final Rect src = new Rect();

        /** n: 0 el borde de arriba del tablero (hacia el vidrio), 1 la rejilla (cara), 2 debajo (pies). */
        Jet(android.content.res.AssetManager as, int n, float x0, float x1, float reach) throws java.io.IOException {
            this.x0 = CX + x0; this.x1 = CX + x1; this.reach = reach;
            float mid = (this.x0 + this.x1) / 2;
            base = n == 0 ? ClimaFace.bow(mid, 182, 158) : n == 1 ? ClimaFace.bow(mid, 210, 193) : 250;
            box.set(CX - 20, Math.min(base, base + reach) - 24, CX + 480, Math.max(base, base + reach) + 24);
            body = sheet(as, "clima/air" + n + "a.webp");
            thread = sheet(as, "clima/air" + n + "b.webp");
        }

        private static Bitmap sheet(android.content.res.AssetManager as, String name) throws java.io.IOException {
            java.io.InputStream in = as.open(name);
            Bitmap b = android.graphics.BitmapFactory.decodeStream(in);
            in.close();
            Bitmap a = b.extractAlpha();        // la cuarta parte de la memoria
            b.recycle();
            return a;
        }

        void draw(Canvas c, Bitmap b, int i, Paint p) {
            int w = b.getWidth() / COLS, h = b.getHeight() / (FRAMES / COLS), x = i % COLS * w, y = i / COLS * h;
            src.set(x, y, x + w, y + h);
            c.drawBitmap(b, src, box, p);
        }
    }
}
