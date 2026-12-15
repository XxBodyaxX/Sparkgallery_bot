package com.spark.music

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import java.util.Locale
import java.util.concurrent.ExecutionException

class MainActivity : AppCompatActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private lateinit var trackTitle: TextView
    private lateinit var trackSubtitle: TextView
    private lateinit var status: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var elapsed: TextView
    private lateinit var duration: TextView
    private lateinit var queueInfo: TextView
    private lateinit var shuffleButton: Button
    private lateinit var repeatButton: Button
    private lateinit var streamInput: EditText
    private val handler = Handler(Looper.getMainLooper())
    private val lime = Color.rgb(199, 243, 107)
    private val muted = Color.rgb(157, 166, 158)
    private val panel = Color.rgb(29, 36, 30)
    private val tick = object : Runnable {
        override fun run() {
            updateProgress()
            handler.postDelayed(this, 700)
        }
    }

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
        controller?.addMediaItems(items)
        if (controller?.playWhenReady != true) controller?.prepare()
        controller?.play()
        status.text = "В очередь добавлено: ${uris.size}"
        updateQueue()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(13, 17, 14)
        window.navigationBarColor = Color.rgb(13, 17, 14)
        buildUi()
        requestNotificationPermission()
        val token = SessionToken(this, android.content.ComponentName(this, PlaybackService::class.java))
        controllerFuture = MediaController.Builder(this, token).buildAsync()
        controllerFuture?.addListener({
            try {
                controller = controllerFuture?.get()
                controller?.addListener(object : Player.Listener {
                    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = updateTrack()
                    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                        updateTrack()
                        updateQueue()
                    }
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        status.text = if (isPlaying) "ВОСПРОИЗВЕДЕНИЕ" else "ПАУЗА"
                        updatePlayButton()
                    }
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        updateTrack()
                        updateProgress()
                    }
                    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                        shuffleButton.text = if (shuffleModeEnabled) "🔀 Перемешивание: ВКЛ" else "🔀 Перемешивание: ВЫКЛ"
                    }
                    override fun onRepeatModeChanged(repeatMode: Int) {
                        repeatButton.text = when (repeatMode) {
                            Player.REPEAT_MODE_ONE -> "🔂 Повтор: трек"
                            Player.REPEAT_MODE_ALL -> "🔁 Повтор: очередь"
                            else -> "↻ Повтор: выкл"
                        }
                    }
                })
                updateTrack()
                updateQueue()
                updatePlayButton()
            } catch (e: ExecutionException) {
                status.text = "Ошибка запуска: ${e.cause?.message ?: e.message}"
            } catch (_: Exception) {
                status.text = "Не удалось подключиться к плееру"
            }
        }, mainExecutor)
        handler.post(tick)
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(Color.rgb(13, 17, 14)) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(30))
        }
        scroll.addView(root)
        root.addView(label("SPARK", 30f, lime, true))
        root.addView(label("M U S I C", 13f, Color.WHITE, true))
        root.addView(label("ТВОЯ МУЗЫКА. ТВОЙ РИТМ.", 11f, muted))
        root.addView(space(22))

        val playerCard = card()
        playerCard.addView(label("СЕЙЧАС ИГРАЕТ", 10f, lime, true))
        playerCard.addView(space(12))
        playerCard.addView(label("♫", 62f, lime, true))
        trackTitle = label("Ничего не играет", 20f, Color.WHITE, true)
        playerCard.addView(trackTitle)
        trackSubtitle = label("Добавь аудио, чтобы начать", 12f, muted)
        playerCard.addView(trackSubtitle)
        status = label("ОЖИДАНИЕ", 10f, muted, true)
        playerCard.addView(status)
        playerCard.addView(space(14))
        seekBar = SeekBar(this).apply {
            max = 1000
            progressTintList = android.content.res.ColorStateList.valueOf(lime)
            thumbTintList = android.content.res.ColorStateList.valueOf(lime)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {}
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {
                    val c = controller ?: return
                    if (c.duration > 0) c.seekTo((c.duration * ((bar?.progress ?: 0) / 1000f)).toLong())
                }
            })
        }
        playerCard.addView(seekBar)
        val times = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        elapsed = label("0:00", 11f, muted)
        duration = label("0:00", 11f, muted)
        times.addView(elapsed, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(duration)
        playerCard.addView(times)
        playerCard.addView(space(12))
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL }
        controls.addView(actionButton("⏮", false) { controller?.seekToPreviousMediaItem() }, weighted())
        val playButton = actionButton("▶", true) { togglePlayback() }
        playButton.tag = "play"
        controls.addView(playButton, weighted(1.3f))
        controls.addView(actionButton("⏭", false) { controller?.seekToNextMediaItem() }, weighted())
        playerCard.addView(controls)
        playerCard.addView(space(12))
        val modes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        shuffleButton = actionButton("🔀 Перемешивание: ВЫКЛ", false) {
            controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
        }
        repeatButton = actionButton("↻ Повтор: выкл", false) {
            controller?.let {
                it.repeatMode = when (it.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
            }
        }
        modes.addView(shuffleButton, weighted())
        modes.addView(repeatButton, weighted())
        playerCard.addView(modes)
        root.addView(playerCard)

        root.addView(space(16))
        val library = card()
        library.addView(label("ТВОЯ БИБЛИОТЕКА", 14f, Color.WHITE, true))
        library.addView(label("Выбирай несколько файлов сразу — они попадут в очередь.", 12f, muted))
        library.addView(space(8))
        library.addView(actionButton("＋  Добавить аудиофайлы", true) { picker.launch(arrayOf("audio/*")) })
        root.addView(library)

        root.addView(space(14))
        val stream = card()
        stream.addView(label("ПРЯМАЯ АУДИОССЫЛКА", 14f, Color.WHITE, true))
        stream.addView(label("Вставь прямую ссылку на MP3, M4A, AAC, OGG или аудиопоток.", 12f, muted))
        streamInput = EditText(this).apply {
            hint = "https://example.com/audio.mp3"
            setHintTextColor(muted)
            setTextColor(Color.WHITE)
            textSize = 13f
            isSingleLine = true
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(panel, 12)
        }
        stream.addView(streamInput, LinearLayout.LayoutParams(-1, dp(50)).apply { topMargin = dp(10) })
        stream.addView(space(8))
        stream.addView(actionButton("▶  Воспроизвести ссылку", true) { playStream() })
        root.addView(stream)

        root.addView(space(14))
        val queue = card()
        queue.addView(label("ОЧЕРЕДЬ", 14f, Color.WHITE, true))
        queueInfo = label("Очередь пуста", 12f, muted)
        queue.addView(queueInfo)
        queue.addView(space(8))
        queue.addView(actionButton("Очистить очередь", false) {
            controller?.clearMediaItems()
            updateTrack()
            updateQueue()
            status.text = "ОЧЕРЕДЬ ОЧИЩЕНА"
        })
        root.addView(queue)
        root.addView(space(18))
        root.addView(label("Фоновое воспроизведение работает через системный медиасервис Android. Управляй музыкой из уведомления или с экрана блокировки.", 11f, muted))
        setContentView(scroll)
    }

    private fun playStream() {
        val raw = streamInput.text.toString().trim()
        val uri = Uri.parse(raw)
        if ((uri.scheme != "https" && uri.scheme != "http") || uri.host.isNullOrBlank()) {
            status.text = "Введи корректную http/https аудиоссылку"
            return
        }
        val name = uri.lastPathSegment?.takeIf { it.contains('.') } ?: uri.host ?: "Интернет-аудио"
        val item = MediaItem.Builder().setUri(uri).setMediaMetadata(
            MediaMetadata.Builder().setTitle(name).setArtist("Интернет-поток").build()
        ).build()
        controller?.setMediaItem(item)
        controller?.prepare()
        controller?.play()
        status.text = "ЗАГРУЗКА ПОТОКА"
        updateQueue()
    }

    private fun togglePlayback() {
        controller?.let { if (it.isPlaying) it.pause() else { if (it.mediaItemCount == 0) { picker.launch(arrayOf("audio/*")); return }; it.play() } }
    }

    private fun updatePlayButton() {
        val button = findPlayButton() ?: return
        button.text = if (controller?.isPlaying == true) "Ⅱ" else "▶"
    }

    private fun findPlayButton(): Button? {
        fun walk(view: View): Button? {
            if (view is Button && view.tag == "play") return view
            if (view is ViewGroup) for (i in 0 until view.childCount) walk(view.getChildAt(i))?.let { return it }
            return null
        }
        return walk(window.decorView)
    }

    private fun updateTrack() {
        val c = controller
        val item = c?.currentMediaItem
        trackTitle.text = item?.mediaMetadata?.title?.toString() ?: "Ничего не играет"
        trackSubtitle.text = item?.mediaMetadata?.artist?.toString() ?: item?.localConfiguration?.uri?.host ?: "Добавь аудио, чтобы начать"
        updateProgress()
        updateQueue()
    }

    private fun updateProgress() {
        val c = controller ?: return
        val d = c.duration.takeIf { it > 0 } ?: 0L
        val p = c.currentPosition.coerceAtLeast(0L)
        if (!seekBar.isPressed) seekBar.progress = if (d > 0) ((p.toFloat() / d) * 1000).toInt().coerceIn(0, 1000) else 0
        elapsed.text = time(p)
        duration.text = if (d > 0) time(d) else "LIVE"
    }

    private fun updateQueue() {
        val c = controller ?: return
        queueInfo.text = if (c.mediaItemCount == 0) "Очередь пуста" else
            "Трек ${c.currentMediaItemIndex + 1} из ${c.mediaItemCount}\n" +
            (c.currentMediaItem?.mediaMetadata?.title?.toString() ?: "Аудио")
    }

    private fun time(ms: Long): String {
        val total = (ms / 1000).coerceAtLeast(0)
        return String.format(Locale.getDefault(), "%d:%02d", total / 60, total % 60)
    }

    private fun displayName(uri: Uri): String? =
        contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) it.getString(0) else null
        }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = rounded(panel, 20)
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(null, Typeface.BOLD)
            setPadding(dp(3), dp(4), dp(3), dp(4))
        }

    private fun actionButton(value: String, primary: Boolean, action: () -> Unit) =
        Button(this).apply {
            text = value
            textSize = if (primary) 13f else 11f
            isAllCaps = false
            setTextColor(if (primary) Color.rgb(18, 23, 18) else Color.WHITE)
            background = rounded(if (primary) lime else Color.rgb(48, 57, 49), 14)
            setOnClickListener { action() }
            minHeight = dp(46)
            setPadding(dp(8), dp(4), dp(8), dp(4))
        }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun space(height: Int) = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(height))
    }

    private fun weighted(weight: Float = 1f) =
        LinearLayout.LayoutParams(0, dp(48), weight).apply { setMargins(dp(3), 0, dp(3), 0) }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        controller?.release()
        controller = null
        super.onDestroy()
    }
}
