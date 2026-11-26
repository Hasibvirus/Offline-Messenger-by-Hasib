package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

class OfflineMeshForegroundService : Service() {

  companion object {
    const val CHANNEL_MESH = "mesh_session"
    const val CHANNEL_SOS = "sos_alerts"
    const val CHANNEL_MESSAGES = "offline_messages"
    private const val NOTIFICATION_ID_MESH = 1001
    const val EXTRA_STATUS_TEXT = "extra_status_text"

    fun ensureChannels(context: Context) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val meshChannel =
          NotificationChannel(
              CHANNEL_MESH,
              context.getString(R.string.channel_mesh_name),
              NotificationManager.IMPORTANCE_LOW,
            )
            .apply { description = context.getString(R.string.channel_mesh_desc) }
        val sosChannel =
          NotificationChannel(
              CHANNEL_SOS,
              context.getString(R.string.channel_sos_name),
              NotificationManager.IMPORTANCE_HIGH,
            )
            .apply {
              description = context.getString(R.string.channel_sos_desc)
              enableVibration(true)
            }
        val msgChannel =
          NotificationChannel(
              CHANNEL_MESSAGES,
              context.getString(R.string.channel_messages_name),
              NotificationManager.IMPORTANCE_DEFAULT,
            )
            .apply { description = context.getString(R.string.channel_messages_desc) }
        manager.createNotificationChannels(listOf(meshChannel, sosChannel, msgChannel))
      }
    }

    fun startOrUpdate(context: Context, statusText: String) {
      ensureChannels(context)
      val intent =
        Intent(context, OfflineMeshForegroundService::class.java).apply {
          putExtra(EXTRA_STATUS_TEXT, statusText)
        }
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          context.startForegroundService(intent)
        } else {
          context.startService(intent)
        }
      }
    }

    fun stop(context: Context) {
      runCatching { context.stopService(Intent(context, OfflineMeshForegroundService::class.java)) }
    }

    fun showSosNotification(
      context: Context,
      senderName: String,
      roomName: String,
      message: String,
      vibrate: Boolean,
    ) {
      ensureChannels(context)
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      val tapIntent =
        PendingIntent.getActivity(
          context,
          2001,
          Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
          },
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      val notification =
        NotificationCompat.Builder(context, CHANNEL_SOS)
          .setSmallIcon(android.R.drawable.ic_dialog_alert)
          .setContentTitle("SOS ALERT from $senderName ($roomName)")
          .setContentText(message.ifBlank { "Emergency alert sent from nearby peer" })
          .setPriority(NotificationCompat.PRIORITY_HIGH)
          .setCategory(NotificationCompat.CATEGORY_ALARM)
          .setAutoCancel(true)
          .setContentIntent(tapIntent)
          .build()
      runCatching { manager.notify((System.currentTimeMillis() % 10000).toInt() + 2000, notification) }

      if (vibrate) {
        triggerSosVibration(context)
      }
    }

    private fun triggerSosVibration(context: Context) {
      runCatching {
        val pattern = longArrayOf(0, 300, 150, 300, 150, 500)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
          vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } else {
          @Suppress("DEPRECATION")
          val v = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
          } else {
            @Suppress("DEPRECATION") v.vibrate(pattern, -1)
          }
        }
      }
    }
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    ensureChannels(this)
    val statusText =
      intent?.getStringExtra(EXTRA_STATUS_TEXT) ?: getString(R.string.status_offline_ready)

    val tapIntent =
      PendingIntent.getActivity(
        this,
        1001,
        Intent(this, MainActivity::class.java).apply {
          setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val notification =
      NotificationCompat.Builder(this, CHANNEL_MESH)
        .setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
        .setContentTitle(getString(R.string.app_name))
        .setContentText(statusText)
        .setOngoing(true)
        .setContentIntent(tapIntent)
        .build()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      startForeground(
        NOTIFICATION_ID_MESH,
        notification,
        ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
      )
    } else {
      startForeground(NOTIFICATION_ID_MESH, notification)
    }
    return START_STICKY
  }
}
