package kz.school.raspisanie8d;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.Calendar;
import java.util.List;

/** Напоминание за пару минут до урока: «Скоро урок: Физика · Кабинет 203 · осталось 2 минуты». */
public class LessonAlarm extends BroadcastReceiver {

    static final String ACTION = "kz.school.raspisanie8d.REMIND";
    static final String CH = "lessons";

    static int lead(Context c) {
        return Math.max(1, Math.min(15, LessonWidget.prefs(c).getInt("remind_min", 2)));
    }

    static boolean on(Context c) {
        return LessonWidget.prefs(c).getBoolean("remind", true);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        if (ACTION.equals(intent.getAction())) {
            try { notifyNow(ctx); } catch (Throwable ignored) {}
        }
        schedule(ctx);
    }

    /** Ближайший урок, который начнётся через [lead] минут или чуть позже. */
    private static void notifyNow(Context ctx) {
        if (!on(ctx) || !ChatJob.permitted(ctx)) return;
        long now = System.currentTimeMillis();
        Calendar c = Calendar.getInstance();
        long d0 = LessonWidget.midnight(c);
        List<Schedule.Lesson> day = Schedule.lessonsFor(ctx, c);
        for (Schedule.Lesson l : day) {
            long s = LessonWidget.at(d0, l.start);
            long left = s - now;
            if (left > -30_000 && left <= (lead(ctx) + 1) * 60_000L) {
                int m = (int) Math.max(1, Math.round(left / 60_000.0));
                NotificationManager nm = ctx.getSystemService(NotificationManager.class);
                if (nm == null) return;
                if (nm.getNotificationChannel(CH) == null) {
                    NotificationChannel ch = new NotificationChannel(CH, "Следующий урок", NotificationManager.IMPORTANCE_HIGH);
                    ch.setDescription("Напоминание за пару минут до звонка");
                    nm.createNotificationChannel(ch);
                }
                String room = LessonWidget.kab(l.room);
                String txt = (room.isEmpty() ? "" : room + " · ") + "осталось " + m + " " + minWord(m);
                PendingIntent pi = PendingIntent.getActivity(ctx, 5, new Intent(ctx, MainActivity.class),
                        PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
                Notification n = new Notification.Builder(ctx, CH)
                        .setSmallIcon(R.drawable.ic_lesson)
                        .setColor(0xFFFF6B3D)
                        .setContentTitle("Скоро урок: " + l.subject)
                        .setContentText(txt)
                        .setContentIntent(pi)
                        .setAutoCancel(true)
                        .setTimeoutAfter(Math.max(60_000L, left + 60_000L))
                        .setCategory(Notification.CATEGORY_REMINDER)
                        .build();
                nm.notify(4700, n);
                return;
            }
        }
    }

    static String minWord(int m) {
        int a = m % 10, b = m % 100;
        if (a == 1 && b != 11) return "минута";
        if (a >= 2 && a <= 4 && (b < 12 || b > 14)) return "минуты";
        return "минут";
    }

    private static PendingIntent pi(Context ctx) {
        Intent i = new Intent(ctx, LessonAlarm.class).setAction(ACTION);
        return PendingIntent.getBroadcast(ctx, 6, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Поставить будильник на «за [lead] минут до ближайшего урока» (сегодня или в следующие дни). */
    static void schedule(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am == null) return;
        if (!on(ctx)) { am.cancel(pi(ctx)); return; }
        try {
            long now = System.currentTimeMillis();
            long lead = lead(ctx) * 60_000L;
            Calendar c = Calendar.getInstance();
            for (int k = 0; k < 8; k++) {
                long d0 = LessonWidget.midnight(c);
                for (Schedule.Lesson l : Schedule.lessonsFor(ctx, c)) {
                    long t = LessonWidget.at(d0, l.start) - lead;
                    if (t > now + 5_000) {
                        am.setWindow(AlarmManager.RTC_WAKEUP, t, 20_000, pi(ctx));
                        return;
                    }
                }
                c.add(Calendar.DAY_OF_MONTH, 1);
            }
        } catch (Throwable ignored) {}
    }
}
