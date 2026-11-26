package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ChatRoom
import com.example.model.PollWithOptions
import com.example.model.SosAlertItem
import com.example.ui.components.EmptyRadarState
import com.example.ui.components.OfflineTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime

/** Screen 13: Offline Group Poll Screen */
@Composable
fun PollScreen(
  initialRoomId: String?,
  rooms: List<ChatRoom>,
  polls: List<PollWithOptions>,
  localMemberId: String?,
  onCreatePoll: (roomId: String, question: String, options: List<String>) -> Unit,
  onVote: (pollId: String, optionId: String) -> Unit,
  onClosePoll: (pollId: String) -> Unit,
  onBack: () -> Unit,
) {
  var selectedRoomId by remember(initialRoomId, rooms) {
    mutableStateOf(initialRoomId ?: rooms.firstOrNull()?.roomId)
  }
  var showCreateDialog by remember { mutableStateOf(false) }

  val filteredPolls =
    remember(polls, selectedRoomId) {
      if (selectedRoomId == null) polls else polls.filter { it.roomId == selectedRoomId }
    }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Offline Group Polls",
        subtitle = "Single-Choice & Host Sync",
        onBack = onBack,
      )
    },
    floatingActionButton = {
      if (selectedRoomId != null) {
        FloatingActionButton(
          onClick = { showCreateDialog = true },
          modifier = Modifier.testTag("create_poll_fab"),
        ) {
          Icon(Icons.Default.Add, contentDescription = "Create poll")
        }
      }
    },
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      if (rooms.isNotEmpty()) {
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(rooms, key = { it.roomId }) { room ->
              FilterChip(
                selected = room.roomId == selectedRoomId,
                onClick = { selectedRoomId = room.roomId },
                label = { Text(room.name) },
              )
            }
          }
        }
      }

      if (filteredPolls.isEmpty()) {
        item {
          EmptyRadarState(
            title = "No Group Polls Yet",
            subtitle = "Create an offline poll to collect votes and sync automatically through the group host.",
          )
        }
      } else {
        items(filteredPolls, key = { it.pollId }) { poll ->
          PollCard(
            poll = poll,
            isCreator = poll.createdBy == localMemberId,
            onVote = { optId -> onVote(poll.pollId, optId) },
            onClose = { onClosePoll(poll.pollId) },
          )
        }
      }
    }
  }

  if (showCreateDialog && selectedRoomId != null) {
    CreatePollDialog(
      onDismiss = { showCreateDialog = false },
      onSubmit = { q, opts ->
        onCreatePoll(selectedRoomId!!, q, opts)
        showCreateDialog = false
      },
    )
  }
}

@Composable
private fun PollCard(
  poll: PollWithOptions,
  isCreator: Boolean,
  onVote: (String) -> Unit,
  onClose: () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    shape = RoundedCornerShape(18.dp),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text("By ${poll.createdByName}", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          if (poll.pendingSync) {
            StatusPill(
              text = "Pending Sync",
              containerColor = MaterialTheme.colorScheme.tertiaryContainer,
              contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
          StatusPill(
            text = if (poll.isClosed) "Closed" else "${poll.totalVotes} votes",
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            icon = if (poll.isClosed) Icons.Default.Lock else Icons.Default.HowToVote,
          )
        }
      }
      Spacer(Modifier.height(8.dp))
      Text(poll.question, style = MaterialTheme.typography.titleLarge)
      Spacer(Modifier.height(10.dp))

      poll.options.forEach { option ->
        val selected = poll.myVotedOptionId == option.optionId
        val pct =
          if (poll.totalVotes > 0) (option.voteCount.toFloat() / poll.totalVotes.toFloat()) else 0f
        Surface(
          color =
            if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          shape = RoundedCornerShape(12.dp),
          modifier =
            Modifier.fillMaxWidth()
              .padding(vertical = 4.dp)
              .clickable(enabled = !poll.isClosed && poll.myVotedOptionId == null) {
                onVote(option.optionId)
              },
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              RadioButton(
                selected = selected,
                onClick =
                  if (!poll.isClosed && poll.myVotedOptionId == null) {
                    { onVote(option.optionId) }
                  } else null,
              )
              Text(option.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
              Text("${option.voteCount}", style = MaterialTheme.typography.labelMedium)
            }
            LinearProgressIndicator(
              progress = { pct },
              modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )
          }
        }
      }

      if (isCreator && !poll.isClosed) {
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
          Text("Close Poll")
        }
      }
    }
  }
}

@Composable
private fun CreatePollDialog(
  onDismiss: () -> Unit,
  onSubmit: (question: String, options: List<String>) -> Unit,
) {
  var question by remember { mutableStateOf("") }
  val options = remember { mutableStateListOf("", "") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Offline Group Poll") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = question,
          onValueChange = { question = it },
          label = { Text("Poll Question") },
          modifier = Modifier.fillMaxWidth().testTag("poll_question_input"),
        )
        options.forEachIndexed { idx, value ->
          OutlinedTextField(
            value = value,
            onValueChange = { options[idx] = it },
            label = { Text("Option ${idx + 1}") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
        if (options.size < 5) {
          TextButton(onClick = { options.add("") }) { Text("+ Add Option") }
        }
      }
    },
    confirmButton = {
      val validOpts = options.map { it.trim() }.filter { it.isNotBlank() }
      Button(
        onClick = { onSubmit(question, validOpts) },
        enabled = question.isNotBlank() && validOpts.size >= 2,
      ) {
        Text("Create Poll")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

/** Screen 14: Emergency SOS Screen */
@Composable
fun EmergencySosScreen(
  initialRoomId: String?,
  rooms: List<ChatRoom>,
  alerts: List<SosAlertItem>,
  onSendSos: (roomId: String?, message: String) -> Unit,
  onResolveSos: (SosAlertItem) -> Unit,
  onBack: () -> Unit,
) {
  var selectedRoomId by remember(initialRoomId) { mutableStateOf(initialRoomId) }
  var sosMessage by remember { mutableStateOf("") }

  Scaffold(
    topBar = {
      OfflineTopBar(
        title = "Emergency SOS",
        subtitle = "Nearby Peer Broadcast",
        onBack = onBack,
      )
    }
  ) { innerPadding ->
    LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
          shape = RoundedCornerShape(18.dp),
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
              Spacer(Modifier.width(8.dp))
              Text(
                "Offline Peer-Only Alert",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                fontWeight = FontWeight.Bold,
              )
            }
            Spacer(Modifier.height(6.dp))
            Text(
              text =
                "Broadcasts an urgent alert ONLY to connected nearby Offline Messenger peers. Does NOT contact emergency services (911/999) and does NOT silently share GPS location.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      if (rooms.isNotEmpty()) {
        item {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
              FilterChip(
                selected = selectedRoomId == null,
                onClick = { selectedRoomId = null },
                label = { Text("All Connected Rooms") },
              )
            }
            items(rooms, key = { it.roomId }) { room ->
              FilterChip(
                selected = selectedRoomId == room.roomId,
                onClick = { selectedRoomId = room.roomId },
                label = { Text(room.name) },
              )
            }
          }
        }
      }

      item {
        OutlinedTextField(
          value = sosMessage,
          onValueChange = { sosMessage = it },
          label = { Text("Optional Emergency Note") },
          placeholder = { Text("e.g., Need medical kit at North Gate") },
          modifier = Modifier.fillMaxWidth().testTag("sos_message_input"),
        )
        Spacer(Modifier.height(10.dp))
        Button(
          onClick = {
            onSendSos(selectedRoomId, sosMessage)
            sosMessage = ""
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.fillMaxWidth().height(58.dp).testTag("send_sos_button"),
        ) {
          Icon(Icons.Default.NotificationsActive, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("BROADCAST SOS ALERT", fontWeight = FontWeight.Bold)
        }
      }

      if (alerts.isEmpty()) {
        item {
          EmptyRadarState(
            title = "No SOS Alerts",
            subtitle = "Incoming and sent SOS alerts will appear here with sender identity and timestamp.",
          )
        }
      } else {
        items(alerts, key = { it.alertId }) { alert ->
          Card(
            colors =
              CardDefaults.cardColors(
                containerColor =
                  if (alert.isResolved) MaterialTheme.colorScheme.surface
                  else MaterialTheme.colorScheme.errorContainer
              ),
            shape = RoundedCornerShape(16.dp),
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "${alert.senderName} • ${alert.roomName}",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                )
                StatusPill(
                  text = if (alert.isResolved) "Resolved" else "ACTIVE",
                  containerColor =
                    if (alert.isResolved) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.error,
                  contentColor =
                    if (alert.isResolved) MaterialTheme.colorScheme.onSecondaryContainer
                    else MaterialTheme.colorScheme.onError,
                )
              }
              Spacer(Modifier.height(4.dp))
              Text(alert.message, style = MaterialTheme.typography.bodyLarge)
              Text(
                formatDateTime(alert.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (!alert.isResolved) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onResolveSos(alert) }) {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Mark Resolved")
                }
              }
            }
          }
        }
      }
    }
  }
}
