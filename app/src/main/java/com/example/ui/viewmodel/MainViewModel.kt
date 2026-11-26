package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.audio.VoicePlaybackState
import com.example.audio.VoiceRecordingState
import com.example.data.repository.MessagingRepository
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.FileTransferItem
import com.example.model.GroupMember
import com.example.model.LanguageMode
import com.example.model.LocalConnectivityInfo
import com.example.model.MemberRole
import com.example.model.PeerDevice
import com.example.model.PollWithOptions
import com.example.model.RoomType
import com.example.model.SosAlertItem
import com.example.model.ThemeMode
import com.example.model.UserProfile
import com.example.model.WalkieState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(private val repo: MessagingRepository) : ViewModel() {

  val profile: StateFlow<UserProfile?> =
    repo.profile.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val onboardingCompleted: StateFlow<Boolean?> =
    repo.onboardingCompleted
      .map<Boolean, Boolean?> { it }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  val themeMode: StateFlow<ThemeMode> =
    repo.themeMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.DARK)

  val languageMode: StateFlow<LanguageMode> =
    repo.languageMode.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      LanguageMode.ENGLISH,
    )

  val autoAcceptTrusted: StateFlow<Boolean> =
    repo.prefs.autoAcceptTrusted.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val preferHighBandwidthWifi: StateFlow<Boolean> =
    repo.prefs.preferHighBandwidthWifi.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      true,
    )

  val sosVibrate: StateFlow<Boolean> =
    repo.prefs.sosVibrate.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val allRooms: StateFlow<List<ChatRoom>> =
    repo.allRooms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val privateRooms: StateFlow<List<ChatRoom>> =
    repo.privateRooms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val groupRooms: StateFlow<List<ChatRoom>> =
    repo.groupRooms.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val peers: StateFlow<List<PeerDevice>> =
    repo.peers
      .map { it.values.sortedByDescending { p -> p.lastSeenAt } }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val connectivityInfo: StateFlow<LocalConnectivityInfo> = repo.connectivityInfo
  val isAdvertising: StateFlow<Boolean> = repo.isAdvertising
  val isDiscovering: StateFlow<Boolean> = repo.isDiscovering
  val nearbyError: StateFlow<String?> = repo.nearbyError
  val statusBanner: StateFlow<String?> = repo.statusBanner

  val walkieState: StateFlow<WalkieState> = repo.walkieState
  val voiceRecordingState: StateFlow<VoiceRecordingState> = repo.voiceRecordingState
  val voicePlaybackState: StateFlow<VoicePlaybackState> = repo.voicePlaybackState

  val allPolls: StateFlow<List<PollWithOptions>> = repo.allPolls
  val sosAlerts: StateFlow<List<SosAlertItem>> =
    repo.sosAlerts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val activeSosAlerts: StateFlow<List<SosAlertItem>> =
    repo.activeSosAlerts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val fileTransfers: StateFlow<List<FileTransferItem>> =
    repo.fileTransfers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
  val voiceMessages: StateFlow<List<ChatMessage>> =
    repo.voiceMessages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _historyQuery = MutableStateFlow("")
  val historyQuery: StateFlow<String> = _historyQuery.asStateFlow()

  @Suppress("OPT_IN_USAGE")
  val searchedMessages: StateFlow<List<ChatMessage>> =
    _historyQuery
      .flatMapLatest { q ->
        if (q.isBlank()) repo.allMessages else repo.searchMessages(q.trim())
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  fun observeRoom(roomId: String): Flow<ChatRoom?> = repo.observeRoom(roomId)
  fun observeMessages(roomId: String): Flow<List<ChatMessage>> = repo.observeMessages(roomId)
  fun observeMembers(roomId: String): Flow<List<GroupMember>> = repo.observeMembers(roomId)

  fun completeOnboarding() {
    viewModelScope.launch { repo.prefs.setOnboardingCompleted(true) }
  }

  fun saveProfile(name: String, bio: String, avatarUri: String?, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      repo.saveProfile(name, bio, avatarUri)
      onDone()
    }
  }

  fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repo.prefs.setThemeMode(mode) }
  fun setLanguageMode(mode: LanguageMode) = viewModelScope.launch { repo.prefs.setLanguageMode(mode) }
  fun setAutoAcceptTrusted(enabled: Boolean) =
    viewModelScope.launch { repo.prefs.setAutoAcceptTrusted(enabled) }
  fun setPreferHighBandwidthWifi(enabled: Boolean) =
    viewModelScope.launch { repo.prefs.setPreferHighBandwidthWifi(enabled) }
  fun setSosVibrate(enabled: Boolean) = viewModelScope.launch { repo.prefs.setSosVibrate(enabled) }

  fun startNearbyMesh(useStarHost: Boolean = false) = repo.startNearbyMesh(useStarHost)
  fun stopNearbyMesh() = repo.stopNearbyMesh()
  fun connectToPeer(endpointId: String) = repo.connectToPeer(endpointId)
  fun acceptPeer(endpointId: String) = repo.acceptPeerConnection(endpointId)
  fun rejectPeer(endpointId: String) = repo.rejectPeerConnection(endpointId)
  fun disconnectPeer(endpointId: String) = repo.disconnectPeer(endpointId)
  fun refreshConnectivity() = repo.connectivityMonitor.refresh()
  fun clearStatusBanner() = repo.clearStatusBanner()

  fun createRoom(name: String, type: RoomType, onCreated: (ChatRoom) -> Unit) {
    viewModelScope.launch {
      val room = repo.createRoom(name, type)
      onCreated(room)
    }
  }

  fun joinRoomWithCode(code: String, roomIdHint: String = "", onResult: (Boolean) -> Unit = {}) {
    viewModelScope.launch {
      val ok = repo.requestJoinRoomWithCode(code, roomIdHint)
      onResult(ok)
    }
  }

  fun clearUnread(roomId: String) = viewModelScope.launch { repo.clearRoomUnread(roomId) }

  fun sendTextMessage(roomId: String, text: String, isAnnouncement: Boolean = false) {
    viewModelScope.launch { repo.sendTextMessage(roomId, text, isAnnouncement) }
  }

  fun deleteMessage(message: ChatMessage) = viewModelScope.launch { repo.deleteMessage(message) }
  fun clearRoomHistory(roomId: String) = viewModelScope.launch { repo.clearRoomHistory(roomId) }

  fun renameRoom(roomId: String, name: String) =
    viewModelScope.launch { repo.renameRoom(roomId, name) }
  fun setRoomMuted(roomId: String, muted: Boolean) =
    viewModelScope.launch { repo.setRoomMuted(roomId, muted) }
  fun leaveOrDeleteRoom(roomId: String, onDone: () -> Unit = {}) {
    viewModelScope.launch {
      repo.leaveOrDeleteRoom(roomId)
      onDone()
    }
  }

  fun setMemberRole(roomId: String, memberId: String, role: MemberRole) =
    viewModelScope.launch { repo.setMemberRole(roomId, memberId, role) }

  fun kickMember(roomId: String, memberId: String) =
    viewModelScope.launch { repo.kickMember(roomId, memberId) }

  // Walkie-Talkie
  fun selectWalkieRoom(roomId: String) = repo.selectWalkieRoom(roomId)
  fun toggleWalkieMute() = repo.toggleWalkieMute()
  fun startPushToTalk(roomId: String) = repo.startPushToTalk(roomId)
  fun stopPushToTalk() = repo.stopPushToTalk()

  // Voice Notes
  fun startVoiceRecording() = repo.voiceRecorderPlayer.startRecording()
  fun cancelVoiceRecording() = repo.voiceRecorderPlayer.cancelRecording()
  fun stopAndSendVoiceRecording(roomId: String) {
    val result = repo.voiceRecorderPlayer.stopRecording() ?: return
    viewModelScope.launch { repo.sendVoiceMessage(roomId, result.first, result.second) }
  }

  fun togglePlayVoice(messageId: String, filePath: String) =
    repo.voiceRecorderPlayer.togglePlayPause(messageId, filePath)

  // Files
  fun sendFileUri(roomId: String, uri: Uri) = viewModelScope.launch { repo.sendFileUri(roomId, uri) }
  fun acceptTransfer(transferId: String) =
    viewModelScope.launch { repo.acceptIncomingTransfer(transferId) }
  fun rejectTransfer(transferId: String) =
    viewModelScope.launch { repo.rejectIncomingTransfer(transferId) }

  fun exportFileToUserUri(sourcePath: String, destinationUri: Uri, onDone: (Boolean) -> Unit) {
    viewModelScope.launch { onDone(repo.exportFileToUserUri(sourcePath, destinationUri)) }
  }

  // Polls
  fun createPoll(roomId: String, question: String, options: List<String>) =
    viewModelScope.launch { repo.createPoll(roomId, question, options) }

  fun voteOnPoll(pollId: String, optionId: String) =
    viewModelScope.launch { repo.voteOnPoll(pollId, optionId) }

  fun closePoll(pollId: String) = viewModelScope.launch { repo.closePollByCreator(pollId) }

  // SOS
  fun sendSosAlert(roomId: String?, message: String) =
    viewModelScope.launch { repo.sendSosAlert(roomId, message) }

  fun resolveSosAlert(alert: SosAlertItem) =
    viewModelScope.launch { repo.resolveSosAlert(alert) }

  // History Search
  fun updateHistoryQuery(query: String) {
    _historyQuery.value = query
  }

  class Factory(private val repo: MessagingRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return MainViewModel(repo) as T
    }
  }
}
