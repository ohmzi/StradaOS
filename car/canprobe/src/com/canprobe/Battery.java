package com.canprobe;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Does the CAN box say how full the hybrid battery is? NOT TESTED IN THE CAR YET. Somebody counts the bars of the dash while parked,
 * and {@link Watch} looks for a byte of the box's messages that follows them. Pure Java, tested off the device. Nothing here sends anything.
 */
final class Battery {
    private Battery() { }

    /** Compares every byte of every box message with the known level. */
    static final class Watch {
        private static final class Sample { double v; Map<String, byte[]> box; }
        private final TreeMap<String, byte[]> now = new TreeMap<String, byte[]>();
        private final List<Sample> all = new ArrayList<Sample>();
        /** What the level has to do before the answer means something, in bars. Few readings, so the fit has to be good. */
        private static final double SPAN = 3, SWING = 2, FIT = 0.95;
        private String key = ""; private int at, form; private double a, c, top;       // the best guess so far

        /** One whole box frame; its last byte is a checksum and is left out. */
        synchronized void frame(String key, byte[] raw) { now.put(key, java.util.Arrays.copyOf(raw, Math.max(0, raw.length - 1))); }

        /** So many bars on the dash now. */
        synchronized void level(double v) {
            if (all.size() >= 2000) return;
            Sample s = new Sample(); s.v = v; s.box = new TreeMap<String, byte[]>(now); all.add(s);
        }

        /** The level that the best guess gives for the newest message, in bars, or NaN without a guess. */
        synchronized double guess() {
            byte[] b = now.get(key);
            return b == null || at + (form < 3 ? 0 : 1) >= b.length ? Double.NaN : a * field(b, at, form) + c;
        }

        synchronized int count() { return all.size(); }

        /** Times the level changed direction. A level that only climbs looks like any counter that climbs. */
        private static int turns(double[] v, double swing) {
            double lo = v[0], hi = v[0]; int dir = 0, n = 0;
            for (double x : v) {
                lo = Math.min(lo, x); hi = Math.max(hi, x);
                if (dir >= 0 && hi - x >= swing) { if (dir > 0) n++; dir = -1; lo = x; }
                else if (dir <= 0 && x - lo >= swing) { if (dir < 0) n++; dir = 1; hi = x; }
            }
            return n;
        }

        private boolean enough(double[] v) {
            if (v.length < 8) return false;
            double lo = v[0], hi = v[0];
            for (double x : v) { lo = Math.min(lo, x); hi = Math.max(hi, x); }
            return hi - lo >= SPAN && turns(v, SWING) >= 2;
        }

        /** True once the level went up and down enough for the answer to mean something. */
        synchronized boolean ready() {
            double[] v = new double[all.size()];
            for (int i = 0; i < v.length; i++) v[i] = all.get(i).v;
            return enough(v);
        }

        private static final String[] FORM = {"", " high half", " low half", " with the next one", " with the one before"};
        private static double field(byte[] b, int i, int form) {
            int x = b[i] & 0xFF;
            return form == 0 ? x : form == 1 ? x >> 4 : form == 2 ? x & 15 : form == 3 ? x << 8 | b[i + 1] & 0xFF : (b[i + 1] & 0xFF) << 8 | x;
        }

        /** The best byte of each kind of message that follows the level, or "". A guess until checked against the dash. */
        synchronized String links() {
            StringBuilder out = new StringBuilder(); key = ""; top = 0;
            for (String k0 : now.keySet()) {
                List<Sample> has = new ArrayList<Sample>(); int len = 99;
                for (Sample s : all) { byte[] b = s.box.get(k0); if (b != null) { has.add(s); len = Math.min(len, b.length); } }
                double[] v = new double[has.size()];
                for (int i = 0; i < v.length; i++) v[i] = has.get(i).v;
                if (!enough(v)) continue;
                double best = 0; String say = "";
                for (int form = 0; form < 5; form++) for (int i = 3; i < (form < 3 ? len : len - 1); i++) {
                    double sx = 0, sy = 0, sxx = 0, syy = 0, sxy = 0; int n = v.length;
                    for (int k = 0; k < n; k++) { double x = field(has.get(k).box.get(k0), i, form), y = v[k]; sx += x; sy += y; sxx += x * x; syy += y * y; sxy += x * y; }
                    double dx = sxx - sx * sx / n, dy = syy - sy * sy / n, xy = sxy - sx * sy / n;
                    if (dx < 1e-9 || dy < 1e-9) continue;
                    double r = xy / Math.sqrt(dx * dy);
                    if (Math.abs(r) < FIT || Math.abs(r) < best + 0.005) continue;       // plain bytes come first and win a near tie
                    best = Math.abs(r); double m = xy / dx, z = (sy - m * sx) / n;
                    say = String.format(Locale.US, "%s  byte %d%s: bars = %.4g x it %+.1f, fit %.0f %%", k0, i, FORM[form], m, Math.round(z * 10) / 10.0, best * 100);
                    if (best > top) { top = best; key = k0; at = i; this.form = form; a = m; c = z; }
                }
                if (say.length() > 0) out.append(out.length() > 0 ? "\n" : "").append(say);
            }
            return out.toString();
        }

        /** One line for the screen and the file. */
        synchronized String verdict() {
            if (all.isEmpty()) return "";
            if (!ready()) return "Too early to tell: 8 marks or more, and the bars have to go up and down";
            String l = links();
            return l.length() == 0 ? "No box message follows the bars so far" : "GUESS, to check: " + l;
        }
    }
}
