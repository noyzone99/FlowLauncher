package dev.noyzone99.flowlauncher.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.noyzone99.flowlauncher.data.AppInfo
import dev.noyzone99.flowlauncher.domain.model.AppShortcut
import dev.noyzone99.flowlauncher.domain.model.Folder
import dev.noyzone99.flowlauncher.domain.model.LauncherNode
import dev.noyzone99.flowlauncher.ui.theme.LocalThemedIcons

/** Mask shared by apps and folders. */
val IconShape = RoundedCornerShape(percent = 34)

@Composable
fun AppIcon(app: AppInfo, size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size)) {
        val themed = app.icon.monochrome.takeIf { LocalThemedIcons.current }
        if (themed != null) {
            Image(
                bitmap = themed,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(IconShape).background(MaterialTheme.colorScheme.primaryContainer),
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                filterQuality = FilterQuality.Medium,
            )
        } else {
            Image(
                bitmap = app.icon.color,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(IconShape),
                filterQuality = FilterQuality.Medium,
            )
        }
        if (app.otherProfile) {
            Icon(
                Icons.Rounded.Work,
                contentDescription = null,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(2.dp, 2.dp)
                    .size(size * 0.36f)
                    .background(MaterialTheme.colorScheme.primary, CircleShape)
                    .padding(size * 0.07f),
                tint = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

/** Plate with a preview of the first four elements. */
@Composable
fun FolderIcon(folder: Folder, size: Dp, modifier: Modifier = Modifier, container: Color = MaterialTheme.colorScheme.secondaryContainer) {
    val catalog = LocalCatalog.current
    Box(modifier.size(size).clip(IconShape).background(container)) {
        val mini = size * 0.32f
        val gap = size * 0.07f
        val inset = (size - mini * 2 - gap) / 2
        folder.children.take(4).forEachIndexed { index, child ->
            val position = Modifier.offset(inset + (mini + gap) * (index % 2), inset + (mini + gap) * (index / 2))
            when (child) {
                is AppShortcut -> catalog[child.app]?.let { AppIcon(it, mini, position) }
                is Folder -> Box(
                    position.size(mini).clip(IconShape)
                        .background(MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.24f)),
                )
            }
        }
    }
}

@Composable
fun NodeIcon(node: LauncherNode, size: Dp, modifier: Modifier = Modifier) {
    when (node) {
        is AppShortcut -> LocalCatalog.current[node.app]?.let { AppIcon(it, size, modifier) } ?: Box(modifier.size(size))
        is Folder -> FolderIcon(node, size, modifier)
    }
}

@Composable
fun LauncherNode.label(): String = when (this) {
    is AppShortcut -> LocalCatalog.current[app]?.label.orEmpty()
    is Folder -> name
}

/** Icon with its name, in the proportions shared by Home, folders and editors. */
@Composable
fun NodeItem(
    node: LauncherNode,
    iconSize: Dp,
    labelHeight: Dp,
    labelColor: Color,
    modifier: Modifier = Modifier,
    labelShadow: Color = Color.Transparent,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        NodeIcon(node, iconSize)
        ItemLabel(node.label(), labelColor, Modifier.padding(top = 6.dp).height(labelHeight).fillMaxWidth(), labelShadow)
    }
}

@Composable
fun ItemLabel(text: String, color: Color, modifier: Modifier = Modifier, shadow: Color = Color.Transparent) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelMedium.withShadow(shadow),
    )
}

fun TextStyle.withShadow(color: Color): TextStyle =
    if (color == Color.Transparent) this else copy(shadow = Shadow(color, blurRadius = 8f))
