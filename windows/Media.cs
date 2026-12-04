using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.IO;
using System.Linq;

namespace Raspisanie8D
{
    /// <summary>Вложения беседы: фото, GIF, видео, голосовые. Сжимаем на компьютере и грузим на сервер кусками по 1 МБ.</summary>
    static class Media
    {
        const long MaxVideo = 30_000_000, MaxGif = 8_000_000;

        sealed class Msg : Exception { public Msg(string m) : base(m) { } }

        static Dictionary<string, object> M(string stage, string tag) => new Dictionary<string, object> { { "stage", stage }, { "tag", tag } };

        /// <summary>Файл, выбранный в окне «Открыть». send — отдаёт сообщение странице (window.onMedia).</summary>
        public static void FromFile(string path, string tag, Action<Dictionary<string, object>> send)
        {
            try
            {
                string ext = Path.GetExtension(path).ToLowerInvariant();
                long size = new FileInfo(path).Length;
                if (ext == ".gif")
                {
                    if (size > MaxGif) throw new Msg("GIF больше 8 МБ");
                    byte[] data = File.ReadAllBytes(path);
                    int w = 0, h = 0;
                    string thumb = "";
                    try
                    {
                        using (var ms = new MemoryStream(data))
                        using (var img = Image.FromStream(ms)) { w = img.Width; h = img.Height; thumb = Thumb(img); }
                    }
                    catch { }
                    var p = M("prep", tag); p["kind"] = "gif"; p["thumb"] = thumb; p["w"] = w; p["h"] = h;
                    send(p);
                    Upload(tag, "gif", "image/gif", data, w, h, 0, send);
                }
                else if (new[] { ".jpg", ".jpeg", ".png", ".bmp", ".jfif", ".tif", ".tiff" }.Contains(ext))
                {
                    // аватарка (a…) — 384px, баннер (b…) — 1080px, остальное — 1600px
                    int side = tag.StartsWith("a") ? 384 : tag.StartsWith("b") ? 1080 : 1600;
                    byte[] jpg;
                    int w, h;
                    string thumb;
                    using (var src = LoadOriented(path))
                    using (var bmp = Scale(src, side))
                    {
                        w = bmp.Width; h = bmp.Height;
                        jpg = Jpeg(bmp, 82);
                        thumb = Thumb(bmp);
                    }
                    var p = M("prep", tag); p["kind"] = "photo"; p["thumb"] = thumb; p["w"] = w; p["h"] = h;
                    send(p);
                    Upload(tag, "photo", "image/jpeg", jpg, w, h, 0, send);
                }
                else if (ext == ".webp" || ext == ".heic")
                {
                    throw new Msg("Этот формат Windows не открывает — сохрани картинку как JPG или PNG");
                }
                else
                {
                    string mime = ext == ".mp4" || ext == ".m4v" ? "video/mp4" : ext == ".webm" ? "video/webm" : ext == ".mov" ? "video/quicktime"
                        : ext == ".mkv" ? "video/x-matroska" : ext == ".3gp" ? "video/3gpp" : null;
                    if (mime == null) throw new Msg("Можно отправить только фото, видео или GIF");
                    if (size > MaxVideo) throw new Msg("Видео больше 30 МБ — обрежь его или выбери покороче");
                    var p = M("prep", tag); p["kind"] = "video"; p["thumb"] = ""; p["w"] = 0; p["h"] = 0; p["dur"] = 0;
                    send(p);
                    Upload(tag, "video", mime, File.ReadAllBytes(path), 0, 0, 0, send);
                }
            }
            catch (Msg m) { Fail(send, tag, m.Message); }
            catch (OutOfMemoryException) { Fail(send, tag, "Файл слишком большой"); }
            catch (Exception e) { Fail(send, tag, "Не получилось: " + e.GetType().Name); }
        }

        /// <summary>Голосовое из страницы (запись в браузере, audio/webm) — base64.</summary>
        public static void FromBase64(string tag, string kind, string mime, string b64, int w, int h, int dur, Action<Dictionary<string, object>> send)
        {
            try
            {
                byte[] data = Convert.FromBase64String(b64);
                if (data.Length < 200) throw new Msg("Слишком короткое голосовое");
                Upload(tag, kind, mime, data, w, h, dur, send);
            }
            catch (Msg m) { Fail(send, tag, m.Message); }
            catch (Exception e) { Fail(send, tag, "Не получилось: " + e.GetType().Name); }
        }

        static void Fail(Action<Dictionary<string, object>> send, string tag, string err)
        {
            var o = M("error", tag); o["error"] = err; send(o);
        }

        static void Upload(string tag, string kind, string mime, byte[] data, int w, int h, int dur, Action<Dictionary<string, object>> send)
        {
            var st = Server.ClubObj("media/start", Store.Json.Serialize(new Dictionary<string, object> {
                { "kind", kind }, { "mime", mime }, { "size", data.Length }, { "w", w }, { "h", h }, { "dur", dur } }));
            if (!Store.B(st, "ok")) throw new Msg(Store.S(st, "error", "Сервер не принял файл"));
            string id = Store.S(st, "id");
            int chunk = (int)Math.Max(100_000, Store.L(st, "chunk") > 0 ? Store.L(st, "chunk") : 1_000_000);
            int parts = (data.Length + chunk - 1) / chunk;
            for (int n = 0; n < parts; n++)
            {
                int off = n * chunk, len = Math.Min(chunk, data.Length - off);
                Dictionary<string, object> r = null;
                for (int attempt = 0; attempt < 3; attempt++) // плохая сеть — пробуем ещё
                {
                    try
                    {
                        r = Store.Obj(Server.PostBytes(Server.Api + "/club/media/chunk?id=" + id + "&n=" + n, data, off, len));
                        if (Store.B(r, "ok")) break;
                    }
                    catch
                    {
                        if (attempt == 2) throw new Msg("Нет связи");
                        System.Threading.Thread.Sleep(1500 * (attempt + 1));
                    }
                }
                if (!Store.B(r, "ok")) throw new Msg(r == null ? "Нет связи" : Store.S(r, "error", "Ошибка загрузки"));
                var up = M("up", tag); up["p"] = (int)Math.Round((n + 1) * 100.0 / parts); send(up);
            }
            var d = Server.ClubObj("media/done", Store.Json.Serialize(new Dictionary<string, object> { { "id", id } }));
            if (!Store.B(d, "ok")) throw new Msg(Store.S(d, "error", "Файл не дошёл"));
            var done = M("done", tag); done["kind"] = kind; done["id"] = id; done["url"] = Store.S(d, "url");
            send(done);
        }

        /* ---------- картинки ---------- */

        /// <summary>Картинка с учётом поворота из EXIF (фото с телефона).</summary>
        public static Image LoadOriented(string path)
        {
            Image img;
            using (var fs = File.OpenRead(path)) img = Image.FromStream(new MemoryStream(ReadAll(fs)));
            try
            {
                if (img.PropertyIdList.Contains(0x0112))
                {
                    int o = img.GetPropertyItem(0x0112).Value[0];
                    RotateFlipType t = o == 3 ? RotateFlipType.Rotate180FlipNone : o == 6 ? RotateFlipType.Rotate90FlipNone : o == 8 ? RotateFlipType.Rotate270FlipNone : RotateFlipType.RotateNoneFlipNone;
                    if (t != RotateFlipType.RotateNoneFlipNone) img.RotateFlip(t);
                }
            }
            catch { }
            return img;
        }

        static byte[] ReadAll(Stream s)
        {
            using (var ms = new MemoryStream()) { s.CopyTo(ms); return ms.ToArray(); }
        }

        public static Bitmap Scale(Image src, int maxSide)
        {
            double k = Math.Min(1.0, maxSide / (double)Math.Max(src.Width, src.Height));
            int w = Math.Max(1, (int)Math.Round(src.Width * k)), h = Math.Max(1, (int)Math.Round(src.Height * k));
            var bmp = new Bitmap(w, h, PixelFormat.Format24bppRgb);
            using (var g = Graphics.FromImage(bmp))
            {
                g.Clear(Color.White); // прозрачный PNG — на белом, как в галерее
                g.InterpolationMode = InterpolationMode.HighQualityBicubic;
                g.PixelOffsetMode = PixelOffsetMode.HighQuality;
                g.CompositingQuality = CompositingQuality.HighQuality;
                g.DrawImage(src, 0, 0, w, h);
            }
            return bmp;
        }

        public static byte[] Jpeg(Image img, long quality)
        {
            var codec = ImageCodecInfo.GetImageEncoders().First(c => c.FormatID == ImageFormat.Jpeg.Guid);
            using (var ep = new EncoderParameters(1))
            using (var ms = new MemoryStream())
            {
                ep.Param[0] = new EncoderParameter(System.Drawing.Imaging.Encoder.Quality, quality);
                img.Save(ms, codec, ep);
                return ms.ToArray();
            }
        }

        static string Thumb(Image img)
        {
            try
            {
                using (var t = Scale(img, 320)) return "data:image/jpeg;base64," + Convert.ToBase64String(Jpeg(t, 60));
            }
            catch { return ""; }
        }
    }
}
