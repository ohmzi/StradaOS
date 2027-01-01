package com.stradaos.launcher;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Piezas de los Ajustes grandes (la versión para cualquier carro): tarjetas enteras que se tocan, botones altos y un
 * movimiento corto al cambiar. Pensadas para pantallas de 10 a 12 pulgadas; «s» son píxeles por unidad, como en Main.
 */
final class Big {
    private Big() { }

    /** Alto mínimo de lo que se toca, en unidades: 66 son unos 80 px en una pantalla de 1920×720. */
    static final float KEY = 66, GAP = 13, ROUND = 23;
    static final int MOVE = 150;

    // ── colores: salen del tema y del acento elegidos ──

    static int mix(int a, int b, float f) {
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f),
            (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }
    static float luma(int c) { return (Color.red(c) * 0.299f + Color.green(c) * 0.587f + Color.blue(c) * 0.114f) / 255; }
    /** El acento como fondo de un botón: un poco más oscuro, para leer encima. */
    static int fill() { return mix(Main.RED, Color.BLACK, 0.14f); }
    /** La letra sobre {@link #fill}: oscura con los acentos claros (amarillo, plata). */
    static int onFill() { return luma(fill()) > 0.55f ? 0xFF15171C : Color.WHITE; }
    static int note() { return Main.LIGHT ? 0xFF5E6672 : 0xFFA3A8B2; }
    /** El acento como letra, sobre una tarjeta. */
    static int value() { return Main.LIGHT ? mix(Main.RED, Color.BLACK, luma(Main.RED) > 0.5f ? 0.45f : 0.18f) : mix(Main.RED, Color.WHITE, 0.42f); }
    static int tint() { return mix(Main.CARD, Main.RED, 0.075f); }
    static int track() { return Main.LIGHT ? 0xFFBCC3CE : 0xFF454B58; }
    static int key() { return Main.LIGHT ? Main.BTN : 0xFF323743; }

    static GradientDrawable round(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(r);
        return d;
    }
    static Drawable button(int color, float r) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, round(Dlg.pressedOf(color), r));
        d.addState(new int[0], round(color, r));
        return d;
    }

    static TextView text(Context c, CharSequence t, float px, int color, boolean medium) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        v.setIncludeFontPadding(false);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return v;
    }

    /** Se hunde unos píxeles al tocarla (los mismos en un botón chico y en una tarjeta ancha). */
    static void press(View v, boolean down) {
        if (!v.isClickable() || v.getWidth() == 0) return;
        float k = down ? 1 - Math.min(0.04f, 14f / v.getWidth()) : 1;
        v.animate().scaleX(k).scaleY(k).setDuration(down ? 80 : 160).start();
    }

    // ── tarjetas ──

    /** Una tarjeta de ajuste. «wide»: ocupa las dos columnas. */
    static class Card extends LinearLayout {
        boolean wide;
        Card(Context c) { super(c); }
        @Override public void setPressed(boolean p) { boolean was = isPressed(); super.setPressed(p); if (was != isPressed()) press(this, p); }
        /** ¿Lo de adentro no cabe en este ancho? (los botones de una fila con textos largos) */
        boolean needs(int w) {
            if (wide) return true;
            for (int i = 0; i < getChildCount(); i++)
                if (getChildAt(i) instanceof Seg && ((Seg) getChildAt(i)).natural() > w - getPaddingLeft() - getPaddingRight()) return true;
            return false;
        }
    }

    /** Marca dónde empieza una sección y cómo se llama; no se ve. */
    static class Head extends View {
        final String id;
        Head(Context c, String id) { super(c); this.id = id; setVisibility(GONE); }
    }

    static class Tile extends FrameLayout {
        Tile(Context c) { super(c); }
        @Override public void setPressed(boolean p) { boolean was = isPressed(); super.setPressed(p); if (was != isPressed()) press(this, p); }
    }

    static class Key extends TextView {
        Key(Context c) { super(c); }
        @Override public void setPressed(boolean p) { boolean was = isPressed(); super.setPressed(p); if (was != isPressed()) press(this, p); }
    }

    static Key key(Context c, CharSequence t, float px, float s, int bg, int fg) {
        Key k = new Key(c);
        k.setText(t);
        k.setTextColor(fg);
        k.setTextSize(TypedValue.COMPLEX_UNIT_PX, px);
        k.setIncludeFontPadding(false);
        k.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        k.setGravity(Gravity.CENTER);
        k.setBackground(button(bg, 21 * s));
        return k;
    }

    /**
     * Las tarjetas de una sección, en dos columnas si hay ancho. Las dos de una fila quedan igual de altas. Lo que no es
     * una tarjeta (una nota, una vista previa) y lo que no cabe en media pantalla ocupa todo el ancho.
     */
    static class Cards extends LinearLayout {
        private final int gap, two;
        private int[] box = new int[0];

        Cards(Context c, float s) { super(c); setOrientation(VERTICAL); gap = (int) (GAP * s); two = (int) (860 * s); }

        private static boolean half(View v, int cw) { return v instanceof Card && !((Card) v).needs(cw); }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec), n = getChildCount(), y = 0;
            int cw = (w - gap) / 2;
            if (box.length < n * 4) box = new int[n * 4];
            boolean pairs = false;
            int i = next(-1);
            while (i < n) {
                int j = next(i);
                View a = getChildAt(i), b = j < n ? getChildAt(j) : null;
                if (y > 0) y += gap;
                if (w >= two && half(a, cw) && (b != null ? half(b, cw) : pairs)) {
                    fit(a, cw, 0);
                    int hh = a.getMeasuredHeight();
                    if (b != null) { fit(b, cw, 0); hh = Math.max(hh, b.getMeasuredHeight()); }
                    fit(a, cw, hh);
                    put(i, 0, y, cw, hh);
                    if (b != null) { fit(b, cw, hh); put(j, cw + gap, y, cw, hh); }
                    y += hh;
                    pairs = true;
                    i = b != null ? next(j) : n;
                } else {
                    fit(a, w, 0);
                    put(i, 0, y, w, a.getMeasuredHeight());
                    y += a.getMeasuredHeight();
                    i = j;
                }
            }
            setMeasuredDimension(w, y);
        }

        private int next(int i) { do i++; while (i < getChildCount() && getChildAt(i).getVisibility() == GONE); return i; }

        private void fit(View v, int w, int h) {
            ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (h > 0 && v.getMeasuredHeight() == h && v.getMeasuredWidth() == w) return;
            v.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), h > 0 ? MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY)
                : lp != null && lp.height > 0 ? MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        }

        private void put(int i, int x, int y, int w, int h) { box[i * 4] = x; box[i * 4 + 1] = y; box[i * 4 + 2] = w; box[i * 4 + 3] = h; }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            for (int i = 0; i < getChildCount(); i++) if (getChildAt(i).getVisibility() != GONE && i * 4 + 3 < box.length)
                getChildAt(i).layout(box[i * 4], box[i * 4 + 1], box[i * 4] + box[i * 4 + 2], box[i * 4 + 1] + box[i * 4 + 3]);
        }

        int shown() { int n = 0; for (int i = 0; i < getChildCount(); i++) if (getChildAt(i).getVisibility() != GONE) n++; return n; }
    }

    // ── controles ──

    /** Interruptor: la perilla cruza en {@link #MOVE} ms. */
    static class Switch extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float at;

        Switch(Context c, boolean on) { super(c); at = on ? 1 : 0; }

        void flip(boolean on) {
            ValueAnimator a = ValueAnimator.ofFloat(at, on ? 1 : 0);
            a.setDuration(MOVE);
            a.setInterpolator(new DecelerateInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { public void onAnimationUpdate(ValueAnimator v) { at = (Float) v.getAnimatedValue(); invalidate(); } });
            a.start();
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), pad = h * 0.1f, k = h - 2 * pad;
            r.set(0, 0, w, h);
            p.setColor(mix(track(), Main.RED, at));
            c.drawRoundRect(r, h / 2, h / 2, p);
            p.setColor(Color.WHITE);
            c.drawCircle(pad + k / 2 + (w - 2 * pad - k) * at, h / 2, k / 2, p);
        }
    }

    interface Pick { void on(int i); }

    /** Opciones en una barra alta; lo elegido se desliza de una a otra. Si no caben en una fila, usa dos o más. */
    static class Seg extends ViewGroup {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final TextView[] tv;
        private final float s;
        private final int pad, keyH;
        private int cols = 1, rows = 1, sel;
        private float fromX, fromY, t = 1;
        private int from;

        Seg(Context c, float s, String[] opts, int sel, final Pick cb) {
            super(c);
            this.s = s;
            this.sel = from = sel;
            pad = (int) (13 * s);
            keyH = (int) (KEY * s);
            setWillNotDraw(false);
            tv = new TextView[opts.length];
            for (int i = 0; i < opts.length; i++) {
                final int idx = i;
                TextView o = tv[i] = text(c, opts[i], 19 * s * Main.FONT, i == sel ? onFill() : Main.SOFT, true);
                o.setGravity(Gravity.CENTER);
                o.setMaxLines(2);
                o.setEllipsize(TextUtils.TruncateAt.END);
                o.setPadding(pad / 2, 0, pad / 2, 0);
                o.setOnClickListener(new OnClickListener() { public void onClick(View v) { if (idx != Seg.this.sel) { go(idx); cb.on(idx); } } });
                addView(o);
            }
        }

        private void go(int i) {
            from = sel; sel = i;
            for (int k = 0; k < tv.length; k++) tv[k].setTextColor(k == i ? onFill() : Main.SOFT);
            ValueAnimator a = ValueAnimator.ofFloat(0, 1);
            a.setDuration(MOVE);
            a.setInterpolator(new DecelerateInterpolator());
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { public void onAnimationUpdate(ValueAnimator v) { t = (Float) v.getAnimatedValue(); invalidate(); } });
            a.start();
        }

        /** Ancho para que todas quepan en una fila. */
        int natural() {
            float m = 0;
            for (TextView o : tv) m = Math.max(m, o.getPaint().measureText(o.getText().toString()));
            return (int) ((m + pad * 2) * tv.length);
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec), one = Math.max(1, natural() / Math.max(1, tv.length));
            cols = Math.max(1, Math.min(tv.length, w / one));
            if (cols < tv.length) cols = (tv.length + (tv.length + cols - 1) / cols - 1) / ((tv.length + cols - 1) / cols);   // filas parejas: 5 en 3 + 2
            rows = (tv.length + cols - 1) / cols;
            for (TextView o : tv) o.measure(MeasureSpec.makeMeasureSpec(w / cols, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(keyH, MeasureSpec.EXACTLY));
            setMeasuredDimension(w, rows * keyH);
        }

        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            int w = (r - l) / cols;
            for (int i = 0; i < tv.length; i++) tv[i].layout(i % cols * w, i / cols * keyH, (i % cols + 1) * w, (i / cols + 1) * keyH);
        }

        @Override protected void onDraw(Canvas c) {
            float rad = 20 * s, w = getWidth() / (float) cols;
            r.set(0, 0, getWidth(), getHeight());
            p.setColor(Main.BTN);
            c.drawRoundRect(r, rad, rad, p);
            if (sel < 0 || sel >= tv.length) return;
            int f = Math.max(0, from);
            float x = (f % cols + (sel % cols - f % cols) * t) * w, y = (f / cols + (sel / cols - f / cols) * t) * keyH;
            r.set(x, y, x + w, y + keyH);
            p.setColor(fill());
            c.drawRoundRect(r, rad, rad, p);
        }
    }

    /** Círculos de color grandes; si no caben en una fila, pasan a la siguiente. */
    static class Dots extends ViewGroup {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int d, gap;
        private final float s;
        private int sel;

        Dots(Context c, float s, final int[] colors, String[] names, int sel, final Pick cb) {
            super(c);
            this.s = s;
            this.sel = sel;
            d = (int) (84 * s);
            gap = (int) (9 * s);
            for (int i = 0; i < colors.length; i++) {
                final int idx = i, col = colors[i];
                View v = new View(c) {
                    @Override protected void onDraw(Canvas k) {
                        float m = d / 2f, r = 36.5f * Dots.this.s;
                        p.setStyle(Paint.Style.FILL);
                        p.setColor(col);
                        k.drawCircle(m, m, r, p);
                        p.setStyle(Paint.Style.STROKE);
                        // un aro tenue alrededor de los que se confunden con la tarjeta
                        if (Math.abs(luma(col) - luma(Main.CARD)) < 0.12f) { p.setStrokeWidth(1.2f * Dots.this.s); p.setColor(track()); k.drawCircle(m, m, r, p); }
                        if (idx == Dots.this.sel) { p.setStrokeWidth(3.4f * Dots.this.s); p.setColor(Main.TEXT); k.drawCircle(m, m, m - 2 * Dots.this.s, p); }
                    }
                    @Override public void setPressed(boolean b) { boolean was = isPressed(); super.setPressed(b); if (was != isPressed()) press(this, b); }
                };
                v.setContentDescription(names[i]);
                v.setOnClickListener(new OnClickListener() { public void onClick(View x) {
                    if (idx == Dots.this.sel) return;
                    Dots.this.sel = idx;
                    for (int k = 0; k < getChildCount(); k++) getChildAt(k).invalidate();
                    cb.on(idx);
                }});
                addView(v);
            }
        }

        int natural() { return getChildCount() * (d + gap) - gap; }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED ? natural() : Math.min(natural(), MeasureSpec.getSize(wSpec));
            int cols = Math.max(1, (w + gap) / (d + gap)), rows = (getChildCount() + cols - 1) / cols;
            for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(d, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(d, MeasureSpec.EXACTLY));
            setMeasuredDimension(w, rows * (d + gap) - gap);
        }

        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            int cols = Math.max(1, (r - l + gap) / (d + gap));
            for (int i = 0; i < getChildCount(); i++) {
                int x = i % cols * (d + gap), y = i / cols * (d + gap);
                getChildAt(i).layout(x, y, x + d, y + d);
            }
        }
    }

    // ── movimiento ──

    /** Una página nueva entra de lado, corto. */
    static void enter(View v, float s, boolean back) {
        v.setAlpha(0);
        v.setTranslationX((back ? -34 : 34) * s);
        v.animate().alpha(1).translationX(0).setDuration(200).setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }
}
