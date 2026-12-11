package kz.school.raspisanie8d;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Уведомления о новых оценках из BilimClass («Физика · 8/10»).
 * Фоновое обновление (SyncJob, раз в ~30 минут) сохраняет свежие данные через SyncStore.saveResult —
 * там же вызывается {@link #check}: что появилось в журнале с прошлого раза, о том и уведомляем.
 * Первый раз (или после «Отключить BilimClass») только запоминаем, что уже есть, — без уведомлений.
 */
final class GradeAlerts {
    private GradeAlerts() {}

    static final String CH = "grades";
    private static final String PREFS = "grade_alerts";
    private static final String[] MON = {"января", "февраля", "марта", "апреля", "мая", "июня",
            "июля", "августа", "сентября", "октября", "ноября", "декабря"};
    /** Сколько отдельных уведомлений за раз; больше — одно общее «Новые оценки: 7». */
    private static final int MAX_SINGLE = 3;

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Включено ли (по умолчанию да). */
    static boolean on(Context c) {
        return prefs(c).getBoolean("on", true);
    }

    static void setOn(Context c, boolean on) {
        prefs(c).edit().putBoolean("on", on).apply();
    }

    /** Отключили BilimClass — забыть известные оценки, чтобы при новом входе снова начать молча. */
    static void reset(Context c) {
        prefs(c).edit().remove("known").apply();
    }

    /** Кнопка в настройках: показать, как выглядит уведомление. false — уведомления запрещены. */
    static boolean test(Context c) {
        if (!ChatJob.permitted(c)) return false;
        Grade g = new Grade();
        g.date = dayKey(0);
        g.subject = "Физика";
        g.key = "test";
        g.title = "Физика · 9/10";
        g.text = "Новая оценка, " + human(g.date) + " (это пример)";
        List<Grade> one = new ArrayList<>();
        one.add(g);
        show(c, one);
        return true;
    }

    /** Одна оценка из журнала. */
    private static final class Grade {
        String key, date, subject, title, text;
    }

    /**
     * @param oldDays дни до обновления (null — данных ещё не было)
     * @param newDays дни после обновления (уже слитые со старыми)
     */
    static synchronized void check(Context c, JSONObject oldDays, JSONObject newDays) {
        if (newDays == null) return;
        String yearStart = SyncStore.yearStart();
        List<Grade> all = collect(newDays, yearStart);
        SharedPreferences p = prefs(c);
        boolean first = !p.contains("known");
        Set<String> known = new HashSet<>();
        if (!first) for (String k : p.getString("known", "").split("\n")) if (!k.isEmpty()) known.add(k);

        // Новые — те, которых ещё не видели. Дни, которых до этого обновления вообще не было и которые
        // старше недели (догрузили прошлые недели учебного года), — не новость: просто запоминаем.
        String weekAgo = dayKey(-7);
        List<Grade> fresh = new ArrayList<>();
        for (Grade g : all) {
            if (known.contains(g.key)) continue;
            boolean dayWasThere = oldDays != null && oldDays.has(g.date);
            if (dayWasThere || g.date.compareTo(weekAgo) >= 0) fresh.add(g);
        }

        // Запоминаем всё, что есть сейчас (и что видели раньше в этом учебном году) — чтобы оценка,
        // которая на один раз пропала из ответа сайта и вернулась, не пришла второй раз.
        StringBuilder sb = new StringBuilder();
        Set<String> keep = new HashSet<>();
        for (String k : known) if (k.compareTo(yearStart) >= 0) keep.add(k);
        for (Grade g : all) keep.add(g.key);
        for (String k : keep) sb.append(k).append('\n');
        p.edit().putString("known", sb.toString()).apply();

        if (first || fresh.isEmpty()) return;
        if (!on(c) || ChatJob.appVisible || !ChatJob.permitted(c)) return; // в приложении и так видно
        show(c, fresh);
    }

    /** Все оценки, СОР и СОЧ за учебный год: ключ «дата|начало|предмет|вид|значение». */
    private static List<Grade> collect(JSONObject days, String yearStart) {
        List<Grade> out = new ArrayList<>();
        Iterator<String> it = days.keys();
        while (it.hasNext()) {
            String date = it.next();
            if (date.compareTo(yearStart) < 0) continue;
            JSONObject day = days.optJSONObject(date);
            JSONArray ls = day != null ? day.optJSONArray("lessons") : null;
            if (ls == null) continue;
            for (int i = 0; i < ls.length(); i++) {
                JSONObject l = ls.optJSONObject(i);
                if (l == null) continue;
                add(out, date, l, "mark", "max", "");
                add(out, date, l, "sor", "sorMax", "СОР ");
                add(out, date, l, "soch", "sochMax", "СОЧ ");
            }
        }
        return out;
    }

    private static void add(List<Grade> out, String date, JSONObject l, String k, String kMax, String label) {
        if (l.isNull(k)) return;
        String v = l.optString(k, "").trim();
        if (v.isEmpty() || v.equals("null")) return;
        String max = l.isNull(kMax) ? "" : l.optString(kMax, "").trim();
        if (max.equals("null")) max = "";
        String subject = l.optString("subject", "").trim();
        Grade g = new Grade();
        g.date = date;
        g.subject = subject.isEmpty() ? "Урок" : subject;
        g.key = date + "|" + l.optString("start") + "|" + subject + "|" + k + "|" + v;
        String val = label + v + (max.isEmpty() || !v.matches("\\d+([.,]\\d+)?") ? "" : "/" + max);
        g.title = g.subject + " · " + val;
        g.text = (label.isEmpty() ? "Новая оценка" : "Новая оценка за " + label.trim()) + ", " + human(date);
        out.add(g);
    }

    private static void show(Context c, List<Grade> fresh) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        if (nm.getNotificationChannel(CH) == null) {
            NotificationChannel ch = new NotificationChannel(CH, "Новые оценки", NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription("Когда в журнале BilimClass появляется новая оценка, СОР или СОЧ");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(c, MainActivity.class).putExtra("open", "grades")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, 6, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        if (fresh.size() <= MAX_SINGLE) {
            for (Grade g : fresh) {
                nm.notify(4800 + (g.key.hashCode() & 0x3FF), base(c, pi).setContentTitle(g.title).setContentText(g.text).build());
            }
            return;
        }
        Notification.InboxStyle st = new Notification.InboxStyle();
        for (int i = 0; i < fresh.size() && i < 7; i++) st.addLine(fresh.get(i).title);
        if (fresh.size() > 7) st.setSummaryText("и ещё " + (fresh.size() - 7));
        nm.notify(4799, base(c, pi)
                .setContentTitle("Новые оценки: " + fresh.size())
                .setContentText(fresh.get(0).title + (fresh.size() > 1 ? " и другие" : ""))
                .setStyle(st)
                .build());
    }

    private static Notification.Builder base(Context c, PendingIntent pi) {
        return new Notification.Builder(c, CH)
                .setSmallIcon(R.drawable.ic_grade)
                .setColor(0xFF7C5CFF)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_EVENT);
    }

    /** Ключ дня ГГГГ-ММ-ДД со сдвигом от сегодня. */
    private static String dayKey(int shift) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_MONTH, shift);
        return String.format(Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    /** 2026-12-11 → «11 декабря». */
    private static String human(String date) {
        try {
            String[] p = date.split("-");
            return Integer.parseInt(p[2]) + " " + MON[Integer.parseInt(p[1]) - 1];
        } catch (Exception e) {
            return date;
        }
    }
}
