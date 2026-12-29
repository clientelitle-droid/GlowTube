package cl.glowtube

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import java.net.URL
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : AppCompatActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var player: MediaController? = null
    private lateinit var prefs: SharedPreferences
    private lateinit var status: TextView
    private lateinit var urlInput: EditText
    private lateinit var titleInput: EditText
    private lateinit var historyList: LinearLayout
    private lateinit var resultsList: LinearLayout
    private lateinit var playerView: PlayerView
    private lateinit var root: LinearLayout
    private val sleepHandler = Handler(Looper.getMainLooper())
    private var sleepTimer: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("glowtube", Context.MODE_PRIVATE)
        buildScreen()
        connectPlayer()
    }

    private fun buildScreen() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 18)
            setBackgroundColor(0xFF171322.toInt())
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.teddy_bear)
            contentDescription = "Osito GlowTube"
        }, LinearLayout.LayoutParams(58, 58))
        header.addView(TextView(this).apply {
            text = "GlowTube"
            textSize = 27f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(12, 0, 0, 0)
        })
        root.addView(header)
        root.addView(TextView(this).apply {
            text = "Tu espacio de vídeo y música"
            textSize = 14f
            setTextColor(0xFFC4B5FD.toInt())
            setPadding(0, 5, 0, 18)
        })

        val search = EditText(this).apply {
            hint = "Buscar vídeos en YouTube"
            setSingleLine(true)
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFAAA2BC.toInt())
            setPadding(14, 12, 14, 12)
            setBackgroundColor(0xFF292238.toInt())
        }
        root.addView(search, matchWidth())
        root.addView(Button(this).apply {
            text = "Buscar vídeos"
            setOnClickListener {
                val q = search.text.toString().trim()
                if (q.isNotEmpty()) performSearch(q) else status.text = "Escribe algo para buscar."
            }
        }, matchWidth())

        playerView = PlayerView(this).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            setBackgroundColor(0xFF080610.toInt())
        }
        root.addView(playerView, LinearLayout.LayoutParams(-1, dp(220)).apply { bottomMargin = 10 })

        resultsList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(resultsList, matchWidth())

        val shorts = Switch(this).apply {
            text = "Mostrar Shorts"
            setTextColor(0xFFFFFFFF.toInt())
            isChecked = prefs.getBoolean("show_shorts", false)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("show_shorts", checked).apply() }
        }
        root.addView(shorts)

        root.addView(TextView(this).apply {
            text = "REPRODUCIR"
            textSize = 12f
            setTextColor(0xFFC4B5FD.toInt())
            setPadding(0, 18, 0, 8)
        })
        titleInput = EditText(this).apply {
            hint = "Nombre del contenido (opcional)"
            setSingleLine(true)
            setTextColor(-1)
            setHintTextColor(0xFFAAA2BC.toInt())
            setBackgroundColor(0xFF292238.toInt())
        }
        root.addView(titleInput, matchWidth())
        urlInput = EditText(this).apply {
            hint = "Enlace directo de audio/vídeo o URL YouTube"
            setSingleLine(true)
            setTextColor(-1)
            setHintTextColor(0xFFAAA2BC.toInt())
            setBackgroundColor(0xFF292238.toInt())
        }
        root.addView(urlInput, matchWidth())
        root.addView(Button(this).apply {
            text = "▶ Reproducir enlace"
            setOnClickListener { playUrl() }
        }, matchWidth())

        val row = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        row.addView(Button(this).apply { text = "Ⅱ Pausa"; setOnClickListener { player?.pause(); refreshStatus() } },
            LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Button(this).apply { text = "▶ Continuar"; setOnClickListener { player?.play(); refreshStatus() } },
            LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(row)

        root.addView(Button(this).apply {
            text = "★ Añadir a favoritos"
            setOnClickListener { addFavorite() }
        }, matchWidth())
        root.addView(Button(this).apply {
            text = "◷ Temporizador: 30 minutos"
            setOnClickListener { startSleepTimer(30) }
        }, matchWidth())
        root.addView(Button(this).apply {
            text = "Cancelar temporizador"
            setOnClickListener { sleepTimer?.let(sleepHandler::removeCallbacks); sleepTimer = null; status.text = "Temporizador cancelado." }
        }, matchWidth())

        status = TextView(this).apply {
            text = "Conectando reproductor…"
            textSize = 13f
            setTextColor(0xFFD8D1E8.toInt())
            setPadding(0, 14, 0, 8)
        }
        root.addView(status)
        root.addView(TextView(this).apply {
            text = "Historial reciente"
            textSize = 15f
            setTextColor(0xFFC4B5FD.toInt())
        })
        historyList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(historyList)
        refreshHistory()
        root.addView(TextView(this).apply {
            text = "Búsqueda integrada de YouTube. Selecciona un resultado para copiar su enlace al reproductor."
            textSize = 12f
            setTextColor(0xFFAAA2BC.toInt())
            setPadding(0, 16, 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun matchWidth() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 }
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun performSearch(query: String) {
        status.text = "Buscando vídeos dentro de GlowTube…"
        resultsList.removeAllViews()
        Thread {
            try {
                val results = YouTubeSearch.search(query)
                runOnUiThread {
                    resultsList.removeAllViews()
                    if (results.isEmpty()) {
                        status.text = "No se encontraron vídeos para esta búsqueda."
                    } else {
                        status.text = "${results.size} resultados encontrados."
                        results.forEach { addSearchResult(it) }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "No se pudo completar la búsqueda: ${e.message ?: "error de conexión"}"
                }
            }
        }.start()
    }

    private fun addSearchResult(item: YouTubeSearchItem) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 10, 10, 12)
            setBackgroundColor(0xFF292238.toInt())
            isClickable = true
            isFocusable = true
        }
        val thumbnail = ImageView(this).apply {
            contentDescription = "Miniatura: ${item.title}"
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFF3A3348.toInt())
        }
        row.addView(thumbnail, LinearLayout.LayoutParams(-1, 190).apply { bottomMargin = 8 })
        val details = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(2, 0, 2, 0)
        }
        details.addView(TextView(this).apply {
            text = item.title
            textSize = 16f
            maxLines = 3
            setTextColor(0xFFFFFFFF.toInt())
        })
        details.addView(TextView(this).apply {
            text = listOf(item.channel, item.duration).filter { it.isNotBlank() }.joinToString(" • ")
            textSize = 12f
            setTextColor(0xFFC4B5FD.toInt())
            setPadding(0, 5, 0, 0)
        })
        row.addView(details, LinearLayout.LayoutParams(-1, -2))
        val select = Button(this).apply {
            text = "▶ Reproducir vídeo"
            isAllCaps = false
            setOnClickListener { resolveAndPlay(item) }
        }
        row.addView(select, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 6 })
        row.setOnClickListener { resolveAndPlay(item) }
        resultsList.addView(row, matchWidth())
        if (item.thumbnail.isNotBlank()) {
            Thread {
                try {
                    val connection = URL(item.thumbnail).openConnection()
                    connection.connectTimeout = 8000
                    connection.readTimeout = 10000
                    val bitmap = connection.getInputStream().use { BitmapFactory.decodeStream(it) }
                    if (bitmap != null) runOnUiThread { thumbnail.setImageBitmap(bitmap) }
                } catch (_: Exception) { }
            }.start()
        }
    }

    private fun connectPlayer() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            try {
                player = controllerFuture?.get()
                playerView.player = player
                player?.addListener(object : Player.Listener {
                    override fun onPlayerError(error: PlaybackException) {
                        status.text = "Error al reproducir: ${error.errorCodeName}. ${error.message ?: "stream rechazado"}"
                    }
                })
                refreshStatus()
                val last = prefs.getString("last_url", null)
                if (!last.isNullOrBlank()) status.text = "Reproductor listo. Último enlace disponible para reanudar."
            } catch (_: Exception) { status.text = "No se pudo conectar el reproductor." }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun resolveAndPlay(item: YouTubeSearchItem) {
        titleInput.setText(item.title)
        urlInput.setText(item.watchUrl)
        status.text = "Resolviendo el stream real de YouTube…"
        Thread {
            try {
                val resolved = YouTubeStreamResolver.resolve(item.watchUrl)
                runOnUiThread {
                    titleInput.setText(resolved.title.ifBlank { item.title })
                    urlInput.setText(resolved.url)
                    startPlayback(resolved.url, resolved.title.ifBlank { item.title }, resolved.mimeType)
                    status.text = if (resolved.audioOnly) {
                        "Reproduciendo audio. Este vídeo no entregó una pista de vídeo compatible."
                    } else {
                        "Vídeo cargado en GlowTube."
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    status.text = "No se pudo resolver YouTube: ${e.message ?: e.javaClass.simpleName}"
                }
            }
        }.start()
    }

    private fun playUrl() {
        val value = urlInput.text.toString().trim()
        if (!(value.startsWith("https://") || value.startsWith("http://"))) {
            status.text = "Introduce una dirección http(s) válida."
            return
        }
        startPlayback(value, titleInput.text.toString().trim().ifBlank { value }, null)
    }

    private fun startPlayback(value: String, title: String, mimeType: String?) {
        val p = player
        if (p == null) { status.text = "El reproductor aún se está iniciando."; return }
        val builder = MediaItem.Builder().setUri(value)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
        if (!mimeType.isNullOrBlank()) builder.setMimeType(mimeType)
        p.setMediaItem(builder.build())
        p.prepare()
        p.play()
        prefs.edit().putString("last_url", value).putString("last_title", title).apply()
        saveHistory(title, value)
        status.text = "Preparando reproducción…"
        refreshHistory()
    }

    private fun addFavorite() {
        val value = urlInput.text.toString().trim()
        if (value.isBlank()) { status.text = "Pega primero el enlace que quieres guardar."; return }
        val title = titleInput.text.toString().trim().ifBlank { value }
        val items = prefs.getStringSet("favorites", emptySet())?.toMutableSet() ?: mutableSetOf()
        items.add("$title|$value")
        prefs.edit().putStringSet("favorites", items).apply()
        status.text = "Guardado en favoritos."
    }

    private fun saveHistory(title: String, url: String) {
        val items = prefs.getStringSet("history", emptySet())?.toMutableSet() ?: mutableSetOf()
        items.remove("$title|$url")
        items.add("$title|$url")
        prefs.edit().putStringSet("history", items.toList().takeLast(30).toSet()).apply()
    }

    private fun refreshHistory() {
        if (!::historyList.isInitialized) return
        historyList.removeAllViews()
        val items = prefs.getStringSet("history", emptySet())?.toList()?.reversed() ?: emptyList()
        items.take(8).forEach { entry ->
            val parts = entry.split("|", limit = 2)
            if (parts.size == 2) historyList.addView(Button(this).apply {
                text = parts[0]
                setOnClickListener { titleInput.setText(parts[0]); urlInput.setText(parts[1]); playUrl() }
            }, matchWidth())
        }
        if (items.isEmpty()) historyList.addView(TextView(this).apply {
            text = "Todavía no hay reproducciones."
            setTextColor(0xFFAAA2BC.toInt())
        })
    }

    private fun startSleepTimer(minutes: Int) {
        sleepTimer?.let(sleepHandler::removeCallbacks)
        val task = Runnable {
            player?.pause()
            sleepTimer = null
            status.text = "Temporizador finalizado. Reproducción pausada."
        }
        sleepTimer = task
        sleepHandler.postDelayed(task, minutes * 60_000L)
        status.text = "Temporizador activado: $minutes minutos."
    }

    private fun refreshStatus() {
        status.text = if (player?.isPlaying == true) "Reproduciendo en segundo plano" else "Reproductor listo"
    }

    override fun onDestroy() {
        sleepTimer?.let(sleepHandler::removeCallbacks)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        playerView.player = null
        player = null
        super.onDestroy()
    }
}