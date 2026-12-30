package io.github.clientelitle.glowplayer.data.account

/** Keeps what GlowPlayer holds in step with the signed-in account while the app is in use. Every other build binds none. */
interface AccountSync {
    /** Called once as the app starts; the work itself runs later, off the main thread. */
    fun install()
}
