package com.stradaos.launcher;

import android.content.Context;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

/**
 * La llegada del carro, al cambiarlo en Ajustes y volver al inicio. El sedán entra de noche a un estacionamiento, da dos
 * donas y de la última cae en su sitio; la SUV sube y baja una loma de piedra en el desierto y se estaciona. Mientras se
 * detiene, el lugar se deshace sobre el mapa y el carro queda siendo el del inicio. Unos 10 segundos, con su sonido.
 * Tocarla, Atrás o empezar a andar la salta. La dibuja {@link CarStage}.
 */
final class CarArrival extends FrameLayout implements Floating.Greeting {
    interface Host {
        /** ¿El inicio tiene el carro a la izquierda? Si no, el carro se va con el lugar. */
        boolean carHome();
        boolean lights();
        boolean moving();
        /** Cuánto se ve el carro del inicio: 0 mientras este no ha llegado. */
        void homeCar(float v);
        /** false: el inicio está tapado del todo y no hace falta dibujarlo. */
        void homeDrawn(boolean yes);
        /** ¿Ya cargó el sonido, o no va a sonar? */
        boolean soundReady();
        /** Empieza el sonido. Devuelve cuándo se oye (uptimeMillis), para ir a la par. */
        long sound();
        void hush();
        void end();
    }

    private static final long DARK = 260, LOAD_MAX = 7000, SOUND_MAX = 1500, OUT = 350;
    private final Host host;
    private final float[] color;
    private final View dark;
    private final long made = SystemClock.uptimeMillis();
    private CarStage.Kit kit;
    private CarStage stage;
    private long ready, darkAt, startAt, leftAt;
    private float fadeAt;                                            // desde cuándo se deshace el lugar, en segundos
    private boolean ended, sounding;
    /** Solo pruebas: quieta en ese instante (ms), y paciente: no se salta aunque esta pantalla no alcance a moverla. */
    long freeze = -1;
    boolean patient;

    CarArrival(Context c, float[] color, Host host) {
        super(c);
        this.host = host; this.color = color;
        setContentDescription(I18n.t("Llegada del carro"));
        dark = new View(c); dark.setBackgroundColor(0xFF000000); dark.setAlpha(0);
        addView(dark, new LayoutParams(-1, -1));
    }

    /** Llegó lo que se lee de assets; null: no se pudo, y se queda el inicio. */
    void with(CarStage.Kit k) {
        if (kit != null || ended) return;
        if (k == null) { skip(); return; }
        kit = k;
        while (fadeAt < k.seconds() && k.fade(fadeAt) > 59.5f) fadeAt += 0.05f;
        stage = new CarStage(getContext(), k, color, new CarStage.Listener() { public void onReady(boolean slow) {
            if (slow && !patient) { android.util.Log.i("StradaLlegada", "esta pantalla no alcanza a moverla"); skip(); } else ready = SystemClock.uptimeMillis();
        }});
        stage.still = freeze >= 0;
        addView(stage, new LayoutParams(-1, -1));
    }

    private final Runnable step = new Runnable() { public void run() {
        if (ended) return;
        long now = SystemClock.uptimeMillis();
        if (leftAt == 0 && freeze < 0 && (host.moving() || startAt == 0 && !patient && now - made > LOAD_MAX)) skip();
        if (leftAt != 0) {                                           // se va ya, desvaneciéndose
            float a = 1 - CarWelcome.ramp(now - leftAt, 0, OUT);
            host.homeDrawn(true); host.homeCar(startAt == 0 && host.carHome() ? 1 - a : 1); setAlpha(a);
            if (a <= 0) { finish(); return; }
        } else if (startAt == 0) {
            // mientras se prepara se ve el inicio, con el sitio del carro vacío; se oscurece cuando ya puede empezar
            host.homeCar(host.carHome() ? 0 : 1);
            if (darkAt == 0 && ready != 0 && (freeze >= 0 || host.soundReady() || now - ready > SOUND_MAX)) darkAt = now;
            float a = darkAt == 0 ? 0 : CarWelcome.ramp(now - darkAt, 0, DARK);
            dark.setAlpha(a);
            if (a >= 1) { host.homeDrawn(false); sounding = freeze < 0; startAt = sounding ? Math.max(now, host.sound()) : now; }
        } else if (play(freeze >= 0 ? freeze / 1000f : Math.max(0, now - startAt) / 1000f)) { finish(); return; }
        if (freeze >= 0 && startAt != 0) postDelayed(this, 200); else postOnAnimation(this);
    }};

    /** Un momento de la escena; true cuando terminó. */
    private boolean play(float t) {
        boolean home = host.carHome();
        float end = home ? kit.seconds() : fadeAt + 1.8f, out = home ? CarWelcome.ramp(t, end - OUT / 1000f, end) : CarWelcome.ramp(t, fadeAt + 0.6f, end);
        if (t > 1 && dark.getVisibility() == VISIBLE) dark.setVisibility(GONE);      // el lugar ya la tapa
        host.homeDrawn(t > fadeAt - 1);                              // un poco antes de verse, para que el mapa ya esté
        host.homeCar(home ? out : 1);
        stage.setAlpha(1 - out);
        stage.show(Math.min(t, kit.seconds()), host.lights() ? 1 : 0, !Main.LIGHT);
        return t >= end && freeze < 0;
    }

    private void finish() {
        if (ended) return;
        ended = true;
        if (stage != null) android.util.Log.i("StradaLlegada", "terminó, " + Math.round(stage.pace()) + " ms por cuadro");
        post(new Runnable() { public void run() { host.end(); } });
    }

    public void skip() {
        if (leftAt != 0 || ended) return;
        leftAt = SystemClock.uptimeMillis();
        android.util.Log.i("StradaLlegada", "se salta a los " + (startAt == 0 ? 0 : leftAt - startAt) + " ms");
        quiet();
    }

    private void quiet() { if (sounding) { sounding = false; host.hush(); } }

    public long remaining() {
        if (ended) return 0;
        long now = SystemClock.uptimeMillis();
        if (leftAt != 0) return Math.max(0, leftAt + OUT - now);
        return Math.max(0, (startAt == 0 ? now + 1000 : startAt) + (kit == null ? 10000 : Math.round(kit.seconds() * 1000)) - now);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (startAt == 0 && darkAt == 0 || leftAt != 0) { skip(); return false; }      // todavía (o ya) se ve el inicio: el toque es para él
        if (e.getActionMasked() == MotionEvent.ACTION_UP) skip();
        return true;
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); postOnAnimation(step); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); removeCallbacks(step); if (!ended) quiet(); ended = true; }
    /** Se abrió otra app encima: no sigue sonando sola. */
    @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v != VISIBLE && startAt + ready != 0) { quiet(); finish(); } }
}
