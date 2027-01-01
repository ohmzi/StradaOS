package com.stradaos.launcher;

import java.io.DataInputStream;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.Inflater;

/**
 * Límites de velocidad de un estado, sin internet. El archivo lo hace limits/limits.py con datos de OpenStreetMap; trae SOLO las
 * vías que tienen límite. Usa las mismas teselas de {@link RoadInfo}. Java puro (ver ExtrasTest).
 */
final class LimitPack {
    static final class Road { String name; short all, fwd, bwd; boolean metric; double[] p; }          // en km/h; metric: así lo dice la señal (Canadá), no en millas
    private static final double T = 0.015;

    private final RandomAccessFile f;
    private final int[] idx;            // x, y, dónde, bytes
    private final long body;
    final int day, n;

    LimitPack(File file) throws IOException {
        f = new RandomAccessFile(file, "r");
        byte[] h = new byte[12];
        f.readFully(h);
        DataInputStream in = new DataInputStream(new java.io.ByteArrayInputStream(h));
        if (in.readInt() != 0x534C5032) { f.close(); throw new IOException("no es un archivo de límites"); }
        day = in.readInt(); n = in.readInt();
        if (n < 0 || n > 2000000 || 12 + 16L * n > file.length()) { f.close(); throw new IOException("archivo de límites dañado"); }
        byte[] b = new byte[16 * n];
        f.readFully(b);
        idx = new int[4 * n];
        java.nio.ByteBuffer.wrap(b).asIntBuffer().get(idx);
        body = 12 + 16L * n;
    }

    void close() { try { f.close(); } catch (IOException ignored) { } }

    /** Las vías con límite de esa tesela; null si el archivo no llega hasta ahí. */
    synchronized List<Road> tile(int x, int y) throws IOException {
        int a = 0, b = n - 1;
        while (a <= b) {
            int m = (a + b) >>> 1, k = m * 4;
            if (idx[k] == x && idx[k + 1] == y) return read(idx[k + 2], idx[k + 3], x, y);
            if (idx[k] < x || idx[k] == x && idx[k + 1] < y) a = m + 1; else b = m - 1;
        }
        return null;
    }

    private byte[] d;
    private int at;
    private int var() { int v = 0, s = 0; while ((d[at] & 0x80) != 0) { v |= (d[at++] & 0x7f) << s; s += 7; } return v | d[at++] << s; }
    private int zig() { int v = var(); return v >>> 1 ^ -(v & 1); }

    /** 1 a 159: km/h; 160 + n: n millas por hora. */
    private static short kmh(int v) { return (short) (v < 160 ? v : Math.round((v - 160) * 1.609344)); }

    private List<Road> read(int off, int len, int x, int y) throws IOException {
        byte[] z = new byte[len];
        f.seek(body + off); f.readFully(z);
        Inflater q = new Inflater();
        q.setInput(z);
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream(len * 4);
        byte[] t = new byte[8192];
        try { while (!q.finished()) { int k = q.inflate(t); if (k == 0 && (q.needsInput() || q.needsDictionary())) throw new IOException("tesela cortada"); o.write(t, 0, k); } }
        catch (java.util.zip.DataFormatException e) { throw new IOException("tesela dañada"); }
        finally { q.end(); }
        d = o.toByteArray(); at = 0;
        List<Road> l = new ArrayList<Road>();
        try {
            for (int i = var(); i > 0; i--) {
                Road r = new Road();
                int k = var();
                r.name = k == 0 ? null : new String(d, at, k, "UTF-8"); at += k;
                int a = d[at++] & 0xff, b = d[at++] & 0xff, c = d[at++] & 0xff;
                r.all = kmh(a); r.fwd = kmh(b); r.bwd = kmh(c); r.metric = a < 160 && b < 160 && c < 160;
                r.p = new double[var() * 2];
                int la = (int) Math.round((y * T - 90) * 1e5), lo = (int) Math.round((x * T - 180) * 1e5);
                for (int j = 0; j < r.p.length; j += 2) { la += zig(); lo += zig(); r.p[j] = la / 1e5; r.p[j + 1] = lo / 1e5; }
                l.add(r);
            }
        } catch (RuntimeException e) { throw new IOException("tesela dañada"); }
        return l;
    }
}
