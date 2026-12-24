package com.example.minieditor

import android.app.AlertDialog
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import java.io.File
import java.util.concurrent.Executors

@UnstableApi
class MainActivity : AppCompatActivity() {

    // ---- Views ----
    private lateinit var playerView: PlayerView
    private lateinit var selectionBorder: View
    private lateinit var statusPill: TextView
    private lateinit var btnPlayPause: ImageButton
    private lateinit var btnUndo: ImageButton
    private lateinit var btnRedo: ImageButton
    private lateinit var tvTimeIndicator: TextView
    private lateinit var filmstripScroll: HorizontalScrollView
    private lateinit var filmstripContainer: LinearLayout
    private lateinit var playheadLine: View
    private lateinit var trimHandleLeft: View
    private lateinit var trimHandleRight: View
    private lateinit var toolbarContainer: LinearLayout

    // ---- Player ----
    private var player: ExoPlayer? = null

    // ---- State ----
    private var currentVideoFile: File? = null
    private val historyStack = mutableListOf<File>()
    private var historyIndex = -1
    private var isModeB = false
    private var isMuted = false
    private var currentSpeed = 1.0f
    private var currentRotation = 0f
    private var isFlipped = false
    private var currentFilter = "None"
    private var currentAspectRatio = "Original"
    private var trimStartMs = 0L
    private var trimEndMs = 0L
    private var videoDurationMs = 0L

    // ---- Thumbnails ----
    private val thumbnailExecutor = Executors.newSingleThreadExecutor()

    // ---- Transformer ----
    private var activeTransformer: Transformer? = null

    // ---- Activity result launchers ----
    private val pickVideoLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { handlePickedVideo(it) }
    }

    private val pickAudioLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { handlePickedAudio(it) }
    }

    // ========================================================================
    // LIFECYCLE
    // ========================================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)
            bindViews()
            setupPlayer()
            setupIcons()
            setupListeners()
            buildToolbarModeA()
        } catch (t: Throwable) {
            showStartupError(t)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        activeTransformer?.cancel()
        player?.release()
        player = null
        thumbnailExecutor.shutdownNow()
    }

    private fun showStartupError(t: Throwable) {
        val tv = TextView(this).apply {
            text = "Startup error:\n${t.message ?: t.javaClass.simpleName}"
            setTextColor(Color.RED)
            setPadding(32, 32, 32, 32)
            gravity = Gravity.CENTER
        }
        setContentView(tv)
    }

    // ========================================================================
    // VIEW BINDING
    // ========================================================================

    private fun bindViews() {
        playerView = findViewById(R.id.playerView)
        selectionBorder = findViewById(R.id.selectionBorder)
        statusPill = findViewById(R.id.statusPill)
        btnPlayPause = findViewById(R.id.btnPlayPause)
        btnUndo = findViewById(R.id.btnUndo)
        btnRedo = findViewById(R.id.btnRedo)
        tvTimeIndicator = findViewById(R.id.tvTimeIndicator)
        filmstripScroll = findViewById(R.id.filmstripScroll)
        filmstripContainer = findViewById(R.id.filmstripContainer)
        playheadLine = findViewById(R.id.playheadLine)
        trimHandleLeft = findViewById(R.id.trimHandleLeft)
        trimHandleRight = findViewById(R.id.trimHandleRight)
        toolbarContainer = findViewById(R.id.toolbarContainer)
    }

    private fun setupIcons() {
        findViewById<ImageButton>(R.id.btnAddVideo).setImageDrawable(AppIcons.add(this))
        findViewById<ImageButton>(R.id.btnSave).setImageDrawable(AppIcons.save(this))
        btnPlayPause.setImageDrawable(AppIcons.play(this))
        btnUndo.setImageDrawable(AppIcons.undo(this))
        btnRedo.setImageDrawable(AppIcons.redo(this))
    }

    // ========================================================================
    // PLAYER SETUP
    // ========================================================================

    private fun setupPlayer() {
        player = ExoPlayer.Builder(this).build().also { exo ->
            playerView.player = exo
            exo.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    btnPlayPause.setImageDrawable(
                        if (isPlaying) AppIcons.pause(this@MainActivity)
                        else AppIcons.play(this@MainActivity)
                    )
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY) {
                        videoDurationMs = exo.duration.coerceAtLeast(0L)
                        if (trimEndMs <= 0L) trimEndMs = videoDurationMs
                        updateTimeIndicator()
                    }
                }
            })
        }
    }

    // ========================================================================
    // LISTENERS
    // ========================================================================

    private fun setupListeners() {
        findViewById<ImageButton>(R.id.btnAddVideo).setOnClickListener {
            pickVideoLauncher.launch(arrayOf("video/*"))
        }

        findViewById<ImageButton>(R.id.btnSave).setOnClickListener {
            saveToGallery()
        }

        btnPlayPause.setOnClickListener {
            player?.let { if (it.isPlaying) it.pause() else it.play() }
        }

        btnUndo.setOnClickListener {
            if (historyIndex > 0) {
                historyIndex--
                loadVideoFile(historyStack[historyIndex], addToHistory = false)
            }
        }

        btnRedo.setOnClickListener {
            if (historyIndex < historyStack.size - 1) {
                historyIndex++
                loadVideoFile(historyStack[historyIndex], addToHistory = false)
            }
        }

        filmstripScroll.setOnScrollChangeListener { _, scrollX, _, _, _ ->
            if (currentVideoFile == null || videoDurationMs <= 0) return@setOnScrollChangeListener
            val maxScroll = filmstripContainer.width - filmstripScroll.width
            if (maxScroll <= 0) return@setOnScrollChangeListener
            val fraction = scrollX.toFloat() / maxScroll.toFloat()
            val seekMs = (fraction * videoDurationMs).toLong()
            player?.seekTo(seekMs)
            updateTimeIndicator(seekMs)
        }

        // ---- Trim Handle Drag Listeners (Mode B) ----
        trimHandleLeft.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0f
            private var initialTrimStart = 0L
            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                if (event == null) return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = event.rawX
                        initialTrimStart = trimStartMs
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val deltaPx = event.rawX - initialX
                        val totalWidth = filmstripContainer.width.coerceAtLeast(1)
                        val deltaMs = (deltaPx / totalWidth * videoDurationMs).toLong()
                        val newStart = (initialTrimStart + deltaMs)
                            .coerceIn(0L, (trimEndMs - 500L).coerceAtLeast(0L))
                        trimStartMs = newStart
                        player?.seekTo(trimStartMs)
                        updateTimeIndicator(trimStartMs)
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        showStatus("Trim start set: ${formatMs(trimStartMs)}", brief = true)
                        return true
                    }
                }
                return false
            }
        })

        trimHandleRight.setOnTouchListener(object : View.OnTouchListener {
            private var initialX = 0f
            private var initialTrimEnd = 0L
            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                if (event == null) return false
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> {
                        initialX = event.rawX
                        initialTrimEnd = trimEndMs
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val deltaPx = event.rawX - initialX
                        val totalWidth = filmstripContainer.width.coerceAtLeast(1)
                        val deltaMs = (deltaPx / totalWidth * videoDurationMs).toLong()
                        val newEnd = (initialTrimEnd + deltaMs)
                            .coerceIn((trimStartMs + 500L).coerceAtMost(videoDurationMs), videoDurationMs)
                        trimEndMs = newEnd
                        player?.seekTo(trimEndMs)
                        updateTimeIndicator(trimEndMs)
                        return true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        showStatus("Trim end set: ${formatMs(trimEndMs)}", brief = true)
                        return true
                    }
                }
                return false
            }
        })
    }

    // ========================================================================
    // VIDEO PICKING & LOADING
    // ========================================================================

    private fun handlePickedVideo(uri: Uri) {
        try {
            val outFile = File(cacheDir, "aura_input_${System.currentTimeMillis()}.mp4")
            contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output -> input.copyTo(output) }
            }
            loadVideoFile(outFile, addToHistory = true)
        } catch (t: Throwable) {
            showStatus("Failed to load video: ${t.message}", brief = false)
        }
    }

    private fun loadVideoFile(file: File, addToHistory: Boolean) {
        currentVideoFile = file
        isModeB = false
        isMuted = false
        currentSpeed = 1.0f
        currentRotation = 0f
        isFlipped = false
        currentFilter = "None"
        currentAspectRatio = "Original"
        trimStartMs = 0L
        trimEndMs = 0L

        if (addToHistory) {
            while (historyStack.size > historyIndex + 1) {
                historyStack.removeAt(historyStack.size - 1)
            }
            historyStack.add(file)
            historyIndex = historyStack.size - 1
        }

        player?.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        player?.prepare()
        player?.playWhenReady = false
        player?.seekTo(0)

        selectionBorder.visibility = View.GONE
        trimHandleLeft.visibility = View.GONE
        trimHandleRight.visibility = View.GONE

        extractThumbnails(file)
        buildToolbarModeA()
    }

    // ========================================================================
    // THUMBNAIL EXTRACTION
    // ========================================================================

    private fun extractThumbnails(file: File) {
        thumbnailExecutor.execute {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                videoDurationMs = durationMs
                trimEndMs = durationMs
                val count = 14
                val bitmaps = mutableListOf<Bitmap>()
                for (i in 0 until count) {
                    val timeMs = if (durationMs > 0) (durationMs * i / (count - 1)) else 0L
                    val bmp = retriever.getFrameAtTime(
                        timeMs * 1000,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                    )
                    if (bmp != null) {
                        bitmaps.add(Bitmap.createScaledBitmap(bmp, 120, 80, false))
                    }
                }
                runOnUiThread {
                    populateFilmstrip(bitmaps)
                    updateTimeIndicator()
                }
            } catch (_: Throwable) {
                // ignore thumbnail failure
            } finally {
                retriever.release()
            }
        }
    }

    private fun populateFilmstrip(bitmaps: List<Bitmap>) {
        filmstripContainer.removeAllViews()
        for (bmp in bitmaps) {
            val iv = ImageView(this).apply {
                setImageBitmap(bmp)
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = LinearLayout.LayoutParams(120, 80).apply {
                    marginEnd = 2
                }
            }
            filmstripContainer.addView(iv)
        }
        filmstripScroll.post {
            filmstripScroll.scrollTo(0, 0)
        }
    }

    // ========================================================================
    // TIME INDICATOR
    // ========================================================================

    private fun updateTimeIndicator(positionMs: Long = player?.currentPosition ?: 0L) {
        val total = if (videoDurationMs > 0) videoDurationMs else 0L
        tvTimeIndicator.text = "${formatMs(positionMs)} / ${formatMs(total)}"
    }

    private fun formatMs(ms: Long): String {
        val totalSec = (ms / 1000).coerceAtLeast(0)
        val min = totalSec / 60
        val sec = totalSec % 60
        return "%02d:%02d".format(min, sec)
    }

    // ========================================================================
    // TOOLBAR BUILDING
    // ========================================================================

    private fun buildToolbarModeA() {
        toolbarContainer.removeAllViews()
        addToolButton("Edit", AppIcons.edit(this)) { enterModeB() }
        addToolButton("Audio", AppIcons.audio(this)) {
            pickAudioLauncher.launch(arrayOf("audio/*"))
        }
        addToolButton("Text", AppIcons.text(this)) { showTextDialog() }
        addToolButton("Filters", AppIcons.filter(this)) { showFilterDialog() }
        addToolButton("Ratio", AppIcons.ratio(this)) { showRatioDialog() }
    }

    private fun buildToolbarModeB() {
        toolbarContainer.removeAllViews()
        addToolButton("Back", AppIcons.back(this)) { exitModeB() }
        addToolButton("Split", AppIcons.split(this)) { performSplit() }
        addToolButton(
            if (isMuted) "Unmute" else "Mute",
            if (isMuted) AppIcons.unmute(this) else AppIcons.mute(this)
        ) { performMuteToggle() }
        addToolButton("Speed", AppIcons.speed(this)) { showSpeedDialog() }
        addToolButton("Rotate", AppIcons.rotate(this)) { performRotate() }
        addToolButton("Flip", AppIcons.flip(this)) { performFlip() }
    }

    private fun addToolButton(label: String, icon: android.graphics.drawable.Drawable, onClick: () -> Unit) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            ).apply {
                marginStart = 4
                marginEnd = 4
            }
            setPadding(12, 6, 12, 6)
            isClickable = true
            setOnClickListener { onClick() }
        }

        val iv = ImageView(this).apply {
            setImageDrawable(icon)
            layoutParams = LinearLayout.LayoutParams(28, 28)
        }

        val tv = TextView(this).apply {
            text = label
            textSize = 10f
            setTextColor(Color.parseColor("#9CA3AF"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 2
            }
        }

        container.addView(iv)
        container.addView(tv)
        toolbarContainer.addView(container)
    }

    // ========================================================================
    // MODE B ENTER / EXIT
    // ========================================================================

    private fun enterModeB() {
        if (currentVideoFile == null) return
        isModeB = true
        selectionBorder.visibility = View.VISIBLE
        selectionBorder.setBackgroundColor(Color.parseColor("#338B5CF6"))
        trimHandleLeft.visibility = View.VISIBLE
        trimHandleRight.visibility = View.VISIBLE
        buildToolbarModeB()
    }

    private fun exitModeB() {
        isModeB = false
        selectionBorder.visibility = View.GONE
        trimHandleLeft.visibility = View.GONE
        trimHandleRight.visibility = View.GONE
        buildToolbarModeA()
    }

    // ========================================================================
    // FEATURE: SPLIT
    // ========================================================================

    private fun performSplit() {
        val file = currentVideoFile ?: return
        val pos = player?.currentPosition ?: return
        if (pos <= 0 || pos >= videoDurationMs) {
            showStatus("Move playhead to a valid position", brief = true)
            return
        }
        showChoiceDialog("Split at ${formatMs(pos)}", listOf("Keep Left", "Keep Right")) { choice ->
            val startMs = if (choice == "Keep Left") 0L else pos
            val endMs = if (choice == "Keep Left") pos else videoDurationMs
            runTransformer(
                inputFile = file,
                label = "Splitting...",
                trimStartMs = startMs,
                trimEndMs = endMs
            )
        }
    }

    // ========================================================================
    // FEATURE: MUTE / UNMUTE
    // ========================================================================

    private fun performMuteToggle() {
        val file = currentVideoFile ?: return
        isMuted = !isMuted
        runTransformer(
            inputFile = file,
            label = if (isMuted) "Applying Mute..." else "Restoring Audio...",
            removeAudio = isMuted
        )
        buildToolbarModeB()
    }

    // ========================================================================
    // FEATURE: SPEED
    // ========================================================================

    private fun showSpeedDialog() {
        val options = listOf("0.5x", "1.0x", "1.5x", "2.0x")
        showChoiceDialog("Speed", options) { choice ->
            currentSpeed = when (choice) {
                "0.5x" -> 0.5f
                "1.5x" -> 1.5f
                "2.0x" -> 2.0f
                else -> 1.0f
            }
            performSpeed()
        }
    }

    private fun performSpeed() {
        val file = currentVideoFile ?: return
        runTransformer(
            inputFile = file,
            label = "Applying Speed...",
            speed = currentSpeed
        )
    }

    // ========================================================================
    // FEATURE: ROTATE
    // ========================================================================

    private fun performRotate() {
        val file = currentVideoFile ?: return
        currentRotation = (currentRotation + 90f) % 360f
        runTransformer(
            inputFile = file,
            label = "Rotating...",
            rotationDegrees = currentRotation
        )
    }

    // ========================================================================
    // FEATURE: FLIP
    // ========================================================================

    private fun performFlip() {
        val file = currentVideoFile ?: return
        isFlipped = !isFlipped
        runTransformer(
            inputFile = file,
            label = "Flipping...",
            flipHorizontal = isFlipped
        )
    }

    // ========================================================================
    // FEATURE: FILTERS
    // ========================================================================

    private fun showFilterDialog() {
        val options = listOf("None", "B&W", "Sepia", "Invert")
        showChoiceDialog("Filter", options) { choice ->
            currentFilter = choice
            performFilter()
        }
    }

    private fun performFilter() {
        val file = currentVideoFile ?: return
        if (currentFilter == "None") {
            loadVideoFile(file, addToHistory = false)
            showStatus("Filter: None", brief = true)
            return
        }
        runTransformer(
            inputFile = file,
            label = "Applying $currentFilter...",
            filter = currentFilter
        )
    }

    // ========================================================================
    // FEATURE: ASPECT RATIO
    // ========================================================================

    private fun showRatioDialog() {
        val options = listOf("Original", "9:16", "16:9", "1:1")
        showChoiceDialog("Aspect Ratio", options) { choice ->
            currentAspectRatio = choice
            performRatio()
        }
    }

    private fun performRatio() {
        val file = currentVideoFile ?: return
        if (currentAspectRatio == "Original") {
            showStatus("Ratio: Original", brief = true)
            return
        }
        val ratio = when (currentAspectRatio) {
            "9:16" -> 9f / 16f
            "16:9" -> 16f / 9f
            "1:1" -> 1f
            else -> 0f
        }
        runTransformer(
            inputFile = file,
            label = "Applying $currentAspectRatio...",
            aspectRatio = ratio
        )
    }

    // ========================================================================
    // FEATURE: TEXT OVERLAY
    // ========================================================================

    private fun showTextDialog() {
        val input = EditText(this).apply {
            hint = "Enter text"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
        }
        AlertDialog.Builder(this)
            .setTitle("Add Text Overlay")
            .setView(input)
            .setPositiveButton("Apply") { _, _ ->
                val text = input.text.toString().trim()
                if (text.isNotEmpty()) performTextOverlay(text)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun performTextOverlay(text: String) {
        val file = currentVideoFile ?: return
        runTransformer(
            inputFile = file,
            label = "Adding Text...",
            overlayText = text
        )
    }

    // ========================================================================
    // FEATURE: AUDIO PICK
    // ========================================================================

    private fun handlePickedAudio(uri: Uri) {
        try {
            val audioFile = File(cacheDir, "aura_audio_${System.currentTimeMillis()}.m4a")
            contentResolver.openInputStream(uri)?.use { input ->
                audioFile.outputStream().use { output -> input.copyTo(output) }
            }
            val videoFile = currentVideoFile ?: return
            runAudioMixTransformer(videoFile, audioFile)
        } catch (t: Throwable) {
            showStatus("Failed to load audio: ${t.message}", brief = false)
        }
    }

    // ========================================================================
    // TRANSFORMER CORE
    // ========================================================================

    private fun runTransformer(
        inputFile: File,
        label: String,
        removeAudio: Boolean = false,
        speed: Float? = null,
        rotationDegrees: Float? = null,
        flipHorizontal: Boolean = false,
        filter: String? = null,
        aspectRatio: Float? = null,
        overlayText: String? = null,
        trimStartMs: Long? = null,
        trimEndMs: Long? = null
    ) {
        showStatus(label)
        val outputFile = File(cacheDir, "aura_out_${System.currentTimeMillis()}.mp4")

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(Uri.fromFile(inputFile))
        if (trimStartMs != null || trimEndMs != null) {
            val clipBuilder = MediaItem.ClippingConfiguration.Builder()
            trimStartMs?.let { clipBuilder.setStartPositionMs(it) }
            trimEndMs?.let { clipBuilder.setEndPositionMs(it) }
            mediaItemBuilder.setClippingConfiguration(clipBuilder.build())
        }
        val mediaItem = mediaItemBuilder.build()

        val videoEffects = mutableListOf<Effect>()

        if (rotationDegrees != null && rotationDegrees != 0f) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(rotationDegrees)
                    .build()
            )
        }

        if (flipHorizontal) {
            videoEffects.add(
                ScaleAndRotateTransformation.Builder()
                    .setScale(-1f, 1f)
                    .build()
            )
        }

        if (aspectRatio != null && aspectRatio > 0f) {
            videoEffects.add(
                Presentation.createForAspectRatio(
                    aspectRatio,
                    Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                )
            )
        }

        if (overlayText != null) {
            val overlay = createTextOverlay(overlayText)
            videoEffects.add(OverlayEffect(listOf(overlay)))
        }

        val editedMediaItem = EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(removeAudio)
            .setEffects(
                Effects(
                    emptyList(),
                    videoEffects
                )
            )
            .apply {
                if (speed != null && speed != 1.0f) {
                    setDurationUs((videoDurationMs * 1000L / speed).toLong())
                }
            }
            .build()

        val transformer = Transformer.Builder(this)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    runOnUiThread {
                        hideStatus()
                        loadVideoFile(outputFile, addToHistory = true)
                        showStatus("Done", brief = true)
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    runOnUiThread {
                        hideStatus()
                        showStatus("Error: ${exportException.message}", brief = false)
                    }
                }
            })
            .build()

        activeTransformer = transformer
        try {
            transformer.start(editedMediaItem, outputFile.absolutePath)
        } catch (t: Throwable) {
            hideStatus()
            showStatus("Transform failed: ${t.message}", brief = false)
        }
    }

    // ========================================================================
    // AUDIO MIX TRANSFORMER (FIXED FOR MEDIA3 1.5.1)
    // ========================================================================

    private fun runAudioMixTransformer(videoFile: File, audioFile: File) {
        showStatus("Mixing Audio...")
        val outputFile = File(cacheDir, "aura_out_${System.currentTimeMillis()}.mp4")

        // Video sequence: remove original audio so background audio can replace it
        val videoItem = EditedMediaItem.Builder(
            MediaItem.fromUri(Uri.fromFile(videoFile))
        )
            .setRemoveAudio(true)
            .build()
        val videoSequence = EditedMediaItemSequence(listOf(videoItem))

        // Audio sequence: remove video track, audio only
        val audioItem = EditedMediaItem.Builder(
            MediaItem.fromUri(Uri.fromFile(audioFile))
        )
            .setRemoveVideo(true)
            .build()
        val audioSequence = EditedMediaItemSequence(listOf(audioItem))

        // Composition combines both sequences; audio overlaps video in time
        val composition = Composition.Builder(listOf(videoSequence, audioSequence)).build()

        val transformer = Transformer.Builder(this)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    runOnUiThread {
                        hideStatus()
                        loadVideoFile(outputFile, addToHistory = true)
                        showStatus("Audio mixed", brief = true)
                    }
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    runOnUiThread {
                        hideStatus()
                        showStatus("Audio mix failed: ${exportException.message}", brief = false)
                    }
                }
            })
            .build()

        activeTransformer = transformer
        try {
            transformer.start(composition, outputFile.absolutePath)
        } catch (t: Throwable) {
            hideStatus()
            showStatus("Audio mix failed: ${t.message}", brief = false)
        }
    }

    // ========================================================================
    // TEXT OVERLAY HELPER (FIXED FOR MEDIA3 1.5.1)
    // ========================================================================

    private fun createTextOverlay(text: String): BitmapOverlay {
        return object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                val bmp = Bitmap.createBitmap(400, 100, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 48f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText(text, 200f, 60f, paint)
                return bmp
            }

            override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
                return OverlaySettings.Builder()
                    .setAlphaScale(1f)
                    .build()
            }
        }
    }

    // ========================================================================
    // SAVE TO GALLERY
    // ========================================================================

    private fun saveToGallery() {
        val file = currentVideoFile ?: run {
            showStatus("No video to save", brief = true)
            return
        }
        try {
            val fileName = "AuraEdit_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/AuraEdit")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Video.Media.getContentUri(
                MediaStore.VOLUME_EXTERNAL_PRIMARY
            )
            val uri = contentResolver.insert(collection, values)
            if (uri != null) {
                contentResolver.openOutputStream(uri)?.use { out ->
                    file.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                showStatus("Saved to Movies/AuraEdit", brief = true)
            } else {
                showStatus("Save failed: null uri", brief = false)
            }
        } catch (t: Throwable) {
            showStatus("Save failed: ${t.message}", brief = false)
        }
    }

    // ========================================================================
    // STATUS PILL
    // ========================================================================

    private fun showStatus(message: String, brief: Boolean = false) {
        statusPill.text = message
        statusPill.visibility = View.VISIBLE
        if (brief) {
            statusPill.postDelayed({
                if (statusPill.text == message) {
                    statusPill.visibility = View.GONE
                }
            }, 1500)
        }
    }

    private fun hideStatus() {
        statusPill.visibility = View.GONE
    }

    // ========================================================================
    // DIALOG HELPER
    // ========================================================================

    private fun showChoiceDialog(title: String, options: List<String>, onPick: (String) -> Unit) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setItems(options.toTypedArray()) { _, which ->
                onPick(options[which])
            }
            .show()
    }
}
