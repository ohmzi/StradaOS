package android.microntek.canbus;

import android.app.Service;
import android.content.Intent;
import android.os.*;

/** Stand-in for the real service: only 2 registerCallback and 3 unregisterCallback. Any other call is logged as unexpected. */
public class CanBusServer extends Service {
    private static final String ME = "android.microntek.canbus.aidl.CanBusServiceInf", CB = "android.microntek.canbus.aidl.ICanBusAidlCallBack";
    private static final java.util.List<IBinder> list = new java.util.concurrent.CopyOnWriteArrayList<IBinder>();

    /** cmd, len, data -> 2E, cmd, len, data, checksum, sent like the real one (it waits for each listener). */
    public static void raw(byte[] f) {
        byte[] b = new byte[f.length + 2];
        b[0] = 0x2E;
        int sum = 0;
        for (int i = 0; i < f.length; i++) { b[i + 1] = f[i]; sum += f[i] & 0xFF; }
        b[b.length - 1] = (byte) (sum ^ 0xFF);
        for (IBinder c : list) {
            Parcel d = Parcel.obtain(), r = Parcel.obtain();
            try { d.writeInterfaceToken(CB); d.writeByteArray(b); c.transact(1, d, r, 0); r.readException(); }
            catch (Throwable e) { list.remove(c); }
            finally { d.recycle(); r.recycle(); }
        }
    }

    /** Like the real one after the stereo went off and on: it forgets who was listening, and says nothing. */
    public static void forget() { list.clear(); }

    private final Binder binder = new Binder() {
        { attachInterface(null, ME); }
        @Override protected boolean onTransact(int code, Parcel d, Parcel r, int f) throws RemoteException {
            if (code > 0 && code < 100) {
                d.enforceInterface(ME);
                if (code == 2) list.add(d.readStrongBinder());
                else if (code == 3) list.remove(d.readStrongBinder());
                android.util.Log.i("CANREPLAY", code == 2 || code == 3 ? "callback call " + code : "UNEXPECTED CALL " + code);
                if (r != null) r.writeNoException();
                return true;
            }
            return super.onTransact(code, d, r, f);
        }
    };
    @Override public IBinder onBind(Intent i) { return binder; }
}
