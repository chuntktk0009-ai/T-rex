package com.example.data

import kotlin.math.min

object CareEngine {

    private const val MIN_STAT = 0f
    private const val MAX_STAT = 100f

    // Real-time rates per minute
    private const val HUNGER_INCREASE_AWAKE_PER_MIN = 0.45f
    private const val HUNGER_INCREASE_SLEEP_PER_MIN = 0.20f
    private const val ENERGY_DRAIN_AWAKE_PER_MIN = 0.30f
    private const val ENERGY_RECOVER_SLEEP_PER_MIN = 1.40f
    private const val HAPPINESS_DRAIN_AWAKE_PER_MIN = 0.25f
    private const val HAPPINESS_DRAIN_SLEEP_PER_MIN = 0.05f
    private const val HEALTH_DRAIN_NEGLECT_PER_MIN = 0.30f
    private const val HEALTH_RECOVER_WELL_PER_MIN = 0.22f

    fun xpForNextLevel(level: Int): Int = (level.coerceAtLeast(1)) * 100

    fun applyElapsedTime(current: DinoData, nowMs: Long): DinoData {
        val elapsedMs = (nowMs - current.lastCareTimestampMs).coerceAtLeast(0L)
        if (elapsedMs < 1_000L) return current

        // Cap offline decay at 72 hours so returning after days doesn't feel punitive
        val cappedMinutes = min(elapsedMs / 60_000.0, 72.0 * 60.0).toFloat()

        var hunger = current.hunger
        var energy = current.energy
        var happiness = current.happiness
        var health = current.health

        if (current.isSleeping) {
            hunger = (hunger + HUNGER_INCREASE_SLEEP_PER_MIN * cappedMinutes).coerceIn(MIN_STAT, MAX_STAT)
            energy = (energy + ENERGY_RECOVER_SLEEP_PER_MIN * cappedMinutes).coerceIn(MIN_STAT, MAX_STAT)
            happiness = (happiness - HAPPINESS_DRAIN_SLEEP_PER_MIN * cappedMinutes).coerceIn(MIN_STAT, MAX_STAT)
        } else {
            hunger = (hunger + HUNGER_INCREASE_AWAKE_PER_MIN * cappedMinutes).coerceIn(MIN_STAT, MAX_STAT)
            energy = (energy - ENERGY_DRAIN_AWAKE_PER_MIN * cappedMinutes).coerceIn(MIN_STAT, MAX_STAT)
            happiness = (happiness - HAPPINESS_DRAIN_AWAKE_PER_MIN * cappedMinutes).coerceIn(MIN_STAT, MAX_STAT)
        }

        val isNeglected = hunger >= 80f || energy <= 15f || happiness <= 15f
        val isWellCared = hunger <= 55f && energy >= 35f && happiness >= 35f
        health = when {
            isNeglected -> (health - HEALTH_DRAIN_NEGLECT_PER_MIN * cappedMinutes).coerceIn(MIN_STAT, MAX_STAT)
            isWellCared -> (health + HEALTH_RECOVER_WELL_PER_MIN * cappedMinutes).coerceIn(MIN_STAT, MAX_STAT)
            else -> health.coerceIn(MIN_STAT, MAX_STAT)
        }

        return current.copy(
            hunger = hunger,
            energy = energy,
            happiness = happiness,
            health = health,
            lastCareTimestampMs = nowMs
        )
    }

    fun feed(current: DinoData, nowMs: Long): CareActionResult {
        val synced = applyElapsedTime(current, nowMs)
        val newHunger = (synced.hunger - 28f).coerceIn(MIN_STAT, MAX_STAT)
        val newHappiness = (synced.happiness + 6f).coerceIn(MIN_STAT, MAX_STAT)
        val newHealth = (synced.health + 4f).coerceIn(MIN_STAT, MAX_STAT)
        val (newLevel, newXp, leveledUp) = grantXp(synced.level, synced.experience, 15)

        val updated = synced.copy(
            hunger = newHunger,
            happiness = newHappiness,
            health = newHealth,
            level = newLevel,
            experience = newXp,
            isSleeping = false,
            lastCareTimestampMs = nowMs
        )
        return CareActionResult(
            updatedData = updated,
            triggeredAnimation = DinoAnimationState.EAT,
            feedbackType = if (leveledUp) PetFeedbackType.LEVEL_UP else PetFeedbackType.FED,
            message = if (leveledUp) "${updated.name} đã lên Cấp $newLevel! Ăn ngon quá!" else "${updated.name} măm táo giòn rụm!",
            leveledUp = leveledUp
        )
    }

    fun play(current: DinoData, nowMs: Long): CareActionResult {
        val synced = applyElapsedTime(current, nowMs)
        if (synced.energy < 10f) {
            val updated = synced.copy(isSleeping = false, lastCareTimestampMs = nowMs)
            return CareActionResult(
                updatedData = updated,
                triggeredAnimation = DinoAnimationState.SAD,
                feedbackType = PetFeedbackType.TIRED_WARNING,
                message = "${updated.name} hết năng lượng rồi, hãy cho bé ngủ nhé!"
            )
        }

        val newHappiness = (synced.happiness + 22f).coerceIn(MIN_STAT, MAX_STAT)
        val newEnergy = (synced.energy - 14f).coerceIn(MIN_STAT, MAX_STAT)
        val newHunger = (synced.hunger + 6f).coerceIn(MIN_STAT, MAX_STAT)
        val newHealth = (synced.health + 2f).coerceIn(MIN_STAT, MAX_STAT)
        val (newLevel, newXp, leveledUp) = grantXp(synced.level, synced.experience, 20)

        val updated = synced.copy(
            happiness = newHappiness,
            energy = newEnergy,
            hunger = newHunger,
            health = newHealth,
            level = newLevel,
            experience = newXp,
            isSleeping = false,
            lastCareTimestampMs = nowMs
        )
        return CareActionResult(
            updatedData = updated,
            triggeredAnimation = DinoAnimationState.JUMP,
            feedbackType = if (leveledUp) PetFeedbackType.LEVEL_UP else PetFeedbackType.PLAYED,
            message = if (leveledUp) "${updated.name} nhảy mừng lên Cấp $newLevel!" else "${updated.name} nhảy tung tăng siêu vui!",
            leveledUp = leveledUp
        )
    }

    fun toggleSleep(current: DinoData, nowMs: Long): CareActionResult {
        val synced = applyElapsedTime(current, nowMs)
        val nowSleeping = !synced.isSleeping
        val (newLevel, newXp, leveledUp) = if (!nowSleeping) {
            grantXp(synced.level, synced.experience, 5)
        } else {
            Triple(synced.level, synced.experience, false)
        }

        val updated = synced.copy(
            isSleeping = nowSleeping,
            level = newLevel,
            experience = newXp,
            lastCareTimestampMs = nowMs
        )
        return if (nowSleeping) {
            CareActionResult(
                updatedData = updated,
                triggeredAnimation = DinoAnimationState.SLEEP,
                feedbackType = PetFeedbackType.SLEEPING,
                message = "${updated.name} đã nhắm mắt đi ngủ... Zzz"
            )
        } else {
            CareActionResult(
                updatedData = updated,
                triggeredAnimation = DinoAnimationState.HAPPY,
                feedbackType = if (leveledUp) PetFeedbackType.LEVEL_UP else PetFeedbackType.WOKE_UP,
                message = "${updated.name} thức dậy tràn đầy năng lượng!",
                leveledUp = leveledUp
            )
        }
    }

    fun pet(current: DinoData, nowMs: Long): CareActionResult {
        val synced = applyElapsedTime(current, nowMs)
        val newHappiness = (synced.happiness + 14f).coerceIn(MIN_STAT, MAX_STAT)
        val newHealth = (synced.health + 2f).coerceIn(MIN_STAT, MAX_STAT)
        val (newLevel, newXp, leveledUp) = grantXp(synced.level, synced.experience, 10)

        val updated = synced.copy(
            happiness = newHappiness,
            health = newHealth,
            level = newLevel,
            experience = newXp,
            isSleeping = false,
            lastCareTimestampMs = nowMs
        )
        return CareActionResult(
            updatedData = updated,
            triggeredAnimation = DinoAnimationState.HAPPY,
            feedbackType = if (leveledUp) PetFeedbackType.LEVEL_UP else PetFeedbackType.PETTED,
            message = if (leveledUp) "${updated.name} thích quá và lên Cấp $newLevel!" else "${updated.name} vẫy tay mừng khi được vuốt ve!",
            leveledUp = leveledUp
        )
    }

    fun resolveBaseAnimation(data: DinoData): DinoAnimationState {
        return when {
            data.isSleeping -> DinoAnimationState.SLEEP
            data.hungerInt >= 75 || data.healthInt <= 30 || data.happinessInt <= 25 || data.energyInt <= 15 ->
                DinoAnimationState.SAD
            else -> DinoAnimationState.IDLE
        }
    }

    private fun grantXp(currentLevel: Int, currentXp: Int, gained: Int): Triple<Int, Int, Boolean> {
        var level = currentLevel.coerceAtLeast(1)
        var xp = (currentXp + gained).coerceAtLeast(0)
        var leveledUp = false
        while (xp >= xpForNextLevel(level)) {
            xp -= xpForNextLevel(level)
            level += 1
            leveledUp = true
        }
        return Triple(level, xp, leveledUp)
    }
}
