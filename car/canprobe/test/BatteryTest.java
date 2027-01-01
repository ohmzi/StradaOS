package com.canprobe;
import java.io.*;
import java.util.*;
public class BatteryTest {
    static void is(String w, boolean v) { if (!v) throw new AssertionError(w); }
    static byte[] f(int... v) { byte[] b = new byte[v.length]; for (int i = 0; i < b.length; i++) b[i] = (byte) v[i]; return b; }
    /** A level that goes up and down between 45 and 75. */
    static double level(double s) { return 60 + 15 * Math.sin(s / 70); }

    static final List<String> asked = new ArrayList<String>();
    static Battery.Elm elm(final Map<String, String> say) {
        final InputStream[] now = {new ByteArrayInputStream(new byte[0])};
        return new Battery.Elm(new InputStream() { public int read() throws IOException { return now[0].read(); } public int available() throws IOException { return now[0].available(); } },
            new OutputStream() { final StringBuilder q = new StringBuilder(); public void write(int c) throws IOException {
                if (c != '\r') { q.append((char) c); return; }
                asked.add(q.toString()); String r = say.get(q.toString()); q.setLength(0);
                now[0] = new ByteArrayInputStream(((r == null ? "OK" : r) + "\r\r>").getBytes("US-ASCII")); } });
    }

    /** args: recorded drives with RAW lines. Nobody knows the level in them; the made up one must not be found there. */
    public static void main(String[] a) throws Exception {
        is("plain", Battery.parse("415B94\r\r") == 0x94); is("spaces", Battery.parse("41 5B 94 \r") == 0x94);
        is("two computers", Battery.parse("415B00\r415B80\r") == 0x80); is("searching", Battery.parse("SEARCHING...\r415B40") == 0x40 && Battery.parse("SEARCHING...415B40") == 0x40);
        is("no data", Battery.parse("NODATA\r") == -1 && Battery.parse("") == -1 && Battery.parse("7F0112") == -1 && Battery.parse("415B") == -1 && Battery.parse("41055B94") == -1);
        is("percent", Battery.percent(255) == 100 && Battery.percent(0) == 0 && Math.abs(Battery.percent(0x94) - 58.04) < 0.01);

        Map<String, String> say = new HashMap<String, String>(); say.put("ATZ", "ELM327 v1.5"); say.put("0100", "SEARCHING...\r4100BE3FA813"); say.put("015B", "415B94");
        Battery.Elm e = elm(say); is("name", e.open().equals("ELM327V1.5")); is("level", e.level() == 0x94);
        for (String q : asked) is("only settings and reads: " + q, q.startsWith("AT") || q.equals("0100") || q.equals("015B"));
        say.put("015B", "NO DATA"); is("car without it", e.level() == -1);
        say.put("0100", "UNABLE TO CONNECT"); boolean off = false; try { elm(say).open(); } catch (IOException x) { off = x.getMessage().contains("Is it ON"); } is("car off", off);

        // a box that says it, as a byte in one message and as 0 to 8 in the low half of another, beside things that move on their own
        Battery.Watch w = Battery.Watch.adapter(); Random r = new Random(1);
        is("nothing yet", w.verdict().length() == 0);
        for (int s = 0; s < 1200; s++) {
            double v = level(s);
            w.frame("RAW 33 trip 0F", f(0x2E, 0x33, 4, r.nextInt(41), s >> 8, s, 0, s)); w.frame("RAW 41 NEW", f(0x2E, 0x41, 2, 7, (int) (v * 2.55), 0));
            w.frame("RAW 1F HYBRID", f(0x2E, 0x1F, 2, 0x50, 0x80 | (int) Math.round((v - 40) / 5), 0));
            if (s % 2 == 0) w.level(v, s * 1000L);
            if (s == 60) is("too early", !w.ready() && w.verdict().startsWith("Too early") && w.links().length() == 0);
        }
        System.out.println(w.links());
        is("byte", w.links().contains("RAW 41 NEW  byte 4: level = 0.39")); is("half", w.links().contains("RAW 1F HYBRID  byte 4") ); is("not the trip", !w.links().contains("33"));
        // a level that only climbs proves nothing: a counter climbs too
        w = Battery.Watch.adapter(); for (int s = 0; s < 600; s++) { w.frame("RAW 33 trip 0F", f(0x2E, 0x33, 1, s / 3, 0)); w.level(30 + s / 15.0, s * 1000L); }
        is("climbing is not enough", !w.ready() && w.links().length() == 0);
        // without an adapter: bars counted on the dash
        w = Battery.Watch.bars(); int[] bars = {5, 6, 8, 7, 5, 4, 3, 5, 7, 8}; for (int i = 0; i < bars.length; i++) { w.frame("RAW 41 NEW", f(0x2E, 0x41, 2, bars[i], i, 0)); w.level(bars[i], i); if (i == 6) is("7 is few", !w.ready()); }
        is("bars", w.links().contains("RAW 41 NEW  byte 3: level = 1.000 x it +0.0") && w.count() == 10);

        for (String p : a) {
            w = Battery.Watch.adapter(); BufferedReader in = new BufferedReader(new FileReader(p)); int n = 0;
            for (String l; (l = in.readLine()) != null; ) {
                String[] c = l.split(" "); int k = -1;
                for (int i = 1; i < Math.min(3, c.length); i++) if (c[i].startsWith("RAW_")) k = i;
                if (k < 0) continue;
                byte[] b = new byte[c.length - k - 1]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(c[k + 1 + i], 16);
                w.frame(Frames.rawKey(b), b); w.level(level(n++), n * 1000L);
            }
            in.close(); System.out.println(p + ": " + n + " messages, " + w.verdict()); is("nothing follows a made up level", w.links().length() == 0);
        }
        System.out.println("Battery OK");
    }
}
