package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.navigation.OfflineMessengerNavHost
import com.example.ui.theme.OfflineMessengerTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

  private val viewModel: MainViewModel by viewModels {
    val app = application as OfflineMessengerApp
    MainViewModel.Factory(app.repository)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
      val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
      val snackbarHostState = remember { SnackbarHostState() }

      LaunchedEffect(banner) {
        val msg = banner
        if (!msg.isNullOrBlank()) {
          snackbarHostState.showSnackbar(msg)
          viewModel.clearStatusBanner()
        }
      }

      OfflineMessengerTheme(themeMode = themeMode) {
        Scaffold(
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          modifier = Modifier.fillMaxSize(),
        ) { innerPadding ->
          Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            OfflineMessengerNavHost(viewModel = viewModel)
          }
        }
      }
    }
  }
}
