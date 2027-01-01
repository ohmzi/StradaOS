package com.stradaos.launcher;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Graba un recorrido en Descargas para poder ajustar el flujo de energía con datos de verdad: consumo, velocidad, sensores
 * de movimiento y tramas de la caja CAN. Nunca el lugar. Lo empieza y lo para el usuario; a la hora se para solo.
 */
final class DriveLog {
    private static final long MAX = 60 * 60 * 1000L;
    private final HandlerThread thread = new HandlerThread("recorrido");
    private Handler h;
    private BufferedWriter w;
    private long start, flushed;
    String name = "";

    /** false si no se pudo crear el archivo. */
    boolean open(Context c, long now) {
        try {
            name = "StradaOS-drive-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt";
            OutputStream o;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues v = new ContentValues();
                v.put("_display_name", name);
                v.put("mime_type", "text/plain");
                v.put("relative_path", Environment.DIRECTORY_DOWNLOADS);
                Uri u = c.getContentResolver().insert(Uri.parse("content://media/external/downloads"), v);
                o = c.getContentResolver().openOutputStream(u);
            } else {
                File d = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                d.mkdirs();
                o = new FileOutputStream(new File(d, name));
            }
            w = new BufferedWriter(new OutputStreamWriter(o, "UTF-8"), 32768);
            start = now;
            thread.start();
            h = new Handler(thread.getLooper());
            line(now, "# ms since start; no places are recorded. F: speed km/h, fuel needle, shown state, accel mph/s, sensor fit, wheels deg | G: GPS speed km/h | A, Y: accelerometer, gyroscope | C: CAN box");
            line(now, "# started " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(new Date()));
            return true;
        } catch (Throwable e) { Guard.log("Recorrido: " + e); w = null; return false; }
    }

    boolean over(long now) { return now - start > MAX; }
    int minutes(long now) { return (int) ((now - start) / 60000); }

    void line(final long now, final String s) {
        if (h == null) return;
        h.post(new Runnable() { public void run() {
            try {
                if (w == null) return;
                w.write((now - start) + " " + s + "\n");
                if (now - flushed > 2000) { flushed = now; w.flush(); }     // la pantalla se apaga sin avisar
            } catch (Throwable e) { Guard.log("Recorrido: " + e); w = null; }
        }});
    }

    void close() {
        if (h == null) return;
        h.post(new Runnable() { public void run() { try { if (w != null) w.close(); } catch (Throwable ignored) { } w = null; thread.quit(); } });
        h = null;
    }
}
