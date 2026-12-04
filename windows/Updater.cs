using System;
using System.Collections;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.IO.Compression;
using System.Net.Http;
using System.Text;

namespace Raspisanie8D
{
    /// <summary>Обновления из GitHub Releases: ищем архив Raspisanie-Windows-X.Y.zip, качаем и заменяем файлы программы.</summary>
    static class Updater
    {
        const string Repo = "nightfeed/raspisanie";
        static readonly HttpClient Http = new HttpClient { Timeout = TimeSpan.FromMinutes(10) };
        static Dictionary<string, object> found;

        static Updater()
        {
            Http.DefaultRequestHeaders.UserAgent.ParseAdd("Raspisanie-app");
        }

        public static string Version
        {
            get
            {
                string v = Store.Asset("version.txt").Trim();
                return v.Length > 0 ? v : "0";
            }
        }

        static int[] Parse(string v)
        {
            var parts = (v ?? "").TrimStart('v', 'V').Split('.');
            var r = new int[4];
            for (int i = 0; i < Math.Min(4, parts.Length); i++) int.TryParse(parts[i], out r[i]);
            return r;
        }

        static int Cmp(string a, string b)
        {
            int[] x = Parse(a), y = Parse(b);
            for (int i = 0; i < 4; i++) if (x[i] != y[i]) return x[i].CompareTo(y[i]);
            return 0;
        }

        /// <summary>manual — кнопка «Проверить обновления»; иначе тихая автопроверка.</summary>
        public static void Check(bool manual, Action<Dictionary<string, object>> send)
        {
            var msg = new Dictionary<string, object>();
            try
            {
                string json = Http.GetStringAsync("https://api.github.com/repos/" + Repo + "/releases?per_page=20").GetAwaiter().GetResult();
                var list = Store.Json.DeserializeObject(json) as IList;
                Dictionary<string, object> best = null;
                string bestVer = null;
                if (list != null)
                    foreach (var ro in list)
                    {
                        if (!(ro is Dictionary<string, object> r) || Store.B(r, "draft") || Store.B(r, "prerelease")) continue;
                        var assets = Store.Arr(r, "assets");
                        if (assets == null) continue;
                        foreach (var ao in assets)
                        {
                            if (!(ao is Dictionary<string, object> a)) continue;
                            string name = Store.S(a, "name").ToLowerInvariant();
                            if (!name.Contains("windows") || !name.EndsWith(".zip")) continue;
                            string ver = Store.S(r, "tag_name").TrimStart('v', 'V');
                            if (bestVer == null || Cmp(ver, bestVer) > 0)
                            {
                                bestVer = ver;
                                best = new Dictionary<string, object> {
                                    { "ver", ver }, { "url", Store.S(a, "browser_download_url") }, { "size", Store.L(a, "size") },
                                    { "notes", Store.S(r, "body").Trim() }, { "page", Store.S(r, "html_url", "https://github.com/" + Repo + "/releases") } };
                            }
                            break;
                        }
                    }
                string cur = Version;
                if (best != null && Cmp(bestVer, cur) > 0 && (manual || Store.Str("upd_later") != bestVer))
                {
                    found = best;
                    msg["state"] = "available"; msg["ver"] = bestVer; msg["cur"] = cur; msg["notes"] = best["notes"]; msg["size"] = best["size"];
                }
                else if (manual)
                {
                    msg["state"] = "none"; msg["cur"] = cur;
                }
            }
            catch
            {
                if (manual)
                {
                    msg["state"] = "error"; msg["msg"] = "Не получилось проверить — нет интернета?";
                    msg["page"] = "https://github.com/" + Repo + "/releases";
                }
            }
            if (msg.Count > 0) send(msg);
        }

        public static void Later(string ver) => Store.Set("upd_later", ver ?? "");

        public static void OpenPage(string page) => MainForm.OpenUrl(string.IsNullOrEmpty(page) ? "https://github.com/" + Repo + "/releases" : page);

        /// <summary>Скачать архив, распаковать во временную папку и подменить файлы после выхода программы.</summary>
        public static void Update(Action<Dictionary<string, object>> send, Action quit)
        {
            var f = found;
            if (f == null) { send(new Dictionary<string, object> { { "state", "error" }, { "msg", "Сначала проверь обновления" } }); return; }
            try
            {
                string tmp = Path.Combine(Path.GetTempPath(), "Raspisanie8D-update");
                if (Directory.Exists(tmp)) Directory.Delete(tmp, true);
                Directory.CreateDirectory(tmp);
                string zip = Path.Combine(tmp, "update.zip");
                using (var resp = Http.GetAsync(Store.S(f, "url"), HttpCompletionOption.ResponseHeadersRead).GetAwaiter().GetResult())
                {
                    resp.EnsureSuccessStatusCode();
                    long total = resp.Content.Headers.ContentLength ?? Store.L(f, "size");
                    using (var src = resp.Content.ReadAsStreamAsync().GetAwaiter().GetResult())
                    using (var dst = File.Create(zip))
                    {
                        var buf = new byte[81920];
                        long got = 0;
                        int n, lastPct = -1;
                        while ((n = src.Read(buf, 0, buf.Length)) > 0)
                        {
                            dst.Write(buf, 0, n);
                            got += n;
                            int pct = total > 0 ? (int)(got * 100 / total) : 0;
                            if (pct != lastPct && pct % 5 == 0) { lastPct = pct; send(new Dictionary<string, object> { { "state", "progress" }, { "pct", pct } }); }
                        }
                    }
                }
                string files = Path.Combine(tmp, "files");
                ZipFile.ExtractToDirectory(zip, files);
                if (!File.Exists(Path.Combine(files, "Raspisanie8D.exe"))) throw new Exception("в архиве нет программы");
                string dir = AppDomain.CurrentDomain.BaseDirectory.TrimEnd('\\');
                string cmd = Path.Combine(tmp, "update.cmd");
                File.WriteAllText(cmd,
                    "@echo off\r\nchcp 65001 >nul\r\n" +
                    "timeout /t 2 /nobreak >nul\r\n" +
                    "xcopy /e /y /q /i \"" + files + "\\*\" \"" + dir + "\\\" >nul\r\n" +
                    "start \"\" \"" + Path.Combine(dir, "Raspisanie8D.exe") + "\"\r\n", new UTF8Encoding(false));
                send(new Dictionary<string, object> { { "state", "installing" } });
                Process.Start(new ProcessStartInfo("cmd.exe", "/c \"" + cmd + "\"") { CreateNoWindow = true, UseShellExecute = false, WindowStyle = ProcessWindowStyle.Hidden });
                quit();
            }
            catch (Exception e)
            {
                send(new Dictionary<string, object> { { "state", "error" }, { "msg", "Не обновилось: " + e.Message + ". Скачай архив вручную." }, { "page", Store.S(f, "page") } });
            }
        }
    }
}
