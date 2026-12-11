package kz.school.raspisanie8d;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.View;
import android.widget.RemoteViews;

import java.io.File;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Виджет «Урок сейчас»: что идёт, до конца, номер и время урока, кабинет, полоска прогресса,
 * два следующих урока справа и совёнок в углу. Своё фото на фон, прозрачность и цвет текста — в настройках.
 */
public class LessonWidget extends AppWidgetProvider {

    static final String ACTION_TICK = "kz.school.raspisanie8d.TICK2";

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        updateAll(ctx);
    }

    @Override
    public void onReceive(Context ctx, Intent intent) {
        super.onReceive(ctx, intent);
        String a = intent.getAction();
        if (ACTION_TICK.equals(a) || Intent.ACTION_TIME_CHANGED.equals(a)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(a) || Intent.ACTION_BOOT_COMPLETED.equals(a)) {
            updateAll(ctx);
            LessonAlarm.schedule(ctx);
        }
    }

    @Override
    public void onDisabled(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(tick(ctx));
    }

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(ScheduleWidget.PREFS, Context.MODE_PRIVATE);
    }

    static File photoFile(Context c) {
        return new File(c.getFilesDir(), "wbg.jpg");
    }

    static int mins(String hhmm) {
        String[] p = hhmm.trim().split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    static long at(long dayStart, String hhmm) {
        return dayStart + mins(hhmm) * 60_000L;
    }

    static long midnight(Calendar c) {
        Calendar m = (Calendar) c.clone();
        m.set(Calendar.HOUR_OF_DAY, 0);
        m.set(Calendar.MINUTE, 0);
        m.set(Calendar.SECOND, 0);
        m.set(Calendar.MILLISECOND, 0);
        return m.getTimeInMillis();
    }

    static String kab(String r) {
        if (r == null || r.isEmpty()) return "";
        if ("с/з".equals(r)) return "Спортзал";
        return r.matches("\\d.*") ? "Кабинет " + r : r;
    }

    private static String kabShort(String r) {
        if (r == null || r.isEmpty()) return "";
        if ("с/з".equals(r)) return "спортзал";
        return r.matches("\\d.*") ? "каб. " + r : r;
    }

    private static final String[] WD = {"Вс", "Пн", "Вт", "Ср", "Чт", "Пт", "Сб"};

    static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, LessonWidget.class));
        if (ids == null || ids.length == 0) return;
        RemoteViews v;
        long next;
        try {
            long now = (System.currentTimeMillis() + 500) / 1000 * 1000;
            v = new RemoteViews(ctx.getPackageName(), R.layout.widget_lesson);
            next = fill(ctx, v, now);
        } catch (Throwable e) {
            v = new RemoteViews(ctx.getPackageName(), R.layout.widget_lesson);
            next = System.currentTimeMillis() + 60_000;
        }
        PendingIntent pi = PendingIntent.getActivity(ctx, 2, new Intent(ctx, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        v.setOnClickPendingIntent(R.id.w2_root, pi);
        mgr.updateAppWidget(ids, v);
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        if (am != null) am.setWindow(AlarmManager.RTC, Math.max(next - 500, System.currentTimeMillis() + 5_000), 1_000, tick(ctx));
    }

    /** Заполнить виджет. Возвращает, когда обновиться в следующий раз. */
    private static long fill(Context ctx, RemoteViews v, long now) {
        SharedPreferences p = prefs(ctx);
        int ink = p.getInt("w2_ink", 0xFFFFFFFF);
        int alpha = Math.max(0, Math.min(100, p.getInt("w2_alpha", 92)));
        int mut = (ink & 0x00FFFFFF) | 0xA6000000;

        // фон: своё фото или тёмно-синяя плитка; прозрачность — ползунком в настройках
        Bitmap photo = null;
        File f = photoFile(ctx);
        if (p.getBoolean("w2_photo", false) && f.exists()) {
            try { photo = BitmapFactory.decodeFile(f.getAbsolutePath()); } catch (Throwable ignored) {}
        }
        int a255 = alpha * 255 / 100;
        if (photo != null) {
            v.setViewVisibility(R.id.w2_photo, View.VISIBLE);
            v.setImageViewBitmap(R.id.w2_photo, photo);
            v.setInt(R.id.w2_photo, "setImageAlpha", a255);
            v.setInt(R.id.w2_bg, "setImageAlpha", a255 / 3);
            v.setViewVisibility(R.id.w2_shade, View.VISIBLE);
        } else {
            v.setViewVisibility(R.id.w2_photo, View.GONE);
            v.setViewVisibility(R.id.w2_shade, View.GONE);
            v.setInt(R.id.w2_bg, "setImageAlpha", a255);
        }

        for (int id : new int[]{R.id.w2_title, R.id.w2_s1, R.id.w2_s2}) v.setTextColor(id, ink);
        for (int id : new int[]{R.id.w2_t1, R.id.w2_t2}) v.setTextColor(id, mut);

        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        long d0 = midnight(c);
        List<Schedule.Lesson> day = Schedule.lessonsFor(ctx, c);
        long nextMid = d0 + 24 * 3600_000L + 1000;

        for (int i = 0; i < day.size(); i++) {
            Schedule.Lesson l = day.get(i);
            long a = at(d0, l.start), b = at(d0, l.end);
            if (now >= a && now < b) {
                show(v, "СЕЙЧАС ИДЁТ УРОК", "До конца " + left(b - now), (i + 1) + "-Й УРОК · " + l.start + "–" + l.end,
                        l.subject, kab(l.room), (int) ((now - a) * 1000 / (b - a)));
                rightList(v, day, i + 1);
                return Math.min(b, minuteTick(now, b));
            }
            if (i + 1 < day.size()) {
                Schedule.Lesson nx = day.get(i + 1);
                long s2 = at(d0, nx.start);
                if (now >= b && now < s2) {
                    show(v, "ПЕРЕМЕНА", "До урока " + left(s2 - now), (i + 2) + "-Й УРОК · " + nx.start + "–" + nx.end,
                            nx.subject, kab(nx.room), (int) ((now - b) * 1000 / (s2 - b)));
                    rightList(v, day, i + 2);
                    return Math.min(s2, minuteTick(now, s2));
                }
            }
        }
        if (!day.isEmpty() && now < at(d0, day.get(0).start)) {
            Schedule.Lesson l = day.get(0);
            long s = at(d0, l.start);
            show(v, "СКОРО УРОКИ", s - now <= 3600_000L ? "Через " + left(s - now) : "Начало в " + l.start,
                    "1-Й УРОК · " + l.start + "–" + l.end, l.subject, kab(l.room), -1);
            rightList(v, day, 1);
            return Math.min(s, s - now <= 3600_000L ? minuteTick(now, s) : s - 3600_000L);
        }

        // уроков нет: выходные (если включено) или первый урок следующего учебного дня
        boolean rest = p.getBoolean("w2_rest", true);
        Calendar nd = (Calendar) c.clone();
        List<Schedule.Lesson> nl = null;
        for (int k = 1; k <= 7; k++) {
            nd.add(Calendar.DAY_OF_MONTH, 1);
            List<Schedule.Lesson> x = Schedule.lessonsFor(ctx, nd);
            if (!x.isEmpty()) { nl = x; break; }
        }
        String when = nl == null ? "" : (sameNext(c, nd) ? "Завтра" : WD[nd.get(Calendar.DAY_OF_WEEK) - 1]);
        if (rest && day.isEmpty()) {
            v.setTextViewText(R.id.w2_head, "ВЫХОДНОЙ");
            v.setViewVisibility(R.id.w2_chip, nl == null ? View.GONE : View.VISIBLE);
            if (nl != null) v.setTextViewText(R.id.w2_chip, when + " в " + nl.get(0).start);
            v.setViewVisibility(R.id.w2_num, View.GONE);
            v.setTextViewText(R.id.w2_title, "Выходные");
            v.setViewVisibility(R.id.w2_prog, View.GONE);
            v.setViewVisibility(R.id.w2_room, View.VISIBLE);
            v.setTextViewText(R.id.w2_room, "Можно отдыхать ❄");
            v.setViewVisibility(R.id.w2_right, View.GONE);
            v.setViewVisibility(R.id.w2_masc_big, View.VISIBLE);
            v.setViewVisibility(R.id.w2_masc, View.GONE);
            return nextMid;
        }
        if (nl == null) {
            show(v, day.isEmpty() ? "ВЫХОДНОЙ" : "УРОКИ ЗАКОНЧИЛИСЬ", "", "", "Хорошего дня!", "", -1);
            v.setViewVisibility(R.id.w2_right, View.GONE);
            return nextMid;
        }
        Schedule.Lesson f0 = nl.get(0);
        show(v, day.isEmpty() ? "ВЫХОДНОЙ" : "УРОКИ ЗАКОНЧИЛИСЬ", when + " в " + f0.start,
                when.toUpperCase(new Locale("ru")) + " · 1-Й УРОК · " + f0.start + "–" + f0.end, f0.subject, kab(f0.room), -1);
        rightList(v, nl, 1);
        return nextMid;
    }

    private static boolean sameNext(Calendar today, Calendar d) {
        Calendar t = (Calendar) today.clone();
        t.add(Calendar.DAY_OF_MONTH, 1);
        return t.get(Calendar.YEAR) == d.get(Calendar.YEAR) && t.get(Calendar.DAY_OF_YEAR) == d.get(Calendar.DAY_OF_YEAR);
    }

    /** Ближайшая смена минуты в отсчёте до [end]. */
    private static long minuteTick(long now, long end) {
        long r = (end - now) % 60_000;
        return now + (r == 0 ? 60_000 : r);
    }

    private static String left(long ms) {
        return ScheduleWidget.formatLeft(ms / 60_000);
    }

    private static void show(RemoteViews v, String head, String chip, String num, String title, String room, int prog) {
        v.setTextViewText(R.id.w2_head, head);
        v.setViewVisibility(R.id.w2_chip, chip.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.w2_chip, chip);
        v.setViewVisibility(R.id.w2_num, num.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.w2_num, num);
        v.setTextViewText(R.id.w2_title, title);
        v.setViewVisibility(R.id.w2_room, room.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.w2_room, room);
        if (prog >= 0) {
            v.setViewVisibility(R.id.w2_prog, View.VISIBLE);
            v.setProgressBar(R.id.w2_prog, 1000, Math.max(0, Math.min(1000, prog)), false);
        } else v.setViewVisibility(R.id.w2_prog, View.GONE);
        v.setViewVisibility(R.id.w2_right, View.VISIBLE);
        v.setViewVisibility(R.id.w2_masc_big, View.GONE);
        v.setViewVisibility(R.id.w2_masc, View.VISIBLE);
    }

    /** Справа — два урока начиная с [from]. */
    private static void rightList(RemoteViews v, List<Schedule.Lesson> day, int from) {
        int[][] rows = {{R.id.w2_r1, R.id.w2_t1, R.id.w2_s1}, {R.id.w2_r2, R.id.w2_t2, R.id.w2_s2}};
        for (int k = 0; k < 2; k++) {
            int i = from + k;
            if (i < day.size()) {
                Schedule.Lesson l = day.get(i);
                v.setViewVisibility(rows[k][0], View.VISIBLE);
                String r = kabShort(l.room);
                v.setTextViewText(rows[k][1], l.start + "–" + l.end + (r.isEmpty() ? "" : " · " + r));
                v.setTextViewText(rows[k][2], l.subject);
            } else if (k == 0) {
                v.setViewVisibility(rows[k][0], View.VISIBLE);
                v.setTextViewText(rows[k][1], "дальше");
                v.setTextViewText(rows[k][2], "Домой 🎉");
            } else v.setViewVisibility(rows[k][0], View.GONE);
        }
    }

    private static PendingIntent tick(Context ctx) {
        Intent i = new Intent(ctx, LessonWidget.class).setAction(ACTION_TICK);
        return PendingIntent.getBroadcast(ctx, 3, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Сохранить своё фото для фона: обрезаем по центру до 2:1 и уменьшаем, чтобы виджет не тормозил. */
    static boolean savePhoto(Context ctx, android.net.Uri uri) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (java.io.InputStream in = ctx.getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
            int s = 1;
            while (o.outWidth / (s * 2) >= 640 && o.outHeight / (s * 2) >= 320) s *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = s;
            Bitmap b;
            try (java.io.InputStream in = ctx.getContentResolver().openInputStream(uri)) { b = BitmapFactory.decodeStream(in, null, o2); }
            if (b == null) return false;
            int w = b.getWidth(), h = b.getHeight();
            int cw = Math.min(w, h * 2), ch = cw / 2;
            Bitmap crop = Bitmap.createBitmap(b, (w - cw) / 2, (h - ch) / 2, cw, ch);
            Bitmap out = Bitmap.createScaledBitmap(crop, 600, 300, true);
            try (java.io.FileOutputStream os = new java.io.FileOutputStream(photoFile(ctx))) { out.compress(Bitmap.CompressFormat.JPEG, 85, os); }
            prefs(ctx).edit().putBoolean("w2_photo", true).apply();
            updateAll(ctx);
            return true;
        } catch (Throwable e) {
            return false;
        }
    }
}
