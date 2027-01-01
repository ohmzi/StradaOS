package replay;

import android.app.Activity;
import android.content.Intent;
import android.os.*;
import android.view.View;
import android.widget.*;

/** Buttons for the replay. Start one, then press Home to watch StradaOS. */
public class Main extends Activity {
    private LinearLayout box;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        ScrollView s = new ScrollView(this);
        s.addView(box);
        setContentView(s);
        add("Play the drive, with speed", play());
        add("Play the drive, 5x, on repeat", play().putExtra("speed", 5).putExtra("loop", true));
        add("One frame: climate off", play().putExtra("frame", "21 09 04 10 00 00 01 00 00 00 00"));
        add("One frame: A/C on, fan 7 (vent popup)", play().putExtra("frame", "21 09 D0 37 FF FF 01 00 00 00 00"));
        add("One frame: made up, 38 mi range, 47.2 mpg, trip 312.6 mi", play().putExtra("frame", "33 0F 01 14 01 D8 FF FF 01 D8 00 0C 36 00 26 C0 1A"));
        add("Made up hybrid frame 1F: battery drives, level 5", play().putExtra("frame", "1F 02 85 12"));
        add("Made up hybrid frame 1F: braking charge, level 6", play().putExtra("frame", "1F 02 86 21"));
        add("Stop", play().putExtra("stop", true));
    }

    private Intent play() { return new Intent(this, Player.class); }

    private void add(String t, final Intent i) {
        Button b = new Button(this);
        b.setText(t);
        b.setAllCaps(false);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i); else startService(i);
        }});
        box.addView(b);
    }
}
