package com.projectx.pa.wake

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import com.k2fsa.sherpa.onnx.getFeatureConfig
import kotlin.concurrent.thread

private const val RATE = 16_000

// The model files the build puts in the app (android/app/build.gradle.kts, fetchWakeModel).
private const val MODEL = "wake/model"

/**
 * Spots "Hey Z" on the phone (D-040). Sound goes from the microphone straight into the spotter in
 * memory, a tenth of a second at a time; nothing is saved or sent anywhere. [onWake] is called on
 * the spotter's own thread.
 */
class WakeSpotter(private val context: Context, private val onWake: () -> Unit) {
    @Volatile
    private var running = false
    private var worker: Thread? = null
    private var spotter: KeywordSpotter? = null

    /** Starts spotting. False if the microphone is not allowed or the spotter could not start. */
    fun start(): Boolean {
        if (running) return true
        if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            return false
        }
        val ready = spotter ?: try {
            KeywordSpotter(assetManager = context.assets, config = config()).also { spotter = it }
        } catch (_: Throwable) {
            // A missing model or a phone the spotter cannot run on: hands-free stays off.
            return false
        }
        val mic = openMic() ?: return false
        running = true
        worker = thread(name = "hey-z", isDaemon = true) { spot(ready, mic) }
        return true
    }

    /** Stops spotting and lets go of the microphone. */
    fun stop() {
        running = false
        worker?.join(500)
        worker = null
    }

    /** Stops for good. */
    fun close() {
        stop()
        spotter?.release()
        spotter = null
    }

    private fun config() = KeywordSpotterConfig(
        featConfig = getFeatureConfig(sampleRate = RATE, featureDim = 80),
        modelConfig = OnlineModelConfig(
            transducer = OnlineTransducerModelConfig(
                encoder = "$MODEL/encoder.int8.onnx",
                decoder = "$MODEL/decoder.onnx",
                joiner = "$MODEL/joiner.int8.onnx",
            ),
            tokens = "$MODEL/tokens.txt",
            modelType = "zipformer2",
        ),
        keywordsFile = "wake/keywords.txt",
    )

    @SuppressLint("MissingPermission") // Checked in start().
    private fun openMic(): AudioRecord? {
        val bytes = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (bytes <= 0) return null
        val mic = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bytes * 2,
            )
        } catch (_: RuntimeException) {
            return null
        }
        if (mic.state != AudioRecord.STATE_INITIALIZED) {
            mic.release()
            return null
        }
        return mic
    }

    private fun spot(spotter: KeywordSpotter, mic: AudioRecord) {
        val stream = spotter.createStream()
        val buffer = ShortArray(RATE / 10)
        var lastWake: Long? = null
        try {
            mic.startRecording()
            while (running) {
                val read = mic.read(buffer, 0, buffer.size)
                if (read <= 0) continue
                stream.acceptWaveform(FloatArray(read) { buffer[it] / 32_768f }, sampleRate = RATE)
                while (spotter.isReady(stream)) {
                    spotter.decode(stream)
                    val keyword = spotter.getResult(stream).keyword
                    if (keyword.isBlank()) continue
                    // The spotter must be reset right after each hit.
                    spotter.reset(stream)
                    val now = SystemClock.elapsedRealtime()
                    if (isNewWake(keyword, now, lastWake)) {
                        lastWake = now
                        onWake()
                    }
                }
            }
        } catch (_: RuntimeException) {
            // The microphone was taken or failed; the service starts again when it can.
        } finally {
            stream.release()
            try {
                mic.stop()
            } catch (_: RuntimeException) {
            }
            mic.release()
        }
    }
}
