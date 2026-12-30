package io.github.clientelitle.glowplayer.auth.comments

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.auth.account.YouTubeAccounts
import io.github.clientelitle.glowplayer.auth.session.SessionState
import io.github.clientelitle.glowplayer.data.model.Comment
import io.github.clientelitle.glowplayer.data.model.CommentEditText
import io.github.clientelitle.glowplayer.data.model.CommentMenuAction
import io.github.clientelitle.glowplayer.data.model.CommentMenuKind
import io.github.clientelitle.glowplayer.ui.components.shared.CommentComposerEvents
import io.github.clientelitle.glowplayer.ui.components.shared.CommentComposerTarget
import io.github.clientelitle.glowplayer.ui.components.shared.CommentText
import io.github.clientelitle.glowplayer.ui.components.shared.PostedComment
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PostState {
    IDLE,
    POSTING,
    POSTED,
    FAILED,
}

@HiltViewModel
class CommentComposerViewModel
    @Inject
    constructor(
        private val comments: YouTubeComments,
        private val drafts: CommentDrafts,
        accounts: YouTubeAccounts,
    ) : ViewModel() {
        val avatarUrl: StateGlowPlayer<String?> =
            accounts.state
                .map { (it as? SessionState.Active)?.session?.display?.avatarUrl }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        private val _state = MutableStateGlowPlayer(PostState.IDLE)
        val state: StateGlowPlayer<PostState> = _state.asStateGlowPlayer()

        fun draft(target: CommentComposerTarget): String = drafts[target.key] ?: target.edit?.text.orEmpty()

        fun saveDraft(
            target: CommentComposerTarget,
            text: String,
        ) {
            drafts[target.key] = if (text == target.edit?.text) "" else text
        }

        /**
         * Sends [text] as a comment on the target's video, a reply or an edit. [onSent] clears the field; the list shows
         * what was written at once when YouTube's answer carries it.
         */
        fun send(
            target: CommentComposerTarget,
            text: String,
            events: CommentComposerEvents,
            onSent: () -> Unit,
        ) {
            val written = text.trim()
            if (_state.value == PostState.POSTING || written.isEmpty()) return
            _state.value = PostState.POSTING
            viewModelScope.launch {
                val sent = send(target, written)
                val comment = sent?.comment
                val editing = target.editing
                when {
                    sent == null -> Unit
                    editing != null -> events.onEdited(editing, CommentText(comment?.text ?: written, comment?.richText))
                    comment != null -> events.onPosted(PostedComment(target.videoId, target.replyTo?.threadId, comment))
                }
                _state.value =
                    when {
                        sent == null -> PostState.FAILED
                        editing == null && comment == null -> PostState.POSTED
                        else -> PostState.IDLE
                    }
                if (sent != null) {
                    drafts[target.key] = ""
                    onSent()
                }
            }
        }

        private suspend fun send(
            target: CommentComposerTarget,
            text: String,
        ): YouTubeComments.Sent? {
            val edit = target.editAction
            val replyParams = target.replyTo?.replyParams
            return when {
                edit != null -> comments.edit(target.videoId, edit.action, text, isReply = edit.edit?.isReply == true)
                replyParams != null -> comments.reply(target.videoId, replyParams, text)
                else -> comments.comment(target.videoId, text)
            }
        }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }

/** A reply's id is its thread's and its own, joined by a dot. */
private val Comment.threadId: String get() = id.substringBefore('.')

internal val CommentComposerTarget.editAction: CommentMenuAction?
    get() = editing?.menuActions?.firstOrNull { it.kind == CommentMenuKind.EDIT }

internal val CommentComposerTarget.edit: CommentEditText? get() = editAction?.edit

/** What a draft is for: the video itself, one reply, or one edit. */
internal val CommentComposerTarget.key: String
    get() =
        when {
            editing != null -> "$videoId/edit/${editing.id}"
            replyTo != null -> "$videoId/reply/${replyTo.id}"
            else -> videoId
        }
