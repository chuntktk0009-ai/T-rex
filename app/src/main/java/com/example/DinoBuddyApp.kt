package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.DinoPreferencesRepository
import com.example.data.dinoDataStore
import com.example.sound.DinoSoundPlayer

class DinoBuddyApp : Application() {

    lateinit var repository: DinoPreferencesRepository
        private set

    lateinit var soundPlayer: DinoSoundPlayer
        private set

    override fun onCreate() {
        super.onCreate()
        repository = DinoPreferencesRepository(dinoDataStore)
        soundPlayer = DinoSoundPlayer()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                OVERLAY_CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    companion object {
        const val OVERLAY_CHANNEL_ID = "dino_buddy_overlay_channel"
    }
}
