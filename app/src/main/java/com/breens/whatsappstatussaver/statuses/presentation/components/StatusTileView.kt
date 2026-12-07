package com.breens.whatsappstatussaver.statuses.presentation.components

import android.text.format.DateUtils
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.media.VideoDurations
import com.breens.whatsappstatussaver.statuses.presentation.StatusTile
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.image.JengaImage
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme

private val TileShape = RoundedCornerShape(14.dp)
private val PillScrim = Color.Black.copy(alpha = 0.62f)

/**
 * A status in the grid (spec 2.1 R3): thumbnail, a NEW badge until opened, a tick once saved
 * (or while selected), and the length of a video. TalkBack reads one summary, e.g.
 * "Photo, 12 minutes ago, saved".
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StatusTileView(
    tile: StatusTile,
    selecting: Boolean,
    selected: Boolean,
    now: Long,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = tile.item
    val context = LocalContext.current
    val duration by produceState<Long?>(null, item.uri, item.lastModified) {
        if (item.isVideo) value = VideoDurations.durationMs(context, item.uri, item.lastModified)
    }

    val ago = DateUtils.getRelativeTimeSpanString(item.lastModified, now, DateUtils.MINUTE_IN_MILLIS).toString()
    var description = stringResource(if (item.isVideo) R.string.tile_video else R.string.tile_photo, ago)
    if (tile.isSaved) description = stringResource(R.string.tile_saved, description)
    if (tile.isNew) description = stringResource(R.string.tile_new, description)

    val brand = JengaTheme.colors.brand
    Box(
        modifier = modifier
            .aspectRatio(0.76f)
            .clip(TileShape)
            .then(if (selected) Modifier.border(3.dp, brand, TileShape) else Modifier)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .clearAndSetSemantics {
                contentDescription = description
                role = if (selecting) Role.Checkbox else Role.Button
                if (selecting) this.selected = selected
            },
    ) {
        // Video frames come from Coil's VideoFrameDecoder, registered on the app's ImageLoader.
        JengaImage(
            url = item.uri.toString(),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            shape = TileShape,
            placeholderColor = JengaTheme.colors.surfaceVariant,
        )

        if (tile.isNew && !selecting) {
            Pill(
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                background = brand,
            ) {
                JengaText(
                    text = stringResource(R.string.statuses_new_badge),
                    color = JengaTheme.colors.onBrand,
                    style = JengaTheme.typography.caption.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                )
            }
        }

        if (selected || (tile.isSaved && !selecting)) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (selected) brand else Color.Black.copy(alpha = 0.45f))
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                JengaIcon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = if (selected) JengaTheme.colors.onBrand else Color.White,
                    size = 14.dp,
                )
            }
        }

        if (item.isVideo) {
            Pill(modifier = Modifier.align(Alignment.BottomStart).padding(6.dp), background = PillScrim) {
                JengaIcon(Icons.Rounded.PlayArrow, contentDescription = null, tint = Color.White, size = 12.dp)
                duration?.let {
                    JengaText(
                        text = VideoDurations.format(it),
                        color = Color.White,
                        style = JengaTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun Pill(modifier: Modifier, background: Color, content: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}
