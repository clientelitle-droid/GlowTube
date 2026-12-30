package io.github.clientelitle.glowplayer.ui.components.shared

import androidx.annotation.StringRes
import io.github.clientelitle.glowplayer.R
import io.github.clientelitle.glowplayer.data.music.artwork.ArtworkSource

@StringRes
fun artworkSourceLabel(source: ArtworkSource): Int =
    when (source) {
        ArtworkSource.APPLE_MUSIC -> R.string.player_appearance_animated_artwork_source_apple
        ArtworkSource.SPOTIFY_CANVAS -> R.string.player_appearance_animated_artwork_source_canvas
        ArtworkSource.MUSIC_VIDEO -> R.string.player_appearance_animated_artwork_source_music_video
    }

@StringRes
fun artworkSourceDescription(source: ArtworkSource): Int =
    when (source) {
        ArtworkSource.APPLE_MUSIC -> R.string.player_appearance_animated_artwork_source_apple_desc
        ArtworkSource.SPOTIFY_CANVAS -> R.string.player_appearance_animated_artwork_source_canvas_desc
        ArtworkSource.MUSIC_VIDEO -> R.string.player_appearance_animated_artwork_source_music_video_desc
    }
