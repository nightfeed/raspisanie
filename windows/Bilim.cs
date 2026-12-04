using System;
using System.Collections;
using System.Collections.Generic;
using System.Drawing;
using System.Runtime.InteropServices;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;

namespace Raspisanie8D
{
    /// <summary>То, что пришло из BilimClass: уроки по датам и статус (порт SyncStore.java).</summary>
    static class BilimStore
    {
        const string DataFile = "bilim.json";
        static readonly string[] MarkKeys = { "mark", "max", "mt", "sor", "sorMax", "soch", "sochMax", "po", "att" };

        public static bool Connected => Store.Bool("bc_connected");
        public static long FetchedAt => Store.Num("bc_fetchedAt");
        public static long FullAt => Store.Num("bc_fullAt2");
        public static string Status => Store.Str("bc_status", "none");
        public static void SetStatus(string s) => Store.Set("bc_status", s);

        /// <summary>Учебный год в адресе сайта: с сентября — текущий год, иначе прошлый.</summary>
        public static string DiaryUrl()
        {
            var d = DateTime.Now;
            int y = d.Year - (d.Month < 8 ? 1 : 0);
            return "https://www.bilimclass.kz/" + y + "/diary";
        }

        static string YearStart()
        {
            var d = DateTime.Now;
            return (d.Year - (d.Month < 8 ? 1 : 0)) + "-08-01";
        }

        static Dictionary<string, object> Data() => Store.Obj(Store.ReadFile(DataFile));

        /// <summary>Свежие данные сливаются со старыми: недели, которых в этот раз не грузили, остаются.</summary>
        public static void SaveResult(string json)
        {
            var o = Store.Obj(json);
            if (o == null || !Store.B(o, "ok")) return;
            var old = Data();
            var fresh = (o.TryGetValue("days", out object fd) ? fd as Dictionary<string, object> : null) ?? new Dictionary<string, object>();
            bool allOld = !Store.B(o, "marksOk");
            string ys = YearStart();
            var merged = new Dictionary<string, object>();
            var od = old != null && old.TryGetValue("days", out object odv) ? odv as Dictionary<string, object> : null;
            if (od != null)
                foreach (var kv in od)
                    if (string.CompareOrdinal(kv.Key, ys) >= 0) merged[kv.Key] = kv.Value;
            foreach (var kv in fresh)
            {
                if (!(kv.Value is Dictionary<string, object> day)) continue;
                if (allOld || Store.L(day, "nm") == 1)
                    KeepOldMarks(day, od != null && od.TryGetValue(kv.Key, out object ov) ? ov as Dictionary<string, object> : null);
                day.Remove("nm");
                merged[kv.Key] = day;
            }
            o["days"] = merged;
            var periods = Store.Arr(o, "periods");
            if ((periods == null || periods.Count == 0) && old != null && old.ContainsKey("periods")) o["periods"] = old["periods"];
            bool full = Store.B(o, "full");
            o.Remove("full");
            Store.WriteFile(DataFile, Store.Json.Serialize(o));
            Store.Set("bc_fetchedAt", Store.Now);
            Store.Set("bc_status", "ok");
            Store.Set("bc_connected", true);
            if (full) Store.Set("bc_fullAt2", Store.Now);
        }

        static bool IsNull(Dictionary<string, object> o, string k) => !o.TryGetValue(k, out object v) || v == null;

        /// <summary>Оценки из старого дня в новый: то же время начала и тот же предмет.</summary>
        static void KeepOldMarks(Dictionary<string, object> a, Dictionary<string, object> b)
        {
            if (a == null || b == null) return;
            IList la = Store.Arr(a, "lessons"), lb = Store.Arr(b, "lessons");
            if (la == null || lb == null) return;
            foreach (var xo in la)
            {
                if (!(xo is Dictionary<string, object> x)) continue;
                foreach (var yo in lb)
                {
                    if (!(yo is Dictionary<string, object> y) || Store.S(x, "start") != Store.S(y, "start") || Store.S(x, "subject") != Store.S(y, "subject")) continue;
                    foreach (var k in MarkKeys)
                        if (IsNull(x, k) && !IsNull(y, k)) x[k] = y[k];
                    break;
                }
            }
        }

        public static void SaveJournal(string json)
        {
            if (json != null && json.Length < 4000) Store.Set("bc_jh", json);
        }

        public static string Journal => Store.Str("bc_jh");

        public static void SaveAuthLog(string log)
        {
            if (log != null && log.Length < 1500) Store.Set("bc_authLog", log);
        }

        public static void Disconnect()
        {
            foreach (var k in new[] { "bc_connected", "bc_fetchedAt", "bc_fullAt2", "bc_status", "bc_jh", "bc_authLog" }) Store.Set(k, null);
            Store.DeleteFile(DataFile);
        }

        /// <summary>Всё для страницы: данные + статус (как SyncStore.forPage).</summary>
        public static string ForPage()
        {
            string raw = Store.ReadFile(DataFile).Trim();
            if (raw.Length == 0 || Store.Obj(raw) == null) raw = "null";
            return "{\"status\":" + Store.Q(Status) + ",\"connected\":" + (Connected ? "true" : "false") + ",\"fetchedAt\":" + FetchedAt
                + ",\"authLog\":" + Store.Q(Store.Str("bc_authLog")) + ",\"data\":" + raw + "}";
        }

        /// <summary>Скрипты для страниц BilimClass: мост SyncBridge + bilim_sync.js (только на bilimclass.kz).</summary>
        public static string Scripts()
        {
            return Store.Asset("win_bilim.js") + "\nif(/(^|\\.)bilimclass\\.kz$/.test(location.hostname)){\n" + Store.Asset("bilim_sync.js") + "\n}";
        }
    }

    /// <summary>Мост для bilim_sync.js (window.SyncBridge на страницах BilimClass).</summary>
    [ComVisible(true)]
    [ClassInterface(ClassInterfaceType.AutoDual)]
    public class SyncBc
    {
        readonly Action<string> done;
        readonly bool foreground;

        internal SyncBc(Action<string> done, bool foreground)
        {
            this.done = done;
            this.foreground = foreground;
        }

        public void result(string json)
        {
            BilimStore.SaveResult(json);
            done("ok");
        }

        public void saveJournal(string json) => BilimStore.SaveJournal(json);
        public double lastFull() => BilimStore.FullAt;
        public string journalHeaders() => BilimStore.Journal;
        public void authLog(string log) => BilimStore.SaveAuthLog(log);

        public void needLogin()
        {
            BilimStore.SetStatus("login");
            done("login");
        }

        public void fail(string why)
        {
            // В фоне сайт часто просто не успевает загрузиться — не пугаем ошибкой
            if (foreground) BilimStore.SetStatus("fail");
            done("fail");
        }
    }

    /// <summary>Окно входа в BilimClass. Пароль вводится прямо на сайте — программа его не видит и не хранит.</summary>
    class BilimForm : Form
    {
        readonly WebView2 web = new WebView2 { Dock = DockStyle.Fill };
        readonly Label status = new Label { Dock = DockStyle.Fill, ForeColor = Color.FromArgb(0xF4, 0xEC, 0xF8), TextAlign = ContentAlignment.MiddleLeft, Padding = new Padding(10, 0, 0, 0) };
        readonly CoreWebView2Environment env;
        readonly Action onSynced;
        bool synced;

        public BilimForm(CoreWebView2Environment env, Action onSynced, Icon icon)
        {
            this.env = env;
            this.onSynced = onSynced;
            Text = "Вход в BilimClass";
            Icon = icon;
            BackColor = Color.FromArgb(0x14, 0x0A, 0x1B);
            float k = DeviceDpi / 96f;
            Size = new Size((int)(520 * k), (int)(860 * k));
            StartPosition = FormStartPosition.CenterParent;

            var bar = new TableLayoutPanel { Dock = DockStyle.Top, Height = (int)(84 * k), ColumnCount = 2, RowCount = 2, BackColor = BackColor };
            bar.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 60));
            bar.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 40));
            bar.RowStyles.Add(new RowStyle(SizeType.Percent, 50));
            bar.RowStyles.Add(new RowStyle(SizeType.Percent, 50));
            bar.Controls.Add(status, 0, 0);
            bar.SetColumnSpan(status, 2);
            bar.Controls.Add(Btn("Синхронизировать", () => web.CoreWebView2?.Navigate(BilimStore.DiaryUrl())), 0, 1);
            bar.Controls.Add(Btn("Закрыть", Close), 1, 1);
            Controls.Add(web);
            Controls.Add(bar);
            UpdateStatus();
            Load += async (s, e) =>
            {
                try
                {
                    await web.EnsureCoreWebView2Async(env);
                    web.CoreWebView2.AddHostObjectToScript("bc", new SyncBc(Done, true));
                    await web.CoreWebView2.AddScriptToExecuteOnDocumentCreatedAsync(BilimStore.Scripts());
                    web.CoreWebView2.NewWindowRequested += (o, a) => { a.Handled = true; web.CoreWebView2.Navigate(a.Uri); };
                    web.CoreWebView2.Navigate("https://bilimclass.kz/");
                }
                catch (Exception ex)
                {
                    status.Text = "Не открылось: " + ex.Message;
                }
            };
        }

        Button Btn(string text, Action a)
        {
            var b = new Button { Text = text, Dock = DockStyle.Fill, FlatStyle = FlatStyle.Flat, BackColor = Color.FromArgb(0x9B, 0x2F, 0xD0), ForeColor = Color.White, Margin = new Padding(6) };
            b.FlatAppearance.BorderSize = 0;
            b.Click += (s, e) => a();
            return b;
        }

        void Done(string st)
        {
            BeginInvoke(new Action(() =>
            {
                if (st == "ok")
                {
                    synced = true;
                    onSynced();
                }
                UpdateStatus();
            }));
        }

        void UpdateStatus()
        {
            status.Text = synced
                ? "✓ Подключено. Расписание и оценки загружены — дальше программа обновляет их сама. Можно закрыть."
                : "Войди в BilimClass своим логином и паролем, потом нажми «Синхронизировать».";
        }
    }
}
