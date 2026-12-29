package cl.glowtube

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class MainActivity : AppCompatActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var player: MediaController? = null
    private lateinit var prefs: SharedPreferences
    private lateinit var status: TextView
    private lateinit var urlInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("glowtube", Context.MODE_PRIVATE)
        buildScreen()
        connectPlayer()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 20, 22, 18)
            setBackgroundColor(0xFF171322.toInt())
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val bear = ImageView(this).apply {
            setImageResource(R.drawable.teddy_bear)
            contentDescription = "Osito GlowTube"
        }
        header.addView(bear, LinearLayout.LayoutParams(58, 58))
        val title = TextView(this).apply {
            text = "GlowTube"
            textSize = 27f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(12, 0, 0, 0)
        }
        header.addView(title)
        root.addView(header)

        val subtitle = TextView(this).apply {
            text = "Tu espacio de vídeo y música"
            textSize = 14f
            setTextColor(0xFFC4B5FD.toInt())
            setPadding(0, 5, 0, 18)
        }
        root.addView(subtitle)

        val search = EditText(this).apply {
            hint = "Buscar vídeos en YouTube"
            setSingleLine(true)
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFAAA2BC.toInt())
            setPadding(14, 12, 14, 12)
            setBackgroundColor(0xFF292238.toInt())
        }
        root.addView(search, matchWidth())
        val searchButton = Button(this).apply {
            text = "Buscar"
            setOnClickListener {
                val q = Uri.encode(search.text.toString().trim())
                if (q.isNotEmpty()) startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                    Uri.parse("https://www.youtube.com/results?search_query=$q")))
            }
        }
        root.addView(searchButton, matchWidth())

        val shorts = Switch(this).apply {
            text = "Mostrar Shorts"
            setTextColor(0xFFFFFFFF.toInt())
            isChecked = prefs.getBoolean("show_shorts", false)
            setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("show_shorts", checked).apply() }
        }
        root.addView(shorts)

        val section = TextView(this).apply {
            text = "REPRODUCIR DESDE UN ENLACE"
            textSize = 12f
            setTextColor(0xFFC4B5FD.toInt())
            setPadding(0, 18, 0, 8)
        }
        root.addView(section)
        urlInput = EditText(this).apply {
            hint = "Pega una URL directa de audio o vídeo"
            setSingleLine(true)
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFAAA2BC.toInt())
            setPadding(14, 12, 14, 12)
            setBackgroundColor(0xFF292238.toInt())
        }
        root.addView(urlInput, matchWidth())
        val play = Button(this).apply {
            text = "▶  Reproducir"
            setOnClickListener { playUrl() }
        }
        root.addView(play, matchWidth())

        val controls = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            orientation = LinearLayout.HORIZONTAL
        }
        controls.addView(Button(this).apply {
            text = "Ⅱ  Pausa"
            setOnClickListener { player?.pause(); refreshStatus() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        controls.addView(Button(this).apply {
            text = "▶  Continuar"
            setOnClickListener { player?.play(); refreshStatus() }
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(controls)

        status = TextView(this).apply {
            text = "Conectando reproductor…"
            textSize = 13f
            setTextColor(0xFFD8D1E8.toInt())
            setPadding(0, 14, 0, 0)
        }
        root.addView(status)
        val note = TextView(this).apply {
            text = "El audio puede continuar con la pantalla apagada. La búsqueda web se abre en YouTube; la extracción integrada de vídeos está en desarrollo."
            textSize = 12f
            setTextColor(0xFFAAA2BC.toInt())
            setPadding(0, 16, 0, 0)
        }
        root.addView(note)
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun matchWidth() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 }

    private fun connectPlayer() {
        val token = SessionToken(this, ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            try {
                player = controllerFuture?.get()
                refreshStatus()
            } catch (_: Exception) { status.text = "No se pudo conectar el reproductor." }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun playUrl() {
        val value = urlInput.text.toString().trim()
        if (!(value.startsWith("https://") || value.startsWith("http://"))) {
            status.text = "Introduce una dirección http(s) válida."
            return
        }
        val p = player
        if (p == null) { status.text = "El reproductor aún se está iniciando."; return }
        p.setMediaItem(MediaItem.fromUri(value))
        p.prepare()
        p.play()
        prefs.edit().putString("last_url", value).apply()
        status.text = "Reproduciendo enlace. Los controles también aparecen en la notificación."
    }

    private fun refreshStatus() {
        status.text = if (player?.isPlaying == true) "Reproduciendo en segundo plano" else "Reproductor listo"
    }

    override fun onDestroy() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        player = null
        super.onDestroy()
    }
}