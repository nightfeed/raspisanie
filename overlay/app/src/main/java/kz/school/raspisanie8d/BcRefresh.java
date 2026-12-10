package kz.school.raspisanie8d;

import android.content.Context;
import android.content.SharedPreferences;
import android.webkit.CookieManager;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Продление входа в BilimClass без пароля — так же, как это делает сам сайт:
 * ключ входа живёт около 3 часов, и сайт меняет его на новый по «ключу продления» (кука r_t),
 * запрос POST api/v2/os/refresh_token. Если приложение долго не открывало сайт, сайт этого сделать
 * не успевал — и приходилось входить заново. Теперь продлеваем сами перед каждым обновлением оценок.
 * Ключи берутся и кладутся обратно только в приватное хранилище приложения и куки сайта на телефоне;
 * запрос уходит только на сервер BilimClass. Пароль не используется и не хранится.
 */
final class BcRefresh {
    private static final String API = "https://api.bilimclass.kz/api/v2/os/refresh_token";
    private static final String[] URLS = {"https://www.bilimclass.kz", "https://bilimclass.kz"};
    private static final Pattern JWT = Pattern.compile("[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}");

    private BcRefresh() {}

    /** Продлить вход, если с прошлого продления прошло больше 40 минут. Вызывать НЕ на главном потоке. */
    static void maybe(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(BcSession.PREFS, Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - p.getLong("refAt", 0) < 40 * 60_000L) return;
        try { run(ctx, p); } catch (Throwable ignored) { }
    }

    private static String cookie(String all, String name) {
        if (all == null) return null;
        for (String kv : all.split("; ")) {
            int e = kv.indexOf('=');
            if (e > 0 && kv.substring(0, e).trim().equals(name)) return kv.substring(e + 1);
        }
        return null;
    }

    private static void run(Context ctx, SharedPreferences p) throws Exception {
        CookieManager cm = CookieManager.getInstance();
        String ck = cm.getCookie(URLS[0]);
        String rt = cookie(ck, "r_t");
        String school = cookie(ck, "schoolId");
        String store = p.getString("store", "");
        if (rt == null || rt.isEmpty() || store.isEmpty()) return;
        String rtRaw = java.net.URLDecoder.decode(rt, "UTF-8");
        JSONObject snap = new JSONObject(store);
        JSONObject ls = snap.optJSONObject("ls");
        String tokVal = ls != null ? ls.optString("token", "") : "";
        String access = "";
        Matcher m = JWT.matcher(tokVal);
        if (m.find()) access = m.group();
        else access = tokVal.replace("\"", "").replace("Bearer ", "").trim();
        if (access.isEmpty()) return;
        long sid = 0;
        try { sid = Long.parseLong(school == null ? "" : java.net.URLDecoder.decode(school, "UTF-8").replace("\"", "").trim()); } catch (Exception ignored) { }

        JSONObject body = new JSONObject();
        if (sid > 0) body.put("schoolId", sid);
        body.put("refreshToken", rtRaw);
        HttpURLConnection c = (HttpURLConnection) new URL(API).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Accept", "application/json");
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization", "Bearer " + access);
        c.setRequestProperty("X-Localization", "ru");
        if (sid > 0) c.setRequestProperty("x-school-id", String.valueOf(sid));
        c.setRequestProperty("Origin", "https://www.bilimclass.kz");
        c.setRequestProperty("Referer", "https://www.bilimclass.kz/");
        try (OutputStream o = c.getOutputStream()) { o.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
        int code = c.getResponseCode();
        String txt = read(code < 400 ? c.getInputStream() : c.getErrorStream());
        c.disconnect();
        p.edit().putString("refLog", code + "").apply();
        if (code < 200 || code >= 300) return;
        JSONObject r = new JSONObject(txt);
        JSONObject d = r.optJSONObject("data") != null ? r.optJSONObject("data") : r;
        String na = d.optString("access_token", d.optString("accessToken", d.optString("token", "")));
        String nr = d.optString("refresh_token", d.optString("refreshToken", ""));
        if (na.isEmpty()) return;

        // новый ключ — в снимок хранилища сайта (вместо старого, в том же виде), сайт подхватит при следующем открытии
        String s2 = store.replace(access, na);
        if (!nr.isEmpty()) s2 = s2.replace(rtRaw, nr);
        JSONObject ns = new JSONObject(s2);
        ns.put("force", 1);
        ns.put("t", System.currentTimeMillis());
        p.edit().putString("store", ns.toString()).putLong("refAt", System.currentTimeMillis())
                .putString("exp", d.optString("exp_time", "")).apply();

        // куки: заменить старые ключи новыми (и на www, и на основном домене)
        String[] hosts = {"https://www.bilimclass.kz", "https://bilimclass.kz"};
        for (String u : hosts) {
            String all = cm.getCookie(u);
            if (all == null) continue;
            for (String kv : all.split("; ")) {
                int e = kv.indexOf('=');
                if (e <= 0) continue;
                String name = kv.substring(0, e).trim(), val = kv.substring(e + 1);
                String dec = java.net.URLDecoder.decode(val, "UTF-8");
                String nv = null;
                if (!nr.isEmpty() && dec.equals(rtRaw)) nv = nr;
                else if (dec.contains(access)) nv = dec.replace(access, na);
                if (nv == null) continue;
                String enc = val.equals(dec) ? nv : java.net.URLEncoder.encode(nv, "UTF-8");
                // одна копия, с тем же охватом, что у сайта: есть на основном домене — значит, кука на весь домен
                boolean dom = u.equals(hosts[1]) || cookie(cm.getCookie(hosts[1]), name) != null;
                cm.setCookie(hosts[0], name + "=" + enc + (dom ? "; Domain=.bilimclass.kz" : "") + "; Max-Age=31536000; Path=/; Secure");
            }
        }
        cm.flush();
        BcSession.saveCookies(ctx);
    }

    private static String read(InputStream in) throws Exception {
        if (in == null) return "";
        try (InputStream i = in) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int k;
            while ((k = i.read(b)) > 0) o.write(b, 0, k);
            return o.toString(StandardCharsets.UTF_8.name());
        }
    }
}
