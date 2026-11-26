package com.example.data.repository

import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatRoomEntity
import com.example.data.local.FileTransferEntity
import com.example.data.local.GroupMemberEntity
import com.example.data.local.SosAlertEntity
import com.example.data.local.UserProfileEntity
import com.example.model.ChatMessage
import com.example.model.ChatRoom
import com.example.model.FileTransferItem
import com.example.model.GroupMember
import com.example.model.SosAlertItem
import com.example.model.UserProfile

fun UserProfileEntity.toDomain() =
  UserProfile(
    memberId = memberId,
    displayName = displayName,
    avatarUri = avatarUri,
    statusBio = statusBio,
    publicKeyBase64 = publicKeyBase64,
    createdAt = createdAt,
  )

fun UserProfile.toEntity() =
  UserProfileEntity(
    memberId = memberId,
    displayName = displayName,
    avatarUri = avatarUri,
    statusBio = statusBio,
    publicKeyBase64 = publicKeyBase64,
    createdAt = createdAt,
  )

fun ChatRoomEntity.toDomain() =
  ChatRoom(
    roomId = roomId,
    name = name,
    roomType = roomType,
    inviteCode = inviteCode,
    roomSaltBase64 = roomSaltBase64,
    hostId = hostId,
    isHost = isHost,
    lastMessagePreview = lastMessagePreview,
    lastMessageTime = lastMessageTime,
    unreadCount = unreadCount,
    isMuted = isMuted,
    createdAt = createdAt,
  )

fun ChatRoom.toEntity() =
  ChatRoomEntity(
    roomId = roomId,
    name = name,
    roomType = roomType,
    inviteCode = inviteCode,
    roomSaltBase64 = roomSaltBase64,
    hostId = hostId,
    isHost = isHost,
    lastMessagePreview = lastMessagePreview,
    lastMessageTime = lastMessageTime,
    unreadCount = unreadCount,
    isMuted = isMuted,
    createdAt = createdAt,
  )

fun ChatMessageEntity.toDomain() =
  ChatMessage(
    messageId = messageId,
    roomId = roomId,
    senderId = senderId,
    senderName = senderName,
    messageType = messageType,
    textContent = textContent,
    localFilePath = localFilePath,
    fileName = fileName,
    fileSizeBytes = fileSizeBytes,
    mimeType = mimeType,
    durationMs = durationMs,
    status = status,
    timestamp = timestamp,
    isOutgoing = isOutgoing,
  )

fun ChatMessage.toEntity() =
  ChatMessageEntity(
    messageId = messageId,
    roomId = roomId,
    senderId = senderId,
    senderName = senderName,
    messageType = messageType,
    textContent = textContent,
    localFilePath = localFilePath,
    fileName = fileName,
    fileSizeBytes = fileSizeBytes,
    mimeType = mimeType,
    durationMs = durationMs,
    status = status,
    timestamp = timestamp,
    isOutgoing = isOutgoing,
  )

fun GroupMemberEntity.toDomain() =
  GroupMember(
    roomId = roomId,
    memberId = memberId,
    displayName = displayName,
    publicKeyBase64 = publicKeyBase64,
    role = role,
    isConnected = isConnected,
    lastSeenAt = lastSeenAt,
    endpointId = endpointId,
  )

fun GroupMember.toEntity() =
  GroupMemberEntity(
    roomId = roomId,
    memberId = memberId,
    displayName = displayName,
    publicKeyBase64 = publicKeyBase64,
    role = role,
    isConnected = isConnected,
    lastSeenAt = lastSeenAt,
    endpointId = endpointId,
  )

fun SosAlertEntity.toDomain() =
  SosAlertItem(
    alertId = alertId,
    roomId = roomId,
    roomName = roomName,
    senderId = senderId,
    senderName = senderName,
    message = message,
    createdAt = createdAt,
    isResolved = isResolved,
    resolvedAt = resolvedAt,
  )

fun FileTransferEntity.toDomain() =
  FileTransferItem(
    transferId = transferId,
    roomId = roomId,
    peerEndpointId = peerEndpointId,
    senderName = senderName,
    fileName = fileName,
    fileSizeBytes = fileSizeBytes,
    mimeType = mimeType,
    nearbyPayloadId = nearbyPayloadId,
    direction = direction,
    status = status,
    bytesTransferred = bytesTransferred,
    localFilePath = localFilePath,
    sha256 = sha256,
    updatedAt = updatedAt,
  )
