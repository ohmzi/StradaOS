package com.canprobe;
import java.io.*;
import java.util.*;
public class BatteryTest {
    static void is(String w, boolean v) { if (!v) throw new AssertionError(w); }
    static byte[] f(int... v) { byte[] b = new byte[v.length]; for (int i = 0; i < b.length; i++) b[i] = (byte) v[i]; return b; }

    /** args: recorded drives with RAW lines. Nobody knows the level in them; made up bars must not be found there. */
    public static void main(String[] a) throws Exception {
        // a box that says it, as a byte in one message and as the low half of a byte in another, beside things that move on their own
        int[] bars = {5, 6, 8, 7, 5, 4, 3, 5, 7, 8, 6, 4}; Random r = new Random(1);
        Battery.Watch w = new Battery.Watch(); is("nothing yet", w.verdict().length() == 0 && Double.isNaN(w.guess()));
        for (int i = 0; i < bars.length; i++) {
            w.frame("RAW 33 trip 0F", f(0x2E, 0x33, 4, r.nextInt(41), i, 0, 0, i)); w.frame("RAW 41 NEW", f(0x2E, 0x41, 2, 7, bars[i] * 25 + r.nextInt(8), 0));
            w.frame("RAW 1F HYBRID", f(0x2E, 0x1F, 2, 0x80 | bars[i], r.nextInt(256), 0));
            w.level(bars[i]); if (i == 6) is("7 is few", !w.ready() && w.verdict().startsWith("Too early"));
        }
        String l = w.links(); System.out.println(l);
        is("byte", l.contains("RAW 41 NEW  byte 4: bars = 0.0")); is("half", l.contains("RAW 1F HYBRID  byte 3: bars = 1.000 x it -128.0")); is("not the trip", !l.contains("33"));
        w.frame("RAW 1F HYBRID", f(0x2E, 0x1F, 2, 0x82, 9, 0)); is("the guess follows new messages", Math.abs(w.guess() - 2) < 0.01);
        // a level that only climbs proves nothing: a counter climbs too
        w = new Battery.Watch(); for (int i = 0; i < 10; i++) { w.frame("RAW 33 trip 0F", f(0x2E, 0x33, 1, i, 0)); w.level(i); }
        is("climbing is not enough", !w.ready() && w.links().length() == 0);
        for (String p : a) {
            w = new Battery.Watch(); BufferedReader in = new BufferedReader(new FileReader(p)); int n = 0;
            for (String s; (s = in.readLine()) != null; ) {
                String[] c = s.split(" "); int k = -1;
                for (int i = 1; i < Math.min(3, c.length); i++) if (c[i].startsWith("RAW_")) k = i;
                if (k < 0) continue;
                byte[] b = new byte[c.length - k - 1]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(c[k + 1 + i], 16);
                w.frame(Frames.rawKey(b), b); if (n++ % 150 == 0) w.level(bars[n / 150 % bars.length]);
            }
            in.close(); System.out.println(p + ": " + n + " messages, " + w.verdict()); is("nothing follows made up bars", w.links().length() == 0);
        }
        System.out.println("Battery OK");
    }
}
