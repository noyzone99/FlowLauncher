package dev.noyzone99.flowlauncher.data

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.MediaStore
import androidx.core.net.toUri
import dev.noyzone99.flowlauncher.R
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.domain.model.MAX_FAVORITES
import java.util.UUID

/** First contents of Home and Flow, built only from the apps that are really installed. */
class SuggestedContent(private val context: Context, private val catalog: Catalog) {
    private val ownApps = catalog.apps.filterNot { it.otherProfile }

    private val dialer = resolve(Intent(Intent.ACTION_DIAL))
    private val messages = resolve(Intent(Intent.ACTION_SENDTO, "smsto:".toUri()))
    private val browser = resolve(Intent(Intent.ACTION_VIEW, "https://example.com".toUri()))
    private val camera = resolve(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
    private val mail = resolve(Intent(Intent.ACTION_SENDTO, "mailto:".toUri()))
    private val maps = resolve(Intent(Intent.ACTION_VIEW, "geo:0,0".toUri()))
    private val alarms = resolve(Intent(AlarmClock.ACTION_SHOW_ALARMS))
    private val search = resolve(Intent(SearchManager.INTENT_ACTION_GLOBAL_SEARCH))

    fun favorites(): List<LauncherNode> {
        val preferred = listOf(dialer, "com.whatsapp", messages, browser, camera, mail, maps, "com.spotify.music",
            "com.google.android.apps.photos", "com.google.android.youtube", "com.android.vending", "com.android.settings")
        return preferred.mapNotNull(::app).distinct().take(MAX_FAVORITES).map { AppShortcut(it.key) }
    }

    fun flow(): List<LauncherNode> {
        val used = mutableSetOf<AppInfo>()
        val groups = listOf(
            Group(R.string.branch_work, ApplicationInfo.CATEGORY_PRODUCTIVITY, "com.microsoft.teams",
                "com.microsoft.office.outlook", "com.Slack", "com.github.android", "com.openai.chatgpt",
                "com.anthropic.claude", "com.google.android.apps.docs", "com.google.android.apps.docs.editors.docs",
                "com.google.android.apps.docs.editors.sheets", "com.microsoft.office.word", "com.microsoft.skydrive"),
            Group(R.string.branch_people, ApplicationInfo.CATEGORY_SOCIAL, "com.whatsapp", "org.telegram.messenger",
                dialer, messages, mail, "com.google.android.contacts", "com.android.contacts",
                "com.instagram.android", "com.facebook.orca"),
            Group(R.string.branch_leisure, ApplicationInfo.CATEGORY_VIDEO, "com.spotify.music",
                "com.google.android.youtube", "com.netflix.mediaclient", "com.google.android.apps.youtube.music",
                "com.google.android.apps.photos", "com.amazon.avod.thirdpartyclient", "com.zhiliaoapp.musically",
                "com.reddit.frontpage"),
            Group(R.string.branch_mobility, ApplicationInfo.CATEGORY_MAPS, maps, "com.waze",
                "com.google.android.apps.walletnfcrel", "com.booking", "com.ubercab", "com.lynxspa.prontotreno",
                "com.google.android.apps.translate"),
            Group(R.string.branch_tools, null, browser, "com.google.android.apps.nbu.files",
                "com.google.android.documentsui", camera, "com.google.android.calculator", "com.android.settings",
                "com.google.android.apps.authenticator2"),
            Group(R.string.branch_daily, ApplicationInfo.CATEGORY_NEWS, "com.google.android.calendar",
                "com.google.android.keep", alarms, "com.amazon.mShop.android.shopping", search,
                "com.google.android.apps.chromecast.app", "com.android.vending"),
        )
        // Known apps first for every group, so a generic category never takes them away.
        val known = groups.map { group ->
            group.packages.mapNotNull(::app).filter(used::add).take(SUGGESTED_APPS)
        }
        return groups.zip(known).mapNotNull { (group, apps) ->
            val extra = ownApps.filter { group.category != null && it.category == group.category && it !in used }
                .take(SUGGESTED_APPS - apps.size)
            used += extra
            val children = (apps + extra).map { AppShortcut(it.key) }
            when (children.size) {
                0 -> null
                1 -> children.single()
                else -> Folder(UUID.randomUUID().toString(), context.getString(group.name), children)
            }
        }
    }

    private companion object {
        /** Apps of a suggested branch: the rest of the room is for the user. */
        const val SUGGESTED_APPS = 6
    }

    private class Group(val name: Int, val category: Int?, vararg val packages: String?)

    private fun app(packageName: String?): AppInfo? = ownApps.firstOrNull { it.key.packageName == packageName }

    private fun resolve(intent: Intent): String? =
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo?.packageName?.takeIf { it != "android" }
}
