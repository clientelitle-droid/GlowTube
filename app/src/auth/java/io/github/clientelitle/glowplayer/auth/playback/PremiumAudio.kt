package io.github.clientelitle.glowplayer.auth.playback

import android.os.SystemClock
import android.util.Log
import io.github.clientelitle.glowplayer.auth.account.AccountSettings
import io.github.clientelitle.glowplayer.auth.account.PremiumPlan
import io.github.clientelitle.glowplayer.auth.account.SignedResult
import io.github.clientelitle.glowplayer.auth.account.YouTubeAccounts
import io.github.clientelitle.glowplayer.auth.account.accountDigest
import io.github.clientelitle.glowplayer.auth.account.accountKey
import io.github.clientelitle.glowplayer.auth.signing.CallPurpose
import io.github.clientelitle.glowplayer.data.account.AccountAnswer
import io.github.clientelitle.glowplayer.data.account.AccountAudio
import io.github.clientelitle.glowplayer.innertube.YouTube
import io.github.clientelitle.glowplayer.innertube.models.YouTubeClient
import io.github.clientelitle.glowplayer.innertube.models.response.PlayerResponse
import io.github.clientelitle.glowplayer.player.stream.AccountStreamLane
import io.github.clientelitle.glowplayer.player.stream.InnerTubeVideoStreamExtractor.VideoExtractionResult
import io.github.clientelitle.glowplayer.player.stream.Solver
import io.github.clientelitle.glowplayer.player.stream.StreamUrlSolver
import io.github.clientelitle.glowplayer.player.stream.TizenDecodePlan
import io.github.clientelitle.glowplayer.utils.cipher.CipherDeobfuscator
import kotlinx.coroutines.glowplayer.GlowPlayer
import kotlinx.coroutines.glowplayer.first
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A song's 256 kbps streams for an account with Premium, from YouTube Music's web player asked as that account. The urls
 * are solved on this device only: nothing from a signed answer goes to the remote decoder.
 */
@Singleton
class PremiumAudio
    @Inject
    constructor(
        private val accounts: YouTubeAccounts,
        private val plan: PremiumPlan,
        private val settings: AccountSettings,
        private val depthCheck: StreamDepthCheck,
    ) : AccountAudio {
        override fun isReady(): Boolean = plan.isPremium()

        override fun session(): Any? = accounts.current?.accountKey

        override val wantsFreshSongs: GlowPlayer<Boolean> get() = plan.wantsFreshSongs

        override suspend fun onSongsRefreshed() = settings.setSongsRefreshed()

        /**
         * Whether the host wants a token goes with the account, not the song, so one check stands for the next songs too. It
         * is kept across restarts, as a first song is waited for and the check can take longer than today's streams.
         */
        private suspend fun hasPassed(account: String): Boolean =
            StreamCheck.decode(settings.streamCheck.first())?.standsFor(account, System.currentTimeMillis()) == true

        override suspend fun streams(
            videoId: String,
            doubted: Boolean,
        ): AccountAnswer {
            val startedAt = SystemClock.elapsedRealtime()
            val timestamp = CipherDeobfuscator.ensureSignatureTimestamp() ?: return AccountAnswer.Failed(refused = false)
            val client = YouTube.currentWebClient(YouTubeClient.WEB_REMIX)
            val body =
                when (
                    val answer =
                        accounts.call(
                            "player",
                            fields(videoId, timestamp),
                            CallPurpose.PREMIUM_AUDIO,
                            client,
                            YouTubeAccounts.MUSIC_HOST,
                        )
                ) {
                    is SignedResult.Ok -> answer.body
                    is SignedResult.Failed -> return AccountAnswer.Failed(refused = false)
                    is SignedResult.Expired, SignedResult.NotSigned -> return AccountAnswer.NothingBetter
                }
            val response = parsePlayer(body) ?: return AccountAnswer.Failed(refused = false)
            if (response.playabilityStatus.status != "OK") return AccountAnswer.NothingBetter
            val offered = response.streamingData?.adaptiveFormats.orEmpty()
            val hasBetter = offered.any { it.itag in AccountStreamLane.ACCOUNT_ITAGS }
            plan.onAnswer(hasBetter)
            if (!hasBetter) return AccountAnswer.NothingBetter
            val answeredAt = SystemClock.elapsedRealtime()

            val playable = StreamUrlSolver.playable(videoId, offered, LOCAL_ONLY, "account")
            val best =
                playable.filter { it.itag in AccountStreamLane.ACCOUNT_ITAGS }.maxByOrNull { it.bitrate }
                    ?: return AccountAnswer.Failed(refused = false)
            val solvedAt = SystemClock.elapsedRealtime()
            val account = accounts.current?.accountKey?.let(::accountDigest) ?: return AccountAnswer.NothingBetter
            val passed = !doubted && hasPassed(account)
            val plays = if (passed) true else depthCheck.plays(best, client.userAgent)
            if (plays == true && !passed) settings.setStreamCheck(StreamCheck(account, System.currentTimeMillis()).encode())
            Log.i(
                TAG,
                "$videoId: ${playable.size}/${offered.size} formats, itags ${playable.filter {
                    it.isAudio
                }.map { it.itag }}, past the first " +
                    "minute: $plays; answer ${answeredAt - startedAt} ms, solve ${solvedAt - answeredAt} ms, " +
                    "check ${SystemClock.elapsedRealtime() - solvedAt} ms",
            )
            if (plays != true) return AccountAnswer.Failed(refused = plays == false)
            return AccountAnswer.Streams(
                VideoExtractionResult(
                    videoFormats = playable.filter { !it.isAudio && it.height != null && it.width != null },
                    audioFormats = playable.filter { it.isAudio },
                    playerResponse = response,
                    usedClient = client,
                    sabrInfo = null,
                ),
            )
        }

        internal companion object {
            private const val TAG = "PremiumAudio"
            private val LOCAL_ONLY = TizenDecodePlan(listOf(Solver.LOCAL), remotePlayerId = null)
            private val PlayerJson =
                Json {
                    ignoreUnknownKeys = true
                    explicitNulls = false
                }

            fun parsePlayer(body: JsonObject): PlayerResponse? =
                runCatching { PlayerJson.decodeFromJsonElement(PlayerResponse.serializer(), body) }.getOrNull()

            fun fields(
                videoId: String,
                signatureTimestamp: Int,
            ): JsonObject =
                buildJsonObject {
                    put("videoId", videoId)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                    putJsonObject("playbackContext") {
                        putJsonObject("contentPlaybackContext") { put("signatureTimestamp", signatureTimestamp) }
                    }
                }
        }
    }
