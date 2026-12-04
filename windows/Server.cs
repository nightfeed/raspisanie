using System;
using System.Collections.Generic;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Security.Cryptography;
using System.Text;
using System.Text.RegularExpressions;
using Microsoft.Win32;

namespace Raspisanie8D
{
    /// <summary>Сервер класса (Cloudflare): регистрация через Telegram-бота и раздел «Класс». Как Gate.java на телефоне.</summary>
    static class Server
    {
        static readonly HttpClient Http = new HttpClient { Timeout = TimeSpan.FromSeconds(60) };
        static Dictionary<string, object> cfg;

        static Server()
        {
            Http.DefaultRequestHeaders.UserAgent.ParseAdd("Raspisanie-app");
        }

        static Dictionary<string, object> Cfg => cfg ?? (cfg = Store.Obj(Store.Asset("server.json")) ?? new Dictionary<string, object>());

        public static string Api => Store.S(Cfg, "api").Trim().TrimEnd('/');
        public static string Bot => Store.S(Cfg, "bot").Trim().TrimStart('@');
        public static bool Enabled => Api.StartsWith("https://") && Bot.Length > 0;

        static string hwid;

        /// <summary>ID этого компьютера: из MachineGuid Windows (переживает переустановку программы). Наружу не отдаём.</summary>
        public static string Hwid
        {
            get
            {
                if (hwid != null) return hwid;
                string guid = null;
                try
                {
                    using (var k = RegistryKey.OpenBaseKey(RegistryHive.LocalMachine, RegistryView.Registry64).OpenSubKey(@"SOFTWARE\Microsoft\Cryptography"))
                        guid = k?.GetValue("MachineGuid") as string;
                }
                catch { }
                if (string.IsNullOrEmpty(guid))
                {
                    guid = Store.Str("rid");
                    if (guid.Length == 0) { guid = Guid.NewGuid().ToString("N"); Store.Set("rid", guid); }
                }
                using (var sha = SHA256.Create())
                {
                    byte[] h = sha.ComputeHash(Encoding.UTF8.GetBytes("raspisanie8d-pc:" + guid));
                    var sb = new StringBuilder();
                    for (int i = 0; i < 8; i++) sb.Append(h[i].ToString("X2"));
                    hwid = sb.ToString();
                }
                return hwid;
            }
        }

        public static string Get(string url, bool withHwid)
        {
            using (var req = new HttpRequestMessage(HttpMethod.Get, url))
            {
                if (withHwid) req.Headers.Add("X-Hwid", Hwid);
                using (var r = Http.SendAsync(req).GetAwaiter().GetResult())
                    return r.Content.ReadAsStringAsync().GetAwaiter().GetResult();
            }
        }

        public static string Post(string url, string json, bool withHwid)
        {
            using (var req = new HttpRequestMessage(HttpMethod.Post, url))
            {
                if (withHwid) req.Headers.Add("X-Hwid", Hwid);
                req.Content = new StringContent(json ?? "{}", Encoding.UTF8, "application/json");
                using (var r = Http.SendAsync(req).GetAwaiter().GetResult())
                    return r.Content.ReadAsStringAsync().GetAwaiter().GetResult();
            }
        }

        public static string PostBytes(string url, byte[] data, int off, int len)
        {
            using (var req = new HttpRequestMessage(HttpMethod.Post, url))
            {
                req.Headers.Add("X-Hwid", Hwid);
                req.Content = new ByteArrayContent(data, off, len);
                req.Content.Headers.ContentType = new MediaTypeHeaderValue("application/octet-stream");
                using (var r = Http.SendAsync(req).GetAwaiter().GetResult())
                    return r.Content.ReadAsStringAsync().GetAwaiter().GetResult();
            }
        }

        static readonly Regex ClubPath = new Regex(@"^[a-z]+(/[a-z]+)?(\?[a-z]{1,8}=[A-Za-z0-9%._~\-]{0,200}(&[a-z]{1,8}=[A-Za-z0-9%._~\-]{0,200}){0,4})?$");

        /// <summary>Запрос к разделу «Класс». Всегда возвращает JSON-объект (без сети — ok:false, offline:true).</summary>
        public static string Club(string path, string body)
        {
            try
            {
                if (!Enabled) throw new Exception("off");
                if (path == null || !ClubPath.IsMatch(path)) throw new Exception("path");
                string url = Api + "/club/" + path;
                string res = string.IsNullOrEmpty(body) ? Get(url, true) : Post(url, body, true);
                if (Store.Obj(res) == null) throw new Exception("not json");
                return res;
            }
            catch
            {
                return Store.Json.Serialize(new Dictionary<string, object> {
                    { "ok", false }, { "offline", true }, { "error", Enabled ? "Нет связи с сервером" : "Сервер не настроен" } });
            }
        }

        public static Dictionary<string, object> ClubObj(string path, string body) => Store.Obj(Club(path, body)) ?? new Dictionary<string, object>();

        /* ---------- регистрация ---------- */

        public static string Info()
        {
            return Store.Json.Serialize(new Dictionary<string, object> {
                { "enabled", Enabled }, { "status", Store.Str("gate_status", "none") }, { "nick", Store.Str("gate_nick") },
                { "hwid", Hwid }, { "bot", Bot } });
        }

        /// <summary>Статус у сервера. Без интернета — последний известный.</summary>
        public static string Check()
        {
            var o = new Dictionary<string, object>();
            try
            {
                var r = Store.Obj(Get(Api + "/status?hwid=" + Hwid, false));
                if (r == null) throw new Exception("bad");
                string st = Store.S(r, "status", "none");
                Store.Set("gate_status", st);
                if (Store.S(r, "nick").Length > 0) Store.Set("gate_nick", Store.S(r, "nick"));
                o["status"] = st;
                var mt = r.TryGetValue("maint", out object m) ? m as Dictionary<string, object> : null;
                if (mt != null) o["maint"] = mt;
                Store.Set("gate_maint", mt != null ? Store.S(mt, "text") : null);
            }
            catch
            {
                o["status"] = Store.Str("gate_status", "none");
                o["offline"] = true;
                string mt = Store.Str("gate_maint", null);
                if (mt != null) o["maint"] = new Dictionary<string, object> { { "text", mt } };
            }
            return Store.Json.Serialize(o);
        }

        /// <summary>Заявка на вход: отправить ник и открыть бота с кодом.</summary>
        public static string Register(string nick)
        {
            var o = new Dictionary<string, object>();
            try
            {
                string body = Store.Json.Serialize(new Dictionary<string, object> {
                    { "hwid", Hwid }, { "nick", (nick ?? "").Trim() }, { "model", "Windows ПК" } });
                var r = Store.Obj(Post(Api + "/register", body, false)) ?? new Dictionary<string, object>();
                if (Store.B(r, "ok"))
                {
                    Store.Set("gate_nick", (nick ?? "").Trim());
                    Store.Set("gate_status", "pending");
                    string link = "https://t.me/" + Bot + "?start=" + Store.S(r, "code");
                    MainForm.OpenUrl(link);
                    o["status"] = "pending";
                    o["link"] = link;
                }
                else if (Store.S(r, "status") == "banned")
                {
                    Store.Set("gate_status", "banned");
                    o["status"] = "banned";
                }
                else
                {
                    o["status"] = "error";
                    o["msg"] = Store.S(r, "error", "Не получилось");
                }
            }
            catch
            {
                o["status"] = "error";
                o["msg"] = "Нет связи с сервером. Проверь интернет.";
            }
            return Store.Json.Serialize(o);
        }
    }
}
