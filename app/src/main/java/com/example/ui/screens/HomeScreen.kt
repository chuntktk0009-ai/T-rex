package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.SentimentSatisfiedAlt
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.renderer3d.Dino3DCanvas
import com.example.ui.components.BigCareActionButton
import com.example.ui.components.DinoFloatingEffectOverlay
import com.example.ui.components.StatProgressRow
import com.example.ui.theme.CoralFood
import com.example.ui.theme.CoralFoodSoft
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DinoGreenBright
import com.example.ui.theme.DinoGreenPrimary
import com.example.ui.theme.DinoGreenSoft
import com.example.ui.theme.HealthEmerald
import com.example.ui.theme.RosePet
import com.example.ui.theme.RosePetSoft
import com.example.ui.theme.SkySleep
import com.example.ui.theme.SkySleepSoft
import com.example.ui.theme.SunnyAmber
import com.example.ui.theme.SunnyAmberSoft
import com.example.viewmodel.DinoUiState

@Composable
fun HomeScreen(
    uiState: DinoUiState,
    onFeed: () -> Unit,
    onPlay: () -> Unit,
    onToggleSleep: () -> Unit,
    onPet: () -> Unit,
    onRename: (String) -> Unit,
    onToggleSound: () -> Unit,
    onLaunchOverlay: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onHideOverlay: () -> Unit,
    onStopOverlayService: () -> Unit,
    onDismissBanner: () -> Unit
) {
    var showPermissionDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    val dino = uiState.dino
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.surface
        )
    )

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = Color.Transparent
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgBrush)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val isWideScreen = maxWidth >= 720.dp

                Column(
                    modifier = Modifier
                        .widthIn(max = if (isWideScreen) 980.dp else 600.dp)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Top Logo Header
                    DinoTopHeader(
                        soundEnabled = dino.soundEnabled,
                        onToggleSound = onToggleSound,
                        onOpenRename = { showRenameDialog = true }
                    )

                    // Feedback banner if active
                    AnimatedVisibility(visible = uiState.statusBannerMessage != null) {
                        uiState.statusBannerMessage?.let { msg ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onDismissBanner,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Đóng thông báo",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (isWideScreen) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                DinoHeroStageCard(
                                    uiState = uiState,
                                    onDinoTapped = onPet,
                                    onOpenRename = { showRenameDialog = true }
                                )
                                FloatingPetControlCard(
                                    uiState = uiState,
                                    onLaunchOrShow = {
                                        if (uiState.hasOverlayPermission) {
                                            onLaunchOverlay()
                                        } else {
                                            showPermissionDialog = true
                                        }
                                    },
                                    onHide = onHideOverlay,
                                    onStop = onStopOverlayService
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                DinoStatsCard(uiState = uiState)
                                CareActionsCard(
                                    isSleeping = dino.isSleeping,
                                    onFeed = onFeed,
                                    onPlay = onPlay,
                                    onToggleSleep = onToggleSleep,
                                    onPet = onPet
                                )
                            }
                        }
                    } else {
                        DinoHeroStageCard(
                            uiState = uiState,
                            onDinoTapped = onPet,
                            onOpenRename = { showRenameDialog = true }
                        )

                        FloatingPetControlCard(
                            uiState = uiState,
                            onLaunchOrShow = {
                                if (uiState.hasOverlayPermission) {
                                    onLaunchOverlay()
                                } else {
                                    showPermissionDialog = true
                                }
                            },
                            onHide = onHideOverlay,
                            onStop = onStopOverlayService
                        )

                        DinoStatsCard(uiState = uiState)

                        CareActionsCard(
                            isSleeping = dino.isSleeping,
                            onFeed = onFeed,
                            onPlay = onPlay,
                            onToggleSleep = onToggleSleep,
                            onPet = onPet
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    if (showPermissionDialog) {
        AlertDialog(
            onDismissRequest = { showPermissionDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Layers,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = "Cấp quyền hiển thị nổi",
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = "Để ${dino.name} có thể đứng và vui chơi phía trên màn hình chính cũng như các ứng dụng khác, bạn hãy bật quyền \"Hiển thị trên ứng dụng khác\" cho Dino Buddy nhé.",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPermissionDialog = false
                        onRequestOverlayPermission()
                    },
                    modifier = Modifier.testTag("grant_overlay_permission_button")
                ) {
                    Text("Mở Cài Đặt")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPermissionDialog = false }) {
                    Text("Để sau")
                }
            }
        )
    }

    if (showRenameDialog) {
        var draftName by remember(dino.name) { mutableStateOf(dino.name) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = {
                Text("Đặt tên cho khủng long", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { if (it.length <= 18) draftName = it },
                    singleLine = true,
                    label = { Text("Tên bé khủng long") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_dino_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRename(draftName)
                        showRenameDialog = false
                    },
                    modifier = Modifier.testTag("confirm_rename_button")
                ) {
                    Text("Lưu tên")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun DinoTopHeader(
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onOpenRename: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            shadowElevation = 2.dp,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
            modifier = Modifier.size(48.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.dino_icon_fg_1795950037019),
                contentDescription = "Logo Dino Buddy",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Dino Buddy",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Bé khủng long T-Rex 3D dễ thương",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        FilledTonalButton(
            onClick = onOpenRename,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.testTag("rename_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = "Đổi tên",
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Tên", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.width(6.dp))
        IconButton(
            onClick = onToggleSound,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .testTag("sound_toggle_button")
        ) {
            Icon(
                imageVector = if (soundEnabled) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                contentDescription = if (soundEnabled) "Tắt âm thanh" else "Bật âm thanh",
                tint = if (soundEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DinoHeroStageCard(
    uiState: DinoUiState,
    onDinoTapped: () -> Unit,
    onOpenRename: () -> Unit
) {
    val dino = uiState.dino
    val xpNeeded = dino.xpThreshold()
    val xpFraction = (dino.experience.toFloat() / xpNeeded.toFloat()).coerceIn(0f, 1f)

    Card(
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Identity Row: Name, Level, Age
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = dino.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("dino_name_text")
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Cấp ${dino.level}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                .testTag("dino_level_text")
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = SunnyAmberSoft
                ) {
                    Text(
                        text = dino.ageText(),
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF8D5400),
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("dino_age_text")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // XP Bar + Mood label
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = dino.moodLabel(),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "XP ${dino.experience}/$xpNeeded",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { xpFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = DinoGreenBright,
                trackColor = DinoGreenSoft
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Center 3D Dinosaur Stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(276.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFE7FAEC),
                                Color(0xFFF6FCF7),
                                Color(0xFFFFFDF7)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Soft meadow ground ellipse shadow
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawOval(
                        color = Color(0x284CAF50),
                        topLeft = Offset(size.width * 0.24f, size.height * 0.78f),
                        size = androidx.compose.ui.geometry.Size(size.width * 0.52f, size.height * 0.11f)
                    )
                }

                Dino3DCanvas(
                    baseAnimation = uiState.baseAnimation,
                    oneShotTrigger = uiState.oneShotAnimation,
                    onDinoTapped = onDinoTapped,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("dino_3d_stage")
                )

                DinoFloatingEffectOverlay(
                    isSleeping = dino.isSleeping,
                    feedbackType = uiState.feedbackType,
                    modifier = Modifier.fillMaxSize()
                )

                Text(
                    text = "Chạm để vuốt ve • Vuốt ngang để xoay 3D",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 10.dp)
                )
            }
        }
    }
}

@Composable
private fun FloatingPetControlCard(
    uiState: DinoUiState,
    onLaunchOrShow: () -> Unit,
    onHide: () -> Unit,
    onStop: () -> Unit
) {
    val isVisible = uiState.isOverlayServiceRunning && uiState.isOverlayPetVisible
    val isRunningButHidden = uiState.isOverlayServiceRunning && !uiState.isOverlayPetVisible

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isVisible) DinoGreenSoft else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            1.5.dp,
            if (isVisible) DinoGreenBright.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(DinoGreenPrimary.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pets,
                        contentDescription = null,
                        tint = DinoGreenPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            isVisible -> "${uiState.dino.name} đang nổi trên màn hình"
                            isRunningButHidden -> "${uiState.dino.name} đang tạm ẩn"
                            else -> "Thú cưng nổi trên mọi ứng dụng"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isVisible) {
                            "Chạm 1 lần để chơi • Chạm 2 lần mở bảng nhanh • Nhấn giữ để kéo"
                        } else {
                            "Cho khủng long 3D đồng hành khi lướt web, xem video"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isVisible) {
                Button(
                    onClick = onLaunchOrShow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("launch_floating_pet_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DinoGreenPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isRunningButHidden) "Hiện lại thú cưng" else "Đưa thú cưng ra màn hình",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                }
            }

            if (uiState.isOverlayServiceRunning) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isVisible) {
                        OutlinedButton(
                            onClick = onHide,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("hide_floating_pet_button"),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ẩn thú cưng", maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        onClick = onStop,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("stop_overlay_service_button"),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                        border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tắt hẳn", maxLines = 1)
                    }
                }
            } else {
                // Keep explicit Hide button accessible/clear when inactive? Only show when running or disabled info
                OutlinedButton(
                    onClick = onHide,
                    enabled = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("hide_floating_pet_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ẩn thú cưng (chưa bật nổi)")
                }
            }
        }
    }
}

@Composable
private fun DinoStatsCard(uiState: DinoUiState) {
    val dino = uiState.dino
    val hungerColor = when {
        dino.hungerInt >= 75 -> DangerRed
        dino.hungerInt >= 45 -> SunnyAmber
        else -> DinoGreenPrimary
    }
    val hungerTag = when {
        dino.hungerInt >= 75 -> "Rất đói"
        dino.hungerInt >= 45 -> "Hơi đói"
        else -> "No bụng"
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Chỉ số sức khỏe & chăm sóc",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            StatProgressRow(
                label = "Độ đói",
                statusTag = hungerTag,
                value = dino.hungerInt,
                icon = Icons.Rounded.Restaurant,
                accentColor = hungerColor,
                trackColor = CoralFoodSoft,
                testTag = "stat_hunger_bar"
            )

            StatProgressRow(
                label = "Độ vui vẻ",
                statusTag = if (dino.happinessInt >= 70) "Rất vui" else if (dino.happinessInt >= 35) "Ổn định" else "Hơi buồn",
                value = dino.happinessInt,
                icon = Icons.Rounded.SentimentSatisfiedAlt,
                accentColor = SunnyAmber,
                trackColor = SunnyAmberSoft,
                testTag = "stat_happiness_bar"
            )

            StatProgressRow(
                label = "Năng lượng",
                statusTag = if (dino.isSleeping) "Đang hồi" else if (dino.energyInt >= 40) "Khỏe khoắn" else "Hơi mệt",
                value = dino.energyInt,
                icon = Icons.Rounded.BatteryChargingFull,
                accentColor = SkySleep,
                trackColor = SkySleepSoft,
                testTag = "stat_energy_bar"
            )

            StatProgressRow(
                label = "Sức khỏe",
                statusTag = if (dino.healthInt >= 75) "Tuyệt vời" else if (dino.healthInt >= 40) "Bình thường" else "Cần chăm",
                value = dino.healthInt,
                icon = Icons.Rounded.HealthAndSafety,
                accentColor = HealthEmerald,
                trackColor = DinoGreenSoft,
                testTag = "stat_health_bar"
            )
        }
    }
}

@Composable
private fun CareActionsCard(
    isSleeping: Boolean,
    onFeed: () -> Unit,
    onPlay: () -> Unit,
    onToggleSleep: () -> Unit,
    onPet: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Chăm sóc Dino",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BigCareActionButton(
                    title = "FOOD",
                    subtitle = "Cho ăn táo",
                    icon = Icons.Rounded.Restaurant,
                    containerColor = CoralFoodSoft,
                    accentColor = CoralFood,
                    testTag = "action_food_button",
                    onClick = onFeed,
                    modifier = Modifier.weight(1f)
                )
                BigCareActionButton(
                    title = "PLAY",
                    subtitle = "Chơi đùa",
                    icon = Icons.Rounded.SportsEsports,
                    containerColor = DinoGreenSoft,
                    accentColor = DinoGreenPrimary,
                    testTag = "action_play_button",
                    onClick = onPlay,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BigCareActionButton(
                    title = "SLEEP",
                    subtitle = if (isSleeping) "Đánh thức" else "Ngủ nghỉ",
                    icon = if (isSleeping) Icons.Rounded.WbSunny else Icons.Rounded.Bedtime,
                    containerColor = SkySleepSoft,
                    accentColor = SkySleep,
                    testTag = "action_sleep_button",
                    onClick = onToggleSleep,
                    modifier = Modifier.weight(1f)
                )
                BigCareActionButton(
                    title = "PET",
                    subtitle = "Vuốt ve",
                    icon = Icons.Rounded.FavoriteBorder,
                    containerColor = RosePetSoft,
                    accentColor = RosePet,
                    testTag = "action_pet_button",
                    onClick = onPet,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
