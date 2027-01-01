package com.stradaos.launcher;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;

/**
 * Por dónde pasó cada recorrido, para volver a verlo. Un archivo por recorrido, solo en esta pantalla. Java puro (ver ExtrasTest).
 * Registros de 15 bytes, añadidos al final: si se corta la corriente se pierde a lo sumo el último.
 */
final class Track {
    private static final int MAGIC = 0x54524B31, REC = 15;

    static final class Points { long t0; int n; int[] ds; double[] la, lo; float[] kmh; byte[] st; double[] km; }      // ds: décimas de segundo desde t0; km: recorrido hasta ahí

    // ── grabar ──
    private DataOutputStream out;
    private long id = -1, t0, lastT;
    private double la, lo;
    private int state;
    private float speed;

    static File file(File dir, long id) { return new File(dir, id + ".trk"); }

    /** Un punto del GPS. Guarda lo necesario: cada 12 m, al cambiar de estado, al parar y al arrancar. */
    void add(File dir, long drive, long wall, double lat, double lon, float kmh, int st) throws IOException {
        if (drive != id) open(dir, drive, wall);
        boolean first = lastT == 0, stop = kmh < 2 != speed < 2;
        if (!first && wall - lastT < 900) return;
        if (!first && !stop && st == state && Habits.dist(la, lo, lat, lon) < 12 && (kmh < 2 || wall - lastT < 5000)) return;
        long d = (wall - t0) / 100;
        if (d < 0 || d > Integer.MAX_VALUE) return;                        // cambió la hora de la pantalla
        out.writeInt((int) d); out.writeInt((int) Math.round(lat * 1e6)); out.writeInt((int) Math.round(lon * 1e6)); out.writeShort(Math.min(32000, Math.round(kmh * 10))); out.writeByte(st);
        lastT = wall; la = lat; lo = lon; state = st; speed = kmh;
    }

    private void open(File dir, long drive, long wall) throws IOException {
        close();
        if (!dir.exists()) dir.mkdirs();
        File f = file(dir, drive);
        t0 = wall; lastT = 0;
        boolean old = false;
        if (f.length() >= 12) {                                            // el mismo recorrido después de reiniciar
            DataInputStream in = new DataInputStream(new FileInputStream(f));
            try { if (in.readInt() == MAGIC) { t0 = in.readLong(); old = true; } } finally { in.close(); }
            long tail = (f.length() - 12) % REC;
            if (old && tail != 0) { java.io.RandomAccessFile r = new java.io.RandomAccessFile(f, "rw"); try { r.setLength(f.length() - tail); } finally { r.close(); } }
        }
        out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(f, old), 512));
        if (!old) { out.writeInt(MAGIC); out.writeLong(t0); }
        id = drive;
    }

    void flush() throws IOException { if (out != null) out.flush(); }

    void close() { if (out != null) try { out.close(); } catch (IOException ignored) { } out = null; id = -1; }

    // ── leer ──
    static Points read(File f) throws IOException {
        int max = (int) Math.min(200000, (f.length() - 12) / REC);
        if (max < 2) return null;
        Points p = new Points();
        p.ds = new int[max]; p.la = new double[max]; p.lo = new double[max]; p.kmh = new float[max]; p.st = new byte[max]; p.km = new double[max];
        DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(f)));
        try {
            if (in.readInt() != MAGIC) return null;
            p.t0 = in.readLong();
            for (int i = 0; i < max; i++) {
                int ds = in.readInt(); double a = in.readInt() / 1e6, o = in.readInt() / 1e6; float v = in.readShort() / 10f; byte s = in.readByte();
                if (p.n > 0 && ds <= p.ds[p.n - 1]) continue;              // la hora se corrigió hacia atrás
                int k = p.n++;
                p.ds[k] = ds; p.la[k] = a; p.lo[k] = o; p.kmh[k] = v; p.st[k] = s;
                p.km[k] = k == 0 ? 0 : p.km[k - 1] + Habits.dist(p.la[k - 1], p.lo[k - 1], a, o) / 1000;
            }
        } catch (EOFException e) { /* el último registro quedó a medias */ }
        finally { in.close(); }
        return p.n < 2 ? null : p;
    }

    /** Posición (índice con decimales) en ese momento; ds en décimas de segundo. */
    static float at(Points p, float ds) {
        int a = 0, b = p.n - 1;
        if (ds <= p.ds[0]) return 0;
        if (ds >= p.ds[b]) return b;
        while (b - a > 1) { int m = (a + b) >>> 1; if (p.ds[m] <= ds) a = m; else b = m; }
        return a + (ds - p.ds[a]) / (p.ds[b] - p.ds[a]);
    }

    /** {primero, último} del tramo más largo solo con batería, en puntos; null si no llega a 0,3 km. */
    static int[] best(Points p) {
        int[] r = null; double top = 0.3;
        for (int i = 0; i < p.n; ) {
            if (p.st[i] != Flow.BATTERY) { i++; continue; }
            int j = i;
            // detenerse en un semáforo no corta el tramo: el motor siguió apagado
            while (j + 1 < p.n && !(p.ds[j + 1] - p.ds[j] > 300 && p.km[j + 1] - p.km[j] > 0.05) && (p.st[j + 1] == Flow.BATTERY || p.st[j + 1] == Flow.STOPPED)) j++;
            int e = j;
            while (e > i && p.st[e] != Flow.BATTERY) e--;
            if (p.km[e] - p.km[i] > top) { top = p.km[e] - p.km[i]; r = new int[]{i, e}; }
            i = j + 1;
        }
        return r;
    }

    /** Borra los de hace más de days días; 0 = todos. */
    static int prune(File dir, long wall, int days) {
        File[] fs = dir.listFiles();
        int n = 0;
        if (fs != null) for (File f : fs) if (f.getName().endsWith(".trk") && (days == 0 || wall - f.lastModified() > days * 86400000L) && f.delete()) n++;
        return n;
    }
}
