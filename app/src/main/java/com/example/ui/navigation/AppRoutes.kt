package com.example.ui.navigation

import kotlinx.serialization.Serializable

sealed interface AppRoute {
  @Serializable data object Splash : AppRoute
  @Serializable data object Onboarding : AppRoute
  @Serializable data class ProfileSetup(val fromSettings: Boolean = false) : AppRoute
  @Serializable data object HomeDashboard : AppRoute
  @Serializable data object NearbyDevices : AppRoute
  @Serializable data class PrivateChat(val roomId: String? = null) : AppRoute
  @Serializable data class GroupChat(val roomId: String? = null) : AppRoute
  @Serializable data object CreateGroup : AppRoute
  @Serializable data class JoinGroup(val isPrivateRoom: Boolean = false) : AppRoute
  @Serializable data class WalkieTalkie(val roomId: String? = null) : AppRoute
  @Serializable data class FileSharing(val roomId: String? = null) : AppRoute
  @Serializable data class VoiceMessage(val roomId: String? = null) : AppRoute
  @Serializable data class Poll(val roomId: String? = null) : AppRoute
  @Serializable data class EmergencySos(val roomId: String? = null) : AppRoute
  @Serializable data object MessageHistory : AppRoute
  @Serializable data class MemberManagement(val roomId: String) : AppRoute
  @Serializable data class GroupSettings(val roomId: String) : AppRoute
  @Serializable data object AppSettings : AppRoute
  @Serializable data object PermissionsGuide : AppRoute
  @Serializable data object AboutApplication : AppRoute
}
