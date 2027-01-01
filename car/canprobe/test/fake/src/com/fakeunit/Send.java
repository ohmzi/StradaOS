package com.fakeunit;
import android.content.*;
/** adb shell am broadcast -n com.fakeunit/.Send --ei rpm 2000 */
public class Send extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int r = i.getIntExtra("rpm", 800);
        c.sendBroadcast(new Intent("com.microntek.sync").putExtra("syncdata", new byte[]{0x41, 12, 2, (byte) (r >> 8), (byte) r,
            0x17, 0x70, 0x05, (byte) 0x82, (byte) 0xFF, (byte) 0xCE, 0x01, (byte) 0xE2, 0x40}));
        c.sendBroadcast(new Intent("com.microntek.sync").putExtra("syncdata", new byte[]{0x24, 2, (byte) (r > 1500 ? 0x80 : 0), 0}));
        c.sendBroadcast(new Intent("com.test.extra").putExtra("state", r).putExtra("name", "x"));
        c.sendBroadcast(new Intent("com.microntek.light"));
    }
}
