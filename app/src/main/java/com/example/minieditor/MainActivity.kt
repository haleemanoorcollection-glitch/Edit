package com.example.minieditor

import android.content.ContentValues
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import java.io.File
import java.io.FileInputStream
import java.util.Locale

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    private lateinit var playerView: PlayerView
    private lateinit var tvStatus: TextView
    private lateinit var tvStartTime: TextView
    private lateinit var tvEndTime: TextView
    private lateinit var seekStart: SeekBar
    private lateinit var seekEnd: SeekBar

    private var player: ExoPlayer? = null
    private var currentVideoUri: Uri? = null
    private var currentVideoFile: File? = null
    private var videoDurationMs: Long = 0L

    private val pickVideoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            loadNewVideo(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            setContentView(R.layout.activity_main)

            playerView = findViewById(R.id.playerView)
            tvStatus = findViewById(R.id.tvStatus)
            tvStartTime = findViewById(R.id.tvStartTime)
            tvEndTime = findViewById(R.id.tvEndTime)
            seekStart = findViewById(R.id.seekStart)
            seekEnd = findViewById(R.id.seekEnd)

            player = ExoPlayer.Builder(this).build()
            playerView.player = player

            findViewById<ImageButton>(R.id.btnAddVideo).setOnClickListener {
                pickVideoLauncher.launch("video/*")
            }

            findViewById<ImageButton>(R.id.btnSaveGallery).setOnClickListener {
                saveVideoToGallery()
            }

            setupTrimSeekBars()
            setupTools()
        } catch (e: Throwable) {
            val errView = TextView(this).apply {
                text = "Startup Error:\n${e.stackTraceToString()}"
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.BLACK)
                setPadding(32, 64, 32, 32)
            }
            setContentView(errView)
        }
    }
    private fun setupTrimSeekBars() {
        val listener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (seekBar?.id == R.id.seekStart && progress >= seekEnd.progress) {
                    seekStart.progress = (seekEnd.progress - 1).coerceAtLeast(0)
                } else if (seekBar?.id == R.id.seekEnd && progress <= seekStart.progress) {
                    seekEnd.progress = (seekStart.progress + 1).coerceAtMost(100)
                }
                if (videoDurationMs > 0) {
                    val startMs = ((seekStart.progress / 100f) * videoDurationMs).toLong()
                    val endMs = ((seekEnd.progress / 100f) * videoDurationMs).toLong()
                    tvStartTime.text = "Start: ${formatTime(startMs)}"
                    tvEndTime.text = "End: ${formatTime(endMs)}"
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        }
        seekStart.setOnSeekBarChangeListener(listener)
        seekEnd.setOnSeekBarChangeListener(listener)
    }

    private fun setupTools() {
        findViewById<LinearLayout>(R.id.toolTrim).setOnClickListener {
            if (videoDurationMs <= 0L) {
                tvStatus.text = "Load a video first"
                return@setOnClickListener
            }
            val startMs = ((seekStart.progress / 100f) * videoDurationMs).toLong()
            val endMs = ((seekEnd.progress / 100f) * videoDurationMs).toLong()
            if (endMs - startMs < 500L) {
                tvStatus.text = "Trim range too short"
                return@setOnClickListener
            }
            applyEdit(false, emptyList(), startMs, endMs, "Trim")
        }

        findViewById<LinearLayout>(R.id.toolMute).setOnClickListener {
            applyEdit(true, emptyList(), actionName = "Mute")
        }

        findViewById<LinearLayout>(R.id.toolRotate).setOnClickListener {
            val rotate = ScaleAndRotateTransformation.Builder().setRotationDegrees(90f).build()
            applyEdit(false, listOf(rotate), actionName = "Rotate")
        }

        findViewById<LinearLayout>(R.id.toolBW).setOnClickListener {
            val bw = RgbFilter.createGrayscaleFilter()
            applyEdit(false, listOf(bw), actionName = "B&W Filter")
        }
    }

    private fun loadNewVideo(uri: Uri) {
        currentVideoUri = uri
        currentVideoFile = null
        setupDuration(uri)
        tvStatus.text = "Ready to edit"
        playVideo(uri)
    }

    private fun setupDuration(uri: Uri) {
        try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(this, uri)
            val timeStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            retriever.release()
            videoDurationMs = timeStr?.toLongOrNull() ?: 0L
            seekStart.progress = 0
            seekEnd.progress = 100
            tvStartTime.text = "Start: 00:00"
            tvEndTime.text = "End: ${formatTime(videoDurationMs)}"
        } catch (e: Exception) {
            videoDurationMs = 0L
        }
    }

    private fun applyEdit(
        removeAudio: Boolean,
        effects: List<Effect>,
        startMs: Long? = null,
        endMs: Long? = null,
        actionName: String
    ) {
        val uri = currentVideoUri ?: run {
            tvStatus.text = "Tap + to load video"
            return
        }
        tvStatus.text = "Applying $actionName..."

        val outputFile = File(cacheDir, "aura_edit_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) outputFile.delete()

        val itemBuilder = MediaItem.Builder().setUri(uri)
        if (startMs != null && endMs != null) {
            itemBuilder.setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(startMs)
                    .setEndPositionMs(endMs)
                    .build()
            )
        }

        val editedItem = EditedMediaItem.Builder(itemBuilder.build())
            .setRemoveAudio(removeAudio)
            .setEffects(Effects(emptyList(), effects))
            .build()

        Transformer.Builder(this)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    val newUri = Uri.fromFile(outputFile)
                    currentVideoUri = newUri
                    currentVideoFile = outputFile
                    setupDuration(newUri)
                    tvStatus.text = "$actionName applied"
                    playVideo(newUri)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    tvStatus.text = "Error: ${exportException.message}"
                }
            })
            .build()
            .start(editedItem, outputFile.absolutePath)
    }

    private fun saveVideoToGallery() {
        val uri = currentVideoUri ?: run {
            Toast.makeText(this, "No video to save", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val fileName = "AuraEdit_${System.currentTimeMillis()}.mp4"
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AuraEdit")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val itemUri = contentResolver.insert(collection, values)
            if (itemUri != null) {
                contentResolver.openOutputStream(itemUri)?.use { out ->
                    val input = if (currentVideoFile != null) FileInputStream(currentVideoFile!!) else contentResolver.openInputStream(uri)
                    input?.use { it.copyTo(out) }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    contentResolver.update(itemUri, values, null, null)
                }
                tvStatus.text = "Saved to Gallery (Movies/AuraEdit)"
                Toast.makeText(this, "Saved to Gallery!", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            tvStatus.text = "Save failed: ${e.message}"
        }
    }

    private fun playVideo(uri: Uri) {
        player?.setMediaItem(MediaItem.fromUri(uri))
        player?.prepare()
        player?.play()
    }

    private fun formatTime(ms: Long): String {
        val totalSeconds = ms / 1000
        return String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
    }
}
