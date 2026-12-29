package cl.glowtube

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.ui.PlayerView
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.net.URL

class MainActivity : AppCompatActivity() {
    private enum class Page { HOME, SEARCH, LIBRARY, SETTINGS }
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var player: MediaController? = null
    private lateinit var prefs: SharedPreferences
    private lateinit var rootFrame: FrameLayout
    private lateinit var pageContainer: FrameLayout
    private lateinit var miniPlayer: LinearLayout
    private lateinit var miniTitle: TextView
    private lateinit var miniPlay: TextView
    private lateinit var fullOverlay: LinearLayout
    private lateinit var playerView: PlayerView
    private lateinit var status: TextView
    private lateinit var searchInput: EditText
    private lateinit var resultsList: LinearLayout
    private lateinit var queueList: LinearLayout
    private var currentPage = Page.HOME
    private var currentTitle = ""
    private val queue = mutableListOf<YouTubeSearchItem>()
    private val sleepHandler = Handler(Looper.getMainLooper())
    private var sleepTimer: Runnable? = null
    private val bg = Color.rgb(15, 14, 20)
    private val surface = Color.rgb(29, 27, 38)
    private val surface2 = Color.rgb(42, 38, 54)
    private val purple = Color.rgb(190, 160, 255)
    private val white = Color.rgb(250, 248, 255)
    private val muted = Color.rgb(177, 171, 191)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("glowtube", Context.MODE_PRIVATE)
        buildShell()
        showPage(Page.HOME)
        connectPlayer()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun lp(w: Int = -1, h: Int = -2) = LinearLayout.LayoutParams(w, h)
    private fun panel(color: Int, radius: Int = 18) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun txt(value: String, size: Float = 14f, color: Int = white, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }
    private fun small(value: String) = txt(value, 12f, muted).apply { setPadding(0, dp(4), 0, dp(4)) }
    private fun action(value: String, run: () -> Unit) = txt(value, 14f, white, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(13), dp(11), dp(13), dp(11))
        background = panel(surface2, 24)
        isClickable = true
        isFocusable = true
        setOnClickListener { run() }
    }
    private fun heading(value: String) = txt(value, 20f, white, true).apply {
        setPadding(0, dp(18), 0, dp(10))
    }

    private fun buildShell() {
        rootFrame = FrameLayout(this).apply { setBackgroundColor(bg) }
        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(bg) }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(10))
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.teddy_bear)
            contentDescription = "GlowTube"
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        header.addView(txt("GlowTube", 23f, white, true).apply { setPadding(dp(10), 0, 0, 0) },
            LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(action("⌕") { showPage(Page.SEARCH) })
        shell.addView(header)
        pageContainer = FrameLayout(this)
        shell.addView(pageContainer, LinearLayout.LayoutParams(-1, 0, 1f))

        miniPlayer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(7), dp(12), dp(7))
            background = panel(surface2, 14)
            visibility = View.GONE
        }
        miniTitle = txt("Sin reproducción", 13f, white, true).apply { maxLines = 1 }
        miniPlayer.addView(miniTitle, LinearLayout.LayoutParams(0, -2, 1f))
        miniPlay = action("▶") { if (player?.isPlaying == true) player?.pause() else player?.play() }
        miniPlayer.addView(miniPlay, lp(dp(46), dp(42)))
        miniPlayer.setOnClickListener { openFullPlayer() }
        shell.addView(miniPlayer, lp().apply { setMargins(dp(10), dp(5), dp(10), dp(5)) })

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(7), dp(4), dp(8))
            setBackgroundColor(surface)
        }
        listOf(
            Triple("⌂", "Inicio", Page.HOME),
            Triple("⌕", "Buscar", Page.SEARCH),
            Triple("▤", "Biblioteca", Page.LIBRARY),
            Triple("⚙", "Ajustes", Page.SETTINGS)
        ).forEach { item ->
            nav.addView(txt(item.first + "\n" + item.second, 11f, muted, true).apply {
                gravity = Gravity.CENTER
                setOnClickListener { showPage(item.third) }
            }, LinearLayout.LayoutParams(0, -2, 1f))
        }
        shell.addView(nav)
        rootFrame.addView(shell, FrameLayout.LayoutParams(-1, -1))

        fullOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(bg)
            visibility = View.GONE
        }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(action("⌄") { closeFullPlayer() })
        top.addView(txt("REPRODUCTOR", 12f, purple, true).apply { setPadding(dp(14), 0, 0, 0) })
        fullOverlay.addView(top)
        playerView = PlayerView(this).apply {
            useController = true
            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
            setBackgroundColor(Color.BLACK)
        }
        fullOverlay.addView(playerView, lp(-1, dp(235)).apply {
            topMargin = dp(14)
            bottomMargin = dp(14)
        })
        fullOverlay.addView(txt("", 19f, white, true).apply { tag = "full_title" })
        fullOverlay.addView(small("GlowTube · reproduce vídeo y audio"))
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(action("♡ Favorito") { toggleFavoriteCurrent() },
            LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(action("◷ 30 min") { startSleepTimer(30) },
            LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
        fullOverlay.addView(controls, lp())
        status = small("Conectando reproductor…")
        fullOverlay.addView(status)
        fullOverlay.addView(heading("A continuación"))
        queueList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fullOverlay.addView(ScrollView(this).apply { addView(queueList) },
            LinearLayout.LayoutParams(-1, 0, 1f))
        rootFrame.addView(fullOverlay, FrameLayout.LayoutParams(-1, -1))
        setContentView(rootFrame)
    }

    private fun showPage(page: Page) {
        currentPage = page
        pageContainer.removeAllViews()
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(24))
        }
        when (page) {
            Page.HOME -> home(body)
            Page.SEARCH -> search(body)
            Page.LIBRARY -> library(body)
            Page.SETTINGS -> settings(body)
        }
        pageContainer.addView(ScrollView(this).apply { isFillViewport = true; addView(body) },
            FrameLayout.LayoutParams(-1, -1))
    }

    private fun home(body: LinearLayout) {
        body.addView(txt("Hola, ¿qué quieres ver?", 25f, white, true))
        body.addView(small("Tu espacio de vídeo y música, sin distracciones."))
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = panel(surface, 20)
        }
        card.addView(txt("Encuentra tu próximo vídeo", 18f, white, true))
        card.addView(small("Música, canales, tutoriales y más."))
        card.addView(action("⌕  Buscar en YouTube") { showPage(Page.SEARCH) }, lp().apply { topMargin = dp(12) })
        body.addView(card, lp().apply { topMargin = dp(14) })
        body.addView(heading("Tu biblioteca"))
        val shortcuts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        shortcuts.addView(action("♡ Favoritos") { showPage(Page.LIBRARY) },
            LinearLayout.LayoutParams(0, -2, 1f))
        shortcuts.addView(action("◷ Historial") { showPage(Page.LIBRARY) },
            LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
        body.addView(shortcuts)
        body.addView(heading("Reanudar"))
        val last = prefs.getString("last_url", null)
        val title = prefs.getString("last_title", null)
        if (!last.isNullOrBlank()) body.addView(action("▶  " + (title ?: "Último vídeo")) {
            playDirect(last, title ?: last)
        }) else body.addView(small("Tus reproducciones recientes aparecerán aquí."))
        body.addView(heading("GlowTube"))
        body.addView(small("Ligero · segundo plano · Shorts ocultos por defecto."))
    }

    private fun search(body: LinearLayout) {
        body.addView(txt("Buscar", 25f, white, true))
        body.addView(small("Busca vídeos dentro de GlowTube."))
        searchInput = EditText(this).apply {
            hint = "Buscar vídeos, música o canales"
            setSingleLine(true)
            textSize = 15f
            setTextColor(white)
            setHintTextColor(muted)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            background = panel(surface2, 28)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setOnEditorActionListener { _, id, _ ->
                if (id == EditorInfo.IME_ACTION_SEARCH) { runSearch(searchInput.text.toString().trim()); true } else false
            }
        }
        body.addView(searchInput, lp().apply { topMargin = dp(12) })
        body.addView(action("Buscar vídeos  →") { runSearch(searchInput.text.toString().trim()) },
            lp().apply { topMargin = dp(8) })
        status = small("Escribe una búsqueda para comenzar.")
        body.addView(status)
        resultsList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        body.addView(resultsList, lp())
    }

    private fun runSearch(query: String) {
        if (query.isBlank()) { status.text = "Escribe algo para buscar."; return }
        status.text = "Buscando vídeos…"
        resultsList.removeAllViews()
        Thread {
            try {
                val found = YouTubeSearch.search(query)
                runOnUiThread {
                    resultsList.removeAllViews()
                    status.text = if (found.isEmpty()) "No hay resultados disponibles." else found.size.toString() + " vídeos encontrados"
                    found.forEach { addResult(it) }
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "No se pudo buscar: " + (e.message ?: "error de conexión") }
            }
        }.start()
    }

    private fun addResult(item: YouTubeSearchItem) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(12))
            background = panel(surface, 16)
        }
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Miniatura de " + item.title
            background = panel(surface2, 12)
        }
        card.addView(image, lp(-1, dp(190)))
        card.addView(txt(item.title, 15f, white, true).apply {
            maxLines = 2
            setPadding(dp(2), dp(9), dp(2), 0)
        })
        card.addView(small(listOf(item.channel, item.duration).filter { it.isNotBlank() }.joinToString("  ·  ")))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(action("▶ Reproducir") { enqueueAndPlay(item) }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(action("＋ Cola") {
            if (queue.none { it.videoId == item.videoId }) queue.add(item)
            refreshQueue()
            status.text = "Añadido a la cola."
        }, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
        card.addView(row, lp().apply { topMargin = dp(8) })
        resultsList.addView(card, lp().apply { bottomMargin = dp(12) })
        if (item.thumbnail.isNotBlank()) Thread {
            try {
                val c = URL(item.thumbnail).openConnection()
                c.connectTimeout = 7000
                c.readTimeout = 9000
                val bitmap = c.getInputStream().use { BitmapFactory.decodeStream(it) }
                if (bitmap != null) runOnUiThread { image.setImageBitmap(bitmap) }
            } catch (_: Exception) { }
        }.start()
    }

    private fun library(body: LinearLayout) {
        body.addView(txt("Biblioteca", 25f, white, true))
        body.addView(small("Tus favoritos y reproducciones recientes."))
        body.addView(heading("Favoritos"))
        val favorites = prefs.getStringSet("favorites", emptySet())?.toList()?.reversed() ?: emptyList()
        if (favorites.isEmpty()) body.addView(small("Todavía no guardas favoritos."))
        favorites.forEach { entry ->
            val p = entry.split("|", limit = 2)
            if (p.size == 2) body.addView(action("♡  " + p[0]) { playDirect(p[1], p[0]) }, lp().apply { bottomMargin = dp(6) })
        }
        body.addView(heading("Historial"))
        val history = prefs.getStringSet("history", emptySet())?.toList()?.reversed() ?: emptyList()
        if (history.isEmpty()) body.addView(small("Tu historial está vacío."))
        history.take(30).forEach { entry ->
            val p = entry.split("|", limit = 2)
            if (p.size == 2) body.addView(action("◷  " + p[0]) { playDirect(p[1], p[0]) }, lp().apply { bottomMargin = dp(6) })
        }
        body.addView(action("Borrar historial") {
            prefs.edit().remove("history").apply()
            showPage(Page.LIBRARY)
        }, lp().apply { topMargin = dp(14) })
    }

    private fun settings(body: LinearLayout) {
        body.addView(txt("Ajustes", 25f, white, true))
        body.addView(small("Configura GlowTube a tu manera."))
        body.addView(heading("Experiencia"))
        body.addView(Switch(this).apply {
            text = "Mostrar Shorts"
            setTextColor(white)
            isChecked = prefs.getBoolean("show_shorts", false)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("show_shorts", checked).apply() }
        }, lp())
        body.addView(small("Desactivado por defecto."))
        body.addView(heading("Reproducción"))
        body.addView(action("Temporizador de 30 minutos") { startSleepTimer(30) }, lp().apply { bottomMargin = dp(8) })
        body.addView(action("Cancelar temporizador") {
            sleepTimer?.let(sleepHandler::removeCallbacks)
            sleepTimer = null
            statusIfReady("Temporizador cancelado.")
        }, lp())
        body.addView(heading("Acerca de"))
        body.addView(small("GlowTube · reproductor independiente de código abierto."))
        body.addView(small("Sin anuncios propios, rastreadores ni servicios innecesarios."))
    }

    private fun enqueueAndPlay(item: YouTubeSearchItem) {
        if (queue.none { it.videoId == item.videoId }) queue.add(0, item)
        refreshQueue()
        resolveAndPlay(item)
    }

    private fun resolveAndPlay(item: YouTubeSearchItem) {
        currentTitle = item.title
        openFullPlayer()
        fullTitle()?.text = item.title
        statusIfReady("Conectando con YouTube y buscando un stream compatible…")
        Thread {
            try {
                val stream = YouTubeStreamResolver.resolve(item.watchUrl)
                runOnUiThread {
                    currentTitle = stream.title.ifBlank { item.title }
                    startPlayback(stream.url, currentTitle, stream.mimeType)
                    statusIfReady(if (stream.audioOnly) "Se obtuvo audio; este vídeo no entregó pista de imagen." else "Stream obtenido. Preparando reproducción…")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    statusIfReady("No se pudo iniciar este vídeo: " + (e.message ?: e.javaClass.simpleName))
                    fullOverlay.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun playDirect(url: String, title: String) {
        currentTitle = title
        startPlayback(url, title, null)
    }

    private fun startPlayback(url: String, title: String, mime: String?) {
        val p = player
        if (p == null) { statusIfReady("El reproductor todavía está iniciando."); return }
        val builder = MediaItem.Builder().setUri(url)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
        if (!mime.isNullOrBlank()) builder.setMimeType(mime)
        p.setMediaItem(builder.build())
        p.prepare()
        p.play()
        currentTitle = title
        prefs.edit().putString("last_url", url).putString("last_title", title).apply()
        saveHistory(title, url)
        miniPlayer.visibility = View.VISIBLE
        miniTitle.text = title
        openFullPlayer()
        refreshQueue()
    }

    private fun connectPlayer() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            try {
                player = controllerFuture?.get()
                playerView.player = player
                player?.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        miniPlay.text = if (isPlaying) "Ⅱ" else "▶"
                        if (isPlaying) miniPlayer.visibility = View.VISIBLE
                    }
                    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                        val title = mediaMetadata.title?.toString().orEmpty()
                        if (title.isNotBlank()) {
                            currentTitle = title
                            miniTitle.text = title
                            fullTitle()?.text = title
                        }
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_BUFFERING -> statusIfReady("Cargando vídeo…")
                            Player.STATE_READY -> statusIfReady("Vídeo listo.")
                            Player.STATE_ENDED -> statusIfReady("Vídeo finalizado.")
                        }
                    }
                    override fun onPlayerError(error: PlaybackException) {
                        statusIfReady("Media3: " + error.errorCodeName + " · " + (error.message ?: "fallo de fuente"))
                    }
                })
                prefs.getString("last_title", null)?.let { miniTitle.text = it }
                refreshQueue()
            } catch (_: Exception) {
                statusIfReady("No se pudo conectar el servicio de reproducción.")
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun fullTitle(): TextView? = fullOverlay.findViewWithTag("full_title")
    private fun openFullPlayer() {
        fullOverlay.visibility = View.VISIBLE
        miniPlayer.visibility = View.GONE
        fullTitle()?.text = currentTitle
    }
    private fun closeFullPlayer() {
        fullOverlay.visibility = View.GONE
        if (player?.currentMediaItem != null) miniPlayer.visibility = View.VISIBLE
    }

    private fun refreshQueue() {
        if (!::queueList.isInitialized) return
        queueList.removeAllViews()
        if (queue.isEmpty()) queueList.addView(small("Añade vídeos desde los resultados de búsqueda."))
        queue.forEachIndexed { index, item ->
            queueList.addView(action((index + 1).toString() + ". " + item.title) { resolveAndPlay(item) },
                lp().apply { bottomMargin = dp(6) })
        }
    }

    private fun toggleFavoriteCurrent() {
        val url = prefs.getString("last_url", null) ?: return
        val title = currentTitle.ifBlank { prefs.getString("last_title", url) ?: url }
        val values = prefs.getStringSet("favorites", emptySet())?.toMutableSet() ?: mutableSetOf()
        val entry = "$title|$url"
        if (!values.add(entry)) values.remove(entry)
        prefs.edit().putStringSet("favorites", values).apply()
        statusIfReady(if (entry in values) "Guardado en favoritos." else "Quitado de favoritos.")
    }

    private fun saveHistory(title: String, url: String) {
        val values = prefs.getStringSet("history", emptySet())?.toMutableSet() ?: mutableSetOf()
        val entry = "$title|$url"
        values.remove(entry)
        values.add(entry)
        prefs.edit().putStringSet("history", values.toList().takeLast(40).toSet()).apply()
    }

    private fun startSleepTimer(minutes: Int) {
        sleepTimer?.let(sleepHandler::removeCallbacks)
        val task = Runnable {
            player?.pause()
            sleepTimer = null
            statusIfReady("Temporizador finalizado; reproducción pausada.")
        }
        sleepTimer = task
        sleepHandler.postDelayed(task, minutes * 60_000L)
        statusIfReady("Temporizador activado: " + minutes + " minutos.")
    }

    private fun statusIfReady(value: String) {
        if (::status.isInitialized) status.text = value
    }

    @Deprecated("Deprecated in Android API")
    override fun onBackPressed() {
        if (::fullOverlay.isInitialized && fullOverlay.visibility == View.VISIBLE) closeFullPlayer()
        else if (currentPage != Page.HOME) showPage(Page.HOME)
        else super.onBackPressed()
    }

    override fun onDestroy() {
        sleepTimer?.let(sleepHandler::removeCallbacks)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        if (::playerView.isInitialized) playerView.player = null
        player = null
        super.onDestroy()
    }
}