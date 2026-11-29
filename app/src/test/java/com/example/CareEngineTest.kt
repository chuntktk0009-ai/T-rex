package com.example

import com.example.data.CareEngine
import com.example.data.DinoAnimationState
import com.example.data.DinoData
import com.example.data.PetFeedbackType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CareEngineTest {

    @Test
    fun `elapsed time increases hunger and drains energy when awake`() {
        val t0 = 1_000_000L
        val initial = DinoData(
            hunger = 20f,
            happiness = 80f,
            energy = 80f,
            health = 90f,
            lastCareTimestampMs = t0,
            isSleeping = false
        )
        val after60Min = CareEngine.applyElapsedTime(initial, t0 + 60 * 60_000L)

        assertTrue(after60Min.hunger > initial.hunger)
        assertTrue(after60Min.energy < initial.energy)
        assertTrue(after60Min.happiness < initial.happiness)
        assertTrue(after60Min.hunger in 0f..100f)
        assertTrue(after60Min.energy in 0f..100f)
    }

    @Test
    fun `sleeping recovers energy over elapsed time`() {
        val t0 = 1_000_000L
        val sleeping = DinoData(
            hunger = 30f,
            happiness = 70f,
            energy = 25f,
            health = 85f,
            lastCareTimestampMs = t0,
            isSleeping = true
        )
        val after30Min = CareEngine.applyElapsedTime(sleeping, t0 + 30 * 60_000L)

        assertTrue(after30Min.energy > sleeping.energy)
        assertTrue(after30Min.energy <= 100f)
    }

    @Test
    fun `feed reduces hunger and grants xp`() {
        val t0 = 1_000_000L
        val hungry = DinoData(hunger = 60f, experience = 0, lastCareTimestampMs = t0)
        val result = CareEngine.feed(hungry, t0)

        assertEquals(DinoAnimationState.EAT, result.triggeredAnimation)
        assertTrue(result.updatedData.hunger < hungry.hunger)
        assertEquals(15, result.updatedData.experience)
        assertFalse(result.updatedData.isSleeping)
    }

    @Test
    fun `play increases happiness and consumes energy`() {
        val t0 = 1_000_000L
        val rested = DinoData(happiness = 50f, energy = 70f, lastCareTimestampMs = t0)
        val result = CareEngine.play(rested, t0)

        assertEquals(DinoAnimationState.JUMP, result.triggeredAnimation)
        assertTrue(result.updatedData.happiness > rested.happiness)
        assertTrue(result.updatedData.energy < rested.energy)
    }

    @Test
    fun `play warns and refuses when energy is too low`() {
        val t0 = 1_000_000L
        val exhausted = DinoData(happiness = 50f, energy = 5f, lastCareTimestampMs = t0)
        val result = CareEngine.play(exhausted, t0)

        assertEquals(PetFeedbackType.TIRED_WARNING, result.feedbackType)
        assertEquals(DinoAnimationState.SAD, result.triggeredAnimation)
        assertEquals(50f, result.updatedData.happiness, 0.01f)
    }

    @Test
    fun `stats never go below 0 or above 100`() {
        val t0 = 1_000_000L
        val full = DinoData(hunger = 5f, happiness = 98f, energy = 99f, health = 99f, lastCareTimestampMs = t0)
        val fed = CareEngine.feed(full, t0).updatedData
        val petted = CareEngine.pet(fed, t0).updatedData

        assertTrue(petted.hunger in 0f..100f)
        assertTrue(petted.happiness in 0f..100f)
        assertTrue(petted.energy in 0f..100f)
        assertTrue(petted.health in 0f..100f)
    }

    @Test
    fun `base animation reflects sleep sad and idle states`() {
        assertEquals(DinoAnimationState.SLEEP, CareEngine.resolveBaseAnimation(DinoData(isSleeping = true)))
        assertEquals(DinoAnimationState.SAD, CareEngine.resolveBaseAnimation(DinoData(hunger = 85f)))
        assertEquals(DinoAnimationState.IDLE, CareEngine.resolveBaseAnimation(DinoData(hunger = 20f, happiness = 80f, energy = 80f, health = 90f)))
    }
}
