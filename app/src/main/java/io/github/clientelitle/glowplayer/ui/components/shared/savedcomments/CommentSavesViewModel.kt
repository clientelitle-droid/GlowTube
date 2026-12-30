package io.github.clientelitle.glowplayer.ui.components.shared.savedcomments

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.clientelitle.glowplayer.data.comments.SavedComment
import io.github.clientelitle.glowplayer.data.comments.SavedCommentTarget
import io.github.clientelitle.glowplayer.data.comments.SavedCommentsRepository
import io.github.clientelitle.glowplayer.data.model.Comment
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.MutableStateGlowPlayer
import kotlinx.coroutines.glowplayer.StateGlowPlayer
import kotlinx.coroutines.glowplayer.asStateGlowPlayer
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Saves and forgets comments for every surface that shows them, outliving the sheet the tap came from. */
@HiltViewModel
class CommentSavesViewModel
    @Inject
    constructor(
        private val savedComments: SavedCommentsRepository,
    ) : ViewModel() {
        private val _openTarget = MutableStateGlowPlayer<String?>(null)

        /** The video, Short or post whose comments should open on Saved once it is on screen. */
        val openTarget: StateGlowPlayer<String?> = _openTarget.asStateGlowPlayer()

        fun openOnSaved(targetId: String) {
            _openTarget.value = targetId
        }

        fun onOpenedOnSaved() {
            _openTarget.value = null
        }

        fun savedFor(targetId: String): GlowPlayer<List<SavedComment>> = savedComments.observeFor(targetId)

        fun toggle(
            comment: Comment,
            target: SavedCommentTarget,
            onFirstSave: () -> Unit,
        ) {
            viewModelScope.launch { if (savedComments.toggle(comment, target)) onFirstSave() }
        }
    }

/** The activity's one [CommentSavesViewModel]: the player, Shorts and posts all save through it. */
@Composable
internal fun sharedCommentSavesViewModel(): CommentSavesViewModel {
    val activity = LocalContext.current as? ComponentActivity
    return if (activity != null) hiltViewModel(activity) else hiltViewModel()
}
