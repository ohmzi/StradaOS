package com.stradaos.launcher;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Ventana de StradaOS (2.21): una tarjeta redondeada con los colores del tema, el acento y botones grandes para
 * tocar con el carro en marcha, igual en Android 4.1 que en Android 15. Reemplaza el contenido de las ventanas
 * del sistema (Holo en las pantallas viejas, Material en las nuevas), que no combinaban con el launcher.
 *
 * Sigue siendo un AlertDialog flotante (misma ventana, mismo oscurecido de fondo, mismo comportamiento con el
 * teclado y con Atrás): lo único propio es lo que se dibuja adentro. La arma {@link TB}.
 */
class Dlg extends AlertDialog {
    private final TB p;
    private float S = 1f;
    /** La versión para cualquier carro: todo más grande, y las listas en botones altos de dos columnas. */
    private final boolean big;
    private int width;

    Dlg(TB p) {
        super(p.ctx, p.theme);
        this.p = p;
        big = Updates.fork(p.ctx);
        setCancelable(p.cancelable);
        if (p.cancelable) setCanceledOnTouchOutside(true);
        if (p.onCancel != null) setOnCancelListener(p.onCancel);
    }

    @Override
    protected void onCreate(Bundle b) {
        // A propósito sin super.onCreate(): ahí AlertDialog instala su diseño del sistema; aquí el contenido es propio.
        Window w = getWindow();
        try { w.requestFeature(Window.FEATURE_NO_TITLE); } catch (Throwable ignored) { }
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        // en Android 4.x la ventana del diálogo es opaca: sin esto, las esquinas redondeadas salen negras
        w.setFormat(android.graphics.PixelFormat.TRANSLUCENT);
        DisplayMetrics dm = getContext().getResources().getDisplayMetrics();
        int sw = dm.widthPixels, sh = dm.heightPixels;
        S = sw >= sh ? Math.min(sw / 1024f, sh / 600f) : Math.min(sw / 600f, sh / 1024f);
        if (S <= 0) S = 1f;
        boolean grid = big && p.items != null;
        width = (int) Math.min(sw * 0.94f, (grid ? 1030 : big ? p.wide ? 860 : 740 : p.wide ? 640 : 540) * S);
        setContentView(card((int) (sh * 0.9f)), new ViewGroup.LayoutParams(width, ViewGroup.LayoutParams.WRAP_CONTENT));
        w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    /**
     * 2.54: una ventana que se pide tarde (la búsqueda de fotos que termina cuando StradaOS ya se cerró o se volvió a
     * crear) no se abre. Antes Android lanzaba BadTokenException y StradaOS se cerraba (visto en una NWD K2001).
     */
    @Override public void show() {
        if (gone(getContext())) { Guard.note("ventana que no se abrió: la pantalla ya estaba cerrada"); return; }
        try { super.show(); }
        catch (android.view.WindowManager.BadTokenException e) { Guard.note("ventana que no se abrió: " + e.getMessage()); }
    }

    /** La actividad dueña de la ventana ya terminó (el contexto viene envuelto en el tema de la ventana). */
    private static boolean gone(Context c) {
        for (int i = 0; i < 10 && c != null; i++) {
            if (c instanceof android.app.Activity) {
                android.app.Activity a = (android.app.Activity) c;
                return a.isFinishing() || (android.os.Build.VERSION.SDK_INT >= 17 && a.isDestroyed());
            }
            c = c instanceof android.content.ContextWrapper ? ((android.content.ContextWrapper) c).getBaseContext() : null;
        }
        return false;
    }

    /** Cuántas ventanas de StradaOS hay abiertas (2.53): con alguna, la de Waze o Maps se esconde (Android la pinta por encima). */
    static int open;
    static Runnable onChange;
    private boolean counted;

    @Override protected void onStart() {
        super.onStart();
        if (!counted) { counted = true; open++; changed(); }
    }

    @Override protected void onStop() {
        super.onStop();
        if (counted) { counted = false; open = Math.max(0, open - 1); changed(); }
    }

    private static void changed() { Runnable r = onChange; if (r != null) r.run(); }

    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e) {
        View d = getWindow().getDecorView();
        if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) Sounds.quiet(d, e.getX(), e.getY());
        boolean used = super.dispatchTouchEvent(e);
        Sounds.touch(d, e, used);
        return used;
    }

    private int px(float v) { return (int) (v * S); }

    private TextView text(CharSequence t, float size, int color, boolean bold) {
        TextView v = new TextView(getContext());
        v.setText(t);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * S * Main.FONT);
        v.setTypeface(Typeface.create("sans-serif", bold ? Typeface.BOLD : Typeface.NORMAL));
        return v;
    }

    private GradientDrawable round(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(r * S);
        return d;
    }

    /** Mezcla un color con negro (oscuro) o blanco (claro) para el estado «presionado». */
    static int pressedOf(int color) {
        int k = Main.LIGHT ? 0 : 255;
        float f = 0.14f;
        int r = (int) (Color.red(color) + (k - Color.red(color)) * f), g = (int) (Color.green(color) + (k - Color.green(color)) * f),
            b = (int) (Color.blue(color) + (k - Color.blue(color)) * f);
        return Color.argb(255, r, g, b);
    }

    private Drawable button(int color, float r) {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, round(pressedOf(color), r));
        d.addState(new int[0], round(color, r));
        return d;
    }

    /** Fondo de una fila de lista: transparente, y al tocarla un recuadro redondeado que no llega a los bordes. */
    private Drawable rowBg() {
        StateListDrawable d = new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_pressed}, new InsetDrawable(round(Main.INNER, 14), px(10), px(1), px(10), px(1)));
        d.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
        return d;
    }

    private View card(int maxH) {
        Context c = getContext();
        Card card = new Card(c, maxH);
        GradientDrawable bg = round(Main.CARD, 28);
        bg.setStroke(Math.max(1, px(1)), Main.LIGHT ? 0x1A000000 : 0x26FFFFFF);
        card.setBackground(bg);

        CharSequence title = p.t(p.title);
        boolean hasTitle = title != null && title.length() > 0;
        boolean hasButtons = p.posT != null || p.negT != null || p.neuT != null;
        boolean hasList = p.items != null || p.adapter != null;
        boolean custom = !hasTitle && p.customTitle != null;
        card.setPadding(0, px(hasTitle ? 22 : custom ? 0 : 14), 0, px(hasButtons ? big ? 20 : 16 : big && p.items != null ? 24 : 14));

        if (custom) {
            // encabezado propio (desde 2.26 se perdía: TB no lo guardaba y el menú salía sin el kilometraje)
            View ct = p.customTitle;
            if (ct.getParent() instanceof ViewGroup) ((ViewGroup) ct.getParent()).removeView(ct);
            card.addView(ct);
        }

        if (hasTitle && big && p.items != null) card.addView(head(title, !hasButtons && p.cancelable));
        else if (hasTitle) {
            TextView t = text(title, big ? 27 : 21, Main.TEXT, true);
            t.setGravity(Gravity.CENTER_HORIZONTAL);
            t.setMaxLines(3);
            t.setEllipsize(TextUtils.TruncateAt.END);
            t.setPadding(px(28), 0, px(28), 0);
            card.addView(t);
            // rayita con el color de acento: la firma de las ventanas de StradaOS
            FrameLayout line = new FrameLayout(c);
            View pill = new View(c);
            pill.setBackground(round(Main.RED, 2));
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(38), px(4));
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            lp.topMargin = px(11);
            lp.bottomMargin = px(hasList ? 8 : 10);
            line.addView(pill, lp);
            card.addView(line);
        }

        CharSequence msg = p.diag && p.message != null ? pretty(p.translate ? I18n.lines(p.message.toString()) : p.message.toString())
                : p.t(p.message);
        if (msg != null && msg.length() > 0) {
            boolean brief = !p.diag && msg.length() <= 160 && msg.toString().indexOf('\n') < 0;
            TextView m = text(msg, p.diag ? big ? 17 : 14.5f : big ? 19.5f : 16, p.diag ? Main.TEXT : Main.SOFT, false);
            m.setLineSpacing(0, 1.22f);
            m.setGravity(brief ? Gravity.CENTER_HORIZONTAL : Gravity.LEFT);
            m.setPadding(px(28), px(4), px(28), px(hasList || p.view != null ? 8 : 12));
            if (!hasList && p.view == null) {
                ScrollView sv = new ScrollView(c);
                sv.addView(m);
                card.addView(sv);
                card.flex = sv;
            } else card.addView(m);
        }

        if (hasList && big && p.adapter == null) {
            View g = keys();
            card.addView(g);
            card.flex = g;
        } else if (hasList) {
            ListView lv = list();
            card.addView(lv);
            card.flex = lv;
        } else if (p.view != null) {
            View v = p.view;
            if (v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
            if (!scrolls(v)) {
                // contenido que no se desplaza solo: en pantallas bajas se puede deslizar en vez de quedar cortado
                ScrollView sv = new ScrollView(c);
                sv.addView(v, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                v = sv;
            }
            card.addView(v);
            card.flex = v;
        }

        if (hasButtons) card.addView(buttons(c));
        return card;
    }

    /** ¿La vista ya trae su propio desplazamiento (lista o ScrollView)? */
    private static boolean scrolls(View v) {
        if (v instanceof ScrollView || v instanceof AbsListView) return true;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) if (scrolls(g.getChildAt(i))) return true;
        }
        return false;
    }

    private ListView list() {
        final Context c = getContext();
        ListView lv = new ListView(c);
        lv.setCacheColorHint(Color.TRANSPARENT);
        lv.setSelector(new ColorDrawable(Color.TRANSPARENT));
        lv.setDivider(new InsetDrawable(new ColorDrawable(Main.LIGHT ? 0x14000000 : 0x18FFFFFF), px(26), 0, px(26), 0));
        lv.setDividerHeight(Math.max(1, px(1)));
        lv.setVerticalFadingEdgeEnabled(false);
        if (p.adapter != null) {
            lv.setSelector(rowBg());
            lv.setAdapter(p.adapter);
        } else {
            final CharSequence[] it = new CharSequence[p.items.length];
            for (int i = 0; i < it.length; i++) it[i] = p.t(p.items[i]);
            lv.setAdapter(new BaseAdapter() {
                public int getCount() { return it.length; }
                public Object getItem(int pos) { return it[pos]; }
                public long getItemId(int pos) { return pos; }
                public View getView(int pos, View cv, ViewGroup parent) {
                    boolean sel = p.single && pos == p.checked;
                    LinearLayout row = new LinearLayout(c);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setMinimumHeight(px(54));
                    row.setBackground(rowBg());   // antes del margen: en Android 4.x el fondo reemplaza el margen interno
                    row.setPadding(px(28), px(9), px(24), px(9));
                    TextView t = text(it[pos], 17, sel ? Main.RED : Main.TEXT, sel);
                    row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                    if (p.single) {
                        // elegido: círculo con el acento y un punto; los demás, un aro tenue
                        FrameLayout dot = new FrameLayout(c);
                        GradientDrawable ring = new GradientDrawable();
                        ring.setShape(GradientDrawable.OVAL);
                        if (sel) ring.setColor(Main.RED);
                        else { ring.setColor(Color.TRANSPARENT); ring.setStroke(Math.max(2, px(2)), Main.MUTED); }
                        dot.setBackground(ring);
                        if (sel) {
                            View in = new View(c);
                            GradientDrawable g = new GradientDrawable();
                            g.setShape(GradientDrawable.OVAL);
                            g.setColor(Color.WHITE);
                            in.setBackground(g);
                            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(9), px(9));
                            lp.gravity = Gravity.CENTER;
                            dot.addView(in, lp);
                        }
                        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(px(22), px(22));
                        dlp.leftMargin = px(12);
                        row.addView(dot, dlp);
                    }
                    return row;
                }
            });
            if (p.single && p.checked > 3) lv.setSelection(p.checked - 2);
        }
        lv.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> a, View v, int pos, long id) {
                if (p.itemsL != null) p.itemsL.onClick(Dlg.this, pos);
                if (!p.single) dismiss();   // igual que AlertDialog: las listas de una sola opción las cierra quien las abrió
            }
        });
        return lv;
    }

    /** Título a la izquierda y «Cerrar» a la derecha: una lista sin botones abajo no necesita bajar la mano para salir. */
    private View head(CharSequence title, boolean close) {
        LinearLayout r = new LinearLayout(getContext());
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(px(27), 0, px(27), px(18));
        TextView t = text(title, 27, Main.TEXT, true);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        if (close) {
            TextView b = Big.key(getContext(), I18n.t("Cerrar"), 20 * S * Main.FONT, S, Big.key(), Main.TEXT);
            b.setPadding(px(32), 0, px(32), 0);
            b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { cancel(); } });
            r.addView(b, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, px(Big.KEY)));
        }
        return r;
    }

    /** Las opciones como botones altos, en dos columnas si hay ancho; la elegida, con el acento y a la vista. */
    private View keys() {
        final Context c = getContext();
        int cols = width / S >= 760 ? 2 : 1, n = p.items.length;
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(27), px(2), px(27), px(4));
        LinearLayout row = null;
        final View[] chosen = new View[1];
        for (int i = 0; i < n; i++) {
            final int idx = i;
            if (i % cols == 0) {
                row = new LinearLayout(c);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                if (i > 0) lp.topMargin = px(11);
                box.addView(row, lp);
            }
            boolean sel = p.single && i == p.checked;
            Big.Key k = Big.key(c, p.t(p.items[i]), 20 * S * Main.FONT, S, sel ? Big.fill() : Main.BTN, sel ? Big.onFill() : Main.TEXT);
            k.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            k.setPadding(px(25), px(10), px(20), px(10));
            k.setMinimumHeight(px(76));
            k.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                if (p.itemsL != null) p.itemsL.onClick(Dlg.this, idx);
                if (!p.single) dismiss();   // ver list()
            } });
            if (sel) chosen[0] = row;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            if (i % cols > 0) lp.leftMargin = px(11);
            row.addView(k, lp);
        }
        if (row != null) for (int i = n; i % cols != 0; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1);
            lp.leftMargin = px(11);
            row.addView(new View(c), lp);
        }
        ScrollView sv = new ScrollView(c) {
            private boolean done;
            @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
                super.onLayout(ch, l, t, r, b);
                if (!done) { done = true; if (chosen[0] != null) scrollTo(0, Math.max(0, chosen[0].getTop() - (b - t - chosen[0].getHeight()) / 2)); }
            }
        };
        sv.setVerticalFadingEdgeEnabled(true);
        sv.setFadingEdgeLength(px(26));
        sv.addView(box);
        return sv;
    }

    private View buttons(Context c) {
        CharSequence[] txt = {p.t(p.neuT), p.t(p.negT), p.t(p.posT)};
        final DialogInterface.OnClickListener[] ls = {p.neuL, p.negL, p.posL};
        final int[] which = {DialogInterface.BUTTON_NEUTRAL, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_POSITIVE};
        int n = 0;
        float longest = 0;
        float ts = big ? 20 : 16;
        int bh = px(big ? Big.KEY : 50);
        TextView probe = text("", ts, Color.WHITE, true);
        for (CharSequence t : txt) if (t != null) { n++; longest = Math.max(longest, probe.getPaint().measureText(t.toString())); }
        float slot = (width - px(18) * 2 - px(10) * (n - 1)) / n;
        boolean stack = n > 1 && longest + px(28) > slot;   // textos largos: un botón debajo del otro
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        bar.setPadding(px(18), px(12), px(18), 0);
        int added = 0;
        for (int k = 0; k < 3; k++) {
            final int i = stack ? 2 - k : k;   // apilados: el principal arriba
            if (txt[i] == null) continue;
            boolean main = i == 2;
            TextView b = text(txt[i], ts, main ? big ? Big.onFill() : Color.WHITE : Main.TEXT, true);
            b.setGravity(Gravity.CENTER);
            b.setSingleLine(true);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setBackground(button(main ? big ? Big.fill() : Main.RED : Main.BTN, big ? 21 : 25));
            b.setPadding(px(12), 0, px(12), 0);
            b.setClickable(true);
            b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
                if (ls[i] != null) ls[i].onClick(Dlg.this, which[i]);
                dismiss();
            }});
            LinearLayout.LayoutParams lp = stack ? new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, bh)
                    : new LinearLayout.LayoutParams(0, bh, 1);
            if (added > 0) { if (stack) lp.topMargin = px(10); else lp.leftMargin = px(10); }
            bar.addView(b, lp);
            added++;
        }
        return bar;
    }

    /**
     * Texto de diagnóstico con formato: en cada línea (y en cada parte separada por « · ») el nombre del dato va
     * en gris y el valor en el color del texto; ✓ en verde y ✗ en rojo.
     */
    static CharSequence pretty(String s) {
        if (s == null) return null;
        SpannableStringBuilder b = new SpannableStringBuilder(s);
        int at = 0;
        for (String line : s.split("\n", -1)) {
            int lead = 0;
            while (lead < line.length() && line.charAt(lead) == ' ') lead++;
            if (lead < line.length()) {
                char first = line.charAt(lead);
                if (first == '✓') b.setSpan(new ForegroundColorSpan(0xFF3DDC84), at + lead, at + lead + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                else if (first == '✗') b.setSpan(new ForegroundColorSpan(0xFFFF5A4F), at + lead, at + lead + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            int seg = lead;
            while (seg < line.length()) {
                int end = line.indexOf(" · ", seg);
                if (end < 0) end = line.length();
                int colon = line.indexOf(": ", seg);
                if (colon < 0 && line.endsWith(":") && end == line.length()) colon = line.length() - 1;
                if (colon > seg && colon < end && colon - seg <= 64)
                    b.setSpan(new ForegroundColorSpan(Main.MUTED), at + seg, at + colon + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                seg = end + 3;
            }
            at += line.length() + 1;
        }
        return b;
    }

    /**
     * La tarjeta: apila sus partes y, si no caben en el alto disponible, solo se encoge la parte «flexible»
     * (el mensaje, la lista o el contenido propio, que se desplazan); el título y los botones siempre se ven.
     */
    static class Card extends ViewGroup {
        private final int maxH;
        View flex;

        Card(Context c, int maxH) { super(c); this.maxH = maxH; }

        @Override
        protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            int limit = maxH;
            if (MeasureSpec.getMode(hSpec) != MeasureSpec.UNSPECIFIED) limit = Math.min(limit, MeasureSpec.getSize(hSpec));
            int cw = MeasureSpec.makeMeasureSpec(Math.max(0, w - getPaddingLeft() - getPaddingRight()), MeasureSpec.EXACTLY);
            int used = getPaddingTop() + getPaddingBottom();
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                if (ch == flex || ch.getVisibility() == GONE) continue;
                ch.measure(cw, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                used += ch.getMeasuredHeight();
            }
            if (flex != null && flex.getVisibility() != GONE) {
                int room = Math.max(limit - used, Math.min(limit / 3, 160));
                flex.measure(cw, MeasureSpec.makeMeasureSpec(room, MeasureSpec.AT_MOST));
                used += flex.getMeasuredHeight();
            }
            setMeasuredDimension(w, used);
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int y = getPaddingTop(), x = getPaddingLeft();
            for (int i = 0; i < getChildCount(); i++) {
                View ch = getChildAt(i);
                if (ch.getVisibility() == GONE) continue;
                ch.layout(x, y, x + ch.getMeasuredWidth(), y + ch.getMeasuredHeight());
                y += ch.getMeasuredHeight();
            }
        }
    }
}
