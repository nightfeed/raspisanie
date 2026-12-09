package kz.school.raspisanie8d

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.gif.AnimatedImageDecoder
import coil3.gif.GifDecoder
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

/** Приложение целиком на Jetpack Compose. Страницы (WebView) больше нет — только экраны Compose. */
class MainActivity : ComponentActivity() {

    private lateinit var root: FrameLayout
    private var compose: ComposeView? = null
    private var mediaTag = ""
    private var started = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NativeHost.act = this
        if (intent?.getStringExtra("open") == "chat") NativeHost.launchChat = true
        ChatJob.schedule(this)
        Push.sync(this)
        SingletonImageLoader.setSafe { c ->
            ImageLoader.Builder(c).components {
                if (Build.VERSION.SDK_INT >= 28) add(AnimatedImageDecoder.Factory()) else add(GifDecoder.Factory())
            }.build()
        }
        LocalAi.get(this).setSink { json -> runOnUiThread { try { NativeHost.ai.tryEmit(JSONObject(json)) } catch (_: Exception) {} } }

        // Рисуем под строкой состояния и кнопками сами (отступы считает Compose).
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        run {
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
        }
        root = FrameLayout(this)
        applyBg()
        val v = ComposeView(this)
        v.setContent { AppShell(this) }
        root.addView(v, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        compose = v
        setContentView(root)

        // Самый нижний «назад»: с любого раздела — на «Уроки», с «Уроков» — свернуть.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (NativeHost.closeTop()) return
                if (NativeHost.currentTab() != 0) NativeHost.show(0) else moveTaskToBack(true)
            }
        })

        if (Gate.enabled(this)) Gate.check(this) { r -> NativeHost.gate.value = r }
        compose?.postDelayed({ checkUpdate(false); started = true }, 1200)
        if (NativeHost.launchChat) compose?.postDelayed({ openChatPush() }, 500)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getStringExtra("open") == "chat") openChatPush()
    }

    private fun openChatPush() {
        NativeHost.launchChat = false
        NativeHost.show(4)
        NativeHost.open(Ov.Chat)
    }

    /* ---------------- то, что зовут экраны ---------------- */

    fun haptic() { compose?.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }

    fun openBilim() = startActivity(Intent(this, BilimActivity::class.java))

    fun themeChanged() {
        applyBg()
        ScheduleWidget.updateAll(this)
        NativeHost.refresh()
    }

    /** Отключить BilimClass: забыть вход и данные. */
    fun disconnectBilim() {
        SyncStore.disconnect(this)
        SyncJob.cancel(this)
        android.webkit.CookieManager.getInstance().removeAllCookies(null)
        android.webkit.WebStorage.getInstance().deleteAllData()
        NativeHost.refresh()
        ScheduleWidget.updateAll(this)
    }

    /** Синхронизация с BilimClass — невидимо, в этом же окне. */
    fun sync(manual: Boolean) {
        if (SyncRunner.running()) { if (manual) NativeHost.toast("Уже обновляю…"); return }
        NativeHost.syncState.value = "running"
        if (manual) NativeHost.toast("🔄 Обновляю оценки…")
        SyncRunner.run(this, root) { status ->
            if (isFinishing || isDestroyed) return@run
            if (status == "ok") SyncJob.schedule(this)
            NativeHost.syncState.value = status
            NativeHost.refresh()
            if (manual) NativeHost.toast(when (status) { "ok" -> "✓ Оценки обновлены"; "login" -> "Вход истёк — войди заново"; else -> "Не получилось обновить" })
        }
    }

    fun checkUpdate(manual: Boolean) {
        Updater.check(this, manual, false) { msg -> onUpdate(msg, manual) }
    }

    fun onUpdate(msg: JSONObject, manual: Boolean = false) {
        NativeHost.update.value = msg
        when (msg.optString("state")) {
            "available" -> NativeHost.open(Ov.Update)
            "none" -> if (manual) NativeHost.toast("У тебя последняя версия ✓")
            "error" -> if (manual || NativeHost.isOpen(Ov.Update)) NativeHost.toast(msg.optString("msg", "Не получилось проверить"))
        }
    }

    fun updateNow() = Updater.update(this) { m -> onUpdate(m) }
    fun updateLater(ver: String) = Updater.later(this, ver)
    fun openReleases(page: String) = Updater.openPage(this, page)

    fun gateCheck() = Gate.check(this) { r -> NativeHost.gate.value = r }
    fun gateRegister(nick: String) = Gate.register(this, nick) { r -> NativeHost.gate.value = r }

    fun chatNotify(on: Boolean) {
        ChatJob.setEnabled(this, on)
        if (on && Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 77)
        } else if (on && !ChatJob.permitted(this)) openNotifSettings()
    }

    fun openNotifSettings() {
        try {
            startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
        } catch (e: Exception) {
            Toast.makeText(this, "Включи уведомления в настройках приложения", Toast.LENGTH_LONG).show()
        }
    }

    fun openBrowser(url: String) {
        val i = Intent(this, BrowserActivity::class.java)
        if (url.isNotEmpty()) i.putExtra("url", url)
        startActivity(i)
    }

    /** Вложение: фото, видео или GIF из галереи. Ответ придёт в NativeHost.media с этим тегом. */
    @Suppress("DEPRECATION")
    fun pickMedia(tag: String) {
        mediaTag = tag.replace(Regex("[^0-9a-zA-Z_]"), "")
        try {
            val i = Intent(Intent.ACTION_GET_CONTENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
                .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
            startActivityForResult(Intent.createChooser(i, "Фото или видео"), REQ_MEDIA)
        } catch (e: Exception) {
            NativeHost.toast("Не нашлась галерея")
        }
    }

    /** Голосовое: "ok" — пишем, "perm" — спросили разрешение, "err" — не вышло. */
    fun voiceStart(): String {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 78)
            return "perm"
        }
        return if (ChatMedia.voiceStart(this)) "ok" else "err"
    }
    fun voiceLevel(): Int = ChatMedia.voiceLevel()
    fun voiceStop(send: Boolean, tag: String) {
        if (!send) { ChatMedia.voiceCancel(); return }
        ChatMedia.voiceStop(this, tag.replace(Regex("[^0-9a-zA-Z_]"), "")) { o -> NativeHost.media.tryEmit(o) }
    }

    @Suppress("DEPRECATION")
    fun pickBg() {
        try {
            val i = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
            startActivityForResult(Intent.createChooser(i, "Картинка на фон"), REQ_BG)
        } catch (e: Exception) {
            NativeHost.toast("Не нашлась галерея")
        }
    }

    /** Фото задания → в ИИ-приложение. */
    @Suppress("DEPRECATION")
    fun photoAI(camera: Boolean) {
        try {
            if (camera) {
                val out = ApkProvider.shotUri(this)
                ApkProvider.shotFile(this).delete()
                val i = Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, out)
                    .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                i.clipData = ClipData.newRawUri("", out)
                startActivityForResult(i, REQ_CAM)
            } else {
                val i = Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE)
                startActivityForResult(Intent.createChooser(i, "Фото задания"), REQ_GAL)
            }
        } catch (e: Exception) {
            NativeHost.toast(if (camera) "Не нашлась камера" else "Не нашлась галерея")
        }
    }

    /** Свой рисунок на фоне хранится картинкой data:image/jpeg в drawing.txt (как раньше). */
    fun saveDrawing(data: String) {
        val f = File(filesDir, "drawing.txt")
        if (data.isEmpty()) { f.delete(); return }
        if (!data.startsWith("data:image/") || data.length > 8_000_000) return
        try { FileOutputStream(f).use { it.write(data.toByteArray()) } } catch (_: Exception) {}
    }

    fun getDrawing(): String {
        val f = File(filesDir, "drawing.txt")
        return if (f.exists()) try { f.readText() } catch (_: Exception) { "" } else ""
    }

    /* ---------------- системное ---------------- */

    private fun bgColor(): Int = getSharedPreferences(ScheduleWidget.PREFS, MODE_PRIVATE).getInt("bg", 0xFF140A1B.toInt())

    private fun applyBg() {
        if (::root.isInitialized) root.setBackgroundColor(bgColor())
        window.decorView.setBackgroundColor(bgColor())
    }

    override fun onRequestPermissionsResult(req: Int, perms: Array<String>, res: IntArray) {
        super.onRequestPermissionsResult(req, perms, res)
        if (req == 77) NativeHost.refresh()
        if (req == 78) {
            val ok = res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED
            NativeHost.micPerm.tryEmit(ok)
            NativeHost.toast(if (ok) "🎤 Готово — теперь зажми кнопку и говори" else "Без микрофона голосовые не записать")
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (res != RESULT_OK) return
        val uri = data?.data
        when (req) {
            REQ_BG -> if (uri != null) loadBg(uri)
            REQ_MEDIA -> if (uri != null) ChatMedia.fromUri(this, uri, mediaTag) { o -> NativeHost.media.tryEmit(o) }
            REQ_CAM -> if (ApkProvider.shotFile(this).length() > 0) shareShot()
            REQ_GAL -> if (uri != null) {
                try {
                    contentResolver.openInputStream(uri).use { inp -> FileOutputStream(ApkProvider.shotFile(this)).use { os -> inp?.copyTo(os) } }
                    shareShot()
                } catch (e: Exception) {
                    NativeHost.toast("Не получилось открыть фото")
                }
            }
        }
    }

    private fun shareShot() {
        val u = ApkProvider.shotUri(this)
        val send = Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u)
            .putExtra(Intent.EXTRA_TEXT, "Реши это задание по шагам и объясни решение простыми словами.")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = ClipData.newRawUri("", u)
        try {
            startActivity(Intent.createChooser(send, "Решить в ИИ"))
        } catch (e: Exception) {
            NativeHost.toast("Поставь ChatGPT или Gemini — и фото можно будет отправить туда")
        }
    }

    /** Картинка из галереи → уменьшаем под экран → JPEG → drawing.txt. */
    private fun loadBg(uri: Uri) {
        NativeHost.bgPicked.tryEmit("loading")
        val dm = resources.displayMetrics
        val maxSide = minOf(2400, maxOf(dm.widthPixels, dm.heightPixels))
        Thread {
            var st = "fail"
            try {
                var bm: Bitmap?
                if (Build.VERSION.SDK_INT >= 28) {
                    bm = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { dec, info, _ ->
                        val w = info.size.width; val h = info.size.height
                        val k = minOf(1f, maxSide / maxOf(w, h).toFloat())
                        dec.setTargetSize(maxOf(1, Math.round(w * k)), maxOf(1, Math.round(h * k)))
                        dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    }
                } else {
                    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, o) }
                    var ss = 1
                    while (maxOf(o.outWidth, o.outHeight) / (ss * 2) >= maxSide) ss *= 2
                    bm = contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = ss }) }
                    val rot = try {
                        contentResolver.openInputStream(uri).use { inp ->
                            when (android.media.ExifInterface(inp!!).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)) { 6 -> 90; 3 -> 180; 8 -> 270; else -> 0 }
                        }
                    } catch (_: Exception) { 0 }
                    if (bm != null && rot != 0) bm = Bitmap.createBitmap(bm, 0, 0, bm.width, bm.height, Matrix().apply { postRotate(rot.toFloat()) }, true)
                }
                if (bm != null) {
                    val bo = ByteArrayOutputStream()
                    var q = 88
                    bm.compress(Bitmap.CompressFormat.JPEG, q, bo)
                    while (bo.size() > 4_500_000 && q > 50) { bo.reset(); q -= 12; bm.compress(Bitmap.CompressFormat.JPEG, q, bo) }
                    saveDrawing("data:image/jpeg;base64," + android.util.Base64.encodeToString(bo.toByteArray(), android.util.Base64.NO_WRAP))
                    st = "ok"
                }
            } catch (_: Throwable) { st = "fail" }
            runOnUiThread { NativeHost.bgPicked.tryEmit(st); NativeHost.refresh() }
        }.start()
    }

    override fun onPause() {
        super.onPause()
        ChatJob.appVisible = false
        ChatMedia.voiceCancel()
    }

    override fun onResume() {
        super.onResume()
        ChatJob.appVisible = true
        ScheduleWidget.updateAll(this)
        NativeHost.refresh()
        NativeHost.shown.intValue++
        if (started) {
            Updater.check(this, false, true) { m -> onUpdate(m) }
            if (Gate.enabled(this)) gateCheck()
        }
        if (SyncStore.connected(this)) {
            SyncJob.schedule(this)
            if (System.currentTimeMillis() - SyncStore.fetchedAt(this) > 5 * 60_000L) sync(false)
        }
    }

    override fun onStop() {
        super.onStop()
        LocalAi.get(this).release() // свернули — модель ассистента не держим в памяти
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) LocalAi.get(this).release()
    }

    override fun onDestroy() {
        LocalAi.get(this).setSink(null)
        if (NativeHost.act === this) NativeHost.act = null
        super.onDestroy()
    }

    companion object {
        private const val REQ_CAM = 41
        private const val REQ_GAL = 42
        private const val REQ_BG = 43
        private const val REQ_MEDIA = 44
    }
}
