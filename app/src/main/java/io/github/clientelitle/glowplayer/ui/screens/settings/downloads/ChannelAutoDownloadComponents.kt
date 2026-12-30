package io.github.clientelitle.glowplayer.ui.screens.settings.downloads

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.local.ChannelSubscription
import io.github.clientelitle.glowplayer.data.video.DownloadBatchQuality
import io.github.clientelitle.glowplayer.ui.components.shared.ChannelAvatarImage
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerChoice
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerChoiceDialog
import io.github.clientelitle.glowplayer.ui.components.shared.GlowPlayerSwitchRow

private val AvatarSize = 40.dp

@StringRes
internal fun downloadBatchQualityLabel(quality: DownloadBatchQuality): Int =
    when (quality) {
        DownloadBatchQuality.SAME_AS_DOWNLOADS -> R.string.channel_auto_download_quality_same
        DownloadBatchQuality.BEST -> R.string.download_quality_best
        DownloadBatchQuality.Q_2160P -> R.string.quality_2160p_4k
        DownloadBatchQuality.Q_1440P -> R.string.quality_1440p_qhd
        DownloadBatchQuality.Q_1080P -> R.string.quality_1080p_full_hd
        DownloadBatchQuality.Q_720P -> R.string.quality_720p_hd
        DownloadBatchQuality.Q_480P -> R.string.quality_480p
        DownloadBatchQuality.AUDIO_ONLY -> R.string.ui_audio_only
    }

@Composable
internal fun ChannelAutoDownloadQualityDialog(
    selected: DownloadBatchQuality,
    onSelect: (DownloadBatchQuality) -> Unit,
    onDismiss: () -> Unit,
) {
    GlowPlayerChoiceDialog(
        title = stringResource(R.string.channel_auto_download_quality),
        options = DownloadBatchQuality.entries.map { GlowPlayerChoice(it, stringResource(downloadBatchQualityLabel(it))) },
        selected = selected,
        onSelect = onSelect,
        onDismiss = onDismiss,
    )
}

/** One subscription in the channel list, switched on when its new uploads download. */
@Composable
internal fun ChannelAutoDownloadRow(
    channel: ChannelSubscription,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    shape: Shape,
) {
    GlowPlayerSwitchRow(
        title = channel.channelName,
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        shape = shape,
        leadingContent = {
            ChannelAvatarImage(
                url = channel.channelThumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(AvatarSize)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        },
    )
}
