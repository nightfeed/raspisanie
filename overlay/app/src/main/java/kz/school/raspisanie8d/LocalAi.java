package kz.school.raspisanie8d;

import android.content.Context;
import android.content.SharedPreferences;

import com.google.ai.edge.litertlm.Backend;
import com.google.ai.edge.litertlm.Channel;
import com.google.ai.edge.litertlm.Contents;
import com.google.ai.edge.litertlm.Conversation;
import com.google.ai.edge.litertlm.ConversationConfig;
import com.google.ai.edge.litertlm.Engine;
import com.google.ai.edge.litertlm.EngineConfig;
import com.google.ai.edge.litertlm.Message;
import com.google.ai.edge.litertlm.MessageCallback;
import com.google.ai.edge.litertlm.SamplerConfig;
import com.google.ai.edge.litertlm.ThinkingConfig;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Локальный ассистент: модель скачивается один раз и работает прямо на телефоне (LiteRT-LM),
 * без интернета и без ключей. Один экземпляр на всё приложение — переживает пересоздание WebView.
 */
public final class LocalAi {

    /** Куда отдавать события страницы (JSON). */
    public interface Sink { void emit(String json); }

    static final class Model {
        final String id, name, desc, url, file;
        final long size;
        Model(String id, String name, String desc, String url, String file, long size) {
            this.id = id; this.name = name; this.desc = desc; this.url = url; this.file = file; this.size = size;
        }
    }

    static final Model[] MODELS = {
            new Model("qwen3-1.7b", "Умная", "Qwen3 1.7B · лучше отвечает и рассуждает",
                    "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
                    "qwen3-1.7b.litertlm", 977_000_000L),
            new Model("qwen3-0.6b", "Лёгкая", "Qwen3 0.6B · быстрее, для слабых телефонов",
                    "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
                    "qwen3-0.6b.litertlm", 343_000_000L),
    };

    private static LocalAi inst;
    public static synchronized LocalAi get(Context c) {
        if (inst == null) inst = new LocalAi(c.getApplicationContext());
        return inst;
    }

    private final Context app;
    private final ExecutorService work = Executors.newSingleThreadExecutor();
    private volatile Sink sink;

    private Engine engine;
    private String engineId = "";
    private String backend = "";
    private Conversation conv;
    private String system = "";
    private volatile boolean busy;
    private volatile int turn;
    private volatile long cancelAt;

    private volatile Thread dlThread;
    private volatile String dlId = "";
    private volatile long dlGot, dlTotal;
    private volatile boolean dlStop;

    private LocalAi(Context app) { this.app = app; }

    public void setSink(Sink s) { sink = s; }

    private void emit(JSONObject o) {
        Sink s = sink;
        if (s != null) s.emit(o.toString());
    }

    private static JSONObject ev(String t) {
        JSONObject o = new JSONObject();
        try { o.put("t", t); } catch (Exception ignored) {}
        return o;
    }

    private SharedPreferences prefs() { return app.getSharedPreferences("local_ai", Context.MODE_PRIVATE); }

    private File dir() {
        File d = new File(app.getFilesDir(), "ai");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return d;
    }

    private static Model model(String id) {
        for (Model m : MODELS) if (m.id.equals(id)) return m;
        return null;
    }

    private boolean have(Model m) { return new File(dir(), m.file).isFile(); }

    private String selected() {
        String s = prefs().getString("sel", "");
        Model m = model(s);
        if (m != null) return m.id;
        for (Model x : MODELS) if (have(x)) return x.id;
        return MODELS[0].id;
    }

    /** Всё состояние для страницы. */
    public synchronized String state() {
        try {
            JSONObject o = new JSONObject();
            JSONArray a = new JSONArray();
            for (Model m : MODELS) {
                JSONObject j = new JSONObject();
                j.put("id", m.id).put("name", m.name).put("desc", m.desc).put("size", m.size).put("have", have(m));
                File part = new File(dir(), m.file + ".part");
                j.put("part", part.isFile() ? part.length() : 0);
                a.put(j);
            }
            o.put("models", a).put("sel", selected()).put("loaded", engine != null ? engineId : "")
                    .put("backend", backend).put("busy", busy).put("free", dir().getUsableSpace());
            if (dlThread != null) o.put("dl", new JSONObject().put("id", dlId).put("got", dlGot).put("total", dlTotal));
            return o.toString();
        } catch (Exception e) {
            return "{}";
        }
    }

    public void select(String id) {
        if (model(id) == null) return;
        prefs().edit().putString("sel", id).apply();
        if (!id.equals(engineId)) work.execute(this::unload);
    }

    /* ---------------- скачивание модели ---------------- */

    public synchronized void download(String id) {
        Model m = model(id);
        if (m == null || dlThread != null || have(m)) return;
        dlId = id; dlGot = 0; dlTotal = m.size; dlStop = false;
        dlThread = new Thread(() -> runDownload(m), "ai-download");
        dlThread.start();
    }

    public void cancelDownload() { dlStop = true; }

    private void runDownload(Model m) {
        File part = new File(dir(), m.file + ".part"), fin = new File(dir(), m.file);
        String err = null;
        HttpURLConnection c = null;
        try {
            for (int attempt = 0; attempt < 4 && !dlStop; attempt++) {
                long have = part.isFile() ? part.length() : 0;
                try {
                    c = (HttpURLConnection) new URL(m.url).openConnection();
                    c.setInstanceFollowRedirects(true);
                    c.setConnectTimeout(20000);
                    c.setReadTimeout(30000);
                    if (have > 0) c.setRequestProperty("Range", "bytes=" + have + "-");
                    int code = c.getResponseCode();
                    boolean append = code == 206;
                    if (code == 416) { break; } // уже всё скачано
                    if (code != 200 && code != 206) throw new java.io.IOException("HTTP " + code);
                    if (!append) have = 0;
                    long len = c.getContentLengthLong();
                    dlTotal = len > 0 ? have + len : m.size;
                    dlGot = have;
                    long lastEmit = 0;
                    try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(part, append)) {
                        byte[] buf = new byte[256 * 1024];
                        int n;
                        while (!dlStop && (n = in.read(buf)) > 0) {
                            out.write(buf, 0, n);
                            dlGot += n;
                            long now = System.currentTimeMillis();
                            if (now - lastEmit > 400) {
                                lastEmit = now;
                                JSONObject o = ev("dl");
                                o.put("id", m.id).put("got", dlGot).put("total", dlTotal);
                                emit(o);
                            }
                        }
                    }
                    if (!dlStop && dlGot >= dlTotal) break;
                } catch (Exception e) {
                    err = e.getMessage();
                    if (dlStop) break;
                    Thread.sleep(2000);
                } finally {
                    if (c != null) c.disconnect();
                }
            }
            if (dlStop) err = "stopped";
            else if (part.isFile() && part.length() > m.size * 0.9) {
                if (!part.renameTo(fin)) err = "Не удалось сохранить файл";
                else { err = null; prefs().edit().putString("sel", m.id).apply(); }
            } else if (err == null) err = "Файл скачался не полностью";
        } catch (Exception e) {
            err = e.getMessage();
        }
        synchronized (this) { dlThread = null; }
        JSONObject o = ev("dlend");
        try { o.put("id", m.id).put("ok", err == null).put("err", err == null ? "" : err); } catch (Exception ignored) {}
        emit(o);
    }

    public void delete(String id) {
        Model m = model(id);
        if (m == null) return;
        work.execute(() -> {
            if (id.equals(engineId)) unload();
            //noinspection ResultOfMethodCallIgnored
            new File(dir(), m.file).delete();
            //noinspection ResultOfMethodCallIgnored
            new File(dir(), m.file + ".part").delete();
            emit(ev("state"));
        });
    }

    /* ---------------- модель и чат ---------------- */

    private void unload() {
        try { if (conv != null) conv.close(); } catch (Throwable ignored) {}
        conv = null;
        try { if (engine != null) engine.close(); } catch (Throwable ignored) {}
        engine = null; engineId = ""; backend = "";
    }

    /** Загружает модель (на рабочем потоке). Сначала видеокарта, если не вышло — процессор. */
    private boolean ensureEngine() {
        String id = selected();
        Model m = model(id);
        if (m == null || !have(m)) { emitErr("Модель не скачана"); return false; }
        if (engine != null && id.equals(engineId)) return true;
        unload();
        emit(ev("loading"));
        String path = new File(dir(), m.file).getAbsolutePath();
        String cache = app.getCacheDir().getAbsolutePath();
        Throwable last = null;
        Backend[] tries = {new Backend.GPU(), new Backend.CPU()};
        for (Backend b : tries) {
            Engine e = null;
            try {
                e = new Engine(new EngineConfig(path, b, null, null, 4096, null, cache));
                e.initialize();
                engine = e; engineId = id; backend = b instanceof Backend.GPU ? "GPU" : "CPU";
                JSONObject o = ev("loaded");
                o.put("id", id).put("backend", backend);
                emit(o);
                return true;
            } catch (Throwable t) {
                last = t;
                try { if (e != null) e.close(); } catch (Throwable ignored) {}
            }
        }
        emitErr("Не удалось запустить модель: " + (last == null ? "" : last.getMessage()));
        return false;
    }

    private boolean ensureConv() {
        if (!ensureEngine()) return false;
        if (conv != null) return true;
        try {
            Contents sys = system.isEmpty() ? null : Contents.Companion.of(system);
            conv = engine.createConversation(new ConversationConfig(
                    sys,
                    Collections.emptyList(),
                    Collections.emptyList(),
                    new SamplerConfig(40, 0.95, 0.6, 0),
                    true,
                    Collections.singletonList(new Channel("thought", "<think>", "</think>"))));
            return true;
        } catch (Throwable t) {
            emitErr("Не удалось начать чат: " + t.getMessage());
            return false;
        }
    }

    private void emitErr(String msg) {
        JSONObject o = ev("err");
        try { o.put("msg", msg == null ? "Ошибка" : msg); } catch (Exception ignored) {}
        emit(o);
    }

    /** Новый чат с системной подсказкой (её собирает страница: дата, расписание). */
    public void newChat(String sys) {
        stop();
        work.execute(() -> {
            system = sys == null ? "" : sys;
            try { if (conv != null) conv.close(); } catch (Throwable ignored) {}
            conv = null;
        });
    }

    /** Заранее загрузить модель, пока человек печатает. */
    public void warm() { work.execute(this::ensureEngine); }

    private JSONObject tev(String t, int id) {
        JSONObject o = ev(t);
        try { o.put("n", id); } catch (Exception ignored) {}
        return o;
    }

    /** effort: low — без размышлений, mid — коротко подумать, high — подумать как следует.
     *  Запросы идут по очереди на одном рабочем потоке; у каждого свой номер, чтобы страница
     *  не перепутала хвост остановленного ответа с новым. */
    public void send(String text, String effort) {
        final int my = ++turn;
        work.execute(() -> {
            busy = true;
            cancelAt = 0;
            emit(tev("start", my));
            if (!ensureConv()) { busy = false; emit(tev("done", my)); return; }
            boolean think = !"low".equals(effort);
            int budget = "high".equals(effort) ? 2048 : 384;
            int maxOut = "high".equals(effort) ? 3072 : "mid".equals(effort) ? 1536 : 1024;
            String msg = think ? text : text + " /no_think";
            final Object lock = new Object();
            final boolean[] fin = {false}, failed = {false};
            final Conversation cv = conv;
            MessageCallback cb = new MessageCallback() {
                @Override public void onMessage(Message m) {
                    try {
                        String txt = m.toString();
                        Map<String, String> ch = m.getChannels();
                        String th = ch == null ? null : ch.get("thought");
                        if ((txt == null || txt.isEmpty()) && (th == null || th.isEmpty())) return;
                        JSONObject o = tev("tok", my);
                        o.put("text", txt == null ? "" : txt).put("think", th == null ? "" : th);
                        emit(o);
                    } catch (Throwable ignored) {}
                }
                @Override public void onDone() { end(null); }
                @Override public void onError(Throwable t) {
                    end(t instanceof java.util.concurrent.CancellationException || cancelAt > 0 ? null : t);
                }
                private void end(Throwable t) {
                    synchronized (lock) { if (fin[0]) return; fin[0] = true; lock.notifyAll(); }
                    if (t != null) {
                        failed[0] = true;
                        JSONObject o = tev("err", my);
                        try { o.put("msg", "Ошибка модели: " + t.getMessage()); } catch (Exception ignored) {}
                        emit(o);
                    }
                    busy = false;
                    emit(tev("done", my));
                }
            };
            try {
                ThinkingConfig tc = new ThinkingConfig(think, think ? budget : -1);
                cv.sendMessageAsync(msg, cb, Collections.emptyMap(), null, null, null, maxOut, tc);
            } catch (Throwable t) {
                try {
                    cv.sendMessageAsync(msg, cb);
                } catch (Throwable t2) {
                    cb.onError(t2);
                }
            }
            // ждём конца ответа, чтобы следующий запрос не наложился
            synchronized (lock) {
                while (!fin[0]) {
                    try { lock.wait(500); } catch (InterruptedException e) { break; }
                    long ca = cancelAt;
                    if (!fin[0] && ca > 0 && System.currentTimeMillis() - ca > 8000) { cb.onDone(); break; }
                }
            }
            if (failed[0]) {
                // ошибка (например, переполнилась память разговора) — следующий вопрос начнёт его заново
                try { cv.close(); } catch (Throwable ignored) {}
                if (conv == cv) conv = null;
            }
        });
    }

    public void stop() {
        if (!busy) return;
        cancelAt = System.currentTimeMillis();
        try { if (conv != null) conv.cancelProcess(); } catch (Throwable ignored) {}
    }
}
