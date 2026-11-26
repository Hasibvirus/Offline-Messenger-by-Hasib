package com.example.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object PermissionHelper {

  fun requiredNearbyPermissions(): List<String> {
    return buildList {
      when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
          add(Manifest.permission.NEARBY_WIFI_DEVICES)
          add(Manifest.permission.BLUETOOTH_SCAN)
          add(Manifest.permission.BLUETOOTH_ADVERTISE)
          add(Manifest.permission.BLUETOOTH_CONNECT)
        }
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
          add(Manifest.permission.BLUETOOTH_SCAN)
          add(Manifest.permission.BLUETOOTH_ADVERTISE)
          add(Manifest.permission.BLUETOOTH_CONNECT)
          add(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        else -> {
          add(Manifest.permission.ACCESS_FINE_LOCATION)
          add(Manifest.permission.BLUETOOTH)
          add(Manifest.permission.BLUETOOTH_ADMIN)
        }
      }
    }
  }

  fun allRecommendedPermissions(): List<String> {
    return buildList {
      addAll(requiredNearbyPermissions())
      add(Manifest.permission.RECORD_AUDIO)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  fun hasPermission(context: Context, permission: String): Boolean {
    return ContextCompat.checkSelfPermission(context, permission) ==
      PackageManager.PERMISSION_GRANTED
  }

  fun hasNearbyPermissions(context: Context): Boolean {
    return requiredNearbyPermissions().all { hasPermission(context, it) }
  }

  fun missingNearbyPermissions(context: Context): List<String> {
    return requiredNearbyPermissions().filter { !hasPermission(context, it) }
  }

  fun hasAudioPermission(context: Context): Boolean {
    return hasPermission(context, Manifest.permission.RECORD_AUDIO)
  }

  fun hasCameraPermission(context: Context): Boolean {
    return hasPermission(context, Manifest.permission.CAMERA)
  }

  fun hasNotificationPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      hasPermission(context, Manifest.permission.POST_NOTIFICATIONS)
    } else {
      true
    }
  }
}
