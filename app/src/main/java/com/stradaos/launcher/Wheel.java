package com.stradaos.launcher;

import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * El volante de la cabina ({@link ClimaView}), que cambia con la marca del carro.
 *
 * <p>Para agregar una marca: una clase como {@link Plain} con su {@link #badge emblema} (y, si su volante es distinto, con
 * sus propios {@link #spokes}, {@link #rim} o {@link #pad}), y ponerla en {@link #ALL}. Sale sola en Ajustes. Medidas: el
 * centro del volante es 0,0, el aro mide 182 × 150 y el emblema cabe en unos 32 × 26.</p>
 */
abstract class Wheel {
    /** Lo que se guarda en los ajustes, y lo que se lee. */
    final String id, name;

    final Paint f = new Paint(Paint.ANTI_ALIAS_FLAG), l = new Paint(Paint.ANTI_ALIAS_FLAG);
    final RectF q = new RectF();
    static final RectF RIM = new RectF(-91, -75, 91, 75);

    Wheel(String id, String name) {
        this.id = id; this.name = name;
        l.setStyle(Paint.Style.STROKE); l.setStrokeCap(Paint.Cap.ROUND); l.setStrokeJoin(Paint.Join.ROUND);
    }

    static final Wheel[] ALL = {new Plain()};

    static Wheel of(String id) {
        for (Wheel w : ALL) if (w.id.equals(id)) return w;
        return ALL[0];
    }

    static String[] names() { String[] n = new String[ALL.length]; for (int i = 0; i < n.length; i++) n[i] = ALL[i].name; return n; }

    static int index(String id) { Wheel w = of(id); for (int i = 0; i < ALL.length; i++) if (ALL[i] == w) return i; return 0; }

    /** El emblema del centro. */
    abstract void badge(Canvas c);

    /** Metal cepillado, para los emblemas. */
    static Shader chrome(float h) { return grad(0, -h, 0, h, 0xFFFFFFFF, 0xFFC4CEDB, 0xFF8C97A8, 0xFFE4EAF2); }

    static Shader grad(float x, float y, float x2, float y2, int... c) { return ClimaView.grad(x, y, x2, y2, c); }

    static Path shape(float... a) {
        Path q = new Path();
        q.moveTo(a[0], a[1]);
        for (int i = 2; i < a.length; i += 6) q.cubicTo(a[i], a[i + 1], a[i + 2], a[i + 3], a[i + 4], a[i + 5]);
        q.close();
        return q;
    }

    private static final class Plain extends Wheel {
        Plain() { super("plain", "Sin marca"); }
        void badge(Canvas c) { l.setStrokeWidth(3); l.setColor(0xFF000000); l.setShader(chrome(11)); c.drawCircle(0, 1, 11, l); l.setShader(null); }
    }

    // ───────────────────────── el volante de base ─────────────────────────

    /** De atrás hacia adelante. */
    final void paint(Canvas c) {
        l.setColor(0xB3000000); l.setStrokeWidth(17); l.setMaskFilter(new BlurMaskFilter(10, BlurMaskFilter.Blur.NORMAL)); c.save(); c.translate(0, 8); c.drawOval(RIM, l); c.restore(); l.setMaskFilter(null);
        spokes(c);
        rim(c);
        pad(c);
        badge(c);
    }

    /** Dos radios a los lados y uno abajo, en dos patas, cada uno con un filo de metal. */
    void spokes(Canvas c) {
        for (int d = -1; d <= 1; d += 2) {
            c.save(); c.scale(d, 1);
            Path arm = shape(20, -18, 46, -19, 66, -19, 88, -17, 91, -8, 91, 4, 88, 13, 68, 13, 50, 17, 26, 28, 20, 14, 18, -6, 20, -18);
            f.setColor(0xFF000000); f.setShader(grad(0, -20, 0, 26, 0xFF49525F, 0xFF262C35)); c.drawPath(arm, f); f.setShader(null);
            l.setStrokeWidth(2.6f); l.setColor(0xFF000000); l.setShader(grad(34, 0, 86, 0, 0xFFE9EFF7, 0xFF8793A4)); Path blade = new Path(); blade.moveTo(36, 25); blade.cubicTo(50, 18, 66, 14, 85, 14); c.drawPath(blade, l); l.setShader(null);
            Path leg = shape(9, 26, 16, 28, 20, 26, 24, 22, 23, 42, 25, 58, 30, 72, 25, 75, 19, 76, 14, 77, 12, 60, 11, 44, 9, 26);
            f.setColor(0xFF000000); f.setShader(grad(0, 24, 0, 78, 0xFF39414D, 0xFF20252D)); c.drawPath(leg, f); f.setShader(null);
            l.setStrokeWidth(2.2f); l.setColor(0xFF000000); l.setShader(grad(0, 34, 0, 72, 0xFFDCE4EE, 0xFF7A8696)); Path in = new Path(); in.moveTo(11.5f, 40); in.cubicTo(12, 52, 13, 62, 15.5f, 71); c.drawPath(in, l); l.setShader(null);
            c.restore();
        }
    }

    void rim(Canvas c) {
        l.setStrokeWidth(14.5f); l.setColor(0xFF000000); l.setShader(grad(0, -82, 0, 82, 0xFF66707F, 0xFF3A424E, 0xFF272D36, 0xFF323944)); c.drawOval(RIM, l);
        q.set(RIM); q.inset(-6.4f, -6.4f);
        l.setStrokeWidth(1.5f); l.setColor(0xFF000000); l.setShader(grad(0, -82, 0, 20, 0xF2FFFFFF, 0x00FFFFFF)); c.drawOval(q, l);
        q.set(RIM); q.inset(6.8f, 6.8f);
        l.setStrokeWidth(1.3f); l.setColor(0xFF000000); l.setShader(grad(0, -10, 0, 70, 0x00FFFFFF, 0x80FFFFFF)); c.drawOval(q, l); l.setShader(null);
    }

    /** La bolsa de aire del centro. */
    void pad(Canvas c) {
        Path pad = shape(-30, -25, -13, -31, 13, -31, 30, -25, 40, -10, 37, 16, 23, 31, 10, 37, -10, 37, -23, 31, -37, 16, -40, -10, -30, -25);
        f.setColor(0x80000000); f.setMaskFilter(new BlurMaskFilter(6, BlurMaskFilter.Blur.NORMAL)); c.save(); c.translate(0, 4); c.drawPath(pad, f); c.restore(); f.setMaskFilter(null);
        f.setColor(0xFF000000); f.setShader(grad(0, -31, 0, 37, 0xFF5B6575, 0xFF39414D, 0xFF272D36)); c.drawPath(pad, f); f.setShader(null);
        l.setStrokeWidth(1.3f); l.setColor(0xFF000000); l.setShader(grad(0, -31, 0, 37, 0xB3FFFFFF, 0x1AFFFFFF)); c.drawPath(pad, l); l.setShader(null);
    }
}
