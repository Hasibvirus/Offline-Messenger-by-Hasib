package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.model.ChatRoom
import com.example.model.FileTransferItem
import com.example.model.TransferDirection
import com.example.model.TransferStatus
import com.example.ui.components.EmptyRadarState
import com.example.ui.components.OfflineNoticeBanner
import com.example.ui.components.OfflineTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.formatFileSize
import java.io.File

/** Screen 11: File Sharing Screen */
@Composable
fun FileSharingScreen(
  initialRoomId: String?,
  rooms: List<ChatRoom>,
  transfers: List<FileTransferItem>,
  connectedPeerCount: Int,
  onSendFileUri: (roomId: String, uri: Uri) -> Unit,
  onAcceptTransfer: (transferId: String) -> Unit,
  onRejectTransfer: (transferId: String) -> Unit,
  onExportTransfer: (sourcePath: String, destUri: Uri, onDone: (Boolean) -> Unit) -> Unit,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  var selectedRoomId by remember(initialRoomId, rooms) {
    mutableStateOf(initialRoomId ?: rooms.firstOrNull()?.roomId)
  }
  var pendingSavePath by remember { mutableStateOf<String?>(null) }

  val mediaLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null && selectedRoomId != null) onSendFileUri(selectedRoomId!!, uri)
    }

  val pdfOrFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null && selectedRoomId != null) onSendFileUri(selectedRoomId!!, uri)
    }

  val saveDocumentLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { destUri ->
      val src = pendingSavePath
      if (destUri != null && src != null) {
        onExportTransfer(src, destUri) { ok ->
          Toast.makeText(
              context,
              if (ok) "Saved to selected storage" else "Failed to export file",
              Toast.LENGTH_SHORT,
            )
            .show()
        }
      }
      pendingSavePath = null
    }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Photo & File Sharing",
        subtitle = "Zero-RAM Streaming via Nearby FILE Payloads",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      if (connectedPeerCount == 0) {
        item {
          OfflineNoticeBanner("Connect to a nearby peer in Nearby Devices before sending photos, videos, or PDFs.")
        }
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text("Send Files Offline", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            if (rooms.isNotEmpty()) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(rooms, key = { it.roomId }) { room ->
                  FilterChip(
                    selected = room.roomId == selectedRoomId,
                    onClick = { selectedRoomId = room.roomId },
                    label = { Text(room.name) },
                  )
                }
              }
              Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = {
                  mediaLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                  )
                },
                enabled = selectedRoomId != null,
                modifier = Modifier.weight(1f).testTag("pick_photo_video_btn"),
              ) {
                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Photo / Video")
              }
              OutlinedButton(
                onClick = { pdfOrFileLauncher.launch(arrayOf("application/pdf", "*/*")) },
                enabled = selectedRoomId != null,
                modifier = Modifier.weight(1f).testTag("pick_pdf_file_btn"),
              ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("PDF / File")
              }
            }
          }
        }
      }

      if (transfers.isEmpty()) {
        item {
          EmptyRadarState(
            title = "No File Transfers Yet",
            subtitle = "Share photos, videos, PDFs, or documents directly over Wi-Fi Direct or Bluetooth.",
          )
        }
      } else {
        items(transfers, key = { it.transferId }) { item ->
          TransferCard(
            item = item,
            onAccept = { onAcceptTransfer(item.transferId) },
            onReject = { onRejectTransfer(item.transferId) },
            onPreview = { path, mime ->
              runCatching {
                val uri =
                  if (path.startsWith("content://")) Uri.parse(path)
                  else {
                    FileProvider.getUriForFile(
                      context,
                      "${context.packageName}.fileprovider",
                      File(path),
                    )
                  }
                val intent =
                  Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                  }
                context.startActivity(intent)
              }.onFailure {
                Toast.makeText(context, "No installed viewer for ${item.fileName}", Toast.LENGTH_SHORT).show()
              }
            },
            onSaveToStorage = { path, name ->
              pendingSavePath = path
              saveDocumentLauncher.launch(name)
            },
          )
        }
      }
    }
  }
}

@Composable
private fun TransferCard(
  item: FileTransferItem,
  onAccept: () -> Unit,
  onReject: () -> Unit,
  onPreview: (path: String, mime: String) -> Unit,
  onSaveToStorage: (path: String, name: String) -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector =
            if (item.mimeType.startsWith("image/")) Icons.Default.Image
            else if (item.mimeType == "application/pdf") Icons.Default.PictureAsPdf
            else Icons.Default.AttachFile,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(item.fileName, style = MaterialTheme.typography.titleMedium)
          Text(
            text =
              "${if (item.direction == TransferDirection.OUTGOING) "To" else "From"} ${item.senderName} • ${formatFileSize(item.fileSizeBytes)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StatusPill(
          text = item.status.name.replace("_", " "),
          containerColor = MaterialTheme.colorScheme.surfaceVariant,
          contentColor = MaterialTheme.colorScheme.onSurface,
        )
      }

      if (item.status == TransferStatus.IN_PROGRESS && item.fileSizeBytes > 0) {
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(
          progress = {
            (item.bytesTransferred.toFloat() / item.fileSizeBytes.toFloat()).coerceIn(0f, 1f)
          },
          modifier = Modifier.fillMaxWidth(),
        )
      }

      if (item.mimeType.startsWith("image/") &&
        item.status == TransferStatus.COMPLETED &&
        !item.localFilePath.isNullOrBlank()
      ) {
        Spacer(Modifier.height(8.dp))
        AsyncImage(
          model =
            if (item.localFilePath.startsWith("content://")) item.localFilePath
            else File(item.localFilePath),
          contentDescription = item.fileName,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxWidth().height(140.dp).clip(RoundedCornerShape(12.dp)),
        )
      }

      Spacer(Modifier.height(10.dp))
      when {
        item.direction == TransferDirection.INCOMING &&
          item.status == TransferStatus.PENDING_ACCEPTANCE -> {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = onAccept, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Accept")
            }
            OutlinedButton(onClick = onReject, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Reject")
            }
          }
        }
        item.status == TransferStatus.COMPLETED && !item.localFilePath.isNullOrBlank() -> {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
              onClick = { onPreview(item.localFilePath, item.mimeType) },
              modifier = Modifier.weight(1f),
            ) {
              Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text("Preview")
            }
            if (item.direction == TransferDirection.INCOMING) {
              Button(
                onClick = { onSaveToStorage(item.localFilePath, item.fileName) },
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save Copy")
              }
            }
          }
        }
      }
    }
  }
}
