package com.stradaos.launcher;
public class MtcTest {
    static byte[] h(String s) { String[] p = s.split(" "); byte[] b = new byte[p.length]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(p[i], 16); return b; }
    static void near(double a, double b) { if (!(Math.abs(a - b) < 0.02)) throw new AssertionError(a + " != " + b); }
    static void is(boolean v) { if (!v) throw new AssertionError(); }
    public static void main(String[] x) throws Exception {
        Mtc.Car c = new Mtc.Car();
        is(c.frame(h("33 0F 01 01 FF FF FF FF FF FF 00 00 05 02 27 C0 1A")));
        near(c.range / 1.609344, 551); near(c.trip / 1.609344, 0.5); is(Double.isNaN(c.avg));
        is(c.frame(h("33 0F 01 09 00 C2 FF FF 00 25 00 00 0E 02 26 C0 1A")));          // end of the drive: 550 mi, 1.4 mi, 19.4 mpg
        near(c.range / 1.609344, 550); near(c.trip / 1.609344, 1.4); near(235.214583 / c.avg, 19.4);
        is(!c.frame(h("33 0F 01 0A 00 C2 FF FF 00 25 00 00 0E 02 26 C0 1A")));         // only the instant gauge moved
        is(c.frame(h("33 0F 01 09 00 37 FF FF 00 25 00 00 0E 02 26 08 1A"))); near(c.avg, 5.5); near(c.range, 550); near(c.trip, 1.4);
        is(c.frame(h("33 0F 01 09 00 C8 FF FF 00 25 00 00 0E 02 26 04 1A"))); near(c.avg, 5);
        is(c.frame(h("21 09 D0 37 FF FF 01 00 00 00 00"))); is(c.clima == 1 && c.ac && c.fan == 7);
        is(!c.frame(h("21 09 D0 27 FF FF 01 00 00 00 00")));                            // popup flag only
        is(c.frame(h("21 09 04 10 00 00 01 00 00 00 00"))); is(c.clima == 0 && c.fan == 0);
        for (String s : new String[]{"33", "33 0F 01", "D0 02 40 00", "21 09 D0", "33 12 01 01 FF FF FF FF FF FF 00 00 05 02 27 C0 1A 00 00 00"}) is(!c.frame(h(s)));
        is(!c.frame(null)); is(!c.frame(new byte[0]));
        // the whole real drive
        Mtc.Car d = new Mtc.Car(); int prev = -1, jumps = 0, full = 0, n = 0, max = 0; java.io.BufferedReader r = new java.io.BufferedReader(new java.io.FileReader(x[0]));
        for (String l; (l = r.readLine()) != null;) { int i = l.indexOf(" FRAME "); if (i < 0) continue; byte[] b = h(l.substring(i + 7).trim()); d.frame(b);
            if (b[0] != 0x33) continue; n++; is(d.eco >= 0 && d.eco <= 40); if (prev >= 0 && Math.abs(d.eco - prev) > 2) jumps++; prev = d.eco; max = Math.max(max, d.eco); if (d.eco == 40) full++; }
        System.out.println("drive: trip frames=" + n + " jumps=" + jumps + " full=" + full + " max=" + max + " last=" + d.eco);
        is(jumps == 0 && max == 40 && d.eco == 0); near(d.trip / 1.609344, 1.4); near(d.range / 1.609344, 550); near(235.214583 / d.avg, 19.4);
        System.out.println("Mtc decoder OK");
    }
}
