package com.stradaos.launcher;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Handler;
import android.os.HandlerThread;

/**
 * Guarda el computador de viaje ({@link Trips}). Una fila por recorrido, con el contador al empezar y al terminar, y unas
 * pocas filas con el contador, las marcas y lo último que dijo el carro. Todo va en una sola transacción: si se corta la
 * corriente queda lo anterior completo, nunca a medias. Sin lugares ni rutas.
 */
final class TripDb extends SQLiteOpenHelper {
    private static final String[] C = {"km", "fuel_km", "time_km", "litres", "sec", "bat", "both_s", "eng", "chg", "idle"};
    private final Handler io;
    /** No se pudo leer lo guardado: no se escribe encima. */
    private volatile boolean broken;

    TripDb(Context c) {
        super(c.getApplicationContext(), "trips.db", null, 1);
        HandlerThread t = new HandlerThread("StradaTrips");
        t.start();
        io = new Handler(t.getLooper());
    }

    @Override public void onCreate(SQLiteDatabase d) {
        StringBuilder s = new StringBuilder(), e = new StringBuilder(), v = new StringBuilder();
        for (String c : C) { s.append(", s_").append(c).append(" REAL NOT NULL"); e.append(", e_").append(c).append(" REAL NOT NULL"); v.append(", ").append(c).append(" REAL NOT NULL"); }
        d.execSQL("CREATE TABLE drive (id INTEGER PRIMARY KEY, t0 INTEGER NOT NULL, t1 INTEGER NOT NULL" + s + e + ")");
        d.execSQL("CREATE TABLE mark (name TEXT PRIMARY KEY, t INTEGER NOT NULL" + v + ")");
        d.execSQL("CREATE TABLE car (name TEXT PRIMARY KEY, v REAL)");
    }

    @Override public void onUpgrade(SQLiteDatabase d, int a, int b) { }

    private static void put(ContentValues v, String p, Trips.Sum s) {
        double[] x = {s.km, s.fuelKm, s.timeKm, s.litres, s.sec, s.st[0], s.st[1], s.st[2], s.st[3], s.st[4]};
        for (int i = 0; i < C.length; i++) v.put(p + C[i], x[i]);
    }

    private static Trips.Sum get(Cursor c, String p) {
        Trips.Sum s = new Trips.Sum();
        s.km = c.getDouble(c.getColumnIndexOrThrow(p + C[0])); s.fuelKm = c.getDouble(c.getColumnIndexOrThrow(p + C[1]));
        s.timeKm = c.getDouble(c.getColumnIndexOrThrow(p + C[2])); s.litres = c.getDouble(c.getColumnIndexOrThrow(p + C[3])); s.sec = c.getDouble(c.getColumnIndexOrThrow(p + C[4]));
        for (int i = 0; i < 5; i++) s.st[i] = c.getDouble(c.getColumnIndexOrThrow(p + C[5 + i]));
        return s;
    }

    /** Lo guardado, o un computador vacío si no hay nada o no se puede leer. */
    Trips load() {
        Trips t = new Trips();
        Cursor c = null;
        try {
            SQLiteDatabase d = getReadableDatabase();
            c = d.rawQuery("SELECT * FROM mark", null);
            while (c.moveToNext()) {
                String n = c.getString(0);
                Trips.Sum s = get(c, "");
                if ("now".equals(n)) { t.now = s; continue; }
                Trips.Mark m = t.marks[n.charAt(0) - '0'];
                if (n.length() == 1) { m.at = s; m.when = c.getLong(1); } else { m.before = s; m.beforeWhen = c.getLong(1); }
            }
            c.close();
            c = d.rawQuery("SELECT * FROM drive ORDER BY id", null);
            while (c.moveToNext()) {
                Trips.Drive r = new Trips.Drive();
                r.id = c.getLong(0); r.from = c.getLong(1); r.to = c.getLong(2);
                r.start = get(c, "s_"); r.end = get(c, "e_");
                t.drives.add(r);
            }
            if (t.last() != null) t.last().end = t.now;        // el último sigue abierto: termina donde va el contador
            c.close();
            c = d.rawQuery("SELECT name, v FROM car", null);
            while (c.moveToNext()) {
                double v = c.isNull(1) ? Double.NaN : c.getDouble(1);
                String n = c.getString(0);
                if ("trip".equals(n)) t.carTrip = v; else if ("base".equals(n)) t.carBase = v; else if ("fuel".equals(n)) t.carFuel = v;
                else if ("range".equals(n)) t.carRange = v; else if ("range_trip".equals(n)) t.rangeTrip = v;
            }
        } catch (Throwable e) { broken = true; Guard.log("Viajes, leer: " + e); }
        finally { if (c != null) c.close(); }
        return t;
    }

    /** Guarda sin detener la pantalla. Solo cambian el recorrido de ahora y el anterior: los demás ya están escritos. */
    void save(Trips t) {
        t.dirty = false;
        if (broken) return;
        final ContentValues[] drives = new ContentValues[Math.min(2, t.drives.size())];
        for (int i = 0; i < drives.length; i++) {
            Trips.Drive r = t.drives.get(t.drives.size() - drives.length + i);
            ContentValues v = drives[i] = new ContentValues();
            v.put("id", r.id); v.put("t0", r.from); v.put("t1", r.to);
            put(v, "s_", r.start); put(v, "e_", r.end);
        }
        final ContentValues[] marks = new ContentValues[7];
        marks[0] = mark("now", t.now, 0);
        for (int i = 0; i < 3; i++) {
            Trips.Mark m = t.marks[i + 1];
            marks[1 + 2 * i] = mark("" + (i + 1), m.at, m.when);
            if (m.before != null) marks[2 + 2 * i] = mark((i + 1) + "~", m.before, m.beforeWhen);
        }
        final String[] names = {"trip", "base", "fuel", "range", "range_trip"};
        final double[] car = {t.carTrip, t.carBase, t.carFuel, t.carRange, t.rangeTrip};
        io.post(new Runnable() { public void run() {
            SQLiteDatabase d = null;
            try {
                d = getWritableDatabase();
                d.beginTransaction();
                for (ContentValues v : drives) d.insertWithOnConflict("drive", null, v, SQLiteDatabase.CONFLICT_REPLACE);
                d.delete("mark", null, null);
                for (ContentValues v : marks) if (v != null) d.insertOrThrow("mark", null, v);
                for (int i = 0; i < names.length; i++) {
                    ContentValues v = new ContentValues();
                    v.put("name", names[i]);
                    if (Double.isNaN(car[i])) v.putNull("v"); else v.put("v", car[i]);
                    d.insertWithOnConflict("car", null, v, SQLiteDatabase.CONFLICT_REPLACE);
                }
                d.setTransactionSuccessful();
            } catch (Throwable e) { Guard.log("Viajes, guardar: " + e); }
            finally { if (d != null) try { d.endTransaction(); } catch (Throwable ignored) { } }
        }});
    }

    private static ContentValues mark(String n, Trips.Sum s, long t) { ContentValues v = new ContentValues(); v.put("name", n); v.put("t", t); put(v, "", s); return v; }
}
