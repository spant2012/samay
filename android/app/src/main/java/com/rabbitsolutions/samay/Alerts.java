package com.rabbitsolutions.samay;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

final class Alerts {
    static final String CH = "samay_alerts";
    private Alerts() {}

    static void channel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm.getNotificationChannel(CH) != null) return;
        NotificationChannel ch = new NotificationChannel(CH, "Timers and alarms", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("When a timer, focus session or alarm ends");
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 400, 200, 400, 200, 600});
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        nm.createNotificationChannel(ch);
    }

    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("alerts", Context.MODE_PRIVATE); }

    private static PendingIntent fire(Context c, int id, String title, String body) {
        Intent i = new Intent(c, AlertReceiver.class).putExtra("id", id).putExtra("title", title).putExtra("body", body);
        return PendingIntent.getBroadcast(c, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static PendingIntent open(Context c) {
        Intent i = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return PendingIntent.getActivity(c, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static synchronized void set(Context c, String json) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        SharedPreferences p = sp(c);
        try {
            JSONArray old = new JSONArray(p.getString("list", "[]"));
            for (int k = 0; k < old.length(); k++) {
                JSONObject o = old.getJSONObject(k);
                am.cancel(fire(c, o.getInt("id"), o.optString("title"), o.optString("body")));
            }
            JSONArray now = new JSONArray(json == null ? "[]" : json);
            long t0 = System.currentTimeMillis();
            for (int k = 0; k < now.length(); k++) {
                JSONObject o = now.getJSONObject(k);
                long at = o.getLong("at");
                if (at <= t0) continue;
                PendingIntent pi = fire(c, o.getInt("id"), o.optString("title"), o.optString("body"));
                boolean exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms();
                if (exact) am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, open(c)), pi);
                else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            }
            p.edit().putString("list", now.toString()).apply();
        } catch (Exception ignored) {}
    }

    static void reschedule(Context c) { set(c, sp(c).getString("list", "[]")); }

    static void clearShown(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancelAll();
    }
}
