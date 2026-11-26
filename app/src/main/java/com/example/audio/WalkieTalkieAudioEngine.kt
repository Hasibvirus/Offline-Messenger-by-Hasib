package com.example.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import java.io.InputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WalkieTalkieAudioEngine(private val context: Context) {

  companion object {
    const val SAMPLE_RATE = 16_000
    const val CHANNEL_IN = AudioFormat.CHANNEL_IN_MONO
    const val CHANNEL_OUT = AudioFormat.CHANNEL_OUT_MONO
    const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

  private val isRecording = AtomicBoolean(false)
  private val isMuted = AtomicBoolean(false)
  private var recordJob: Job? = null
  private var playJob: Job? = null
  private var pipedOutputStream: PipedOutputStream? = null
  private var activeFocusRequest: AudioFocusRequest? = null

  private var onInterruptionCallback: (() -> Unit)? = null

  private val focusChangeListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      if (
        focusChange == AudioManager.AUDIOFOCUS_LOSS ||
          focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
      ) {
        stopTransmission()
        onInterruptionCallback?.invoke()
      }
    }

  fun setMuted(muted: Boolean) {
    isMuted.set(muted)
  }

  /**
   * Starts capturing microphone PCM audio and returns a PipedInputStream suitable
   * for Nearby Connections Payload.fromStream().
   */
  @SuppressLint("MissingPermission")
  fun startTransmission(onAudioInterrupted: () -> Unit): InputStream? {
    stopTransmission()
    onInterruptionCallback = onAudioInterrupted

    val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_IN, ENCODING)
    if (minBuf <= 0) return null
    val bufferSize = maxOf(minBuf * 2, 4096)

    val recorder =
      runCatching {
          AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            SAMPLE_RATE,
            CHANNEL_IN,
            ENCODING,
            bufferSize,
          )
        }
        .getOrNull() ?: return null

    if (recorder.state != AudioRecord.STATE_INITIALIZED) {
      recorder.release()
      return null
    }

    if (!requestFocus()) {
      recorder.release()
      return null
    }

    val pipedIn = PipedInputStream(bufferSize * 4)
    val pipedOut = PipedOutputStream(pipedIn)
    pipedOutputStream = pipedOut
    isRecording.set(true)

    recordJob =
      scope.launch {
        val buffer = ByteArray(bufferSize / 2)
        val silence = ByteArray(buffer.size)
        try {
          recorder.startRecording()
          while (isRecording.get()) {
            val read = recorder.read(buffer, 0, buffer.size)
            if (read > 0) {
              if (isMuted.get()) {
                pipedOut.write(silence, 0, read)
              } else {
                pipedOut.write(buffer, 0, read)
              }
              pipedOut.flush()
            }
          }
        } catch (_: Throwable) {
          // Stream closed or connection dropped
        } finally {
          runCatching { recorder.stop() }
          runCatching { recorder.release() }
          runCatching { pipedOut.close() }
          abandonFocus()
        }
      }

    return pipedIn
  }

  fun stopTransmission() {
    isRecording.set(false)
    runCatching { pipedOutputStream?.close() }
    pipedOutputStream = null
    recordJob?.cancel()
    recordJob = null
    abandonFocus()
  }

  fun playIncomingStream(inputStream: InputStream, onPlaybackFinished: () -> Unit) {
    stopPlayback()
    val minBuf = AudioTrack.getMinBufferSize(SAMPLE_RATE, CHANNEL_OUT, ENCODING)
    if (minBuf <= 0) {
      onPlaybackFinished()
      return
    }
    val bufferSize = maxOf(minBuf * 2, 4096)

    val track =
      AudioTrack.Builder()
        .setAudioAttributes(
          AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        )
        .setAudioFormat(
          AudioFormat.Builder()
            .setEncoding(ENCODING)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(CHANNEL_OUT)
            .build()
        )
        .setBufferSizeInBytes(bufferSize)
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()

    playJob =
      scope.launch {
        val buffer = ByteArray(bufferSize / 2)
        try {
          track.play()
          while (true) {
            val read = inputStream.read(buffer)
            if (read == -1) break
            if (read > 0) {
              track.write(buffer, 0, read)
            }
          }
        } catch (_: Throwable) {
          // Stream terminated
        } finally {
          runCatching { track.stop() }
          runCatching { track.release() }
          runCatching { inputStream.close() }
          onPlaybackFinished()
        }
      }
  }

  fun stopPlayback() {
    playJob?.cancel()
    playJob = null
  }

  fun release() {
    stopTransmission()
    stopPlayback()
  }

  @Suppress("DEPRECATION")
  private fun requestFocus(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val req =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
              .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
              .build()
          )
          .setOnAudioFocusChangeListener(focusChangeListener)
          .build()
      activeFocusRequest = req
      audioManager.requestAudioFocus(req) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    } else {
      audioManager.requestAudioFocus(
        focusChangeListener,
        AudioManager.STREAM_VOICE_CALL,
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK,
      ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }
  }

  @Suppress("DEPRECATION")
  private fun abandonFocus() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      activeFocusRequest?.let { runCatching { audioManager.abandonAudioFocusRequest(it) } }
      activeFocusRequest = null
    } else {
      runCatching { audioManager.abandonAudioFocus(focusChangeListener) }
    }
  }
}
