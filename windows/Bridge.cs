using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Text.RegularExpressions;
using System.Threading.Tasks;
using System.Windows.Forms;

namespace Raspisanie8D
{
    /// <summary>
    /// Мост страницы и программы — то же, что window.Android на телефоне (win_app.js раскладывает его в window.Android).
    /// Методы вызываются синхронно из страницы, поэтому всё долгое уходит в фон, а ответ приходит через window.onXxx.
    /// </summary>
    [ComVisible(true)]
    [ClassInterface(ClassInterfaceType.AutoDual)]
    public class Bridge
    {
        readonly MainForm f;

        internal Bridge(MainForm f) { this.f = f; }

        static string Clean(string s) => Regex.Replace(s ?? "", "[^0-9a-zA-Z_]", "");

        void Bg(Action a) => Task.Run(() => { try { a(); } catch { } });

        /* ---------- BilimClass ---------- */
        public void openBilim() => f.UI(f.OpenBilim);
        public string getSynced() => BilimStore.ForPage();
        public void syncNow() => f.UI(() => f.RunSync(true));
        public void disconnectBilim() => f.UI(f.DisconnectBilim);

        /* ---------- регистрация через Telegram-бота ---------- */
        public string gateInfo() => Server.Info();
        public void gateCheck() => Bg(() => f.Js("window.onGate&&onGate(" + Server.Check() + ")"));
        public void gateRegister(string nick) => Bg(() => f.Js("window.onGate&&onGate(" + Server.Register(nick) + ")"));

        /* ---------- раздел «Класс» ---------- */
        public void club(string path, string body, string cb)
        {
            string id = Clean(cb);
            Bg(() => f.Js("window.onClub&&onClub('" + id + "'," + Server.Club(path, body) + ")"));
        }

        /* ---------- уведомления беседы ---------- */
        public string chatNotifyState() => Store.Bool("chat_on") ? "on" : Store.Bool("chat_asked") ? "off" : "new";

        public void chatNotify(bool on)
        {
            Store.Set("chat_on", on);
            Store.Set("chat_asked", true);
        }

        public string pushState() => "";
        public void chatNotifySettings() => MainForm.OpenUrl("ms-settings:notifications");

        public void chatSeen(string id)
        {
            if (long.TryParse(id, out long v) && v > Store.Num("chat_seen")) Store.Set("chat_seen", v);
        }

        public string takeLaunch() => f.TakeLaunch();

        /* ---------- вложения и голосовые ---------- */
        public void pickMedia(string tag) => f.UI(() => f.PickMedia(Clean(tag)));

        public void uploadData(string tag, string kind, string mime, string b64, double w, double h, double dur)
        {
            string t = Clean(tag), k = kind == "voice" ? "voice" : "photo", m = mime ?? "";
            Bg(() => Media.FromBase64(t, k, m, b64, (int)w, (int)h, (int)dur, f.SendMedia));
        }

        /* ---------- браузер ---------- */
        public void openBrowser(string url) => MainForm.OpenUrl(string.IsNullOrEmpty(url) ? "https://www.google.com/" : url);

        /* ---------- обновления ---------- */
        public string appVersion() => Updater.Version;
        public void checkUpdate(bool manual) => Bg(() => Updater.Check(manual, f.SendUpdate));
        public void updateNow() => Bg(() => Updater.Update(f.SendUpdate, () => f.UI(f.Quit)));
        public void updateLater(string ver) => Updater.Later(ver);
        public void openReleases(string page) => Updater.OpenPage(page);

        /* ---------- свой фон и тема ---------- */
        public string getDrawing() => Store.ReadFile("drawing.txt");

        public void saveDrawing(string data)
        {
            if (string.IsNullOrEmpty(data)) { Store.DeleteFile("drawing.txt"); return; }
            if (data.StartsWith("data:image/") && data.Length <= 8_000_000) Store.WriteFile("drawing.txt", data);
        }

        public void pickBg() => f.UI(f.PickBg);
        public string getTheme() => Store.ReadFile("theme.json");

        public void setTheme(string json)
        {
            Store.WriteFile("theme.json", json ?? "");
            f.UI(f.ApplyThemeColor);
        }
    }
}
