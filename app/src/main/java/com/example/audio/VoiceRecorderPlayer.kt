package com.example.audio

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class VoiceRecordingState(
  val isRecording: Boolean = false,
  val durationMs: Long = 0L,
  val currentFilePath: String? = null,
)

data class VoicePlaybackState(
  val playingMessageId: String? = null,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
)

class VoiceRecorderPlayer(private val context: Context) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
  private var recorder: MediaRecorder? = null
  private var player: MediaPlayer? = null
  private var recordTimerJob: Job? = null
  private var playbackTimerJob: Job? = null
  private var recordStartTime = 0L

  private val _recordingState = MutableStateFlow(VoiceRecordingState())
  val recordingState: StateFlow<VoiceRecordingState> = _recordingState.asStateFlow()

  private val _playbackState = MutableStateFlow(VoicePlaybackState())
  val playbackState: StateFlow<VoicePlaybackState> = _playbackState.asStateFlow()

  fun voiceNotesDir(): File {
    return File(context.filesDir, "voice_notes").apply { if (!exists()) mkdirs() }
  }

  fun startRecording(): Boolean {
    stopRecording()
    val outputFile = File(voiceNotesDir(), "voice_${System.currentTimeMillis()}.m4a")
    val mr =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(context)
      } else {
        @Suppress("DEPRECATION") MediaRecorder()
      }

    return runCatching {
        mr.setAudioSource(MediaRecorder.AudioSource.MIC)
        mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        mr.setAudioSamplingRate(16000)
        mr.setAudioEncodingBitRate(32000)
        mr.setOutputFile(outputFile.absolutePath)
        mr.prepare()
        mr.start()
        recorder = mr
        recordStartTime = System.currentTimeMillis()
        _recordingState.value =
          VoiceRecordingState(
            isRecording = true,
            durationMs = 0L,
            currentFilePath = outputFile.absolutePath,
          )
        recordTimerJob =
          scope.launch {
            while (isActive && _recordingState.value.isRecording) {
              _recordingState.value =
                _recordingState.value.copy(
                  durationMs = System.currentTimeMillis() - recordStartTime
                )
              delay(100)
            }
          }
        true
      }
      .getOrElse {
        runCatching { mr.release() }
        recorder = null
        false
      }
  }

  fun stopRecording(): Pair<File, Long>? {
    recordTimerJob?.cancel()
    recordTimerJob = null
    val state = _recordingState.value
    val path = state.currentFilePath
    val elapsed = if (recordStartTime > 0L) System.currentTimeMillis() - recordStartTime else state.durationMs
    runCatching { recorder?.stop() }
    runCatching { recorder?.release() }
    recorder = null
    _recordingState.value = VoiceRecordingState()
    if (path == null) return null
    val file = File(path)
    return if (file.exists() && file.length() > 0L) file to elapsed else null
  }

  fun cancelRecording() {
    val path = _recordingState.value.currentFilePath
    stopRecording()
    if (path != null) {
      runCatching { File(path).delete() }
    }
  }

  fun togglePlayPause(messageId: String, filePath: String) {
    val current = _playbackState.value
    if (current.playingMessageId == messageId && player != null) {
      if (current.isPlaying) {
        runCatching { player?.pause() }
        _playbackState.value = current.copy(isPlaying = false)
      } else {
        runCatching { player?.start() }
        _playbackState.value = current.copy(isPlaying = true)
        startPlaybackProgressLoop(messageId)
      }
      return
    }

    stopPlayback()
    val file = File(filePath)
    if (!file.exists()) return

    val mp = MediaPlayer()
    runCatching {
      mp.setDataSource(file.absolutePath)
      mp.prepare()
      mp.setOnCompletionListener { stopPlayback() }
      mp.start()
      player = mp
      _playbackState.value =
        VoicePlaybackState(
          playingMessageId = messageId,
          isPlaying = true,
          positionMs = 0L,
          durationMs = mp.duration.toLong().coerceAtLeast(1L),
        )
      startPlaybackProgressLoop(messageId)
    }.onFailure {
      runCatching { mp.release() }
    }
  }

  private fun startPlaybackProgressLoop(messageId: String) {
    playbackTimerJob?.cancel()
    playbackTimerJob =
      scope.launch {
        while (isActive && _playbackState.value.isPlaying && _playbackState.value.playingMessageId == messageId) {
          val pos = runCatching { player?.currentPosition?.toLong() }.getOrNull() ?: 0L
          _playbackState.value = _playbackState.value.copy(positionMs = pos)
          delay(100)
        }
      }
  }

  fun stopPlayback() {
    playbackTimerJob?.cancel()
    playbackTimerJob = null
    runCatching { player?.stop() }
    runCatching { player?.release() }
    player = null
    _playbackState.value = VoicePlaybackState()
  }

  fun deleteVoiceFile(filePath: String?) {
    if (filePath.isNullOrBlank()) return
    if (_playbackState.value.playingMessageId != null) stopPlayback()
    runCatching { File(filePath).delete() }
  }
}
