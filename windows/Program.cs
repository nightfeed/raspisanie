using System;
using System.Linq;
using System.Net;
using System.Threading;
using System.Windows.Forms;

namespace Raspisanie8D
{
    static class Program
    {
        [STAThread]
        static void Main(string[] args)
        {
            // одна копия программы: второй запуск просто показывает уже открытое окно
            var show = new EventWaitHandle(false, EventResetMode.AutoReset, "Raspisanie8D_show");
            using (var single = new Mutex(true, "Raspisanie8D_single", out bool first))
            {
                if (!first)
                {
                    show.Set();
                    return;
                }
                ServicePointManager.SecurityProtocol |= SecurityProtocolType.Tls12;
                Application.EnableVisualStyles();
                Application.SetCompatibleTextRenderingDefault(false);
                Application.Run(new MainForm(show, args.Contains("--tray")));
                GC.KeepAlive(single);
            }
        }
    }
}
