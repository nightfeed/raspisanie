using System;
using System.Collections;
using System.Collections.Generic;
using System.Diagnostics;
using System.Drawing;
using System.IO;
using System.Threading;
using System.Threading.Tasks;
using System.Windows.Forms;
using Microsoft.Web.WebView2.Core;
using Microsoft.Web.WebView2.WinForms;
using Microsoft.Win32;

namespace Raspisanie8D
{
    /// <summary>Главное окно: страница приложения (app\index.html) в движке Edge + невидимое окошко для обновления из BilimClass.</summary>
    public class MainForm : Form
    {
        const string Host = "app.local";
        readonly WebView2 web = new WebView2 { Dock = DockStyle.Fill };
        readonly WebView2 syncWeb = new WebView2 { Dock = DockStyle.Fill };
        readonly NotifyIcon tray = new NotifyIcon();
        readonly System.Windows.Forms.Timer chatTimer = new System.Windows.Forms.Timer { Interval = 40_000 };
        readonly System.Windows.Forms.Timer syncTimer = new System.Windows.Forms.Timer { Interval = 30 * 60_000 };
        readonly System.Windows.Forms.Timer syncTimeout = new System.Windows.Forms.Timer { Interval = 90_000 };
        readonly EventWaitHandle showEvent;
        CoreWebView2Environment env;
        BilimForm bilim;
        bool ready, quitting, trayHintShown, syncing, syncManual, chatBusy;
        string launch = "";

        public MainForm(EventWaitHandle showEvent, bool fromTray)
        {
            this.showEvent = showEvent;
            Text = "Расписание уроков 8 «Д»";
            try { Icon = Icon.ExtractAssociatedIcon(Application.ExecutablePath); } catch { }
            float k = DeviceDpi / 96f;
            var wa = Screen.PrimaryScreen.WorkingArea;
            Size = new Size(Math.Min((int)(480 * k), wa.Width), Math.Min((int)(940 * k), wa.Height - 20));
            MinimumSize = new Size((int)(360 * k), (int)(560 * k));
            StartPosition = FormStartPosition.CenterScreen;
            ApplyThemeColor();
            web.DefaultBackgroundColor = BackColor;
            syncWeb.DefaultBackgroundColor = BackColor;
            // невидимое окошко обновления лежит под страницей: сайт считает дневник видимым и сам грузит оценки
            Controls.Add(syncWeb);
            Controls.Add(web);
            web.BringToFront();

            tray.Icon = Icon;
            tray.Text = "Расписание уроков 8 «Д»";
            tray.Visible = true;
            var menu = new ContextMenuStrip();
            menu.Items.Add("Открыть", null, (s, e) => ShowMain());
            var auto = new ToolStripMenuItem("Запускать вместе с Windows") { Checked = AutoStart, CheckOnClick = true };
            auto.CheckedChanged += (s, e) => AutoStart = auto.Checked;
            menu.Items.Add(auto);
            menu.Items.Add("Выход", null, (s, e) => Quit());
            tray.ContextMenuStrip = menu;
            tray.DoubleClick += (s, e) => ShowMain();
            tray.BalloonTipClicked += (s, e) => { if (tray.Tag as string == "chat") OpenChat(); else ShowMain(); };

            chatTimer.Tick += (s, e) => ChatCheck();
            syncTimer.Tick += (s, e) => AutoSync(2 * 3600_000);
            syncTimeout.Tick += (s, e) => FinishSync("fail");
            Activated += (s, e) => { if (ready) { AutoSync(5 * 60_000); Js("window.onSynced&&onSynced()"); } };

            if (fromTray) { WindowState = FormWindowState.Minimized; Shown += (s, e) => Hide(); } // автозапуск — сразу в трей
            Load += async (s, e) => await Init();
            new Thread(() => { while (showEvent.WaitOne()) UI(ShowMain); }) { IsBackground = true }.Start();
        }

        /* ---------- запуск ---------- */

        async Task Init()
        {
            try
            {
                var opts = new CoreWebView2EnvironmentOptions("--disable-background-timer-throttling --disable-renderer-backgrounding --disable-backgrounding-occluded-windows --autoplay-policy=no-user-gesture-required");
                env = await CoreWebView2Environment.CreateAsync(null, Path.Combine(Store.Dir, "WebView2"), opts);
            }
            catch (WebView2RuntimeNotFoundException)
            {
                if (MessageBox.Show("Для программы нужен компонент Microsoft Edge WebView2 (он бесплатный и обычно уже есть в Windows 10/11).\n\nОткрыть страницу загрузки?",
                        Text, MessageBoxButtons.YesNo, MessageBoxIcon.Information) == DialogResult.Yes)
                    OpenUrl("https://go.microsoft.com/fwlink/p/?LinkId=2124703");
                Quit();
                return;
            }
            catch (Exception e)
            {
                MessageBox.Show("Не запустился движок страницы: " + e.Message, Text, MessageBoxButtons.OK, MessageBoxIcon.Error);
                Quit();
                return;
            }

            await web.EnsureCoreWebView2Async(env);
            var c = web.CoreWebView2;
            c.SetVirtualHostNameToFolderMapping(Host, Store.AppDir, CoreWebView2HostResourceAccessKind.Allow);
            c.Settings.IsStatusBarEnabled = false;
            c.Settings.AreDevToolsEnabled = true;
            c.Settings.IsZoomControlEnabled = true;
            c.AddHostObjectToScript("native", new Bridge(this));
            await c.AddScriptToExecuteOnDocumentCreatedAsync(Store.Asset("win_app.js"));
            c.PermissionRequested += (s, e) =>
            {
                if (e.PermissionKind == CoreWebView2PermissionKind.Microphone || e.PermissionKind == CoreWebView2PermissionKind.Notifications
                    || e.PermissionKind == CoreWebView2PermissionKind.ClipboardRead)
                    e.State = CoreWebView2PermissionState.Allow;
            };
            c.NewWindowRequested += (s, e) => { e.Handled = true; OpenUrl(e.Uri); };
            c.NavigationStarting += (s, e) =>
            {
                if (!e.Uri.StartsWith("https://" + Host + "/", StringComparison.OrdinalIgnoreCase)) { e.Cancel = true; OpenUrl(e.Uri); }
            };
            c.NavigationCompleted += (s, e) => { ready = true; };
            c.Navigate("https://" + Host + "/index.html");

            await syncWeb.EnsureCoreWebView2Async(env);
            syncWeb.CoreWebView2.Settings.AreDefaultScriptDialogsEnabled = false;
            syncWeb.CoreWebView2.AddHostObjectToScript("bc", new SyncBc(st => UI(() => FinishSync(st)), false));
            await syncWeb.CoreWebView2.AddScriptToExecuteOnDocumentCreatedAsync(BilimStore.Scripts());
            syncWeb.CoreWebView2.NewWindowRequested += (s, e) => e.Handled = true;

            chatTimer.Start();
            syncTimer.Start();
            AutoSync(5 * 60_000);
        }

        /* ---------- окно и трей ---------- */

        public void UI(Action a)
        {
            if (IsDisposed) return;
            try { if (InvokeRequired) BeginInvoke(a); else a(); } catch { }
        }

        /// <summary>Выполнить скрипт на странице (из любого потока).</summary>
        public void Js(string code)
        {
            UI(() => { try { web.CoreWebView2?.ExecuteScriptAsync(code); } catch { } });
        }

        public void SendMedia(Dictionary<string, object> o) => Js("window.onMedia&&onMedia(" + Store.Json.Serialize(o) + ")");
        public void SendUpdate(Dictionary<string, object> o) => Js("window.onUpdate&&onUpdate(" + Store.Json.Serialize(o) + ")");

        public string TakeLaunch()
        {
            string v = launch;
            launch = "";
            return v;
        }

        void ShowMain()
        {
            Show();
            if (WindowState == FormWindowState.Minimized) WindowState = FormWindowState.Normal;
            Activate();
            BringToFront();
        }

        void OpenChat()
        {
            ShowMain();
            if (ready) Js("window.openChatPush&&openChatPush()"); else launch = "chat";
        }

        protected override void OnFormClosing(FormClosingEventArgs e)
        {
            // крестик — сворачиваемся в трей, чтобы приходили уведомления беседы; совсем выйти — «Выход» в меню значка
            if (!quitting && e.CloseReason == CloseReason.UserClosing)
            {
                e.Cancel = true;
                Hide();
                if (!trayHintShown)
                {
                    trayHintShown = true;
                    tray.Tag = "hint";
                    tray.ShowBalloonTip(4000, "Расписание свернулось в трей", "Уведомления беседы продолжат приходить. Выйти совсем — правой кнопкой по значку → «Выход».", ToolTipIcon.Info);
                }
                return;
            }
            tray.Visible = false;
            base.OnFormClosing(e);
        }

        public void Quit()
        {
            quitting = true;
            tray.Visible = false;
            Application.Exit();
        }

        static bool AutoStart
        {
            get
            {
                try { using (var k = Registry.CurrentUser.OpenSubKey(@"Software\Microsoft\Windows\CurrentVersion\Run")) return k?.GetValue("Raspisanie8D") != null; }
                catch { return false; }
            }
            set
            {
                try
                {
                    using (var k = Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Run"))
                        if (value) k.SetValue("Raspisanie8D", "\"" + Application.ExecutablePath + "\" --tray"); else k.DeleteValue("Raspisanie8D", false);
                }
                catch { }
            }
        }

        public static void OpenUrl(string url)
        {
            try { Process.Start(new ProcessStartInfo(url) { UseShellExecute = true }); } catch { }
        }

        public void ApplyThemeColor()
        {
            var t = Store.Obj(Store.ReadFile("theme.json"));
            Color bg = Color.FromArgb(0x14, 0x0A, 0x1B);
            try { string s = Store.S(t, "bg"); if (s.StartsWith("#") && s.Length == 7) bg = ColorTranslator.FromHtml(s); } catch { }
            BackColor = bg;
            try { web.DefaultBackgroundColor = bg; } catch { }
        }

        /* ---------- файлы: вложения беседы и свой фон ---------- */

        public void PickMedia(string tag)
        {
            using (var dlg = new OpenFileDialog
            {
                Title = tag.StartsWith("a") ? "Аватарка" : tag.StartsWith("b") ? "Баннер" : "Фото или видео",
                Filter = "Фото, GIF и видео|*.jpg;*.jpeg;*.png;*.bmp;*.gif;*.jfif;*.mp4;*.m4v;*.webm;*.mov;*.mkv;*.3gp|Все файлы|*.*"
            })
            {
                if (dlg.ShowDialog(this) != DialogResult.OK) return;
                string path = dlg.FileName;
                Task.Run(() => Media.FromFile(path, tag, SendMedia));
            }
        }

        public void PickBg()
        {
            using (var dlg = new OpenFileDialog { Title = "Картинка на фон", Filter = "Картинки|*.jpg;*.jpeg;*.png;*.bmp;*.gif;*.jfif|Все файлы|*.*" })
            {
                if (dlg.ShowDialog(this) != DialogResult.OK) return;
                string path = dlg.FileName;
                Js("window.onBgPicked&&onBgPicked('loading')");
                Task.Run(() =>
                {
                    string st = "fail";
                    try
                    {
                        using (var src = Media.LoadOriented(path))
                        using (var bmp = Media.Scale(src, 2400))
                        {
                            Store.WriteFile("drawing.txt", "data:image/jpeg;base64," + Convert.ToBase64String(Media.Jpeg(bmp, 88)));
                            st = "ok";
                        }
                    }
                    catch { }
                    Js("window.onBgPicked&&onBgPicked('" + st + "')");
                });
            }
        }

        /* ---------- BilimClass ---------- */

        public void OpenBilim()
        {
            if (env == null) return;
            if (bilim != null && !bilim.IsDisposed) { bilim.Activate(); return; }
            bilim = new BilimForm(env, () => { Js("window.onSynced&&onSynced()"); }, Icon);
            bilim.Show(this);
        }

        void AutoSync(long staleMs)
        {
            if (BilimStore.Connected && Store.Now - BilimStore.FetchedAt > staleMs) RunSync(false);
        }

        public void RunSync(bool manual)
        {
            if (syncWeb.CoreWebView2 == null) return;
            if (syncing) { if (manual) Js("window.onSyncState&&onSyncState('running')"); return; }
            syncing = true;
            syncManual = manual;
            Js("window.onSyncState&&onSyncState('running')");
            syncTimeout.Stop();
            syncTimeout.Start();
            syncWeb.CoreWebView2.Navigate(BilimStore.DiaryUrl());
        }

        void FinishSync(string st)
        {
            if (!syncing) return;
            syncing = false;
            syncTimeout.Stop();
            if (st == "fail" && syncManual) BilimStore.SetStatus("fail");
            try { syncWeb.CoreWebView2?.Navigate("about:blank"); } catch { }
            Js("window.onSynced&&onSynced()");
            Js("window.onSyncState&&onSyncState('" + st + "')");
        }

        public void DisconnectBilim()
        {
            BilimStore.Disconnect();
            try { web.CoreWebView2?.CookieManager.DeleteAllCookies(); } catch { }
            Js("window.onSynced&&onSynced()");
        }

        /* ---------- уведомления беседы (пока окно свёрнуто или в трее) ---------- */

        bool AppVisible => Visible && WindowState != FormWindowState.Minimized && ContainsFocus;

        void ChatCheck()
        {
            if (chatBusy || !Store.Bool("chat_on") || !Server.Enabled || AppVisible) return;
            long seen = Store.Num("chat_seen"), shown = Store.Num("chat_shown");
            if (seen == 0) return; // беседу ещё ни разу не открывали
            long after = Math.Max(seen, shown);
            chatBusy = true;
            Task.Run(() =>
            {
                try
                {
                    var r = Server.ClubObj("chat?bg=1&after=" + after, null);
                    var a = Store.Arr(r, "msgs");
                    if (!Store.B(r, "ok") || a == null || a.Count == 0) return;
                    var lines = new List<string>();
                    long last = after;
                    foreach (var mo in a)
                    {
                        if (!(mo is Dictionary<string, object> m)) continue;
                        last = Math.Max(last, Store.L(m, "id"));
                        if (Store.B(m, "mine")) continue;
                        string t = Store.S(m, "prev", Store.S(m, "text")).Replace('\n', ' ');
                        if (t.Length > 120) t = t.Substring(0, 119) + "…";
                        lines.Add(Store.S(m, "nick") + ": " + t);
                    }
                    Store.Set("chat_shown", last);
                    if (lines.Count == 0) return;
                    string body = string.Join("\n", lines.GetRange(Math.Max(0, lines.Count - 4), Math.Min(4, lines.Count)));
                    UI(() =>
                    {
                        tray.Tag = "chat";
                        tray.ShowBalloonTip(6000, lines.Count == 1 ? "Беседа 8 «Д»" : "Беседа 8 «Д» · " + lines.Count + " новых", body, ToolTipIcon.None);
                    });
                }
                catch { }
                finally { chatBusy = false; }
            });
        }
    }
}
