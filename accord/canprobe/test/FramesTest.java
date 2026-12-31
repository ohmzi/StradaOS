package com.canprobe;
public class FramesTest {
    static void eq(Object a, Object b) { if (!a.equals(b)) throw new AssertionError(a + " != " + b); }
    public static void main(String[] x) {
        // rpm 2000, 60.00 km/h, 14.10 V, -5.0 C, 123456 km
        byte[] f = {0x41, 12, 2, 0x07, (byte) 0xD0, 0x17, 0x70, 0x05, (byte) 0x82, (byte) 0xFF, (byte) 0xCE, 0x01, (byte) 0xE2, 0x40};
        eq(Frames.guess(f), "GUESS rpm=2000 speed=60.0 km/h battery=14.10 V temp=-5.0 C odo=123456 km");
        eq(Frames.key("a", "syncdata", f), "a / syncdata cmd=41 page=02");
        eq(Frames.key("a", "e", new byte[0]), "a / e");
        if (Frames.guess(new byte[]{0x41, 1, 2}) != null || Frames.guess(new byte[14]) != null) throw new AssertionError();
        Frames.Row r = new Frames.Row("k");
        eq(r.add(new byte[]{1, 2}, 0), true); eq(r.add(new byte[]{1, 2}, 0), false);
        eq(r.varies(0), false);
        eq(r.add(new byte[]{1, (byte) 200, 9}, 0), true);
        eq(r.varies(0), false); eq(r.varies(1), true); eq(r.varies(2), false); eq(r.max[1], 200);
        eq(r.add(new byte[]{1}, 0), true); eq(r.varies(1), true); eq(r.count, 4L);
        eq(Frames.rawKey(new byte[]{0x2E, 0x1F, 2, 5, 0x12, 0}), "RAW 1F HYBRID on other boxes");
        eq(Frames.rawKey(new byte[]{0x2E, 0x55, 1, 5, 0}), "RAW 55 NEW");
        eq(Frames.rawKey(new byte[]{0x2E, 0x33, 0x0F, 1}), "RAW 33 trip 0F");
        eq(Frames.rawKey(new byte[]{1}), "RAW odd");
        System.out.println("Frames OK");
    }
}
