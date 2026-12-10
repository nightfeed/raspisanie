package kz.school.raspisanie8d;

import android.content.Context;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

import java.util.HashSet;
import java.util.Set;

/**
 * «Вечный вход» в BilimClass — общий для окна входа и фоновой синхронизации.
 * Сайт держит вход в куках без срока (они пропадают, когда система закрывает приложение)
 * и в хранилище страницы. Мы складываем и то и другое в приватные настройки приложения
 * (только на телефоне, никуда не отправляется) и возвращаем перед каждым открытием сайта.
 * Пароль не хранится — его вводят на самом сайте.
 */
final class BcSession {
    static final String PREFS = "bilim_sess";
    private static final String[] URLS = {"https://bilimclass.kz", "https://www.bilimclass.kz"};

    private BcSession() {}

    /** Аналитика и служебное Cloudflare-челленджа — для входа не нужно, а размер куки раздувает. */
    private static boolean junk(String name) {
        return name.startsWith("_ym") || name.startsWith("_ga") || name.startsWith("sbjs_") || name.startsWith("_zero_")
                || name.equals("gmtx") || name.startsWith("cf_chl") || name.equals("_gid") || name.equals("_fbp");
    }

    /**
     * Убрать дубли кук. Раньше приложение возвращало куки «только для www», а сайт ставит их на весь домен —
     * получалось по две копии каждой, и сервер отвечал «400 Request Header Or Cookie Too Large».
     * Копию «только для www» удаляем — остаётся та, что поставил сам сайт.
     */
    static void dedupe(Context c) {
        try {
            CookieManager cm = CookieManager.getInstance();
            String all = cm.getCookie(URLS[1]);
            if (all == null) return;
            Set<String> seen = new HashSet<>(), dup = new HashSet<>();
            for (String kv : all.split("; ")) {
                int e = kv.indexOf('=');
                if (e <= 0) continue;
                String n = kv.substring(0, e).trim();
                if (!seen.add(n)) dup.add(n);
            }
            for (String n : dup) cm.setCookie(URLS[1], n + "=; Max-Age=0; Path=/");
            // дубли остались (обе копии на весь домен) или куки всё равно огромные — пересобираем начисто
            String after = cm.getCookie(URLS[1]);
            if (after != null && (after.length() > 3500 || hasDup(after))) { rebuild(c); return; }
            // всё ещё слишком много — выкидываем аналитику (обе копии)
            String now = cm.getCookie(URLS[1]);
            if (now != null && now.length() > 3000) {
                for (String n : seen) if (junk(n)) {
                    cm.setCookie(URLS[1], n + "=; Max-Age=0; Path=/");
                    cm.setCookie(URLS[1], n + "=; Domain=.bilimclass.kz; Max-Age=0; Path=/");
                }
            }
            cm.flush();
        } catch (Exception ignored) {
        }
    }

    /** Вернуть сохранённые куки входа, которых сейчас нет, — с тем же охватом (весь домен или только www), что был у сайта. */
    static void restoreCookies(Context c) {
        dedupe(c);
        try {
            String saved = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("cookies", "");
            if (saved.isEmpty()) return;
            CookieManager cm = CookieManager.getInstance();
            Set<String> dom = new HashSet<>();
            String www = null;
            for (String line : saved.split("\n")) {
                int p = line.indexOf('|');
                if (p < 0) continue;
                String u = line.substring(0, p);
                if (u.equals("domain")) { for (String n : line.substring(p + 1).split(",")) if (!n.isEmpty()) dom.add(n); }
                else if (u.equals(URLS[1])) www = line.substring(p + 1);
            }
            if (www == null) return;
            Set<String> have = names(cm.getCookie(URLS[1]));
            Set<String> done = new HashSet<>();
            for (String kv : www.split("; ")) {
                int e = kv.indexOf('=');
                if (e <= 0) continue;
                String n = kv.substring(0, e).trim();
                if (junk(n) || have.contains(n) || !done.add(n)) continue;
                cm.setCookie(URLS[1], kv + (dom.contains(n) ? "; Domain=.bilimclass.kz" : "") + "; Max-Age=31536000; Path=/; Secure");
            }
            cm.flush();
        } catch (Exception ignored) {
        }
    }

    /** Сохранить куки входа BilimClass (без аналитики) и запомнить, какие из них стоят на весь домен. */
    static void saveCookies(Context c) {
        try {
            CookieManager cm = CookieManager.getInstance();
            String ck = cm.getCookie(URLS[1]);
            if (ck == null || ck.indexOf("r_t=") < 0) { cm.flush(); return; }
            Set<String> apex = names(cm.getCookie(URLS[0]));
            StringBuilder b = new StringBuilder(), d = new StringBuilder();
            Set<String> done = new HashSet<>();
            for (String kv : ck.split("; ")) {
                int e = kv.indexOf('=');
                if (e <= 0) continue;
                String n = kv.substring(0, e).trim();
                if (junk(n) || !done.add(n)) continue;
                if (b.length() > 0) b.append("; ");
                b.append(kv);
                if (apex.contains(n)) { if (d.length() > 0) d.append(","); d.append(n); }
            }
            c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString("cookies", URLS[1] + "|" + b + "\ndomain|" + d).apply();
            cm.flush();
        } catch (Exception ignored) {
        }
    }

    private static boolean hasDup(String cookie) {
        Set<String> s = new HashSet<>();
        for (String kv : cookie.split("; ")) {
            int e = kv.indexOf('=');
            if (e > 0 && !s.add(kv.substring(0, e).trim())) return true;
        }
        return false;
    }

    /**
     * Пересобрать куки BilimClass начисто: удалить все копии (только www, только основной домен, весь домен)
     * и поставить обратно по одной — самое свежее значение, без аналитики.
     */
    static void rebuild(Context c) {
        try {
            CookieManager cm = CookieManager.getInstance();
            String all = cm.getCookie(URLS[1]);
            if (all == null) return;
            Set<String> apex = names(cm.getCookie(URLS[0]));
            java.util.LinkedHashMap<String, String> last = new java.util.LinkedHashMap<>();
            for (String kv : all.split("; ")) {
                int e = kv.indexOf('=');
                if (e <= 0) continue;
                last.put(kv.substring(0, e).trim(), kv.substring(e + 1)); // более новая копия идёт позже
            }
            for (String n : last.keySet()) {
                for (int i = 0; i < 3; i++) { // у каждой копии может быть своё место — чистим с запасом
                    cm.setCookie(URLS[1], n + "=; Max-Age=0; Path=/");
                    cm.setCookie(URLS[0], n + "=; Max-Age=0; Path=/");
                    cm.setCookie(URLS[1], n + "=; Domain=.bilimclass.kz; Max-Age=0; Path=/");
                    cm.setCookie(URLS[1], n + "=; Domain=bilimclass.kz; Max-Age=0; Path=/");
                }
            }
            for (java.util.Map.Entry<String, String> en : last.entrySet()) {
                String n = en.getKey();
                if (junk(n)) continue;
                cm.setCookie(URLS[1], n + "=" + en.getValue() + (apex.contains(n) ? "; Domain=.bilimclass.kz" : "") + "; Max-Age=31536000; Path=/; Secure");
            }
            cm.flush();
        } catch (Exception ignored) {
        }
    }

    /** Последняя причина неудачного обновления — показывается мелко в настройках, чтобы было что прислать. */
    static void noteError(Context c, String why) {
        String ref = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("refLog", "");
        String v = why == null || why.isEmpty() ? "" :
                new java.text.SimpleDateFormat("HH:mm", java.util.Locale.ROOT).format(new java.util.Date()) + " · " + why + (ref.isEmpty() ? "" : " · продление: " + ref);
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("lastErr", v).apply();
    }

    private static Set<String> names(String cookie) {
        Set<String> s = new HashSet<>();
        if (cookie == null) return s;
        for (String kv : cookie.split("; ")) {
            int e = kv.indexOf('=');
            if (e > 0) s.add(kv.substring(0, e).trim());
        }
        return s;
    }

    /** Мост для bilim_session.js: снимок хранилища страницы. */
    static void attach(WebView web, Context c) {
        Context app = c.getApplicationContext();
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface
            public String load() {
                return app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("store", "");
            }

            @JavascriptInterface
            public void save(String json) {
                // сохраняем только снимок, где есть ключ входа — пустой снимок со страницы входа не затирает рабочий
                if (json != null && !json.isEmpty() && json.contains("\"token\""))
                    app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("store", json).apply();
            }
        }, "BcSess");
    }
}
