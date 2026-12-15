package com.spark.music

import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.concurrent.ExecutionException

class MainActivity : AppCompatActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private lateinit var status: TextView
    private lateinit var title: TextView

    private val picker = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        uris.forEach { uri ->
            try { contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        }
        val items = uris.mapIndexed { index, uri ->
            MediaItem.Builder().setUri(uri).setMediaMetadata(
                MediaMetadata.Builder().setTitle(displayName(uri) ?: "Аудиофайл ${index + 1}").build()
            ).build()
        }
        controller?.setMediaItems(items)
        controller?.prepare()
        controller?.play()
        status.text = "Добавлено файлов: ${uris.size}"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        val token = SessionToken(this, android.content.ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            try {
                controller = controllerFuture?.get()
                controller?.addListener(object : Player.Listener {
                    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                        title.text = mediaMetadata.title?.toString() ?: "SPARK MUSIC"
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        status.text = if (isPlaying) "Сейчас играет" else "Пауза"
                    }
                })
            } catch (e: ExecutionException) {
                status.text = "Не удалось запустить плеер: ${e.cause?.message ?: e.message}"
            } catch (e: Exception) {
                status.text = "Ошибка подключения к плееру"
            }
        }, mainExecutor)
    }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 40, 28, 32)
            setBackgroundColor(android.graphics.Color.rgb(16, 20, 17))
        }
        fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                text = value; textSize = size; setTextColor(color)
                if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(8, 12, 8, 12)
            }
        val lime = android.graphics.Color.rgb(199, 243, 107)
        root.addView(text("SPARK MUSIC", 28f, lime, true))
        root.addView(text("ТВОЯ МУЗЫКА. ТВОЙ РИТМ.", 12f, android.graphics.Color.LTGRAY))
        root.addView(text("♫", 76f, lime, true))
        title = text("Ничего не играет", 20f, android.graphics.Color.WHITE, true)
        root.addView(title)
        status = text("Выбери аудиофайлы, чтобы начать", 13f, android.graphics.Color.LTGRAY)
        root.addView(status)
        fun button(label: String, action: () -> Unit) {
            root.addView(Button(this).apply { text = label; setOnClickListener { action() } },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 10 })
        }
        button("＋  Добавить музыку") { picker.launch(arrayOf("audio/*")) }
        button("▶  Продолжить / Пауза") { controller?.let { if (it.isPlaying) it.pause() else it.play() } }
        button("⏮  Предыдущий трек") { controller?.seekToPreviousMediaItem() }
        button("Следующий трек  ⏭") { controller?.seekToNextMediaItem() }
        button("Очистить очередь") { controller?.clearMediaItems(); title.text = "Ничего не играет"; status.text = "Очередь очищена" }
        root.addView(text("Фоновое воспроизведение через системный медиасервис Android", 11f, android.graphics.Color.GRAY))
        setContentView(root)
    }

    private fun displayName(uri: Uri): String? {
        return contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }

    override fun onDestroy() {
        controller?.release()
        controller = null
        super.onDestroy()
    }
}
