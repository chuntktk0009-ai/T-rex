package com.example.data

import kotlin.math.roundToInt

enum class DinoAnimationState(val gltfName: String, val durationMs: Long, val isLooping: Boolean) {
    IDLE("Idle", 3000L, true),
    WALK("Walk", 800L, true),
    JUMP("Jump", 1000L, false),
    HAPPY("Happy", 1600L, false),
    EAT("Eat", 1800L, false),
    SLEEP("Sleep", 2800L, true),
    SAD("Sad", 2200L, true)
}

enum class PetFeedbackType {
    NONE,
    FED,
    PLAYED,
    PETTED,
    SLEEPING,
    WOKE_UP,
    TIRED_WARNING,
    LEVEL_UP
}

data class DinoData(
    val name: String = "Dino",
    val level: Int = 1,
    val experience: Int = 0,
    val hunger: Float = 25f,
    val happiness: Float = 82f,
    val energy: Float = 85f,
    val health: Float = 94f,
    val lastCareTimestampMs: Long = System.currentTimeMillis(),
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val isSleeping: Boolean = false,
    val overlayX: Int = 120,
    val overlayY: Int = 320,
    val isOverlayHidden: Boolean = false,
    val soundEnabled: Boolean = true
) {
    val hungerInt: Int get() = hunger.roundToInt().coerceIn(0, 100)
    val happinessInt: Int get() = happiness.roundToInt().coerceIn(0, 100)
    val energyInt: Int get() = energy.roundToInt().coerceIn(0, 100)
    val healthInt: Int get() = health.roundToInt().coerceIn(0, 100)

    fun xpThreshold(): Int = CareEngine.xpForNextLevel(level)

    fun ageText(nowMs: Long = System.currentTimeMillis()): String {
        val elapsedMs = (nowMs - createdAtEpochMs).coerceAtLeast(0L)
        val days = elapsedMs / (24L * 60L * 60L * 1000L)
        val hours = (elapsedMs / (60L * 60L * 1000L)) % 24L
        return when {
            days > 0 -> "$days ngày tuổi"
            hours > 0 -> "$hours giờ tuổi"
            else -> "Mới nở hôm nay"
        }
    }

    fun moodLabel(): String = when {
        isSleeping -> "Đang ngủ say"
        hungerInt >= 75 -> "Đang rất đói!"
        energyInt <= 15 -> "Đang buồn ngủ"
        happinessInt <= 25 -> "Đang hơi buồn"
        healthInt <= 35 -> "Cần được chăm sóc"
        happinessInt >= 80 -> "Vui vẻ rạng rỡ"
        else -> "Khỏe mạnh & ngoan"
    }
}

data class CareActionResult(
    val updatedData: DinoData,
    val triggeredAnimation: DinoAnimationState,
    val feedbackType: PetFeedbackType,
    val message: String,
    val leveledUp: Boolean = false
)
