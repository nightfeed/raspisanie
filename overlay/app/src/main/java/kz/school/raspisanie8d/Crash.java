package kz.school.raspisanie8d;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/**
 * Ловец вылетов: если приложение падает, текст ошибки сохраняется в файл,
 * а при следующем запуске вместо падения показывается экран с ошибкой
 * (её можно скопировать) и кнопкой «сбросить оформление и запустить».
 */
public final class Crash {
    private Crash() {}

    static File file(Context c) { return new File(c.getFilesDir(), "crash.txt"); }

    static void install(Context app) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                StringWriter sw = new StringWriter();
                e.printStackTrace(new PrintWriter(sw));
                String ver = "?";
                try { ver = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName; } catch (Throwable ignored) {}
                String txt = "Версия " + ver + " · Android " + Build.VERSION.RELEASE + " · " + Build.MANUFACTURER + " " + Build.MODEL
                        + "\nПоток: " + t.getName() + "\n\n" + sw;
                try (FileOutputStream o = new FileOutputStream(file(app))) { o.write(txt.getBytes(StandardCharsets.UTF_8)); }
            } catch (Throwable ignored) {}
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    /** true — показан экран ошибки, обычный запуск надо пропустить. */
    static boolean showIfCrashed(Activity a, Runnable resetTheme) {
        File f = file(a);
        if (!f.exists()) return false;
        // старые ошибки (больше суток) не показываем
        if (System.currentTimeMillis() - f.lastModified() > 24 * 3600_000L) { f.delete(); return false; }
        String txt;
        try { txt = new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8); } catch (Throwable e) { f.delete(); return false; }
        float d = a.getResources().getDisplayMetrics().density;
        LinearLayout col = new LinearLayout(a);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setBackgroundColor(0xFF0B0B0D);
        int p = (int) (18 * d);
        col.setPadding(p, (int) (48 * d), p, (int) (24 * d));

        TextView h = new TextView(a);
        h.setText("Приложение вылетело 😵");
        h.setTextColor(Color.WHITE); h.setTextSize(22); h.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(h);
        TextView s = new TextView(a);
        s.setText("Скопируй текст ниже и скинь разработчику. Можно сбросить оформление и попробовать запустить снова.");
        s.setTextColor(0xFFB0B0B8); s.setTextSize(14); s.setPadding(0, (int) (6 * d), 0, (int) (12 * d));
        col.addView(s);

        Button copy = btn(a, "📋 Скопировать ошибку");
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("crash", txt));
            copy.setText("✓ Скопировано");
        });
        col.addView(copy);
        Button reset = btn(a, "🎨 Сбросить оформление и запустить");
        reset.setOnClickListener(v -> { try { resetTheme.run(); } catch (Throwable ignored) {} f.delete(); a.recreate(); });
        col.addView(reset);
        Button go = btn(a, "▶ Просто запустить");
        go.setOnClickListener(v -> { f.delete(); a.recreate(); });
        col.addView(go);

        ScrollView sc = new ScrollView(a);
        TextView log = new TextView(a);
        log.setText(txt); log.setTextColor(0xFFE6E6E6); log.setTextSize(11); log.setTypeface(Typeface.MONOSPACE);
        log.setTextIsSelectable(true);
        log.setPadding(0, (int) (12 * d), 0, 0);
        sc.addView(log);
        col.addView(sc, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        a.setContentView(col);
        return true;
    }

    private static Button btn(Context c, String t) {
        Button b = new Button(c);
        b.setText(t); b.setAllCaps(false); b.setGravity(Gravity.CENTER);
        return b;
    }
}
