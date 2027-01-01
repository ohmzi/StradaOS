package com.stradaos.launcher;

/** The volume card: what the head unit's message means, and that the card covers the factory popup whole. */
public class VolumeTest {
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); }

    static void covers(int w, int h, int[] hide) {
        int[] b = VolumeBox.place(w, h, 760, 148, hide);
        ok(b[0] >= 0 && b[1] >= 0 && b[2] <= w && b[3] <= h, "on screen");
        ok(b[2] - b[0] >= 760 && b[3] - b[1] >= 148, "never smaller than the card");
        ok(b[0] <= hide[0] && b[1] <= hide[1] && b[2] >= hide[2] && b[3] >= hide[3], "covers it all");
    }

    public static void main(String[] a) {
        // recorded in the car: mute, then back, then one step up
        VolumeLevel l = new VolumeLevel();
        ok(l.mtc(0, 11, 40) && l.mute && l.now == 11 && l.part() == 0, "mute keeps the level");
        ok(l.mtc(11, 11, 40) && !l.mute && l.now == 11, "back");
        ok(!l.mtc(11, 11, 40), "the same message again shows nothing");
        ok(l.mtc(12, 12, 40) && Math.abs(l.part() - 0.3f) < 1e-6, "12 of 40");
        ok(l.mtc(0, 0, 40) && !l.mute && l.part() == 0, "turned down to zero is not mute");
        ok(!l.mtc(-1, -1, -1), "empty message");
        ok(l.mtc(50, 50, -1) && l.now == 40, "never above the top");

        int[] free = VolumeBox.place(1920, 720, 760, 148, null);
        ok(free[0] == 580 && free[2] == 1340 && free[1] > 0, "centered near the top");
        covers(1920, 720, new int[]{500, 20, 1420, 120});     // wider than the card
        covers(1920, 720, new int[]{0, 0, 1920, 90});         // edge to edge
        covers(1920, 720, new int[]{1780, 160, 1900, 560});   // tall, at the right edge
        covers(1920, 720, new int[]{700, 620, 1200, 720});    // at the bottom
        covers(1024, 600, new int[]{10, 10, 60, 60});
        ok(VolumeBox.fits(1920, 720, new int[]{500, 20, 1420, 120}), "a popup");
        ok(!VolumeBox.fits(1920, 720, new int[]{0, 0, 1920, 720}), "a whole screen is not");
        ok(!VolumeBox.fits(1920, 720, new int[]{0, 0, 1920, 2}), "a line is not");
        System.out.println("Volume OK");
    }
}
