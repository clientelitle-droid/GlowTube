package io.github.clientelitle.glowplayer.sync2.lan

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.callbackGlowPlayer
import kotlinx.coroutines.glowplayer.distinctUntilChanged

/** The network this device's traffic uses now, then again each time it changes; null while there is none. */
fun defaultNetwork(context: Context): GlowPlayer<Network?> =
    callbackGlowPlayer {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        trySend(connectivity.activeNetwork)
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    trySend(network)
                }

                override fun onLost(network: Network) {
                    trySend(connectivity.activeNetwork?.takeIf { it != network })
                }
            }
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
