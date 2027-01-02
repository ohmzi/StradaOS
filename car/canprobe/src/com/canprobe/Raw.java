package com.canprobe;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

/**
 * Every valid frame of the CAN box, from the callback that the unit's own CAN app offers (exported, no permission).
 * Only two of its calls are used here: 2 registerCallback and 3 unregisterCallback. Others write to the box: never call them.
 */
final class Raw implements ServiceConnection {
    private static final String PKG = "android.microntek.canbus", ACTION = "com.microntek.canbusserver",
        SERVICE = "android.microntek.canbus.aidl.CanBusServiceInf", CALLBACK = "android.microntek.canbus.aidl.ICanBusAidlCallBack";
    private static final int REGISTER = 2, UNREGISTER = 3, ON_DATA = 1;
    /** A box that is on says something every few seconds, parked too: this long without a message means that the link is dead. */
    static final long SILENT = 15000;

    volatile String state = "connecting";
    private final App app;
    private final Handler worker;

    private volatile IBinder box;
    private volatile Binder callback;
    private volatile boolean leave;
    volatile long count, lastAt;       // whole box messages, and when the last one came
    volatile int tries;                // times it connected again since the last message
    volatile int drops;                // silences since the app started
    private long from = now(), nextTry;

    Raw(App a, Handler w) { app = a; worker = w; }

    private static long now() { return android.os.SystemClock.elapsedRealtime(); }

    /** A message came just now. */
    boolean alive() { return count > 0 && now() - lastAt < SILENT; }

    /** Seconds without a message. */
    long silence() { return (now() - Math.max(lastAt, from)) / 1000; }

    void start() { bind(); worker.postDelayed(watchdog, 5000); }

    /**
     * Seen in the car: after the stereo went off and on, the service was there and took the callback, but sent nothing. Why is not known.
     * So after a silence it lets go and registers again, with a new callback, and keeps trying more and more slowly.
     */
    private final Runnable watchdog = new Runnable() { public void run() {
        long t = now();
        if (!leave && !alive() && silence() * 1000 >= SILENT && t >= nextTry) {
            tries++; drops++;
            nextTry = t + Math.min(60000, SILENT * tries);
            app.log("RAWLINK silent for " + silence() + " s, state " + state + ": connecting again, try " + tries);
            IBinder b = box; Binder c = callback;
            if (b != null && c != null) try { call(b, UNREGISTER, c); } catch (Throwable e) { app.log("RAWLINK unregister: " + e); }
            box = null; callback = null;
            try { app.unbindService(Raw.this); } catch (Throwable ignored) { }
            bind();
        }
        worker.postDelayed(this, 5000);
    }};

    /** One of the two allowed calls, and nothing else. */
    private static void call(IBinder s, int code, Binder c) throws RemoteException {
        if (code != REGISTER && code != UNREGISTER) throw new IllegalArgumentException();
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try { d.writeInterfaceToken(SERVICE); d.writeStrongBinder(c); s.transact(code, d, r, 0); r.readException(); }
        finally { d.recycle(); r.recycle(); }
    }

    private void bind() {
        try {
            // flag 0, not BIND_AUTO_CREATE: join the service that already runs, never start or restart it
            Intent i = new Intent(ACTION).setComponent(new ComponentName(PKG, PKG + ".CanBusServer"));
            if (!app.bindService(i, this, 0)) state("no CAN app service here");
        } catch (Throwable e) { state("refused: " + e.getClass().getSimpleName()); }
    }

    private void state(String s) { state = s; app.log("RAWLINK " + s); }

    /** The unit's app waits for each call, so copy the bytes and return at once. */
    private final class Callback extends Binder {
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(CALLBACK); return true; }
            if (code < 1 || code > 2) return super.onTransact(code, data, reply, flags);
            data.enforceInterface(CALLBACK);
            if (code == ON_DATA) {
                final byte[] b = data.createByteArray();
                if (b != null) worker.post(new Runnable() { public void run() {
                    if (Callback.this != callback) return;       // one that was let go
                    lastAt = now(); count++;
                    if (tries > 0) { app.log("RAWLINK messages again, after try " + tries); tries = 0; nextTry = 0; }
                    try { app.rawFrame(b); } catch (Throwable e) { app.log("ERROR raw: " + e); }
                }});
            }
            if (reply != null) reply.writeNoException();
            return true;
        }
    }

    @Override public void onServiceConnected(ComponentName n, IBinder s) {
        try {
            String is = s.getInterfaceDescriptor();
            if (!SERVICE.equals(is)) { leave = true; state("different service, left alone: " + is); return; }
            Binder c = new Callback(); callback = c; box = s;
            call(s, REGISTER, c);
            state("listening");
        } catch (Throwable e) { state("failed: " + e); }
    }

    @Override public void onServiceDisconnected(ComponentName n) { box = null; state("CAN app restarted, waiting"); }
}
