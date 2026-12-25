package com.rabbitsolutions.samay;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;

public class AlertReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (MainActivity.foreground) return; // the open app rings by itself
        Alerts.channel(c);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, Alerts.CH) : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_stat)
         .setColor(Color.WHITE)
         .setContentTitle(i.getStringExtra("title"))
         .setContentText(i.getStringExtra("body"))
         .setContentIntent(Alerts.open(c))
         .setAutoCancel(true)
         .setCategory(Notification.CATEGORY_ALARM)
         .setPriority(Notification.PRIORITY_MAX)
         .setDefaults(Notification.DEFAULT_ALL)
         .setVisibility(Notification.VISIBILITY_PUBLIC);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        try { nm.notify(i.getIntExtra("id", 1), b.build()); } catch (SecurityException ignored) {}
    }
}
