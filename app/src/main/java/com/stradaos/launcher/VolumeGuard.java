package com.stradaos.launcher;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.SharedPreferences;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;

/**
 * El volumen de StradaOS encima de cualquier app, en vez del de fábrica. Se activa una vez en Accesibilidad y se apaga ahí mismo.
 *
 * <p>Donde las teclas las maneja Android, el aviso de Android no llega a salir. En Microntek / HCT el aviso lo dibuja un servicio
 * del sistema que no tiene cómo apagarse: se le pone encima la tarjeta, que lo tapa entero ({@link VolumeBox}), hasta que se va.
 * La primera vez se aprende dónde sale. Nada de la pantalla se cambia: al apagar esto, todo queda como venía.</p>
 */
public class VolumeGuard extends AccessibilityService implements Volume.Host {
    static VolumeGuard self;
    static boolean running() { return self != null; }

    private final Handler h = new Handler();
    private SharedPreferences prefs;
    private WindowManager wm;
    private VolumeWindows windows;
    private CabinView view;
    private WindowManager.LayoutParams lp;
    private Rect under;
    private long changedAt;
    private boolean mtc;
    private final Point size = new Point();

    private static final String BOX = "vol_box";
    /** Un aviso de volumen no dura tanto sin cambios. */
    private static final long LONGEST = 12000;

    @Override protected void onServiceConnected() {
        self = this;
        prefs = getSharedPreferences("launcher", 0);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        if (!Updates.fork(this)) return;
        mtc = Mtc.detect(this);
        if (Build.VERSION.SDK_INT >= 22) { windows = new VolumeWindows(this); Volume.over = this; }
        I18n.init(this, prefs);
        Volume.start(this);
        if (windows != null) h.postDelayed(new Runnable() { public void run() {       // para que el primer aviso salga completo, sin estorbar al arranque
            wm.getDefaultDisplay().getRealSize(size);
            if (Volume.on(VolumeGuard.this)) ClimaFace.prepareAny(VolumeGuard.this, unit(), wheel());
        } }, 6000);
        AccessibilityServiceInfo i = getServiceInfo();
        if (i != null && mtc) {                 // las teclas de esa pantalla no pasan por Android: no hace falta verlas
            i.flags &= ~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(i);
        }
        look();
    }

    @Override public boolean onUnbind(android.content.Intent i) { end(); return super.onUnbind(i); }
    @Override public void onDestroy() { end(); super.onDestroy(); }

    private void end() {
        if (Volume.over == this) Volume.over = null;
        if (self == this) self = null;
        h.removeCallbacksAndMessages(null);
        hide();
    }

    @Override public void onInterrupt() { }
    @Override protected boolean onKeyEvent(KeyEvent e) { return Volume.key(this, e, false); }

    /** Apareció o se fue una ventana. */
    @Override public void onAccessibilityEvent(AccessibilityEvent e) { look(); }

    // ── la tarjeta ──

    @Override public void volume(VolumeLevel l) {
        changedAt = SystemClock.uptimeMillis();
        I18n.init(this, prefs);
        try {
            look();
            if (view == null) open();
            view.show(l);
        } catch (Throwable e) { Guard.log("Volumen, ventana: " + e); hide(); }
        for (int ms : new int[]{40, 120, 300, 700}) h.postDelayed(LOOK, ms);      // por si el aviso de ventanas llega tarde
    }

    /** El clima cambió con el volumen a la vista: pasa a mostrarse en la misma ventana. @return false si no hay ventana */
    boolean clima(Mtc.Car c) {
        if (view == null) return false;
        view.show(c);
        return true;
    }

    private final Runnable LOOK = new Runnable() { public void run() { look(); } };

    private void look() {
        if (windows == null) return;
        try {
            if (!Volume.on(this)) { hide(); return; }
            wm.getDefaultDisplay().getRealSize(size);
            Rect b = windows.find(SystemClock.uptimeMillis(), changedAt, size.x, size.y, usual());
            boolean was = under != null;
            if (b != null && SystemClock.uptimeMillis() - changedAt > LONGEST) { windows.giveUp(); prefs.edit().remove(BOX).apply(); b = null; }
            if (b != null && !b.equals(under)) prefs.edit().putString(BOX, size.x + "x" + size.y + ":" + b.flattenToString()).apply();
            under = b;
            if (view == null) return;
            if (b != null) move();
            if (was != (b != null)) view.hold(b != null);
            if (b != null) { h.removeCallbacks(LOOK); h.postDelayed(LOOK, 500); }      // hasta que se vaya
        } catch (Throwable e) { Guard.log("Volumen, aviso de fábrica: " + e); }
    }

    /** Donde salió la última vez en esta pantalla, o null. */
    private Rect usual() {
        String k = size.x + "x" + size.y + ":", v = prefs.getString(BOX, "");
        return v.startsWith(k) ? Rect.unflattenFromString(v.substring(k.length())) : null;
    }

    /** Lo que hay que tapar: lo que se ve ahora o, si aún no salió, donde salió la última vez en esta pantalla. */
    private int[] cover() {
        Rect b = under != null ? under : usual();
        return b == null ? null : new int[]{b.left, b.top, b.right, b.bottom};
    }

    private float unit() { return CabinView.unit(size.x, size.y); }

    private Wheel wheel() { return Wheel.of(Vehicle.brand(prefs.getString("car_vin_brand", null), mtc ? Mtc.canType(this) : -1)); }

    private void open() {
        wm.getDefaultDisplay().getRealSize(size);
        boolean over = mtc || cover() != null;
        lp = new WindowManager.LayoutParams(1, 1, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
                | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                // tapando, los toques se quedan aquí: la barra de abajo no se ve y no debe moverse sola
                | (over ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE), PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        lp.setTitle("StradaOS volume");
        place();
        final CabinView v = new CabinView(this, unit(), wheel(), over, new CabinView.Host() { public void gone(CabinView x) { if (x == view) hide(); } });
        // el clima estaba a la vista en el inicio: esta ventana sigue desde ahí
        if (CabinView.home != null && CabinView.home.isShown()) v.take(CabinView.home, lp.x + lp.width / 2, lp.y + lp.height / 2);
        wm.addView(v, lp);
        view = v;
        corners();
        if (under != null) v.hold(true);
    }

    private void corners() { view.round(VolumeBox.round(new int[]{lp.x, lp.y, lp.x + lp.width, lp.y + lp.height}, cover(), 40 * unit())); }

    private boolean place() {
        int[] b = VolumeBox.place(size.x, size.y, CabinView.widthPx(unit()), CabinView.heightPx(unit()), cover());
        if (lp.x == b[0] && lp.y == b[1] && lp.width == b[2] - b[0] && lp.height == b[3] - b[1]) return false;
        lp.x = b[0]; lp.y = b[1]; lp.width = b[2] - b[0]; lp.height = b[3] - b[1];
        return true;
    }

    private void move() {
        boolean n = place();
        if ((lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0) { lp.flags &= ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; n = true; }
        if (n) { wm.updateViewLayout(view, lp); corners(); }
    }

    @Override public void hide() {
        CabinView v = view;
        view = null;
        if (v != null) try { wm.removeView(v); } catch (Throwable ignored) { }
    }
}
