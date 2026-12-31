package io.github.seojunpark2.recentcloser;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;

public final class Schedule extends BroadcastReceiver {
    static final String RUN = "io.github.seojunpark2.recentcloser.RUN";
    static final String CHANNEL = "failures";

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences("schedule", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context context) {
        return prefs(context).getBoolean("enabled", false);
    }

    static boolean closeRecents(Context context) {
        return prefs(context).getBoolean("closeRecents", true);
    }

    static boolean clearNotifications(Context context) {
        return prefs(context).getBoolean("clearNotifications", false);
    }

    static boolean hasActions(Context context) {
        return closeRecents(context) || clearNotifications(context);
    }

    static boolean authorized(Context context) {
        return Build.VERSION.SDK_INT < 31 || context.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    static void update(Context context) {
        AlarmManager alarms = context.getSystemService(AlarmManager.class);
        PendingIntent pending = PendingIntent.getBroadcast(context, 0,
                new Intent(context, Schedule.class).setAction(RUN), PendingIntent.FLAG_IMMUTABLE);
        alarms.cancel(pending);
        if (!enabled(context) || !hasActions(context) || !authorized(context)) return;
        int minute = prefs(context).getInt("minute", 23 * 60);
        ZonedDateTime now = ZonedDateTime.now();
        LocalTime time = LocalTime.of(minute / 60, minute % 60);
        ZonedDateTime next = now.toLocalDate().atTime(time).atZone(now.getZone());
        if (!next.isAfter(now)) next = now.toLocalDate().plusDays(1).atTime(time).atZone(now.getZone());
        try {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), pending);
        } catch (SecurityException e) {
            failure(context, "정확한 알람 권한이 필요합니다.");
        }
    }

    @Override public void onReceive(Context context, Intent intent) {
        update(context);
        if (RUN.equals(intent.getAction()) && enabled(context) && hasActions(context)) {
            if (Closer.connected == null) failure(context, "접근성 서비스를 켜 주세요.");
            else Closer.connected.runScheduled();
        }
    }

    static void failure(Context context, String reason) {
        prefs(context).edit().putString("result", reason).apply();
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel(CHANNEL, "자동화 실패", NotificationManager.IMPORTANCE_DEFAULT));
        PendingIntent open = PendingIntent.getActivity(context, 0, new Intent(context, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        manager.notify(1, new Notification.Builder(context, CHANNEL)
                .setContentTitle("자동화 실행 실패").setContentText(reason)
                .setSmallIcon(android.R.drawable.stat_notify_error).setContentIntent(open).setAutoCancel(true).build());
    }
}
