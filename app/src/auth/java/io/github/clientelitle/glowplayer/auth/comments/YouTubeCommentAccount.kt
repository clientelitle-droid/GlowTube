package io.github.clientelitle.glowplayer.auth.comments

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.clientelitle.glowplayer.auth.account.YouTubeAccounts
import io.github.clientelitle.glowplayer.auth.session.SessionState
import io.github.clientelitle.glowplayer.data.model.Comment
import io.github.clientelitle.glowplayer.di.ApplicationScope
import io.github.clientelitle.glowplayer.ui.components.shared.CommentAccount
import io.github.clientelitle.glowplayer.ui.components.shared.CommentComposerEvents
import io.github.clientelitle.glowplayer.ui.components.shared.CommentComposerTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.glowplayer.SharingStarted
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.map
import kotlinx.coroutines.glowplayer.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/** Comment likes, replies and new comments as the signed-in YouTube account. */
@Singleton
class YouTubeCommentAccount
    @Inject
    constructor(
        accounts: YouTubeAccounts,
        private val comments: YouTubeComments,
        @ApplicationScope scope: CoroutineScope,
    ) : CommentAccount {
        override val canComment: StateGlowPlayer<Boolean> =
            accounts.state
                .map { it is SessionState.Active }
                .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), accounts.state.value is SessionState.Active)

        override suspend fun setLiked(
            comment: Comment,
            liked: Boolean,
        ): Boolean {
            val action = (if (liked) comment.likeAction else comment.unlikeAction) ?: return false
            return comments.perform(action)
        }

        override suspend fun perform(action: String): Boolean = comments.perform(action)

        @Composable
        override fun Composer(
            target: CommentComposerTarget,
            events: CommentComposerEvents,
            modifier: Modifier,
        ) = CommentComposer(target, events, modifier)

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
