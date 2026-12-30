package io.github.clientelitle.glowplayer.auth.livechat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.auth.account.YouTubeAccounts
import io.github.clientelitle.glowplayer.auth.session.SessionState
import kotlinx.coroutines.Job
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.update
import kotlinx.coroutines.launch
import javax.inject.Inject

internal data class LiveChatInputState(
    val access: ChatAccess? = null,
    val sending: Boolean = false,
    /** The last message was refused; [refusal] is YouTube's reason when it gave one. */
    val refused: Boolean = false,
    val refusal: String? = null,
)

@HiltViewModel
class LiveChatInputViewModel
    @Inject
    constructor(
        private val accounts: YouTubeAccounts,
        private val sender: LiveChatSender,
    ) : ViewModel() {
        private val input = MutableStateGlowPlayer(LiveChatInputState())
        internal val state: StateGlowPlayer<LiveChatInputState> = input.asStateGlowPlayer()

        private var openedFor: String? = null
        private var opening: Job? = null

        fun open(videoId: String) {
            if (openedFor == videoId) return
            openedFor = videoId
            opening?.cancel()
            input.value = LiveChatInputState()
            if (accounts.state.value !is SessionState.Active) return
            opening =
                viewModelScope.launch {
                    val access = sender.access(videoId)
                    // Asked again the next time the chat opens.
                    if (access == null) openedFor = null
                    input.update { it.copy(access = access) }
                }
        }

        /** Sends [text]; the chat shows it as it shows everyone's, a moment later. [onSent] clears the field. */
        fun send(
            text: String,
            onSent: () -> Unit,
        ) {
            val access = input.value.access as? ChatAccess.Open ?: return
            val message = text.trim()
            if (input.value.sending || message.isEmpty()) return
            input.update { it.copy(sending = true, refused = false, refusal = null) }
            viewModelScope.launch {
                val result = sender.send(access, message)
                input.update {
                    it.copy(sending = false, refused = result is ChatSend.Refused, refusal = (result as? ChatSend.Refused)?.reason)
                }
                if (result == ChatSend.Sent) onSent()
            }
        }
    }
