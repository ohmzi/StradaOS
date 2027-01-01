package com.stradaos.launcher;

import android.annotation.TargetApi;
import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

/**
 * Nota si la pantalla dejó de dibujarse y la recupera. Si el procesador gráfico retiene los cuadros más de 4 segundos (por
 * ejemplo al preparar la llegada del carro en una pantalla muy lenta), Android 10 da por perdida la superficie de la ventana y no
 * pide otra: la app sigue andando, pero se queda con la última imagen hasta que se abre otra app. Aquí se pide de nuevo.
 */
@TargetApi(21)
final class Redraw implements ViewTreeObserver.OnDrawListener {
    private View decor;
    private int draws, last, waiting;

    public void onDraw() { draws++; }

    /** Cada 2 segundos con la app a la vista. true: se pidió otra superficie. */
    boolean check(Activity a) {
        View d = a.getWindow().getDecorView();
        if (d != decor) { decor = d; waiting = 0; d.getViewTreeObserver().addOnDrawListener(this); return false; }
        View top = d instanceof ViewGroup && ((ViewGroup) d).getChildCount() > 0 ? ((ViewGroup) d).getChildAt(0) : d;
        // hay algo por dibujar, y desde la revisión anterior no se dibujó nada: dos veces seguidas ya no es casualidad
        waiting = d.getWindowVisibility() == View.VISIBLE && top.isDirty() && draws == last ? waiting + 1 : 0;
        last = draws;
        if (waiting < 2) return false;
        waiting = 0;
        a.getWindow().setAttributes(a.getWindow().getAttributes());
        return true;
    }
}
