package cl.glowtube

import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.setPadding

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28)
            setBackgroundColor(android.graphics.Color.rgb(23, 19, 34))
        }
        val title = TextView(this).apply {
            text = "GlowTube"
            textSize = 32f
            setTextColor(android.graphics.Color.WHITE)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Tu espacio de vídeo y música"
            textSize = 16f
            setTextColor(android.graphics.Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 0)
        }
        val status = TextView(this).apply {
            text = "Base inicial instalada · Próximamente: búsqueda y reproducción"
            textSize = 13f
            setTextColor(android.graphics.Color.rgb(196, 181, 253))
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }
        root.addView(title)
        root.addView(subtitle)
        root.addView(status)
        setContentView(root)
    }
}
