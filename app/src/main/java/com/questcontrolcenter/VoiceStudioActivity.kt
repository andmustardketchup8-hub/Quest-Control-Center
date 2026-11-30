package com.questcontrolcenter

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.ActivityCompat
import kotlin.math.PI
import kotlin.math.sin

/**
 * Local voice-effects and soundboard prototype.
 * Android/Quest does not expose a supported system-wide virtual microphone,
 * so processed audio is monitored locally and is not injected into other games.
 */
class VoiceStudioActivity : Activity() {
    private val bg = Color.rgb(8, 20, 31)
    private val panel = Color.rgb(15, 39, 54)
    private val cyan = Color.rgb(50, 210, 190)
    private val muted = Color.rgb(165, 190, 200)
    private var selectedEffect = "Normal"
    @Volatile private var running = false
    private var audioThread: Thread? = null
    private var recorder: AudioRecord? = null
    private var track: AudioTrack? = null
    private var soundPlayer: MediaPlayer? = null
    private var importedSound: Uri? = null
    private lateinit var status: TextView
    private lateinit var effectStatus: TextView

    private fun label(value: String, size: Float = 15f, color: Int = Color.WHITE) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            setPadding(4, 8, 4, 8)
        }

    private fun actionButton(value: String, action: () -> Unit) =
        Button(this).apply {
            text = value
            isAllCaps = false
            setOnClickListener { action() }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        render()
    }

    private fun render() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 12, 18, 12)
            setBackgroundColor(bg)
        }
        root.addView(label("QUEST VOICE STUDIO", 22f, cyan))
        root.addView(label("Voice effects • Soundboard • Quest 3 / 3S", 13f, muted))
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        content.addView(label("VOICE EFFECT", 17f, cyan))
        effectStatus = label("Selected: $selectedEffect", 15f)
        content.addView(effectStatus)
        listOf("Normal", "Deep", "High", "Robot", "Radio", "Echo").forEach { effect ->
            content.addView(actionButton(effect) {
                selectedEffect = effect
                effectStatus.text = "Selected: $selectedEffect"
            })
        }

        content.addView(label("MICROPHONE TEST", 17f, cyan))
        content.addView(label("Start monitoring to hear the selected effect through the headset. Allow microphone access when asked.", 13f, muted))
        content.addView(actionButton("Start voice monitor") { requestAndStart() })
        content.addView(actionButton("Stop voice monitor") { stopMonitor() })
        status = label("Status: stopped", 14f, muted)
        content.addView(status)

        content.addView(label("SOUNDBOARD", 17f, cyan))
        content.addView(label("Import an audio file, then play it here. This local playback is a test and is not automatically sent into a game's voice chat.", 13f, muted))
        content.addView(actionButton("Import sound") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "audio/*"
            }
            startActivityForResult(intent, 71)
        })
        content.addView(actionButton("Play imported sound") { playImportedSound() })
        content.addView(actionButton("Stop sound") { stopSound() })
        content.addView(actionButton("Play test beep") { playBeep() })
        content.addView(actionButton("Back to Quest Control Center") { finish() })

        content.addView(label(
            "GAME COMPATIBILITY: A normal Quest app cannot replace the microphone input of every other app. Each game must provide an approved voice-chat integration or audio input route. This build does not claim universal game support.",
            13f, muted
        ))
        setContentView(root)
    }

    private fun requestAndStart() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 72)
        } else startMonitor()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 72 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startMonitor()
        } else if (requestCode == 72) {
            status.text = "Status: microphone permission not granted"
        }
    }

    private fun startMonitor() {
        if (running) return
        val rate = 44100
        val minIn = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val minOut = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minIn <= 0 || minOut <= 0) {
            status.text = "Status: audio device unavailable"
            return
        }
        try {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC, rate,
                AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                maxOf(minIn * 2, 4096)
            )
            track = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(minOut * 2, 4096))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
            if (recorder?.state != AudioRecord.STATE_INITIALIZED || track?.state != AudioTrack.STATE_INITIALIZED) {
                stopMonitor()
                status.text = "Status: could not initialize headset audio"
                return
            }
            running = true
            recorder?.startRecording()
            track?.play()
            status.text = "Status: monitoring locally • $selectedEffect"
            audioThread = Thread {
                val input = ShortArray(1024)
                val echo = ShortArray(rate / 3)
                var echoIndex = 0
                var previous = 0.0
                var phase = 0.0
                while (running) {
                    val count = recorder?.read(input, 0, input.size) ?: -1
                    if (count <= 0) continue
                    val effect = selectedEffect
                    val pitch = when (effect) { "Deep" -> 0.78; "High" -> 1.22; else -> 1.0 }
                    val outCount = (count / pitch).toInt().coerceAtLeast(1)
                    val output = ShortArray(outCount)
                    for (i in 0 until outCount) {
                        val sourceIndex = (i * pitch).toInt().coerceIn(0, count - 1)
                        var sample = input[sourceIndex].toDouble()
                        when (effect) {
                            "Robot" -> {
                                sample *= sin(phase)
                                phase += 2.0 * PI * 34.0 / rate
                                if (phase > 2.0 * PI) phase -= 2.0 * PI
                            }
                            "Radio" -> {
                                val highPassed = sample - previous * 0.94
                                previous = sample
                                sample = (highPassed / 5.0).toInt().toDouble() * 5.0
                            }
                            "Echo" -> {
                                val delayed = echo[echoIndex].toDouble()
                                sample += delayed * 0.42
                                echo[echoIndex] = sample.toInt().coerceIn(-32768, 32767).toShort()
                                echoIndex = (echoIndex + 1) % echo.size
                            }
                        }
                        output[i] = sample.toInt().coerceIn(-32768, 32767).toShort()
                    }
                    track?.write(output, 0, output.size)
                }
            }.apply { name = "QuestVoiceMonitor"; start() }
        } catch (e: Exception) {
            stopMonitor()
            status.text = "Status: audio error — ${e.message ?: "unknown"}"
        }
    }

    private fun stopMonitor() {
        running = false
        try { audioThread?.join(300) } catch (_: InterruptedException) {}
        audioThread = null
        try { recorder?.stop() } catch (_: Exception) {}
        try { recorder?.release() } catch (_: Exception) {}
        try { track?.pause(); track?.flush(); track?.release() } catch (_: Exception) {}
        recorder = null
        track = null
        if (::status.isInitialized) status.text = "Status: stopped"
    }

    private fun playImportedSound() {
        val uri = importedSound
        if (uri == null) {
            Toast.makeText(this, "Import a sound first", Toast.LENGTH_SHORT).show()
            return
        }
        stopSound()
        try {
            soundPlayer = MediaPlayer().apply {
                setDataSource(this@VoiceStudioActivity, uri)
                setOnPreparedListener { it.start() }
                setOnCompletionListener { it.release(); if (soundPlayer === it) soundPlayer = null }
                prepareAsync()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "Could not play this audio file", Toast.LENGTH_LONG).show()
        }
    }

    private fun stopSound() {
        try { soundPlayer?.stop() } catch (_: Exception) {}
        try { soundPlayer?.release() } catch (_: Exception) {}
        soundPlayer = null
    }

    private fun playBeep() {
        Thread {
            val rate = 44100
            val samples = ShortArray(rate / 3) { i ->
                (sin(2.0 * PI * 660.0 * i / rate) * 6500).toInt().toShort()
            }
            val min = AudioTrack.getMinBufferSize(rate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val player = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(maxOf(min, samples.size * 2))
                .setTransferMode(AudioTrack.MODE_STREAM).build()
            try { player.play(); player.write(samples, 0, samples.size) } finally { player.stop(); player.release() }
        }.start()
    }

    @Deprecated("Deprecated in Android")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 71 && resultCode == RESULT_OK) {
            importedSound = data?.data
            importedSound?.let {
                try { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                Toast.makeText(this, "Sound imported", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onPause() {
        stopMonitor()
        super.onPause()
    }

    override fun onDestroy() {
        stopMonitor()
        stopSound()
        super.onDestroy()
    }
}
