package dev.noyzone99.flowlauncher.data

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import dev.noyzone99.flowlauncher.domain.model.AppKey
import java.util.concurrent.ConcurrentHashMap

/** Square, unmasked artwork of an app: the shape is applied by the UI. */
class AppIconArt(val color: ImageBitmap, val monochrome: ImageBitmap?)

class IconRepository(private val context: Context) {
    private val cache = ConcurrentHashMap<AppKey, AppIconArt>()

    fun load(key: AppKey, activity: LauncherActivityInfo): AppIconArt = cache.getOrPut(key) {
        val drawable = runCatching { activity.getIcon(context.resources.displayMetrics.densityDpi) }.getOrNull()
            ?: context.packageManager.defaultActivityIcon
        AppIconArt(color = render(drawable), monochrome = monochrome(drawable))
    }

    fun invalidate(packageName: String) {
        cache.keys.removeAll { it.packageName == packageName }
    }

    private fun render(icon: Drawable): ImageBitmap = bitmap { canvas ->
        if (icon is AdaptiveIconDrawable) {
            icon.background?.drawLayer(canvas)
            icon.foreground?.drawLayer(canvas)
        } else {
            // Legacy icons keep their own shape on a neutral plate.
            canvas.drawColor(Color.WHITE)
            val inset = (SIZE * 0.14f).toInt()
            icon.setBounds(inset, inset, SIZE - inset, SIZE - inset)
            icon.draw(canvas)
        }
    }

    private fun monochrome(icon: Drawable): ImageBitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || icon !is AdaptiveIconDrawable) return null
        val layer = icon.monochrome ?: return null
        return bitmap { canvas ->
            layer.setTint(Color.BLACK)
            layer.drawLayer(canvas)
        }
    }

    /** Adaptive layers measure 108 units, of which the central 72 are visible. */
    private fun Drawable.drawLayer(canvas: Canvas) {
        val overflow = SIZE / 4
        setBounds(-overflow, -overflow, SIZE + overflow, SIZE + overflow)
        draw(canvas)
    }

    private inline fun bitmap(draw: (Canvas) -> Unit): ImageBitmap {
        val bitmap = createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        draw(Canvas(bitmap))
        bitmap.prepareToDraw()
        return bitmap.asImageBitmap()
    }

    private companion object {
        /** Enough for the largest icon on a high density phone. */
        const val SIZE = 176
    }
}
