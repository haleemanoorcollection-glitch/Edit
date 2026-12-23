package com.example.minieditor

import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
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

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {

    private lateinit var playerView: PlayerView
    private lateinit var tvStatus: TextView
    private var player: ExoPlayer? = null
    private var selectedVideoUri: Uri? = null

    private val pickVideoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedVideoUri = uri
            tvStatus.text = "Video load ho gayi! Neeche se koi edit chunein."
            playVideo(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        playerView = findViewById(R.id.playerView)
        tvStatus = findViewById(R.id.tvStatus)

        player = ExoPlayer.Builder(this).build()
        playerView.player = player

        findViewById<Button>(R.id.btnSelect).setOnClickListener {
            pickVideoLauncher.launch("video/*")
        }

        findViewById<Button>(R.id.btnMute).setOnClickListener {
            applyEdit(removeAudio = true, effects = emptyList(), actionName = "Mute")
        }

        findViewById<Button>(R.id.btnRotate).setOnClickListener {
            val rotateEffect = ScaleAndRotateTransformation.Builder()
                .setRotationDegrees(90f)
                .build()
            applyEdit(removeAudio = false, effects = listOf(rotateEffect), actionName = "Rotate 90°")
        }

        findViewById<Button>(R.id.btnBW).setOnClickListener {
            val bwFilter = RgbFilter.createGrayscaleFilter()
            applyEdit(removeAudio = false, effects = listOf(bwFilter), actionName = "B&W Filter")
        }
    }

    private fun applyEdit(removeAudio: Boolean, effects: List<Effect>, actionName: String) {
        val uri = selectedVideoUri
        if (uri == null) {
            tvStatus.text = "Pehle video select karein!"
            return
        }

        tvStatus.text = "$actionName apply ho raha hai... Intezaar karein"

        val outputFile = File(cacheDir, "edited_${System.currentTimeMillis()}.mp4")
        if (outputFile.exists()) outputFile.delete()

        val mediaItem = MediaItem.fromUri(uri)
        val editedMediaItem = EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(removeAudio)
            .setEffects(Effects(emptyList(), effects))
            .build()

        val transformer = Transformer.Builder(this)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    tvStatus.text = "Mukammal! $actionName lag gaya."
                    val newUri = Uri.fromFile(outputFile)
                    selectedVideoUri = newUri
                    playVideo(newUri)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    tvStatus.text = "Error: ${exportException.message}"
                }
            })
            .build()

        transformer.start(editedMediaItem, outputFile.absolutePath)
    }

    private fun playVideo(uri: Uri) {
        player?.setMediaItem(MediaItem.fromUri(uri))
        player?.prepare()
        player?.play()
    }

    override fun onDestroy() {
        super.onDestroy()
        player?.release()
    }
}
