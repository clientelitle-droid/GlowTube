package io.github.clientelitle.glowplayer.di

import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.clientelitle.glowplayer.data.account.AccountActions
import io.github.clientelitle.glowplayer.data.account.AccountAudio
import io.github.clientelitle.glowplayer.data.account.AccountFeeds
import io.github.clientelitle.glowplayer.data.account.AccountIdentity
import io.github.clientelitle.glowplayer.data.account.AccountInbox
import io.github.clientelitle.glowplayer.data.account.AccountLibrary
import io.github.clientelitle.glowplayer.data.account.AccountPlaylists
import io.github.clientelitle.glowplayer.data.account.AccountSync
import io.github.clientelitle.glowplayer.data.account.AccountWatch
import io.github.clientelitle.glowplayer.innertube.RequestSigner
import io.github.clientelitle.glowplayer.ui.components.profiles.AccountPrompts
import io.github.clientelitle.glowplayer.ui.components.profiles.ProfileSheetEntry
import io.github.clientelitle.glowplayer.ui.components.shared.CommentAccount
import io.github.clientelitle.glowplayer.ui.components.videoplayer.sheet.LiveChatAccount

/** Hooks a build with sign-in fills. Every other build binds none of them, and each caller treats that as absent. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AccountSeamsModule {
    @BindsOptionalOf
    abstract fun requestSigner(): RequestSigner

    @BindsOptionalOf
    abstract fun profileSheetEntry(): ProfileSheetEntry

    @BindsOptionalOf
    abstract fun accountFeeds(): AccountFeeds

    @BindsOptionalOf
    abstract fun accountActions(): AccountActions

    @BindsOptionalOf
    abstract fun accountLibrary(): AccountLibrary

    @BindsOptionalOf
    abstract fun accountAudio(): AccountAudio

    @BindsOptionalOf
    abstract fun accountInbox(): AccountInbox

    @BindsOptionalOf
    abstract fun accountPlaylists(): AccountPlaylists

    @BindsOptionalOf
    abstract fun commentAccount(): CommentAccount

    @BindsOptionalOf
    abstract fun liveChatAccount(): LiveChatAccount

    @BindsOptionalOf
    abstract fun accountIdentity(): AccountIdentity

    @BindsOptionalOf
    abstract fun accountSync(): AccountSync

    @BindsOptionalOf
    abstract fun accountPrompts(): AccountPrompts

    @BindsOptionalOf
    abstract fun accountWatch(): AccountWatch
}
