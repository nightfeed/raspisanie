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

    /** Вернуть сохранённые куки, которых сейчас нет, и дать им срок год. Свежие куки сайта не трогаем. */
    static void restoreCookies(Context c) {
        try {
            String saved = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("cookies", "");
            if (saved.isEmpty()) return;
            CookieManager cm = CookieManager.getInstance();
            for (String line : saved.split("\n")) {
                int p = line.indexOf('|');
                if (p < 0) continue;
                String u = line.substring(0, p), cookies = line.substring(p + 1);
                Set<String> have = names(cm.getCookie(u));
                for (String kv : cookies.split("; ")) {
                    int e = kv.indexOf('=');
                    if (e <= 0) continue;
                    if (have.contains(kv.substring(0, e).trim())) continue;
                    cm.setCookie(u, kv + "; Max-Age=31536000; Path=/; Secure");
                }
            }
            cm.flush();
        } catch (Exception ignored) {
        }
    }

    /** Сохранить текущие куки BilimClass (если вход есть). */
    static void saveCookies(Context c) {
        try {
            CookieManager cm = CookieManager.getInstance();
            StringBuilder b = new StringBuilder();
            for (String u : URLS) {
                String ck = cm.getCookie(u);
                if (ck != null && !ck.isEmpty()) {
                    if (b.length() > 0) b.append("\n");
                    b.append(u).append("|").append(ck);
                }
            }
            // не затираем сохранённый вход пустым набором (например, после выхода сайта на страницу входа)
            if (b.length() > 0 && b.indexOf("r_t=") >= 0)
                c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("cookies", b.toString()).apply();
            cm.flush();
        } catch (Exception ignored) {
        }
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
