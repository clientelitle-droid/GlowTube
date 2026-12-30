package io.github.clientelitle.glowplayer.data.video

import io.github.clientelitle.glowplayer.data.localmedia.LocalMediaIds
import io.github.clientelitle.glowplayer.data.model.Video

/** The queue as a playlist can hold it: each video once, without files that exist only on this phone. */
internal fun savableQueue(queue: List<Video>): List<Video> = queue.filterNot { LocalMediaIds.isLocal(it.id) }.distinctBy(Video::id)
