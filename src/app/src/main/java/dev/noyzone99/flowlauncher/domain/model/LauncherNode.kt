package dev.noyzone99.flowlauncher.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Stable identity of a launchable activity: `package/class#userSerial`. Labels are never used as keys. */
@JvmInline
@Serializable
value class AppKey(val value: String) {
    val packageName: String get() = value.substringBefore('/')
    val className: String get() = value.substringAfter('/').substringBeforeLast('#')
    val userSerial: Long get() = value.substringAfterLast('#').toLongOrNull() ?: 0L

    companion object {
        fun of(packageName: String, className: String, userSerial: Long) =
            AppKey("$packageName/$className#$userSerial")
    }
}

/** Element of the Home and Flow trees. The two trees share the type, never the instances. */
@Serializable
sealed interface LauncherNode {
    /** Unique among siblings. */
    val key: String
}

@Serializable
@SerialName("app")
data class AppShortcut(val app: AppKey) : LauncherNode {
    override val key: String get() = "app:${app.value}"
}

@Serializable
@SerialName("folder")
data class Folder(
    val id: String,
    val name: String,
    val children: List<LauncherNode> = emptyList(),
) : LauncherNode {
    override val key: String get() = "folder:$id"
}
