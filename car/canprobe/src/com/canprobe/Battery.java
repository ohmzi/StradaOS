package com.canprobe;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * How full is the hybrid battery? NOT TESTED IN THE CAR YET. Two parts: {@link Elm} reads the real level from an OBD adapter, and
 * {@link Watch} looks for a message of the CAN box that follows it, or that follows the bars of the dash if there is no adapter.
 * Pure Java, tested off the device. Nothing here talks to the CAN box.
 */
final class Battery {
    private Battery() { }

    /** An ELM327 adapter on the OBD port. Only these questions exist: adapter settings, and two standard reads (mode 01). */
    static final class Elm {
        static final String LEVEL = "015B";
        private static final String[] SETUP = {"ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATSP0"};
        private final InputStream in; private final OutputStream out;
        Elm(InputStream i, OutputStream o) { in = i; out = o; }

        /** Gets the adapter ready and finds the car. Returns the adapter's name. */
        String open() throws IOException {
            String name = ask(SETUP[0], 5000);
            for (int i = 1; i < SETUP.length; i++) ask(SETUP[i], 2000);
            String r = ask("0100", 15000);              // finding the car's protocol can take several seconds
            if (!r.contains("4100")) throw new IOException("adapter found, but the car does not answer. Is it ON?");
            return name.replace("ATZ", "").trim();
        }

        /** The byte the car gives for its level, 0 to 255, or -1 if it does not give one. */
        int level() throws IOException { return parse(ask(LEVEL, 4000)); }

        private String ask(String q, int ms) throws IOException {
            while (in.available() > 0) if (in.read() < 0) throw new IOException("adapter closed");      // leftovers of the answer before
            out.write((q + "\r").getBytes("US-ASCII")); out.flush();
            StringBuilder b = new StringBuilder();
            long end = System.nanoTime() + ms * 1000000L;
            while (System.nanoTime() < end) {
                if (in.available() <= 0) {
                    try { Thread.sleep(15); } catch (InterruptedException e) { throw new IOException("stopped"); }
                    continue;
                }
                int c = in.read();
                if (c < 0) throw new IOException("adapter closed");
                if (c == '>') return b.toString().toUpperCase(Locale.US).replace(" ", "");
                if (c != 0) b.append((char) c);
            }
            throw new IOException("the adapter stopped answering");
        }
    }

    /** "415B94" gives 0x94. Two computers may answer, one of them with 0: the highest counts. Anything else is -1. */
    static int parse(String answer) {
        int best = -1;
        for (String l : answer.toUpperCase(Locale.US).replace(" ", "").split("[\r\n]+")) {
            int at = l.indexOf("SEARCHING...");
            if (at >= 0) l = l.substring(at + 12);
            if (l.matches("415B[0-9A-F]{2}")) best = Math.max(best, Integer.parseInt(l.substring(4), 16));
        }
        return best;
    }

    static double percent(int raw) { return raw * 100 / 255.0; }

    /** Compares every byte of every box message with the known level. */
    static final class Watch {
        private static final class Sample { double v; Map<String, byte[]> box; }
        private final TreeMap<String, byte[]> now = new TreeMap<String, byte[]>();
        private final List<Sample> all = new ArrayList<Sample>();
        private final double span, swing, fit; private final long every;
        private long at;

        private Watch(double span, double swing, double fit, long every) { this.span = span; this.swing = swing; this.fit = fit; this.every = every; }
        /** Against the adapter's percentage: many readings. */
        static Watch adapter() { return new Watch(15, 8, 0.9, 10000); }
        /** Against the bars somebody counted on the dash: few readings, so the fit has to be better. */
        static Watch bars() { return new Watch(3, 2, 0.95, 0); }

        /** One whole box frame; its last byte is a checksum and is left out. */
        synchronized void frame(String key, byte[] raw) { now.put(key, java.util.Arrays.copyOf(raw, Math.max(0, raw.length - 1))); }

        synchronized void level(double v, long ms) {
            if (!all.isEmpty() && every > 0 && ms - at < every && Math.abs(v - all.get(all.size() - 1).v) < 0.3) return;
            if (all.size() >= 6000) return;
            Sample s = new Sample(); s.v = v; s.box = new TreeMap<String, byte[]>(now); all.add(s); at = ms;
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
            return hi - lo >= span && turns(v, swing) >= 2;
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
            StringBuilder out = new StringBuilder();
            for (String key : now.keySet()) {
                List<Sample> has = new ArrayList<Sample>(); int len = 99;
                for (Sample s : all) { byte[] b = s.box.get(key); if (b != null) { has.add(s); len = Math.min(len, b.length); } }
                double[] v = new double[has.size()];
                for (int i = 0; i < v.length; i++) v[i] = has.get(i).v;
                if (!enough(v)) continue;
                double best = 0; String say = "";
                for (int form = 0; form < 5; form++) for (int i = 3; i < (form < 3 ? len : len - 1); i++) {
                    double sx = 0, sy = 0, sxx = 0, syy = 0, sxy = 0; int n = v.length;
                    for (int k = 0; k < n; k++) { double x = field(has.get(k).box.get(key), i, form), y = v[k]; sx += x; sy += y; sxx += x * x; syy += y * y; sxy += x * y; }
                    double dx = sxx - sx * sx / n, dy = syy - sy * sy / n, xy = sxy - sx * sy / n;
                    if (dx < 1e-9 || dy < 1e-9) continue;
                    double r = xy / Math.sqrt(dx * dy);
                    if (Math.abs(r) < fit || Math.abs(r) < best + 0.005) continue;       // plain bytes come first and win a near tie
                    best = Math.abs(r); double a = xy / dx;
                    say = String.format(Locale.US, "%s  byte %d%s: level = %.4g x it %+.1f, fit %.0f %%", key, i, FORM[form], a, Math.round((sy - a * sx) / n * 10) / 10.0, best * 100);
                }
                if (say.length() > 0) out.append(out.length() > 0 ? "\n" : "").append(say);
            }
            return out.toString();
        }

        /** One line for the screen and the file. */
        synchronized String verdict() {
            if (all.isEmpty()) return "";
            if (!ready()) return "Too early to tell: the level has to go up and down more";
            String l = links();
            return l.length() == 0 ? "No box message follows the level so far" : "GUESS, to check: " + l;
        }
    }
}
