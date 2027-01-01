package com.canprobe;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;

/** Only a notification, so that Android does not close the app during the drive while the home screen is in front. */
public class Keep extends Service {
    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(new NotificationChannel("drive", "Drive recording", NotificationManager.IMPORTANCE_LOW));
            b = new Notification.Builder(this, "drive");
        } else b = new Notification.Builder(this);
        startForeground(1, b.setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("CAN Probe is recording").setContentText("It only listens. Nothing to do.").setOngoing(true).build());
        return START_NOT_STICKY;
    }
}
