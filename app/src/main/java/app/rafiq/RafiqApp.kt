package app.rafiq

import android.app.Application
import android.content.Context
import androidx.room.Room
import app.rafiq.alarm.Notifications
import app.rafiq.data.RafiqDatabase
import app.rafiq.data.SettingsStore

class RafiqApp : Application() {
    val settings by lazy { SettingsStore(this) }
    val journal by lazy { Room.databaseBuilder(this, RafiqDatabase::class.java, "rafiq.db").build().journal() }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}

val Context.rafiq get() = applicationContext as RafiqApp
