package io.github.clientelitle.glowplayer.auth.di

import android.content.Context
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.clientelitle.glowplayer.auth.account.AuthRequestSigner
import io.github.clientelitle.glowplayer.auth.account.YouTubeAccountIdentity
import io.github.clientelitle.glowplayer.auth.comments.YouTubeCommentAccount
import io.github.clientelitle.glowplayer.auth.feed.YouTubeAccountFeeds
import io.github.clientelitle.glowplayer.auth.history.WatchProgressSync
import io.github.clientelitle.glowplayer.auth.inbox.YouTubeInbox
import io.github.clientelitle.glowplayer.auth.library.YouTubeLibrary
import io.github.clientelitle.glowplayer.auth.livechat.YouTubeLiveChatAccount
import io.github.clientelitle.glowplayer.auth.playback.PremiumAudio
import io.github.clientelitle.glowplayer.auth.playlists.YouTubePlaylistEditor
import io.github.clientelitle.glowplayer.auth.session.SessionManager
import io.github.clientelitle.glowplayer.auth.store.KeystoreSessionStore
import io.github.clientelitle.glowplayer.auth.sync.YouTubeAccountActions
import io.github.clientelitle.glowplayer.auth.sync.YouTubeAccountSync
import io.github.clientelitle.glowplayer.auth.ui.YouTubeAccountPrompts
import io.github.clientelitle.glowplayer.auth.ui.YouTubeProfileEntry
import io.github.clientelitle.glowplayer.data.account.AccountActions
import io.github.clientelitle.glowplayer.data.account.AccountAudio
import io.github.clientelitle.glowplayer.data.account.AccountFeeds
import io.github.clientelitle.glowplayer.data.account.AccountIdentity
import io.github.clientelitle.glowplayer.data.account.AccountInbox
import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.account.AccountPlaylists
import io.github.clientelitle.glowplayer.data.account.AccountSync
import io.github.clientelitle.glowplayer.data.account.AccountWatch
import io.github.clientelitle.glowplayer.data.profile.ActiveProfile
import io.github.clientelitle.glowplayer.data.profile.ProfileFiles
import io.github.clientelitle.glowplayer.innertube.RequestSigner
import io.github.clientelitle.glowplayer.ui.components.profiles.AccountPrompts
import io.github.clientelitle.glowplayer.ui.components.profiles.ProfileSheetEntry
import io.github.clientelitle.glowplayer.ui.components.shared.CommentAccount
import io.github.clientelitle.glowplayer.ui.components.videoplayer.sheet.LiveChatAccount
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AuthModule {
    @Binds
    abstract fun requestSigner(signer: AuthRequestSigner): RequestSigner

    @Binds
    abstract fun profileSheetEntry(entry: YouTubeProfileEntry): ProfileSheetEntry

    @Binds
    abstract fun accountFeeds(feeds: YouTubeAccountFeeds): AccountFeeds

    @Binds
    abstract fun accountActions(actions: YouTubeAccountActions): AccountActions

    @Binds
    abstract fun accountLibrary(library: YouTubeLibrary): AccountLibrary

    @Binds
    abstract fun accountAudio(audio: PremiumAudio): AccountAudio

    @Binds
    abstract fun accountInbox(inbox: YouTubeInbox): AccountInbox

    @Binds
    abstract fun accountPlaylists(editor: YouTubePlaylistEditor): AccountPlaylists

    @Binds
    abstract fun commentAccount(account: YouTubeCommentAccount): CommentAccount

    @Binds
    abstract fun liveChatAccount(account: YouTubeLiveChatAccount): LiveChatAccount

    companion object {
        /** One session per GlowPlayer profile, in that profile's never-backed-up folder, under a key only it uses. */
        @Provides
        @Singleton
        fun sessionManager(
            @ApplicationContext context: Context,
        ): SessionManager {
            val profile = ActiveProfile.get(context).id
            val store = KeystoreSessionStore(File(ProfileFiles.noBackupRoot(context), "youtube_session.bin"), "glowplayer_yt_session_v1_$profile")
            return SessionManager(store, epochSeconds = { System.currentTimeMillis() / 1000 })
        }
    }

    @Binds
    abstract fun accountIdentity(identity: YouTubeAccountIdentity): AccountIdentity

    @Binds
    abstract fun accountSync(sync: YouTubeAccountSync): AccountSync

    @Binds
    abstract fun accountPrompts(prompts: YouTubeAccountPrompts): AccountPrompts

    @Binds
    abstract fun accountWatch(progress: WatchProgressSync): AccountWatch
}
