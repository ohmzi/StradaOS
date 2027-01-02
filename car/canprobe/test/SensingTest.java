package com.canprobe;
import java.io.*;
public class SensingTest {
    static void is(String w, boolean v) { if (!v) throw new AssertionError(w); }
    static byte[] f(int... v) { byte[] b = new byte[v.length]; for (int i = 0; i < b.length; i++) b[i] = (byte) v[i]; return b; }

    /** args: recorded drives with RAW lines. None of them has Honda Sensing in it, so none may say there is something new. */
    public static void main(String[] a) throws Exception {
        for (String p : a) {
            Sensing.Watch w = new Sensing.Watch(); int n = 0; long t = 0;
            BufferedReader r = new BufferedReader(new FileReader(p));
            for (String l; (l = r.readLine()) != null; ) {
                String[] c = l.split(" "); int k = -1;
                for (int i = 1; i < Math.min(3, c.length); i++) if (c[i].startsWith("RAW_")) k = i;
                if (k < 0) continue;
                byte[] b = new byte[c.length - k - 1]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(c[k + 1 + i], 16);
                is("same name as the app: " + c[k], Frames.rawKey(b).replace(' ', '_').equals(c[k])); w.frame(Frames.rawKey(b), b, t += 200); n++;
            }
            r.close(); is("read " + p, n > 20); System.out.println(p + ": " + n + " messages, new: [" + w.news() + "]"); is("nothing new in an old drive", w.news().length() == 0);
        }
        // a box that does say it: a new kind with the car ahead in byte 3 bit 0 and its distance in byte 4; lane lines in a spare bit of D1
        Sensing.Watch w = new Sensing.Watch(); long t = 0; int seen = 0;
        for (int s = 0; s < 600; s++, t += 200) {
            boolean ahead = s / 100 % 2 == 1, lanes = s >= 200 && s < 330 || s >= 420;
            if (s % 100 == 5) w.mark(0, ahead, t);                    // the passenger is a second late
            if (s == 0 || s == 330) w.mark(2, false, t); if (s == 200 || s == 420) w.mark(2, true, t);
            w.frame("RAW 33 trip 0F", f(0x2E, 0x33, 0x0F, 1, s & 31, s), t); w.frame("RAW D1 NEW", f(0x2E, 0xD1, 2, 0, lanes ? 0x10 : 0, s), t); w.frame("RAW 41 NEW", f(0x2E, 0x41, 2, ahead ? 1 : 0, ahead ? 2 + s % 3 : 0, s), t);
        }
        System.out.println(w.news()); String l = w.links(t); System.out.println(l);
        is("new kind", w.news().contains("RAW 41 NEW  new kind of message") && w.news().contains("RAW D1 NEW  byte 4 moved, bits 10") && !w.news().contains("33"));
        is("car ahead", l.contains("Car ahead: RAW 41 NEW  byte 3 bit 0")); is("lanes", l.contains("Lane lines: RAW D1 NEW  byte 4 bit 4")); is("cruise was never marked", !l.contains("Cruise"));
        is("the checksum and the trip computer stay out", !l.contains("33 trip") && !l.contains("byte 5"));
        // what comes when the car or the stereo turns on is not news
        w = new Sensing.Watch(); for (int i = 0; i < 9; i++) w.frame("RAW 33 trip 12", f(0x2E, 0x33, 0x12, i, i * 7, i), i * 1000); is("turning on", w.news().length() == 0);
        // no marks at all: still tells what is new
        w = new Sensing.Watch(); w.frame("RAW 41 NEW", f(0x2E, 0x41, 1, 0, 1), 0); is("without marks", w.news().length() > 0 && w.links(99999).length() == 0);
        is("steps", Sensing.steps().size() == 4 && !Sensing.steps().get(0).phases[0].on);
        System.out.println("Sensing OK");
    }
}
