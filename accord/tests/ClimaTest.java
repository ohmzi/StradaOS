package com.stradaos.launcher;
/** When the climate pop-up shows, on recorded messages (vents other than feet, recirculation and auto were never recorded: made up here from the factory app's layout). */
public class ClimaTest {
    static Mtc.Car c = new Mtc.Car();
    static void is(boolean want, String f) throws Exception { c.climaNews = false; c.frame(MtcTest.h(f)); if (c.climaNews != want) throw new AssertionError(f + " news " + c.climaNews); }
    public static void main(String[] a) throws Exception {
        is(false, "21 09 90 23 48 48 01 00 00 00 00");      // first message after start, nothing touched
        is(true, "21 09 90 34 48 48 01 00 00 00 00");       // fan
        is(false, "21 09 90 24 48 48 01 00 00 00 00");      // the car's own pop-up flag clears
        is(true, "21 09 90 34 49 49 01 00 00 00 00");       // temperature
        is(true, "21 09 90 34 FF FF 01 00 00 00 00"); if (c.tempL != Mtc.Car.HI || !c.down || c.up || c.mid) throw new AssertionError();
        is(true, "21 09 D0 74 FF FF 01 00 00 00 00"); if (!c.ac || !c.mid) throw new AssertionError();
        is(true, "21 09 04 10 00 00 01 00 00 00 00"); is(false, "21 09 04 00 00 00 01 00 00 00 00"); if (c.clima != 0) throw new AssertionError();
        c = new Mtc.Car(); is(true, "21 09 90 31 48 48 01 00 00 00 00");   // started because somebody touched it
        is(true, "21 09 B0 31 48 48 01 00 00 00 00"); if (c.recirc) throw new AssertionError("20 = fresh air");      // the driver saw it reversed on the car
        is(true, "21 09 90 31 48 48 01 00 00 00 00"); if (!c.recirc) throw new AssertionError();
        // front defroster alone, in the three ways the box might say it (made up: never recorded)
        for (String f : new String[]{"21 09 B0 90 48 48 81 00 00 00 00", "21 09 B0 10 48 48 81 00 00 00 00", "21 09 B0 15 48 48 01 00 00 00 00"}) { c = new Mtc.Car(); c.frame(MtcTest.h(f)); if (!c.up || c.fan == 0 || c.down || c.mid) throw new AssertionError(f); }
        c = new Mtc.Car(); c.frame(MtcTest.h("21 09 90 23 48 48 01 00 00 00 00")); if (c.up || c.fan != 3) throw new AssertionError();
        System.out.println("Climate OK");
    }
}
