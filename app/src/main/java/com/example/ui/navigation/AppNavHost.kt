package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.model.ConnectionState
import com.example.model.RoomType
import com.example.ui.screens.AboutApplicationScreen
import com.example.ui.screens.AppSettingsScreen
import com.example.ui.screens.CreateGroupScreen
import com.example.ui.screens.EmergencySosScreen
import com.example.ui.screens.FileSharingScreen
import com.example.ui.screens.GroupChatScreen
import com.example.ui.screens.GroupSettingsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.JoinGroupScreen
import com.example.ui.screens.LocalProfileSetupScreen
import com.example.ui.screens.MemberManagementScreen
import com.example.ui.screens.MessageHistoryScreen
import com.example.ui.screens.NearbyDevicesScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PermissionsGuideScreen
import com.example.ui.screens.PollScreen
import com.example.ui.screens.PrivateChatScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.VoiceMessageScreen
import com.example.ui.screens.WalkieTalkieScreen
import com.example.ui.viewmodel.MainViewModel

@Composable
fun OfflineMessengerNavHost(viewModel: MainViewModel) {
  val navController = rememberNavController()

  val profile by viewModel.profile.collectAsStateWithLifecycle()
  val onboardingDone by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
  val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
  val languageMode by viewModel.languageMode.collectAsStateWithLifecycle()
  val autoAccept by viewModel.autoAcceptTrusted.collectAsStateWithLifecycle()
  val preferWifi by viewModel.preferHighBandwidthWifi.collectAsStateWithLifecycle()
  val sosVibrate by viewModel.sosVibrate.collectAsStateWithLifecycle()

  val allRooms by viewModel.allRooms.collectAsStateWithLifecycle()
  val privateRooms by viewModel.privateRooms.collectAsStateWithLifecycle()
  val groupRooms by viewModel.groupRooms.collectAsStateWithLifecycle()
  val peers by viewModel.peers.collectAsStateWithLifecycle()
  val connectivity by viewModel.connectivityInfo.collectAsStateWithLifecycle()
  val isAdvertising by viewModel.isAdvertising.collectAsStateWithLifecycle()
  val isDiscovering by viewModel.isDiscovering.collectAsStateWithLifecycle()
  val nearbyError by viewModel.nearbyError.collectAsStateWithLifecycle()

  val walkieState by viewModel.walkieState.collectAsStateWithLifecycle()
  val voiceRecState by viewModel.voiceRecordingState.collectAsStateWithLifecycle()
  val voicePlayState by viewModel.voicePlaybackState.collectAsStateWithLifecycle()
  val voiceMessages by viewModel.voiceMessages.collectAsStateWithLifecycle()

  val allPolls by viewModel.allPolls.collectAsStateWithLifecycle()
  val sosAlerts by viewModel.sosAlerts.collectAsStateWithLifecycle()
  val activeSosAlerts by viewModel.activeSosAlerts.collectAsStateWithLifecycle()
  val fileTransfers by viewModel.fileTransfers.collectAsStateWithLifecycle()
  val historyQuery by viewModel.historyQuery.collectAsStateWithLifecycle()
  val searchedMessages by viewModel.searchedMessages.collectAsStateWithLifecycle()

  val connectedCount = peers.count { it.state == ConnectionState.CONNECTED }

  NavHost(navController = navController, startDestination = AppRoute.Splash) {
    composable<AppRoute.Splash> {
      SplashScreen(
        onboardingCompleted = onboardingDone,
        hasProfile = profile != null,
        onNavigateNext = { done, hasProf ->
          val dest =
            when {
              !done -> AppRoute.Onboarding
              !hasProf -> AppRoute.ProfileSetup(fromSettings = false)
              else -> AppRoute.HomeDashboard
            }
          navController.navigate(dest) {
            popUpTo<AppRoute.Splash> { inclusive = true }
          }
        },
      )
    }

    composable<AppRoute.Onboarding> {
      OnboardingScreen(
        onContinue = {
          viewModel.completeOnboarding()
          val dest =
            if (profile == null) AppRoute.ProfileSetup(fromSettings = false)
            else AppRoute.HomeDashboard
          navController.navigate(dest) {
            popUpTo<AppRoute.Onboarding> { inclusive = true }
          }
        }
      )
    }

    composable<AppRoute.ProfileSetup> { entry ->
      val args = entry.toRoute<AppRoute.ProfileSetup>()
      LocalProfileSetupScreen(
        existingProfile = profile,
        isEditMode = args.fromSettings,
        onSaveProfile = { name, bio, avatar ->
          viewModel.saveProfile(name, bio, avatar) {
            if (args.fromSettings) {
              navController.popBackStack()
            } else {
              navController.navigate(AppRoute.HomeDashboard) {
                popUpTo<AppRoute.ProfileSetup> { inclusive = true }
              }
            }
          }
        },
        onBack = if (args.fromSettings) ({ navController.popBackStack() }) else null,
      )
    }

    composable<AppRoute.HomeDashboard> {
      HomeDashboardScreen(
        profile = profile,
        languageMode = languageMode,
        connectivity = connectivity,
        peers = peers,
        rooms = allRooms,
        activeSosAlerts = activeSosAlerts,
        isScanning = isDiscovering || isAdvertising,
        onOpenNearbyDevices = { navController.navigate(AppRoute.NearbyDevices) },
        onOpenPrivateChats = { navController.navigate(AppRoute.PrivateChat(null)) },
        onOpenGroups = { navController.navigate(AppRoute.GroupChat(null)) },
        onOpenRoom = { room ->
          if (room.roomType == RoomType.PRIVATE) {
            navController.navigate(AppRoute.PrivateChat(room.roomId))
          } else {
            navController.navigate(AppRoute.GroupChat(room.roomId))
          }
        },
        onOpenWalkie = { navController.navigate(AppRoute.WalkieTalkie(null)) },
        onOpenFileSharing = { navController.navigate(AppRoute.FileSharing(null)) },
        onOpenSos = { navController.navigate(AppRoute.EmergencySos(null)) },
        onOpenPolls = { navController.navigate(AppRoute.Poll(null)) },
        onOpenVoiceNotes = { navController.navigate(AppRoute.VoiceMessage(null)) },
        onOpenHistory = { navController.navigate(AppRoute.MessageHistory) },
        onOpenPermissions = { navController.navigate(AppRoute.PermissionsGuide) },
        onOpenSettings = { navController.navigate(AppRoute.AppSettings) },
      )
    }

    composable<AppRoute.NearbyDevices> {
      NearbyDevicesScreen(
        peers = peers,
        connectivity = connectivity,
        isAdvertising = isAdvertising,
        isDiscovering = isDiscovering,
        nearbyError = nearbyError,
        onStartMesh = viewModel::startNearbyMesh,
        onStopMesh = viewModel::stopNearbyMesh,
        onConnect = viewModel::connectToPeer,
        onAccept = viewModel::acceptPeer,
        onReject = viewModel::rejectPeer,
        onDisconnect = viewModel::disconnectPeer,
        onRefreshConnectivity = viewModel::refreshConnectivity,
        onOpenPermissionsGuide = { navController.navigate(AppRoute.PermissionsGuide) },
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.PrivateChat> { entry ->
      val args = entry.toRoute<AppRoute.PrivateChat>()
      val room = args.roomId?.let { id -> privateRooms.firstOrNull { it.roomId == id } }
      val messages =
        args.roomId?.let { id ->
          viewModel.observeMessages(id).collectAsStateWithLifecycle(emptyList()).value
        } ?: emptyList()
      val members =
        args.roomId?.let { id ->
          viewModel.observeMembers(id).collectAsStateWithLifecycle(emptyList()).value
        } ?: emptyList()

      PrivateChatScreen(
        selectedRoom = room,
        privateRooms = privateRooms,
        messages = messages,
        members = members,
        connectedPeerCount = connectedCount,
        localDisplayName = profile?.displayName ?: "Member",
        playbackState = voicePlayState,
        onSelectRoom = { id -> navController.navigate(AppRoute.PrivateChat(id)) },
        onCreatePrivateRoom = { name ->
          viewModel.createRoom(name, RoomType.PRIVATE) { created ->
            navController.navigate(AppRoute.PrivateChat(created.roomId))
          }
        },
        onOpenJoinPrivateRoom = { navController.navigate(AppRoute.JoinGroup(isPrivateRoom = true)) },
        onSendMessage = viewModel::sendTextMessage,
        onSendFileUri = viewModel::sendFileUri,
        onOpenVoiceNotes = { rId -> navController.navigate(AppRoute.VoiceMessage(rId)) },
        onTogglePlayVoice = viewModel::togglePlayVoice,
        onDeleteMessage = viewModel::deleteMessage,
        onLeaveOrDeleteRoom = { rId ->
          viewModel.leaveOrDeleteRoom(rId) { navController.popBackStack() }
        },
        onClearUnread = viewModel::clearUnread,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.GroupChat> { entry ->
      val args = entry.toRoute<AppRoute.GroupChat>()
      val room = args.roomId?.let { id -> groupRooms.firstOrNull { it.roomId == id } }
      val messages =
        args.roomId?.let { id ->
          viewModel.observeMessages(id).collectAsStateWithLifecycle(emptyList()).value
        } ?: emptyList()
      val members =
        args.roomId?.let { id ->
          viewModel.observeMembers(id).collectAsStateWithLifecycle(emptyList()).value
        } ?: emptyList()

      GroupChatScreen(
        selectedRoom = room,
        groupRooms = groupRooms,
        messages = messages,
        members = members,
        connectedPeerCount = connectedCount,
        localDisplayName = profile?.displayName ?: "Host",
        playbackState = voicePlayState,
        onSelectRoom = { id -> navController.navigate(AppRoute.GroupChat(id)) },
        onOpenCreateGroup = { navController.navigate(AppRoute.CreateGroup) },
        onOpenJoinGroup = { navController.navigate(AppRoute.JoinGroup(isPrivateRoom = false)) },
        onSendMessage = viewModel::sendTextMessage,
        onSendFileUri = viewModel::sendFileUri,
        onOpenVoiceNotes = { rId -> navController.navigate(AppRoute.VoiceMessage(rId)) },
        onTogglePlayVoice = viewModel::togglePlayVoice,
        onDeleteMessage = viewModel::deleteMessage,
        onOpenWalkie = { rId -> navController.navigate(AppRoute.WalkieTalkie(rId)) },
        onOpenPolls = { rId -> navController.navigate(AppRoute.Poll(rId)) },
        onOpenMembers = { rId -> navController.navigate(AppRoute.MemberManagement(rId)) },
        onOpenGroupSettings = { rId -> navController.navigate(AppRoute.GroupSettings(rId)) },
        onClearUnread = viewModel::clearUnread,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.CreateGroup> {
      CreateGroupScreen(
        localDisplayName = profile?.displayName ?: "Host",
        onCreateGroup = { name, onCreated -> viewModel.createRoom(name, RoomType.GROUP, onCreated) },
        onOpenGroupChat = { rId ->
          navController.navigate(AppRoute.GroupChat(rId)) {
            popUpTo<AppRoute.CreateGroup> { inclusive = true }
          }
        },
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.JoinGroup> { entry ->
      val args = entry.toRoute<AppRoute.JoinGroup>()
      JoinGroupScreen(
        isPrivateRoom = args.isPrivateRoom,
        connectedPeerCount = connectedCount,
        onJoinWithCode = viewModel::joinRoomWithCode,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.WalkieTalkie> { entry ->
      val args = entry.toRoute<AppRoute.WalkieTalkie>()
      WalkieTalkieScreen(
        initialRoomId = args.roomId,
        rooms = allRooms,
        walkieState = walkieState,
        connectedPeerCount = connectedCount,
        onSelectRoom = viewModel::selectWalkieRoom,
        onStartPtt = viewModel::startPushToTalk,
        onStopPtt = viewModel::stopPushToTalk,
        onToggleMute = viewModel::toggleWalkieMute,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.FileSharing> { entry ->
      val args = entry.toRoute<AppRoute.FileSharing>()
      FileSharingScreen(
        initialRoomId = args.roomId,
        rooms = allRooms,
        transfers = fileTransfers,
        connectedPeerCount = connectedCount,
        onSendFileUri = viewModel::sendFileUri,
        onAcceptTransfer = viewModel::acceptTransfer,
        onRejectTransfer = viewModel::rejectTransfer,
        onExportTransfer = viewModel::exportFileToUserUri,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.VoiceMessage> { entry ->
      val args = entry.toRoute<AppRoute.VoiceMessage>()
      VoiceMessageScreen(
        initialRoomId = args.roomId,
        rooms = allRooms,
        voiceMessages = voiceMessages,
        recordingState = voiceRecState,
        playbackState = voicePlayState,
        onStartRecording = { viewModel.startVoiceRecording() },
        onCancelRecording = viewModel::cancelVoiceRecording,
        onStopAndSend = viewModel::stopAndSendVoiceRecording,
        onTogglePlay = viewModel::togglePlayVoice,
        onDeleteVoiceMessage = viewModel::deleteMessage,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.Poll> { entry ->
      val args = entry.toRoute<AppRoute.Poll>()
      PollScreen(
        initialRoomId = args.roomId,
        rooms = groupRooms.ifEmpty { allRooms },
        polls = allPolls,
        localMemberId = profile?.memberId,
        onCreatePoll = viewModel::createPoll,
        onVote = viewModel::voteOnPoll,
        onClosePoll = viewModel::closePoll,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.EmergencySos> { entry ->
      val args = entry.toRoute<AppRoute.EmergencySos>()
      EmergencySosScreen(
        initialRoomId = args.roomId,
        rooms = allRooms,
        alerts = sosAlerts,
        onSendSos = viewModel::sendSosAlert,
        onResolveSos = viewModel::resolveSosAlert,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.MessageHistory> {
      MessageHistoryScreen(
        query = historyQuery,
        messages = searchedMessages,
        onQueryChange = viewModel::updateHistoryQuery,
        onDeleteMessage = viewModel::deleteMessage,
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.MemberManagement> { entry ->
      val args = entry.toRoute<AppRoute.MemberManagement>()
      val room = allRooms.firstOrNull { it.roomId == args.roomId }
      val members by viewModel.observeMembers(args.roomId).collectAsStateWithLifecycle(emptyList())
      MemberManagementScreen(
        room = room,
        members = members,
        localMemberId = profile?.memberId,
        localDisplayName = profile?.displayName ?: "Member",
        onSetRole = { mId, role -> viewModel.setMemberRole(args.roomId, mId, role) },
        onKickMember = { mId -> viewModel.kickMember(args.roomId, mId) },
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.GroupSettings> { entry ->
      val args = entry.toRoute<AppRoute.GroupSettings>()
      val room = allRooms.firstOrNull { it.roomId == args.roomId }
      GroupSettingsScreen(
        room = room,
        localDisplayName = profile?.displayName ?: "Host",
        onRenameRoom = { newName -> viewModel.renameRoom(args.roomId, newName) },
        onSetMuted = { muted -> viewModel.setRoomMuted(args.roomId, muted) },
        onClearHistory = { viewModel.clearRoomHistory(args.roomId) },
        onLeaveOrDelete = {
          viewModel.leaveOrDeleteRoom(args.roomId) {
            navController.popBackStack(AppRoute.HomeDashboard, inclusive = false)
          }
        },
        onOpenMembers = { navController.navigate(AppRoute.MemberManagement(args.roomId)) },
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.AppSettings> {
      AppSettingsScreen(
        profile = profile,
        themeMode = themeMode,
        languageMode = languageMode,
        autoAcceptTrusted = autoAccept,
        preferHighBandwidthWifi = preferWifi,
        sosVibrate = sosVibrate,
        onSetTheme = viewModel::setThemeMode,
        onSetLanguage = viewModel::setLanguageMode,
        onSetAutoAccept = viewModel::setAutoAcceptTrusted,
        onSetPreferWifi = viewModel::setPreferHighBandwidthWifi,
        onSetSosVibrate = viewModel::setSosVibrate,
        onEditProfile = { navController.navigate(AppRoute.ProfileSetup(fromSettings = true)) },
        onOpenPermissions = { navController.navigate(AppRoute.PermissionsGuide) },
        onOpenAbout = { navController.navigate(AppRoute.AboutApplication) },
        onBack = { navController.popBackStack() },
      )
    }

    composable<AppRoute.PermissionsGuide> {
      PermissionsGuideScreen(onBack = { navController.popBackStack() })
    }

    composable<AppRoute.AboutApplication> {
      AboutApplicationScreen(onBack = { navController.popBackStack() })
    }
  }
}
