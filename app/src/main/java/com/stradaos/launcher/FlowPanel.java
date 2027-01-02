package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Pantalla completa del flujo de energía: junta los datos ({@link Flow}, {@link Mtc}) y los pasa al dibujo ({@link FlowView}). */
final class FlowPanel extends FrameLayout {
    interface Source {
        /** Velocidad de ahora o NaN. */
        float kmh();
        /** Datos de la caja CAN o null. */
        Mtc.Car car();
        /** Estado de {@link Flow}, que se sigue también con esta pantalla cerrada. */
        int state();
        /** ¿Es híbrido? y ¿se estima quién mueve las ruedas? (ver {@link Flow#plain}) */
        boolean hybrid();
        boolean split();
        /** ¿Se está usando el acelerómetro? (ver {@link Motion}) */
        boolean feels();
        Trips trips();
        /** Luces, puertas, reversa y ruedas (ver {@link FlowView#outside}). */
        void outside(FlowView v);
        void openTrips();
        void close();
    }

    private final Source src;
    private static int shown = Trips.DRIVE;     // la vista elegida se recuerda hasta que se cierre StradaOS
    private float touchX, touchY;
    private final FlowView view;
    private float bar = -1;
    private final String chartLabel;

    FlowPanel(Context c, float k, Source source) {
        super(c);
        src = source;
        setClickable(true);     // lo de abajo no recibe los toques
        view = new FlowView(c);
        chartLabel = I18n.t("Consumo instantáneo") + " · " + I18n.t("últimos 2 minutos");
        addView(view, new LayoutParams(-1, -1));
        view.setOnTouchListener(new OnTouchListener() { public boolean onTouch(View v, MotionEvent e) { touchX = e.getX(); touchY = e.getY(); return false; } });
        view.setOnClickListener(new OnClickListener() { public void onClick(View v) {
            if (view.onNumbers(touchX, touchY)) { shown = (shown + 1) % Trips.VIEWS; show(); }
        }});

        LinearLayout bar = new LinearLayout(c);
        TextView trips = button(c, k, "Viajes");
        trips.setOnClickListener(new OnClickListener() { public void onClick(View v) { src.openTrips(); } });
        bar.addView(trips, new LinearLayout.LayoutParams(-2, Math.round(50 * k)));
        TextView x = button(c, k, "Cerrar");
        x.setOnClickListener(new OnClickListener() { public void onClick(View v) { src.close(); } });
        LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(-2, Math.round(50 * k));
        xp.leftMargin = Math.round(12 * k);
        bar.addView(x, xp);
        LayoutParams p = new LayoutParams(-2, -2, Gravity.TOP | Gravity.RIGHT);
        p.topMargin = Math.round(22 * k);
        p.rightMargin = Math.round(40 * k);
        addView(bar, p);
        show();
    }

    private static TextView button(Context c, float k, String label) {
        TextView x = new TextView(c);
        x.setText(I18n.t(label));
        x.setTextColor(FlowView.INK);
        x.setTextSize(TypedValue.COMPLEX_UNIT_PX, 16 * k);
        x.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        x.setGravity(Gravity.CENTER);
        x.setPadding(Math.round(22 * k), 0, Math.round(22 * k), 0);
        GradientDrawable b = new GradientDrawable();
        b.setColor(0x1FFFFFFF);
        b.setStroke(Math.max(1, Math.round(k)), 0x2EFFFFFF);
        b.setCornerRadius(26 * k);
        x.setBackground(b);
        return x;
    }

    /** 10 veces por segundo mientras se ve; sin verse, nada. */
    private final Runnable tick = new Runnable() { public void run() { show(); postDelayed(this, 100); } };

    @Override protected void onWindowVisibilityChanged(int v) {
        super.onWindowVisibilityChanged(v);
        removeCallbacks(tick);
        if (v == VISIBLE) post(tick);
    }

    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }

    private void show() {
        Mtc.Car c = src.car();
        float kmh = src.kmh();
        int s = src.state();
        boolean split = src.split();
        view.hybrid(src.hybrid());
        view.texts(!split ? "" : I18n.t(src.feels() ? "Estimado con el consumo, el GPS y el movimiento" : "Estimado con el consumo y el GPS"), c != null && c.eco >= 0 || view.charted() ? chartLabel : "");
        if (c == null || c.eco < 0) bar = -1; else bar = bar < 0 ? c.eco : bar + (c.eco - bar) * 0.4f;
        String t = I18n.t(Flow.title(s));
        if (!t.equals(getContentDescription())) setContentDescription(t);
        num(0, Float.isNaN(kmh) ? null : I18n.integer(Math.round(Units.to("km/h", kmh))), Units.unit("km/h"));
        num(1, c == null || Double.isNaN(c.range) ? "" : I18n.integer(Math.round(Units.to("km", (float) c.range))), c == null || Double.isNaN(c.range) ? "" : I18n.t("Autonomía") + " · " + Units.unit("km"));
        Trips tr = src.trips();
        Trips.Sum v = tr == null ? new Trips.Sum() : tr.view(shown, System.currentTimeMillis());
        view.group(I18n.t(Trips.NAMES[shown]), shown, Trips.VIEWS);
        String d = TripsPanel.dist(v.km), a = TripsPanel.avg(v);
        num(2, d.substring(0, d.lastIndexOf(' ')), Units.unit("km"));
        num(3, a.substring(0, a.lastIndexOf(' ')), Units.unit("L/100 km"));
        temp(0, Obd.COOLANT, "Refrigerante");
        temp(1, Obd.OILT, "Aceite");
        src.outside(view);
        view.set(s, t, I18n.t(Flow.detail(s, split)), kmh / 1.609344f, bar);
    }

    /** Temperaturas del motor: la caja CAN no las manda, solo un escáner OBD. Sin lectura reciente no se ve nada. */
    private void temp(int i, Obd.Sensor s, String name) {
        boolean on = Obd.fresh(s);
        view.temp(i, on ? s.text() : null, on ? I18n.t(name) + " · " + s.dunit() : "", s.level);
    }

    private void num(int i, String v, String u) { view.number(i, v == null ? "—" : v, u); }
}
