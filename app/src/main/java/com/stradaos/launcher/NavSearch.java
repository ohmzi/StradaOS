package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/**
 * Buscar a dónde ir, con el aspecto del inicio sobre el mapa: flota a la derecha, sin cuadros, y deja ver el carro. Arriba se
 * escribe o se dicta; debajo se elige quién guía (StradaOS o Google Maps) y salen los lugares; al elegir uno, las rutas.
 */
final class NavSearch extends FrameLayout {
    interface Host {
        void voice();
        /** Busca (parcial: mientras se escribe). */
        void find(String q, boolean partial, Nav.SearchCb cb);
        void category(String key, Nav.SearchCb cb);
        void routes(Nav.Place to, Nav.RoutesCb cb);
        /** Autonomía del carro en km, y lo que se quiere que quede al llegar; NaN si no se sabe o está apagado. */
        double range();
        double margin();
        /** Gasolineras del mapa descargado cerca de la ruta, hasta esa distancia (km). */
        void stations(Nav.Route r, double km, StationsCb cb);
        void routesVia(Nav.Place stop, Nav.Place to, Nav.RoutesCb cb);
        void preview(Nav.Route r, List<Nav.Route> all);
        void start(Nav.Route r);
        void google(Nav.Place p, String text);
        void guide(boolean google);
        void saveHere(String key);
        void maps();
        void close();
    }

    interface StationsCb { void on(List<FuelPlan.Station> l); }

    private static final float X0 = 850, WIDE = 960;
    private final Host host;
    private final int ink, soft, base, accent;
    private final float u;
    private final EditText box;
    private final LinearLayout list, tabs, chips;
    private final TextView[] tab = new TextView[2];
    private final TextView clear;
    private final boolean hasMaps, hasFile, online, mph;
    private boolean google;
    private int seq;
    private Bitmap veil;
    private final Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);

    NavSearch(Context c, float u, int ink, int soft, int base, int accent, boolean google, boolean hasMaps, boolean hasFile, boolean online, boolean mph, Bitmap glass, Bitmap mic, Host host) {
        super(c);
        this.host = host; this.u = u; this.ink = ink; this.soft = soft; this.base = base; this.accent = accent;
        this.google = google && hasMaps; this.hasMaps = hasMaps; this.hasFile = hasFile; this.online = online; this.mph = mph;
        setWillNotDraw(false);

        LinearLayout bar = row();
        bar.setBackground(round(Floating.alpha(ink, 0.10f), 34));
        bar.setPadding(px(26), 0, px(8), 0);
        bar.addView(image(glass, soft), new LinearLayout.LayoutParams(px(32), px(32)));
        box = new EditText(c);
        box.setBackground(null);
        box.setSingleLine(true);
        box.setHint(I18n.t("Dirección o lugar"));
        box.setTextColor(ink); box.setHintTextColor(soft);
        box.setTextSize(TypedValue.COMPLEX_UNIT_PX, 28 * u);
        box.setPadding(px(18), 0, px(10), 0);
        box.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        box.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_POSTAL_ADDRESS | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        bar.addView(box, new LinearLayout.LayoutParams(0, -1, 1));
        clear = text("✕", 24, soft, false);
        clear.setGravity(Gravity.CENTER);
        clear.setVisibility(INVISIBLE);
        clear.setOnClickListener(new OnClickListener() { public void onClick(View v) { box.setText(""); home(); keyboard(true); } });
        bar.addView(clear, new LinearLayout.LayoutParams(px(54), -1));
        ImageView m = image(mic, 0xFFFFFFFF);
        m.setBackground(round(accent, 26));
        m.setPadding(px(11), px(11), px(11), px(11));
        m.setContentDescription(I18n.t("Dictar"));
        m.setOnClickListener(new OnClickListener() { public void onClick(View v) { keyboard(false); NavSearch.this.host.voice(); } });
        bar.addView(m, new LinearLayout.LayoutParams(px(52), px(52)));
        put(bar, 0, 88, WIDE - 74, 68);
        TextView x = text("✕", 30, ink, false);
        x.setGravity(Gravity.CENTER);
        x.setContentDescription(I18n.t("Cerrar"));
        x.setOnClickListener(new OnClickListener() { public void onClick(View v) { done(); } });
        put(x, WIDE - 62, 88, 62, 68);

        tabs = row();
        tabs.addView(text("Guía", 20, soft, false));
        for (int i = 0; i < 2; i++) {
            final int k = i;
            tab[i] = text(i == 0 ? "StradaOS" : "Google Maps", 20, ink, true);
            tab[i].setGravity(Gravity.CENTER);
            tab[i].setPadding(px(22), 0, px(22), 0);
            tab[i].setOnClickListener(new OnClickListener() { public void onClick(View v) { setGuide(k == 1); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, px(44));
            lp.leftMargin = px(i == 0 ? 16 : 8);
            tabs.addView(tab[i], lp);
        }
        tabs.setVisibility(hasMaps ? VISIBLE : GONE);
        put(tabs, 4, 168, 500, 48);

        chips = row();
        chips.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        put(chips, hasMaps ? 440 : 0, 168, WIDE - (hasMaps ? 440 : 0), 48);
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(c);
        sv.setVerticalScrollBarEnabled(false);
        sv.setVerticalFadingEdgeEnabled(true); sv.setFadingEdgeLength(px(26));
        sv.addView(list);
        put(sv, 0, 226, WIDE, 372);

        box.setOnEditorActionListener(new TextView.OnEditorActionListener() { public boolean onEditorAction(TextView v, int id, KeyEvent e) {
            if (id != EditorInfo.IME_ACTION_SEARCH && (e == null || e.getKeyCode() != KeyEvent.KEYCODE_ENTER || e.getAction() != KeyEvent.ACTION_DOWN)) return false;
            keyboard(false);
            search(false);
            return true;
        }});
        box.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) { }
            public void onTextChanged(CharSequence s, int a, int b, int d) { }
            public void afterTextChanged(Editable e) {
                clear.setVisibility(e.length() > 0 ? VISIBLE : INVISIBLE);
                removeCallbacks(later);
                seq++;
                if (e.toString().trim().length() >= 3) postDelayed(later, 500); else if (e.length() == 0) home();
            }
        });
        setGuide(this.google);
        setAlpha(0); animate().alpha(1).setDuration(220);
    }

    private final Runnable later = new Runnable() { public void run() { search(true); } };

    // ── piezas ──
    private int px(float v) { return Math.round(v * u); }
    private GradientDrawable round(int color, float r) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(r * u); return d; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(getContext()); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void put(View v, float x, float y, float w, float h) { LayoutParams lp = new LayoutParams(px(w), px(h)); lp.leftMargin = px(X0 + x); lp.topMargin = px(y); addView(v, lp); }
    private ImageView image(Bitmap b, int color) { ImageView v = new ImageView(getContext()); v.setImageBitmap(b); v.setColorFilter(color); return v; }
    private TextView text(String s, float size, int color, boolean bold) {
        TextView v = new TextView(getContext());
        v.setText(I18n.t(s)); v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * u); v.setTextColor(color); v.setIncludeFontPadding(false);
        v.setSingleLine(true); v.setEllipsize(TextUtils.TruncateAt.END);
        v.setTypeface(android.graphics.Typeface.create(bold ? "sans-serif-medium" : "sans-serif", android.graphics.Typeface.NORMAL));
        return v;
    }

    private void chip(String label, final Runnable act) {
        TextView v = text(label, 20, ink, false);
        v.setGravity(Gravity.CENTER);
        v.setPadding(px(18), 0, px(18), 0);
        v.setBackground(round(Floating.alpha(ink, 0.08f), 22));
        v.setOnClickListener(new OnClickListener() { public void onClick(View x) { act.run(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, px(44));
        lp.leftMargin = px(8);
        chips.addView(v, lp);
    }

    private void note(String s, int color, Runnable act) { item("", s, color, "", false, act); }

    /** Un renglón: nombre, detalle debajo y algo a la derecha. */
    private View item(String name, String sub, int subColor, String right, boolean on, final Runnable act) {
        LinearLayout r = row();
        r.setPadding(px(22), 0, px(22), 0);
        if (on) r.setBackground(round(Floating.alpha(ink, 0.10f), 20));
        LinearLayout t = new LinearLayout(getContext());
        t.setOrientation(LinearLayout.VERTICAL);
        if (name.length() > 0) { TextView n = text("", 26, ink, false); n.setText(name); t.addView(n); }
        if (sub.length() > 0) {
            TextView d = text("", name.length() > 0 ? 18 : 21, subColor, false);
            d.setText(sub); d.setPadding(0, px(name.length() > 0 ? 5 : 0), 0, 0);
            if (name.length() == 0) { d.setSingleLine(false); d.setMaxLines(3); d.setLineSpacing(0, 1.15f); }
            t.addView(d);
        }
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        if (right.length() > 0) { TextView e = text("", 22, soft, false); e.setText(right); e.setPadding(px(16), 0, 0, 0); r.addView(e); }
        if (act != null) r.setOnClickListener(new OnClickListener() { public void onClick(View v) { act.run(); } });
        list.addView(r, new LinearLayout.LayoutParams(-1, name.length() > 0 ? px(74) : -2));
        if (name.length() == 0) r.setPadding(px(22), px(14), px(22), px(14));
        return r;
    }

    // ── estados ──
    private void setGuide(boolean g) {
        google = g && hasMaps;
        for (int i = 0; i < 2; i++) { boolean on = (i == 1) == google; tab[i].setBackground(on ? round(Floating.alpha(ink, 0.16f), 22) : null); tab[i].setTextColor(on ? ink : soft); }
        host.guide(google);
        if (box.length() >= 3) search(false); else home();
    }

    private void home() {
        list.removeAllViews(); chips.removeAllViews();
        saved("nav_home", "Casa"); saved("nav_work", "Trabajo");
        if (hasFile) { cat("fuel", "Gasolina"); cat("food", "Comida"); cat("parking", "Parqueo"); }
        if (!google && !hasFile) note(I18n.t(online ? "Para guiarte sin internet, descarga el mapa de tu estado. Toca aquí" : "Sin internet y sin el mapa de tu estado no hay cómo calcular la ruta. Toca aquí para descargarlo con Wi-Fi"), 0xFFFFB02E, new Runnable() { public void run() { host.maps(); } });
        if (google) note(I18n.t("Google Maps calcula y habla, también con tus mapas descargados. Aquí ves cada giro; la línea de la ruta solo la dibuja Google"), soft, null);
        int n = 0;
        for (Nav.Place q : Nav.favorites(getContext())) if (n++ < 6) place(q, "★  " + q.name);
        for (Nav.Place q : Nav.recents(getContext())) if (n++ < 12) place(q, q.name);
    }

    private void saved(final String key, final String label) {
        final Nav.Place s = Nav.savedPlace(getContext(), key);
        chip(label, new Runnable() { public void run() { if (s != null) pick(s); else host.saveHere(key); } });
    }

    private void cat(final String key, final String label) {
        chip(label, new Runnable() { public void run() { final int q = ++seq; keyboard(false); busy(); host.category(key, cb(q, null, null)); } });
    }

    private void busy() { list.removeAllViews(); note(I18n.t("Buscando…"), soft, null); }

    // ── fallas ──
    private Runnable redo;
    private int redoSeq;
    private final NetBack netBack = new NetBack(new Runnable() { public void run() { if (redo != null && redoSeq == seq) redo.run(); } });
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); netBack.start(getContext()); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); netBack.stop(); }

    /** Qué pasó y un botón para repetirlo. Si vuelve la red y nadie ha tocado nada, se repite solo. */
    private void failed(String error, Runnable again) {
        note(error, Main.LIGHT ? 0xFF9A5B00 : 0xFFFFB02E, null);
        item(I18n.t("Intentar de nuevo"), "", soft, "›", true, again);
        space();
        redo = again; redoSeq = seq;
    }
    private void space() { list.addView(new View(getContext()), new LinearLayout.LayoutParams(-1, px(10))); }

    private Nav.SearchCb cb(final int q, final String text, final Runnable again) {
        return new Nav.SearchCb() { public void onResult(List<Nav.Place> l, String error) {
            if (q != seq) return;
            list.removeAllViews();
            if (google && text != null) item(I18n.t("Buscar en Google Maps") + ": " + text, I18n.t("Google encuentra la dirección"), soft, "›", true, new Runnable() { public void run() { host.google(null, text); } });
            if (l == null && error != null && again != null) { failed(error, again); return; }
            if (l == null || l.isEmpty()) { note(error != null && l == null ? error : I18n.t("No se encontraron resultados"), soft, null); return; }
            for (Nav.Place s : l) place(s, s.name);
        }};
    }

    private void search(boolean partial) {
        String t = box.getText().toString().trim();
        if (t.length() == 0) return;
        removeCallbacks(later);
        int q = ++seq;
        if (!partial) busy();
        host.find(t, partial, cb(q, t, new Runnable() { public void run() { search(false); } }));
    }

    private void place(final Nav.Place s, String name) { item(name, s.sub == null ? "" : s.sub, soft, "", false, new Runnable() { public void run() { pick(s); } }); }

    /** Lo dictado: se escribe y se busca. */
    void say(String t) { box.setText(t); box.setSelection(box.length()); search(false); }

    private void pick(final Nav.Place s) {
        keyboard(false);
        if (google) { host.google(s, null); return; }
        final int q = ++seq;
        list.removeAllViews();
        note(I18n.t("Calculando ruta…"), soft, null);
        host.routes(s, new Nav.RoutesCb() { public void onRoutes(List<Nav.Route> l, String error) {
            if (q != seq) return;
            if (l == null || l.isEmpty()) {
                list.removeAllViews();
                failed(error != null ? error : I18n.t("No se encontró ruta"), new Runnable() { public void run() { pick(s); } });
                if (hasMaps) item(I18n.t("Probar con Google Maps"), s.name, soft, "›", true, new Runnable() { public void run() { host.google(s, null); } });
                return;
            }
            check(s, l);
        }});
    }

    /** ¿Alcanza la gasolina? Si sí, se ven las rutas como siempre, con lo que quedaría. Si no, primero eso. */
    private void check(final Nav.Place s, final List<Nav.Route> l) {
        final double range = host.range(), km = l.get(0).totalDistM / 1000, margin = host.margin();
        if (!FuelPlan.tight(range, km, margin)) { routes(s, l, 0); return; }
        host.preview(l.get(0), l);
        final int q = seq;
        host.stations(l.get(0), Math.min(km, range), new StationsCb() { public void on(List<FuelPlan.Station> st) { if (q == seq) fuel(s, l, FuelPlan.of(range, km, margin, st), st); } });
    }

    private void fuel(final Nav.Place s, final List<Nav.Route> l, final FuelPlan f, List<FuelPlan.Station> st) {
        list.removeAllViews(); chips.removeAllViews();
        TextView t = text("", 30, ink, true);
        t.setText(s.name); t.setPadding(px(22), px(6), px(22), px(6));
        list.addView(t);
        list.addView(new FuelView(getContext(), u, f, st, ink, soft, base), new LinearLayout.LayoutParams(px(WIDE), px(132)));
        boolean out = f.left < 0;
        TextView a = text("", 30, Main.LIGHT ? 0xFF9A5B00 : 0xFFFFC86E, false);
        a.setText(out ? I18n.t("Te faltarían unos") + " " + round(-f.left) : I18n.t("Llegarías con solo unos") + " " + round(f.left));
        a.setPadding(px(22), px(4), px(22), px(6));
        list.addView(a);
        TextView b = text("", 20, soft, false);
        b.setText(f.stop == null ? I18n.t(hasFile ? "No hay gasolineras a tu alcance en esta ruta. Carga antes de salir" : "Carga antes de salir. Con el mapa de tu estado descargado se buscan gasolineras en la ruta")
            : I18n.t("Carga en") + " " + f.stop.name + ". " + I18n.t("Llegas ahí con unos") + " " + round(f.range - f.stop.at));
        b.setPadding(px(22), 0, px(22), px(14));
        list.addView(b);
        LinearLayout r = row();
        r.setPadding(px(10), 0, 0, 0);
        if (f.stop != null) r.addView(big("Agregar esta parada", accent, 0xFFFFFFFF, new Runnable() { public void run() { via(s, f.stop); } }));
        View go = big(f.stop != null ? "Iniciar sin parar" : "Iniciar", f.stop != null ? Floating.alpha(ink, 0.13f) : accent, f.stop != null ? ink : 0xFFFFFFFF, new Runnable() { public void run() { host.start(l.get(0)); } });
        r.addView(go);
        list.addView(r);
    }

    private static String round(double km) { return I18n.integer(Math.round(Units.to("km", (float) km))) + " " + Units.unit("km"); }

    private View big(String label, int color, int ink, final Runnable act) {
        TextView v = text(label, 24, ink, true);
        v.setGravity(Gravity.CENTER); v.setPadding(px(34), 0, px(34), 0); v.setBackground(round(color, 32));
        v.setOnClickListener(new OnClickListener() { public void onClick(View x) { act.run(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, px(64));
        lp.rightMargin = px(18); v.setLayoutParams(lp);
        return v;
    }

    /** Con la parada: se recalcula y se confirma. */
    private void via(final Nav.Place to, final FuelPlan.Station st) {
        final int q = ++seq;
        list.removeAllViews();
        note(I18n.t("Calculando ruta…"), soft, null);
        final Nav.Place stop = Nav.pointPlace(st.lat, st.lon);
        stop.name = st.name;
        host.routesVia(stop, to, new Nav.RoutesCb() { public void onRoutes(final List<Nav.Route> l, String error) {
            if (q != seq) return;
            if (l == null || l.isEmpty()) { list.removeAllViews(); failed(error != null ? error : I18n.t("No se encontró ruta"), new Runnable() { public void run() { via(to, st); } }); return; }
            fuelled = st.name;
            routes(to, l, 0);
            fuelled = null;
        }});
    }

    private String fuelled;

    private void routes(final Nav.Place s, final List<Nav.Route> l, final int sel) {
        list.removeAllViews(); chips.removeAllViews();
        host.preview(l.get(sel), l);
        TextView t = text("", 30, ink, true);
        t.setText(s.name); t.setPadding(px(22), px(6), px(22), px(12));
        list.addView(t);
        for (int i = 0; i < Math.min(3, l.size()); i++) {
            final int k = i;
            Nav.Route r = l.get(i);
            long m = Math.max(1, Math.round(r.totalDurS / 60));
            String time = m >= 60 ? m / 60 + " h " + m % 60 + " min" : m + " min", via = via(r);
            item(time + "  ·  " + Nav.fmtStepDist(r.totalDistM, mph), (i == 0 && l.size() > 1 ? I18n.t("Más rápida") + (via.length() > 0 ? "  ·  " : "") : "") + via + (r.offline ? (via.length() > 0 || i == 0 && l.size() > 1 ? "  ·  " : "") + I18n.t("Sin internet, aproximada") : ""), soft, Nav.fmtClockEta(getContext(), r.totalDurS), i == sel, new Runnable() { public void run() { routes(s, l, k); } });
        }
        double range = host.range(), left = range - l.get(sel).totalDistM / 1000;
        if (fuelled != null) note(I18n.t("Con parada en") + " " + fuelled, Main.LIGHT ? 0xFF1B7F4E : FlowView.GREEN, null);
        else if (range > 0 && left > 0) note(I18n.t("Alcanza la gasolina") + "  ·  " + I18n.t("al llegar te quedan unos") + " " + round(left), soft, null);
        TextView go = text("Iniciar", 26, 0xFFFFFFFF, true);
        go.setGravity(Gravity.CENTER);
        go.setBackground(round(accent, 32));
        go.setOnClickListener(new OnClickListener() { public void onClick(View v) { host.start(l.get(sel)); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(260), px(64));
        lp.topMargin = px(16); lp.leftMargin = px(10);
        list.addView(go, lp);
    }

    /** La calle por la que más se anda. */
    static String via(Nav.Route r) {
        java.util.HashMap<String, Double> m = new java.util.HashMap<String, Double>();
        String best = ""; double top = 0;
        for (Nav.Step s : r.steps) {
            if (s.street == null || s.street.length() == 0) continue;
            double d = (m.containsKey(s.street) ? m.get(s.street) : 0) + s.distM;
            m.put(s.street, d);
            if (d > top) { top = d; best = s.street; }
        }
        return best.length() == 0 ? "" : I18n.t("Por") + " " + best;
    }

    void keyboard(final boolean yes) {
        final InputMethodManager im = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im == null) return;
        if (!yes) { im.hideSoftInputFromWindow(getWindowToken(), 0); box.clearFocus(); return; }
        box.requestFocus();
        postDelayed(new Runnable() { public void run() { im.showSoftInput(box, 0); } }, 120);
    }

    void done() { seq++; removeCallbacks(later); keyboard(false); host.close(); }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        super.onSizeChanged(w, h, ow, oh);
        int bw = 96, bh = 36; int[] q = new int[bw * bh];
        for (int y = 0; y < bh; y++) for (int x = 0; x < bw; x++) {
            float fx = (x + 0.5f) / bw * w / u, fy = (y + 0.5f) / bh * h / u;
            q[y * bw + x] = Floating.alpha(base, 0.97f * ramp(fx, 690, 850) * ramp(fy, 30, 90) * (1 - ramp(fy, 590, 640)));
        }
        veil = Bitmap.createBitmap(q, bw, bh, Bitmap.Config.ARGB_8888);
    }
    private static float ramp(float v, float a, float b) { v = Math.max(0, Math.min(1, (v - a) / (b - a))); return v * v * (3 - 2 * v); }
    @Override protected void onDraw(Canvas c) { if (veil != null) c.drawBitmap(veil, null, new RectF(0, 0, getWidth(), getHeight()), p); }
    /** A la izquierda queda el carro y abajo la barra: esos toques siguen de largo. */
    @Override public boolean onTouchEvent(android.view.MotionEvent e) { return e.getX() / u > X0 - 60 && e.getY() / u > 70 && e.getY() / u < 610; }
}
