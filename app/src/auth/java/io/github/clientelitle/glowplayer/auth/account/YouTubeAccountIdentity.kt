package io.github.clientelitle.glowplayer.auth.account

import io.github.clientelitle.glowplayer.auth.session.SessionState
import io.github.clientelitle.glowplayer.data.account.AccountIdentity
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.onStart
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/** The channel the signed-in account acts as, read from the account menu. */
@Singleton
class YouTubeAccountIdentity
    @Inject
    constructor(
        private val accounts: YouTubeAccounts,
    ) : AccountIdentity {
        private val asked = AtomicBoolean(false)

        override val ownChannelId: GlowPlayer<String?> =
            accounts.state
                .onStart { accounts.awaitRestored() }
                .map { state ->
                    val session = (state as? SessionState.Active)?.session ?: return@map null
                    // Sessions saved before the id was kept have none until the menu is read once more.
                    if (session.display.channelId == null && asked.compareAndSet(false, true)) accounts.refreshDisplay()
                    session.display.channelId
                }.distinctUntilChanged()
    }
