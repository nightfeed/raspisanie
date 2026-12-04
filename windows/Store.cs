using System;
using System.Collections;
using System.Collections.Generic;
using System.Globalization;
using System.IO;
using System.Text;
using System.Web.Script.Serialization;

namespace Raspisanie8D
{
    /// <summary>Настройки и данные программы: %LOCALAPPDATA%\Raspisanie8D (как SharedPreferences на телефоне).</summary>
    static class Store
    {
        public static readonly string Dir = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "Raspisanie8D");
        public static readonly string AppDir = Path.Combine(AppDomain.CurrentDomain.BaseDirectory, "app");
        public static readonly JavaScriptSerializer Json = new JavaScriptSerializer { MaxJsonLength = int.MaxValue, RecursionLimit = 256 };

        static readonly object Lock = new object();
        static Dictionary<string, object> prefs;
        static string PrefsFile => Path.Combine(Dir, "prefs.json");

        static void Load()
        {
            if (prefs != null) return;
            Directory.CreateDirectory(Dir);
            try { prefs = Json.Deserialize<Dictionary<string, object>>(File.ReadAllText(PrefsFile, Encoding.UTF8)); }
            catch { prefs = null; }
            if (prefs == null) prefs = new Dictionary<string, object>();
        }

        static void Save()
        {
            string tmp = PrefsFile + ".tmp";
            File.WriteAllText(tmp, Json.Serialize(prefs), Encoding.UTF8);
            if (File.Exists(PrefsFile)) File.Delete(PrefsFile);
            File.Move(tmp, PrefsFile);
        }

        public static string Str(string k, string def = "")
        {
            lock (Lock)
            {
                Load();
                return prefs.TryGetValue(k, out object v) && v != null ? Convert.ToString(v, CultureInfo.InvariantCulture) : def;
            }
        }

        public static long Num(string k)
        {
            lock (Lock)
            {
                Load();
                if (prefs.TryGetValue(k, out object v) && v != null)
                {
                    try { return Convert.ToInt64(v, CultureInfo.InvariantCulture); } catch { }
                }
                return 0;
            }
        }

        public static bool Bool(string k)
        {
            lock (Lock)
            {
                Load();
                return prefs.TryGetValue(k, out object v) && v is bool b && b;
            }
        }

        public static void Set(string k, object v)
        {
            lock (Lock)
            {
                Load();
                if (v == null) prefs.Remove(k); else prefs[k] = v;
                try { Save(); } catch { }
            }
        }

        public static string ReadFile(string name)
        {
            try { return File.ReadAllText(Path.Combine(Dir, name), Encoding.UTF8); } catch { return ""; }
        }

        public static void WriteFile(string name, string text)
        {
            try
            {
                Directory.CreateDirectory(Dir);
                File.WriteAllText(Path.Combine(Dir, name), text, new UTF8Encoding(false));
            }
            catch { }
        }

        public static void DeleteFile(string name)
        {
            try { File.Delete(Path.Combine(Dir, name)); } catch { }
        }

        /// <summary>Файл из папки app рядом с программой (страница, скрипты, server.json).</summary>
        public static string Asset(string name)
        {
            try { return File.ReadAllText(Path.Combine(AppDir, name), Encoding.UTF8); } catch { return ""; }
        }

        public static long Now => DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();

        /// <summary>Разбор JSON в словарь (null — если это не JSON-объект).</summary>
        public static Dictionary<string, object> Obj(string json)
        {
            try { return Json.DeserializeObject(json) as Dictionary<string, object>; } catch { return null; }
        }

        public static string S(Dictionary<string, object> o, string k, string def = "")
        {
            return o != null && o.TryGetValue(k, out object v) && v != null ? Convert.ToString(v, CultureInfo.InvariantCulture) : def;
        }

        public static bool B(Dictionary<string, object> o, string k)
        {
            return o != null && o.TryGetValue(k, out object v) && v is bool b && b;
        }

        public static long L(Dictionary<string, object> o, string k)
        {
            if (o == null || !o.TryGetValue(k, out object v) || v == null) return 0;
            try { return Convert.ToInt64(v, CultureInfo.InvariantCulture); } catch { return 0; }
        }

        public static IList Arr(Dictionary<string, object> o, string k)
        {
            return o != null && o.TryGetValue(k, out object v) ? v as IList : null;
        }

        /// <summary>Строка JSON для вставки в скрипт страницы.</summary>
        public static string Q(string s) => Json.Serialize(s ?? "");
    }
}
