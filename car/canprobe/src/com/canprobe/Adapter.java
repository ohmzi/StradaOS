package com.canprobe;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** The Bluetooth OBD adapter, on its own thread: connects, asks for the battery level every 2 s, and tries again by itself. */
final class Adapter extends Thread {
    private static final UUID SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    /** Address of the made up adapter, to try the screen without a car. Only by adb: --es obd pretend. */
    static final String PRETEND = "pretend";

    final String address;
    volatile String state = "connecting";
    private final App app;
    private volatile boolean stop;
    private volatile BluetoothSocket socket;

    Adapter(App a, String address) { super("obd"); app = a; this.address = address; setDaemon(true); }

    /** Name and address of each paired device. Pairing is done in the unit's own Bluetooth settings. */
    static List<String[]> paired() throws IOException {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null) throw new IOException("This unit has no Bluetooth that apps can use");
        if (!a.isEnabled()) throw new IOException("Bluetooth is off");
        List<String[]> l = new ArrayList<String[]>();
        for (BluetoothDevice d : a.getBondedDevices()) l.add(new String[]{d.getName() == null ? d.getAddress() : d.getName(), d.getAddress()});
        return l;
    }

    void quit() { stop = true; interrupt(); shut(socket); }

    /** Closing a stuck Bluetooth link can block, so nobody waits for it. */
    private static void shut(final BluetoothSocket s) {
        if (s == null) return;
        Thread t = new Thread("obd-close") { @Override public void run() { try { s.close(); } catch (Throwable ignored) { } } };
        t.setDaemon(true); t.start();
    }

    private void state(String s) { if (s.equals(state)) return; state = s; app.log("OBD " + s); }

    @Override public void run() {
        int fails = 0;
        while (!stop) {
            try {
                Battery.Elm e = connect();
                String name = e.open();
                app.log("OBD adapter says: " + name.replace('\r', ' ').replace('\n', ' '));
                for (int none = 0; !stop; ) {
                    int raw = e.level();
                    if (stop) break;
                    if (raw < 0) { if (++none >= 3) state("connected, but the car does not give a battery level"); }
                    else { none = 0; fails = 0; state("connected"); app.level(raw); }
                    Thread.sleep(2000);
                }
            } catch (InterruptedException ignored) {
            } catch (Throwable e) { if (!stop) state(e instanceof IOException && e.getMessage() != null ? e.getMessage() : e.toString()); }
            shut(socket); socket = null;
            if (!stop) try { Thread.sleep(Math.min(60000, 5000L << Math.min(4, fails++))); } catch (InterruptedException ignored) { }
        }
    }

    private Battery.Elm connect() throws Exception {
        if (PRETEND.equals(address)) return pretend();
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || !a.isEnabled()) throw new IOException("Bluetooth is off");
        BluetoothDevice d = a.getRemoteDevice(address);
        Exception last = null;
        // cheap adapters differ: some only take the plain link, some only channel 1
        for (int i = 0; i < 3 && !stop; i++) {
            final BluetoothSocket s = i == 0 ? d.createInsecureRfcommSocketToServiceRecord(SPP) : i == 1 ? d.createRfcommSocketToServiceRecord(SPP)
                : (BluetoothSocket) d.getClass().getMethod("createRfcommSocket", int.class).invoke(d, 1);
            socket = s;
            Thread limit = new Thread("obd-limit") { @Override public void run() { try { Thread.sleep(20000); } catch (InterruptedException e) { return; } shut(s); } };
            limit.setDaemon(true); limit.start();
            try { s.connect(); return new Battery.Elm(s.getInputStream(), s.getOutputStream()); }
            catch (Exception e) { last = e; shut(s); }
            finally { limit.interrupt(); }
        }
        throw new IOException("adapter not reached. Is it plugged in, and not in use by another app?" + (last == null ? "" : " (" + last.getMessage() + ")"));
    }

    /** Answers like an adapter, with a level that goes up and down. */
    private static Battery.Elm pretend() {
        final InputStream[] now = {new ByteArrayInputStream(new byte[0])};
        final long from = System.currentTimeMillis();
        InputStream in = new InputStream() {
            @Override public int read() throws IOException { return now[0].read(); }
            @Override public int available() throws IOException { return now[0].available(); }
        };
        return new Battery.Elm(in, new OutputStream() {
            private final StringBuilder q = new StringBuilder();
            @Override public void write(int c) throws IOException {
                if (c != '\r') { q.append((char) c); return; }
                String s = q.toString(); q.setLength(0);
                int raw = (int) Math.round((58 + 14 * Math.sin((System.currentTimeMillis() - from) / 15000.0)) * 2.55);
                String r = s.equals("ATZ") ? "PRETEND v0" : s.equals("0100") ? "4100BE3FA813" : s.equals(Battery.Elm.LEVEL) ? "415B" + Frames.hex((byte) raw) : "OK";
                now[0] = new ByteArrayInputStream((r + "\r\r>").getBytes("US-ASCII"));
            }
        });
    }
}
