package io.github.clientelitle.glowplayer.data.localmedia

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PathFolderTest {
    @Test
    fun `a song's folder is its own path, named by its last part`() {
        assertThat(pathFolder("/storage/emulated/0/Music/GlowPlayer/")).isEqualTo(PathFolder("/storage/emulated/0/Music/GlowPlayer", "GlowPlayer"))
    }

    @Test
    fun `a playlist's folder inside GlowPlayer is its own folder`() {
        val folder = pathFolder("/storage/emulated/0/Download/GlowPlayer/Road Trip/")

        assertThat(folder.name).isEqualTo("Road Trip")
        assertThat(folder.id).isNotEqualTo(pathFolder("/storage/emulated/0/Download/GlowPlayer/").id)
    }

    @Test
    fun `two folders with one name stay apart`() {
        assertThat(pathFolder("/storage/emulated/0/Music/GlowPlayer/").id).isNotEqualTo(pathFolder("/storage/emulated/0/Download/GlowPlayer/").id)
    }

    @Test
    fun `a song with no path has no folder name`() {
        assertThat(pathFolder("")).isEqualTo(PathFolder("", ""))
    }
}
