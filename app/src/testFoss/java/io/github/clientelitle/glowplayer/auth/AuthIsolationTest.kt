package io.github.clientelitle.glowplayer.auth

import io.github.clientelitle.glowplayer.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class AuthIsolationTest {
    @Test
    fun `the foss build carries no sign-in code`() {
        for (name in listOf(
            "io.github.clientelitle.glowplayer.auth.session.SessionManager",
            "io.github.clientelitle.glowplayer.auth.store.KeystoreSessionStore",
            "io.github.clientelitle.glowplayer.auth.account.YouTubeAccounts",
        )) {
            assertThrows(name, ClassNotFoundException::class.java) { Class.forName(name) }
        }
    }

    @Test
    fun `the foss build is not the auth build`() {
        assertEquals("foss", BuildConfig.FLAVOR)
    }
}
