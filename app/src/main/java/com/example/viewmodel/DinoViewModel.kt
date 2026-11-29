package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.DinoBuddyApp
import com.example.data.CareActionResult
import com.example.data.CareEngine
import com.example.data.DinoAnimationState
import com.example.data.DinoData
import com.example.data.PetFeedbackType
import com.example.overlay.DinoOverlayRuntimeState
import com.example.overlay.DinoOverlayService
import com.example.overlay.OverlayPermissionHelper
import com.example.sound.DinoSoundPlayer
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class DinoUiState(
    val dino: DinoData = DinoData(),
    val baseAnimation: DinoAnimationState = DinoAnimationState.IDLE,
    val oneShotAnimation: Pair<DinoAnimationState, Long>? = null,
    val feedbackType: PetFeedbackType = PetFeedbackType.NONE,
    val statusBannerMessage: String? = null,
    val hasOverlayPermission: Boolean = false,
    val isOverlayServiceRunning: Boolean = false,
    val isOverlayPetVisible: Boolean = false
)

class DinoViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DinoBuddyApp
    private val repository = app.repository
    private val soundPlayer = app.soundPlayer

    private val oneShotAnimState = MutableStateFlow<Pair<DinoAnimationState, Long>?>(null)
    private val feedbackState = MutableStateFlow(PetFeedbackType.NONE)
    private val messageState = MutableStateFlow<String?>(null)
    private val overlayPermissionState = MutableStateFlow(OverlayPermissionHelper.canDrawOverlays(application))

    val uiState: StateFlow<DinoUiState> = combine(
        repository.dinoDataFlow,
        oneShotAnimState,
        feedbackState,
        messageState,
        overlayPermissionState,
        DinoOverlayRuntimeState.isServiceRunning,
        DinoOverlayRuntimeState.isPetVisible
    ) { values ->
        val dino = values[0] as DinoData
        @Suppress("UNCHECKED_CAST")
        val oneShot = values[1] as Pair<DinoAnimationState, Long>?
        val feedback = values[2] as PetFeedbackType
        val msg = values[3] as String?
        val hasPerm = values[4] as Boolean
        val running = values[5] as Boolean
        val visible = values[6] as Boolean

        DinoUiState(
            dino = dino,
            baseAnimation = CareEngine.resolveBaseAnimation(dino),
            oneShotAnimation = oneShot,
            feedbackType = feedback,
            statusBannerMessage = msg,
            hasOverlayPermission = hasPerm,
            isOverlayServiceRunning = running,
            isOverlayPetVisible = visible
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DinoUiState(
            hasOverlayPermission = OverlayPermissionHelper.canDrawOverlays(application)
        )
    )

    init {
        viewModelScope.launch {
            repository.syncElapsedTime()
            while (isActive) {
                delay(20_000L)
                repository.syncElapsedTime()
                refreshOverlayPermission()
            }
        }
    }

    fun refreshOverlayPermission() {
        val granted = OverlayPermissionHelper.canDrawOverlays(getApplication())
        overlayPermissionState.value = granted
        if (!granted && DinoOverlayRuntimeState.isServiceRunning.value) {
            DinoOverlayService.stop(getApplication())
        }
    }

    fun feed() {
        viewModelScope.launch {
            val result = repository.feed()
            applyCareFeedback(result, DinoSoundPlayer.Effect.EAT_NOM)
        }
    }

    fun play() {
        viewModelScope.launch {
            val result = repository.play()
            val effect = if (result.feedbackType == PetFeedbackType.TIRED_WARNING) {
                DinoSoundPlayer.Effect.SLEEP_LULLABY
            } else {
                DinoSoundPlayer.Effect.JUMP_BOING
            }
            applyCareFeedback(result, effect)
        }
    }

    fun toggleSleep() {
        viewModelScope.launch {
            val result = repository.toggleSleep()
            val effect = if (result.updatedData.isSleeping) {
                DinoSoundPlayer.Effect.SLEEP_LULLABY
            } else {
                DinoSoundPlayer.Effect.HAPPY_CHIRP
            }
            applyCareFeedback(result, effect)
        }
    }

    fun pet() {
        viewModelScope.launch {
            val result = repository.pet()
            applyCareFeedback(result, DinoSoundPlayer.Effect.HAPPY_CHIRP)
        }
    }

    fun renameDino(newName: String) {
        viewModelScope.launch {
            repository.renameDino(newName)
            messageState.value = "Đã đổi tên khủng long thành ${newName.trim().ifBlank { "Dino" }}!"
        }
    }

    fun toggleSound() {
        viewModelScope.launch {
            val next = !uiState.value.dino.soundEnabled
            repository.setSoundEnabled(next)
            if (next) {
                soundPlayer.play(DinoSoundPlayer.Effect.HAPPY_CHIRP, true)
            }
        }
    }

    fun showFloatingPet() {
        refreshOverlayPermission()
        if (overlayPermissionState.value) {
            DinoOverlayService.startShow(getApplication())
            messageState.value = "${uiState.value.dino.name} đã bay ra màn hình chính!"
        }
    }

    fun hideFloatingPet() {
        DinoOverlayService.hide(getApplication())
        messageState.value = "Đã tạm ẩn ${uiState.value.dino.name}. Bạn có thể gọi lại bất cứ lúc nào."
    }

    fun stopFloatingService() {
        DinoOverlayService.stop(getApplication())
        messageState.value = "Đã tắt hoàn toàn thú cưng nổi."
    }

    fun clearBannerMessage() {
        messageState.value = null
    }

    private fun applyCareFeedback(result: CareActionResult, soundEffect: DinoSoundPlayer.Effect) {
        val timestamp = System.currentTimeMillis()
        oneShotAnimState.value = result.triggeredAnimation to timestamp
        feedbackState.value = result.feedbackType
        messageState.value = result.message

        soundPlayer.play(
            if (result.leveledUp) DinoSoundPlayer.Effect.LEVEL_UP else soundEffect,
            result.updatedData.soundEnabled
        )
        DinoOverlayService.triggerAnimationIfRunning(getApplication(), result.triggeredAnimation)

        viewModelScope.launch {
            delay(2_200L)
            if (feedbackState.value == result.feedbackType) {
                feedbackState.value = PetFeedbackType.NONE
            }
        }
    }
}
