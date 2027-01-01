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
    private static final int REGISTER = 2, ON_DATA = 1;

    volatile String state = "connecting";
    private final App app;
    private final Handler worker;

    Raw(App a, Handler w) { app = a; worker = w; }

    void start() {
        try {
            // flag 0, not BIND_AUTO_CREATE: join the service that already runs, never start or restart it
            Intent i = new Intent(ACTION).setComponent(new ComponentName(PKG, PKG + ".CanBusServer"));
            if (!app.bindService(i, this, 0)) state("no CAN app service here");
        } catch (Throwable e) { state("refused: " + e.getClass().getSimpleName()); }
    }

    private void state(String s) { state = s; app.log("RAWLINK " + s); }

    /** The unit's app waits for each call, so copy the bytes and return at once. */
    private final Binder callback = new Binder() {
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws RemoteException {
            if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(CALLBACK); return true; }
            if (code < 1 || code > 2) return super.onTransact(code, data, reply, flags);
            data.enforceInterface(CALLBACK);
            if (code == ON_DATA) {
                final byte[] b = data.createByteArray();
                if (b != null) worker.post(new Runnable() { public void run() {
                    try { app.rawFrame(b); } catch (Throwable e) { app.log("ERROR raw: " + e); }
                }});
            }
            if (reply != null) reply.writeNoException();
            return true;
        }
    };

    @Override public void onServiceConnected(ComponentName n, IBinder s) {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            String is = s.getInterfaceDescriptor();
            if (!SERVICE.equals(is)) { state("different service, left alone: " + is); return; }
            d.writeInterfaceToken(SERVICE);
            d.writeStrongBinder(callback);
            s.transact(REGISTER, d, r, 0);
            r.readException();
            state("listening");
        } catch (Throwable e) { state("failed: " + e); }
        finally { d.recycle(); r.recycle(); }
    }

    @Override public void onServiceDisconnected(ComponentName n) { state("CAN app restarted, waiting"); }
}
