package app.rafiq

import android.app.Application
import android.content.Context
import androidx.room.Room
import app.rafiq.alarm.Notifications
import app.rafiq.audio.Playback
import app.rafiq.audio.QuranFiles
import app.rafiq.audio.Speech
import app.rafiq.audio.VerseTimings
import app.rafiq.data.RafiqDatabase
import app.rafiq.data.SettingsStore
import app.rafiq.data.UsageStore

class RafiqApp : Application() {
    val settings by lazy { SettingsStore(this) }
    val usage by lazy { UsageStore(this) }
    private val database by lazy { Room.databaseBuilder(this, RafiqDatabase::class.java, "rafiq.db").build() }
    val journal by lazy { database.journal() }
    val fasts by lazy { database.fasts() }
    val memos by lazy { database.memos() }
    val weeks by lazy { database.weeks() }

    val playback by lazy { Playback(this) }
    val speech by lazy { Speech(this) }
    val quranFiles by lazy { QuranFiles(this) }
    val verseTimings by lazy { VerseTimings(this) }

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
    }
}

val Context.rafiq get() = applicationContext as RafiqApp
