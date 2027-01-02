package com.stradaos.launcher;
import java.util.*;
/** Steering estimate with a SIMULATED gyroscope/accelerometer at a random mounting angle, plus the recorded door, light and steering messages. */
public class TurnTest {
    static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }
    static double[] unit(Random g) { double[] v = {g.nextGaussian(), g.nextGaussian(), g.nextGaussian()}; double n = Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]); for (int i = 0; i < 3; i++) v[i] /= n; return v; }
    static void is(String w, boolean v) { if (!v) throw new AssertionError(w); }

    /** When the home screen connects to the CAN service again. */
    static void silence() {
        Mtc.Silence s = new Mtc.Silence(1000);
        is("give it time", !s.retry(15000, 0)); is("never a message", s.retry(16000, 0)); is("not at once again", !s.retry(21000, 0)); is("second", s.retry(31000, 0));
        is("more and more slowly", !s.retry(60000, 0) && s.retry(61000, 0)); is("it came back", !s.retry(66000, 65000) && s.tries == 0);
        for (long t = 70000; t < 400000; t += 5000) is("a box that talks is left alone", !s.retry(t, t - 2000));
        is("the stereo slept for an hour", s.retry(4000000, 395000)); int n = 0; for (long t = 4005000; t < 7605000; t += 5000) if (s.retry(t, 395000)) n++;
        is("about once a minute for an hour: " + n, n >= 55 && n <= 65);
    }

    /** When it lets go of the doors because the stereo is about to close every app. */
    static void hold() {
        is("power off", Mtc.Hold.off("com.microntek.bootcheck", "poweroff")); is("other news", !Mtc.Hold.off("com.microntek.bootcheck", "poweron") && !Mtc.Hold.off("com.microntek.bootcheck", null));
        is("screen off", Mtc.Hold.off("android.intent.action.SCREEN_OFF", null)); is("screen on", !Mtc.Hold.off("android.intent.action.SCREEN_ON", null));
        Mtc.Hold d = new Mtc.Hold(); is("nothing held", !d.over(99999, true));
        d.take(1000, Mtc.Hold.POWER); d.take(2000, Mtc.Hold.AWAY); is("the longer one wins", !d.over(6500, true) && d.over(11000, true)); is("not in the dark", !d.over(11000, false));
        d.drop(); is("dropped", !d.held() && !d.over(99999, true));
    }

    public static void main(String[] a) throws Exception {
        Mtc.Car c = new Mtc.Car();
        c.extra(MtcTest.h("24 02 41 02")); if (c.doors != 1 || c.lights != 0 || c.reverse) throw new AssertionError("driver door");
        c.extra(MtcTest.h("24 02 09 02")); if (c.doors != 16) throw new AssertionError("trunk");
        c.extra(MtcTest.h("24 02 01 03")); if (!c.reverse || c.doors != 0) throw new AssertionError("reverse");
        // the link went quiet: nothing may stay open on the screen, and the lights stay as they were
        Mtc.Car q = new Mtc.Car(); if (q.lost()) throw new AssertionError("nothing to lose"); q.extra(MtcTest.h("24 02 41 07")); q.extra(MtcTest.h("D1 02 00 04"));
        if (!q.lost() || q.doors != 0 || q.reverse || q.turn != 0 || q.lights != 1) throw new AssertionError("lost"); q.extra(MtcTest.h("24 02 41 06")); if (q.doors != 1) throw new AssertionError("back");
        silence();
        hold();
        c.extra(MtcTest.h("29 02 C6 0E")); if (Math.abs(c.wheel - 378.2) > .1) throw new AssertionError("" + c.wheel); c.extra(MtcTest.h("29 02 C9 FD")); if (Math.abs(c.wheel + 56.7) > .1) throw new AssertionError("" + c.wheel);
        c.extra(MtcTest.h("24 02 01 06")); if (c.lights != 1 || !Float.isNaN(c.wheel)) throw new AssertionError("lights"); c.extra(MtcTest.h("D1 02 00 04")); if (!"00 04".equals(c.rawD1) || c.lights != 1) throw new AssertionError("D1"); if (c.turn != 1) throw new AssertionError("left"); c.extra(MtcTest.h("D1 02 00 80")); if (c.turn != 2) throw new AssertionError("right"); c.extra(MtcTest.h("D1 02 00 00")); if (c.turn != 0) throw new AssertionError("off");
        for (int k = 0; k < 6; k++) { Random g = new Random(k); double[] up = unit(g), t = unit(g), rt = cross(t, up); Turn w = new Turn(); long now = 1000; double err = 0; int n = 0;
            for (int i = 0; i < 3000; i++) { now += 40; double sec = i * .04, mph = sec < 5 ? 0 : 18 + 14 * Math.sin(sec / 9), v = mph * .44704, deg = sec < 5 ? 0 : 12 * Math.sin(sec / 4), yaw = -v * Math.tan(Math.toRadians(deg)) / Turn.BASE;     // right is +, yaw to the left is +
                w.accel(now, (float) (9.81 * up[0] + g.nextGaussian() * .4), (float) (9.81 * up[1] + g.nextGaussian() * .4), (float) (9.81 * up[2] + g.nextGaussian() * .4));
                double[] y = new double[3]; for (int j = 0; j < 3; j++) y[j] = yaw * up[j] + .02 * rt[j] + .015 * up[j] + g.nextGaussian() * .01;
                w.gyro(now, (float) y[0], (float) y[1], (float) y[2]);
                if (i % 3 == 0) { float s = w.tick(now, (float) mph, false, Float.NaN, Float.NaN); if (sec > 10 && mph > 6) { err += Math.abs(s - deg); n++; } } }
            System.out.printf("mount %d: average error %.1f degrees%n", k, err / n); if (err / n > 2.5) throw new AssertionError(); }
        // backing up with the wheel to the left; the angle arrives reversed on this imaginary car: it must notice
        for (int s = -1; s <= 1; s += 2) { Turn w = new Turn(); long now = 1000; float r = 0; for (int i = 0; i < 900; i++) { now += 40; w.accel(now, 0, 0, 9.81f); w.gyro(now, 0, 0, i < 100 ? 0 : -.25f); if (i % 3 == 0) r = w.tick(now, i < 100 ? 0 : 3, i >= 100, 300 * s, Float.NaN); }
            System.out.println("arrives " + (s > 0 ? "as expected" : "reversed") + ": wheels " + Math.round(r)); if (r > -20) throw new AssertionError(); }
        System.out.println("Turn OK (simulated)");
    }
}
