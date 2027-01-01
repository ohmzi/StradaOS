package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;

/** Avisa cuando vuelve la red, para repetir enseguida lo que había fallado. */
final class NetBack extends BroadcastReceiver {
    private final Handler h = new Handler(Looper.getMainLooper());
    private final Runnable act;
    private Context c;

    NetBack(Runnable act) { this.act = act; }

    @SuppressWarnings("deprecation")
    void start(Context ctx) {
        if (c != null) return;
        Context a = ctx.getApplicationContext();
        try { a.registerReceiver(this, new IntentFilter(android.net.ConnectivityManager.CONNECTIVITY_ACTION)); c = a; } catch (Throwable ignored) { }
    }

    void stop() {
        h.removeCallbacks(act);
        if (c == null) return;
        try { c.unregisterReceiver(this); } catch (Throwable ignored) { }
        c = null;
    }

    @Override public void onReceive(Context x, Intent i) {
        h.removeCallbacks(act);
        if (isInitialStickyBroadcast() || !Nav.hasNetwork(x)) return;
        h.postDelayed(act, 1200);       // recién conectada, la red tarda un momento en dar internet
    }
}
