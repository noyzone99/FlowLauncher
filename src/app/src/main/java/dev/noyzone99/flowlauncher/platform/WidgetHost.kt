package dev.noyzone99.flowlauncher.platform

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.UserManager
import android.util.SizeF
import dev.noyzone99.flowlauncher.domain.widget.WidgetGrid
import dev.noyzone99.flowlauncher.domain.widget.WidgetPlacement
import kotlin.math.ceil

data class WidgetProvider(
    val info: AppWidgetProviderInfo,
    val label: String,
    val description: String?,
    val appLabel: String,
)

/** Hosts the widgets of the system. The launcher keeps only the instances the user has placed. */
class WidgetHost(private val context: Context) {
    private val manager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, HOST_ID)

    fun startListening() = host.startListening()
    fun stopListening() = host.stopListening()

    fun providers(): List<WidgetProvider> {
        val packages = context.packageManager
        return context.getSystemService(UserManager::class.java).userProfiles
            .flatMap { manager.getInstalledProvidersForProfile(it) }
            .filter { it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 }
            .filter { it.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0 }
            .map { info ->
                WidgetProvider(
                    info = info,
                    label = info.loadLabel(packages),
                    description = info.loadDescription(context)?.toString(),
                    appLabel = info.activityInfo.applicationInfo.loadLabel(packages).toString(),
                )
            }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, WidgetProvider::appLabel))
    }

    fun allocate(): Int = host.allocateAppWidgetId()
    fun delete(appWidgetId: Int) = host.deleteAppWidgetId(appWidgetId)
    fun info(appWidgetId: Int): AppWidgetProviderInfo? = manager.getAppWidgetInfo(appWidgetId)

    fun bind(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean =
        manager.bindAppWidgetIdIfAllowed(appWidgetId, info.profile, info.provider, null)

    /** System dialog that authorizes the launcher to host the widget. */
    fun bindIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)

    fun needsConfiguration(info: AppWidgetProviderInfo): Boolean {
        val optional = AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE or
            AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL
        return info.configure != null && info.widgetFeatures and optional != optional
    }

    /** Whether the settings of a placed widget can be opened again. */
    fun hasSettings(info: AppWidgetProviderInfo): Boolean =
        info.configure != null && info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE != 0

    fun configure(activity: Activity, appWidgetId: Int, requestCode: Int): Boolean = try {
        host.startAppWidgetConfigureActivityForResult(activity, appWidgetId, 0, requestCode, SystemIntents.foregroundLaunch())
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /** [context] belongs to the activity, so the widget follows its theme and configuration. */
    fun createView(context: Context, appWidgetId: Int): AppWidgetHostView? =
        info(appWidgetId)?.let { host.createView(context, appWidgetId, it) }

    fun updateSize(view: AppWidgetHostView, width: Float, height: Float) =
        view.updateAppWidgetSize(Bundle(), listOf(SizeF(width, height)))

    /** Releases instances left behind by an interrupted configuration. */
    fun deleteOrphans(placed: List<WidgetPlacement>) {
        val used = placed.mapNotNull { it.appWidgetId }.toSet()
        host.appWidgetIds.filterNot { it in used }.forEach(host::deleteAppWidgetId)
    }

    /** Translates the sizes declared by the provider into cells of the Home grid, given in px. */
    fun placement(id: String, appWidgetId: Int?, info: AppWidgetProviderInfo, cellWidth: Float, cellHeight: Float, gap: Float): WidgetPlacement {
        fun cells(size: Int, cell: Float, max: Int) = ceil((size + gap) / (cell + gap)).toInt().coerceIn(1, max)

        val width = info.targetCellWidth.takeIf { it > 0 }?.coerceAtMost(WidgetGrid.COLUMNS)
            ?: cells(info.minWidth, cellWidth, WidgetGrid.COLUMNS)
        val height = info.targetCellHeight.takeIf { it > 0 }?.coerceAtMost(WidgetGrid.ROWS)
            ?: cells(info.minHeight, cellHeight, WidgetGrid.ROWS)
        val horizontal = info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL != 0
        val vertical = info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL != 0

        fun minimum(resizable: Boolean, size: Int, initial: Int, cell: Float, max: Int) = when {
            !resizable -> initial
            size > 0 -> cells(size, cell, max).coerceAtMost(initial)
            else -> initial
        }

        fun maximum(resizable: Boolean, size: Int, initial: Int, cell: Float, max: Int) = when {
            !resizable -> initial
            size > 0 -> cells(size, cell, max).coerceAtLeast(initial)
            else -> max
        }
        return WidgetPlacement(
            id = id,
            x = 0,
            y = 0,
            w = width,
            h = height,
            minW = minimum(horizontal, info.minResizeWidth, width, cellWidth, WidgetGrid.COLUMNS),
            minH = minimum(vertical, info.minResizeHeight, height, cellHeight, WidgetGrid.ROWS),
            maxW = maximum(horizontal, info.maxResizeWidth, width, cellWidth, WidgetGrid.COLUMNS),
            maxH = maximum(vertical, info.maxResizeHeight, height, cellHeight, WidgetGrid.ROWS),
            appWidgetId = appWidgetId,
            provider = info.provider.flattenToString(),
        )
    }

    private companion object {
        const val HOST_ID = 0x464C
    }
}
