package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.overlay.OverlayPermissionHelper
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.DinoBuddyTheme
import com.example.viewmodel.DinoViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: DinoViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            var awaitingOverlayReturn by remember { mutableStateOf(false) }

            val notificationLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ ->
                viewModel.showFloatingPet()
            }

            val overlaySettingsLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                viewModel.refreshOverlayPermission()
                if (OverlayPermissionHelper.canDrawOverlays(this)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !OverlayPermissionHelper.hasNotificationPermission(this)
                    ) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.showFloatingPet()
                    }
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshOverlayPermission()
                        if (awaitingOverlayReturn && OverlayPermissionHelper.canDrawOverlays(this@MainActivity)) {
                            awaitingOverlayReturn = false
                            viewModel.showFloatingPet()
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            DinoBuddyTheme {
                HomeScreen(
                    uiState = uiState,
                    onFeed = { viewModel.feed() },
                    onPlay = { viewModel.play() },
                    onToggleSleep = { viewModel.toggleSleep() },
                    onPet = { viewModel.pet() },
                    onRename = { viewModel.renameDino(it) },
                    onToggleSound = { viewModel.toggleSound() },
                    onLaunchOverlay = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !OverlayPermissionHelper.hasNotificationPermission(this@MainActivity)
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.showFloatingPet()
                        }
                    },
                    onRequestOverlayPermission = {
                        awaitingOverlayReturn = true
                        overlaySettingsLauncher.launch(
                            OverlayPermissionHelper.createOverlayPermissionIntent(this@MainActivity)
                        )
                    },
                    onHideOverlay = { viewModel.hideFloatingPet() },
                    onStopOverlayService = { viewModel.stopFloatingService() },
                    onDismissBanner = { viewModel.clearBannerMessage() }
                )
            }
        }
    }
}
