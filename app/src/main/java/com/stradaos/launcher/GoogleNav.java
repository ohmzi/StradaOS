package com.stradaos.launcher;

import android.app.Notification;
import android.app.PendingIntent;
import android.graphics.Bitmap;
import android.service.notification.StatusBarNotification;

/**
 * La guía de Google Maps, leída de su notificación (hace falta «Acceso a notificaciones»). Google calcula y habla, también con
 * los mapas sin conexión que tenga descargados; aquí solo se copia lo que dice: distancia, calle, hora de llegada y la flecha.
 * La línea de la ruta no viene en la notificación y ninguna otra app la puede leer.
 *
 * <p>Formato: título «100 yd», texto «High St towards Blah», subtexto «13 min · 4.6 mi · 11:55 ETA», ícono grande = la flecha.</p>
 */
final class GoogleNav {
    static final String PKG = "com.google.android.apps.maps";

    /** Lo que dice la notificación, ya separado. */
    static final class Info { String dist = "", road = "", time = "", left = "", eta = ""; }

    static volatile Info info;
    static volatile Bitmap arrow;
    static volatile long at;
    private static PendingIntent exit;
    private static String key;
    static Runnable onChange;

    static boolean on() { return info != null; }

    private static String s(CharSequence c) { return c == null ? "" : c.toString().replace('\u00A0', ' ').replace('\u202F', ' ').trim(); }

    /** null si no es la guía (por ejemplo «Compartieron contigo un lugar»). */
    static Info parse(CharSequence title, CharSequence text, CharSequence sub) {
        String[] p = s(sub).split("\\s*[·•]\\s*");
        if (p.length < 3) return null;
        Info i = new Info();
        i.dist = s(title); i.road = s(text);
        // «Recalculando…» y avisos parecidos vienen sin distancia: el título es el mensaje
        if (i.road.length() == 0 && !i.dist.matches(".*\\d.*")) { i.road = i.dist; i.dist = ""; }
        // algunas versiones ponen todo en el título: «100 yd - Turn right»
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(\\d[\\d.,]*\\s*\\p{L}{1,3})\\s+[-–—·]\\s+(.+)$").matcher(i.dist);
        if (m.matches()) { i.road = i.road.length() == 0 ? m.group(2) : m.group(2) + " · " + i.road; i.dist = m.group(1); }
        i.time = p[0]; i.left = p[1];
        i.eta = p[2].replaceAll("(?i)\\b(eta|arrival|arrive|llegada|hora de llegada)\\b:?", "").trim();
        return i;
    }

    static boolean is(StatusBarNotification n) { return PKG.equals(n.getPackageName()); }

    static void posted(android.content.Context c, StatusBarNotification n) {
        Notification x = n.getNotification();
        if (x == null || x.extras == null) return;
        Info i = parse(x.extras.getCharSequence(Notification.EXTRA_TITLE), x.extras.getCharSequence(Notification.EXTRA_TEXT), x.extras.getCharSequence(Notification.EXTRA_SUB_TEXT));
        if (i == null) return;
        Bitmap b = null;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 23 && x.getLargeIcon() != null) {
                android.graphics.drawable.Drawable d = x.getLargeIcon().loadDrawable(c);
                if (d != null) { b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, 128, 128); d.draw(new android.graphics.Canvas(b)); }
            }
        } catch (Throwable ignored) { }
        exit = null;
        // el botón «Salir de la navegación» de la propia notificación (el último, si hay varios)
        if (x.actions != null && x.actions.length > 0) exit = x.actions[x.actions.length - 1].actionIntent;
        info = i; arrow = b; key = n.getKey(); at = android.os.SystemClock.elapsedRealtime();
        tell();
    }

    static void removed(StatusBarNotification n) { if (key != null && key.equals(n.getKey())) clear(); }

    static void clear() { if (info == null) return; info = null; arrow = null; exit = null; key = null; tell(); }

    private static void tell() {
        final Runnable r = onChange;
        if (r != null) new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
    }

    /** Termina la guía con el botón de su propia notificación. false: hay que hacerlo en Google Maps. */
    static boolean stop() {
        PendingIntent p = exit;
        if (p == null) return false;
        try { p.send(); return true; } catch (Throwable e) { return false; }
    }

    /** Abre la guía de Google Maps: a un punto, o a lo que se escribió (lo busca Google, con sus mapas descargados si no hay internet). */
    static android.content.Intent intent(Nav.Place p, String text) {
        String q = p != null ? String.format(java.util.Locale.US, "%.6f,%.6f", p.lat, p.lon) : android.net.Uri.encode(text);
        return new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("google.navigation:q=" + q + "&mode=d"))
            .setPackage(PKG).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
    }
}
