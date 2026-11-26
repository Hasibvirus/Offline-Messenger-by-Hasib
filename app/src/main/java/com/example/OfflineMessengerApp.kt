package com.example

import android.app.Application
import com.example.audio.VoiceRecorderPlayer
import com.example.audio.WalkieTalkieAudioEngine
import com.example.data.local.AppDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.MessagingRepository
import com.example.network.ConnectionManager
import com.example.network.LocalConnectivityMonitor
import com.example.network.NearbyCommunicationManager
import com.example.security.CryptoManager
import com.example.service.LocalCleanupWorker
import com.example.service.OfflineMeshForegroundService

class OfflineMessengerApp : Application() {

  lateinit var repository: MessagingRepository
    private set

  override fun onCreate() {
    super.onCreate()
    OfflineMeshForegroundService.ensureChannels(this)
    LocalCleanupWorker.schedule(this)

    val db = AppDatabase.getInstance(this)
    val prefs = PreferencesRepository(this)
    val crypto = CryptoManager()
    val nearby = NearbyCommunicationManager(this)
    val connectionManager = ConnectionManager()
    val connectivityMonitor = LocalConnectivityMonitor(this)
    val walkieAudio = WalkieTalkieAudioEngine(this)
    val voiceRecorderPlayer = VoiceRecorderPlayer(this)

    repository =
      MessagingRepository(
        context = this,
        db = db,
        prefs = prefs,
        crypto = crypto,
        nearby = nearby,
        connectionManager = connectionManager,
        connectivityMonitor = connectivityMonitor,
        walkieAudio = walkieAudio,
        voiceRecorderPlayer = voiceRecorderPlayer,
      )
  }
}
