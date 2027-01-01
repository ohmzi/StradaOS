package com.stradaos.launcher;

/** The volume card: what the head unit's message means, and that the card covers the factory popup whole. */
public class VolumeTest {
    static void ok(boolean b, String what) { if (!b) throw new AssertionError(what); }

    static void covers(int w, int h, int[] hide) {
        float k = Math.min(Math.min(w / 1024f, h / 600f), Math.min(w * 0.94f / 1240, h * 0.80f / 430));      // as VolumeView.unit
        int cw = Math.round(1240 * k), ch = Math.round(430 * k);
        int[] b = VolumeBox.place(w, h, cw, ch, hide);
        ok(b[0] >= 0 && b[1] >= 0 && b[2] <= w && b[3] <= h, "on screen");
        ok(b[2] - b[0] >= cw && b[3] - b[1] >= ch, "never smaller than the card");
        ok(b[0] <= hide[0] && b[1] <= hide[1] && b[2] >= hide[2] && b[3] >= hide[3], "covers it all");
        float r = VolumeBox.round(b, hide, 40), x = r - Math.min(hide[0] - b[0], b[2] - hide[2]), y = r - Math.min(hide[1] - b[1], b[3] - hide[3]);
        ok(r <= 40 && (x <= 0 || y <= 0 || x * x + y * y <= r * r + 0.01f), "the round corners do not show it");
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

        int[] free = VolumeBox.place(1920, 720, 1240, 430, null);
        ok(free[0] == 340 && free[2] == 1580 && free[1] == 145 && free[3] == 575, "centered, where the climate pop-up is");
        ok(java.util.Arrays.equals(free, VolumeBox.place(1920, 720, 1240, 430, new int[]{700, 200, 1200, 400})), "stays centered when that already covers it");
        covers(1920, 720, new int[]{500, 20, 1420, 120});     // wider than the card
        covers(1920, 720, new int[]{0, 0, 1920, 90});         // edge to edge
        covers(1920, 720, new int[]{1780, 160, 1900, 560});   // tall, at the right edge
        covers(1920, 720, new int[]{700, 620, 1200, 720});    // at the bottom
        covers(1024, 600, new int[]{10, 10, 60, 60});
        ok(VolumeBox.fits(1920, 720, new int[]{500, 20, 1420, 120}), "a popup");
        ok(!VolumeBox.fits(1920, 720, new int[]{0, 0, 1920, 720}), "a whole screen is not");
        ok(!VolumeBox.fits(1920, 720, new int[]{0, 0, 1920, 2}), "a line is not");
        ok(VolumeBox.bar(1920, 720, new int[]{0, 0, 1920, 30}) && VolumeBox.bar(1920, 720, new int[]{1840, 0, 1920, 720}), "status and button bars");
        ok(!VolumeBox.bar(1920, 720, new int[]{0, 30, 700, 120}) && !VolumeBox.bar(1920, 720, new int[]{500, 0, 1420, 120}), "a popup is not a bar");
        System.out.println("Volume OK");
    }
}
