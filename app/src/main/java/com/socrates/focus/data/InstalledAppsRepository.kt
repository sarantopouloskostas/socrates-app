package com.socrates.focus.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

data class InstalledApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

/**
 * Reads launchable user applications visible via `<queries>` in AndroidManifest.xml
 * without requiring the Play-Store-restricted QUERY_ALL_PACKAGES permission.
 */
class InstalledAppsRepository(private val context: Context) {
    private val mutex = Mutex()
    private var cached: List<InstalledApp>? = null

    suspend fun loadApps(forceRefresh: Boolean = false): List<InstalledApp> = mutex.withLock {
        if (!forceRefresh) {
            cached?.let { return it }
        }
        val loaded = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val ownPackage = context.packageName
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val activities = pm.queryIntentActivities(launcherIntent, 0)
            val collator = Collator.getInstance(Locale.forLanguageTag("el-GR")).apply {
                strength = Collator.PRIMARY
            }

            activities
                .asSequence()
                .mapNotNull { resolveInfo ->
                    val pkg = resolveInfo.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == ownPackage) return@mapNotNull null
                    val label = resolveInfo.loadLabel(pm)?.toString()?.trim()
                        ?.takeIf { it.isNotBlank() } ?: pkg
                    val bitmap = runCatching {
                        rasterizeIcon(resolveInfo.loadIcon(pm), sizePx = 72)
                    }.getOrNull()
                    pkg to InstalledApp(packageName = pkg, label = label, icon = bitmap)
                }
                .distinctBy { it.first }
                .map { it.second }
                .sortedWith { a, b -> collator.compare(a.label, b.label) }
                .toList()
        }
        cached = loaded
        loaded
    }

    private fun rasterizeIcon(drawable: Drawable?, sizePx: Int): ImageBitmap? {
        if (drawable == null) return null
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return bmp.asImageBitmap()
    }
}
