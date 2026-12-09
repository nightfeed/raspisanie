package kz.school.raspisanie8d

import android.app.ActivityManager
import android.content.Context

/**
 * Режим плавности. «Лёгкий» включается сам на слабых телефонах (мало памяти или до 4 ядер)
 * или вручную в ⚙️ → «Плавность»: без 3D-листания, лесенки появления, бликов и с эффектом фона 20 кадров/с.
 */
object Perf {
    /** true — облегчённый режим. Читается из любого места, обновляется в [init]. */
    @Volatile var lite = false
        private set
    /** Слабый ли телефон по железу (для подписи «Авто»). */
    @Volatile var weak = false
        private set

    fun init(c: Context) {
        weak = detect(c)
        lite = when (ThemeStore.get(c, "perf", "auto")) { "lite" -> true; "full" -> false; else -> weak }
    }

    private fun detect(c: Context): Boolean = try {
        val am = c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        am.isLowRamDevice || mi.totalMem < 3_500L * 1024 * 1024 || Runtime.getRuntime().availableProcessors() <= 4 || am.memoryClass <= 192
    } catch (e: Exception) { false }
}
