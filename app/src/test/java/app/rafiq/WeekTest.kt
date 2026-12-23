package app.rafiq

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.rafiq.alarm.Notifications
import app.rafiq.data.ActDone
import app.rafiq.data.MemoRow
import app.rafiq.data.PrayerLog
import app.rafiq.data.PrayerStatus
import app.rafiq.data.RafiqDatabase
import app.rafiq.data.WeekGoal
import app.rafiq.data.WeekStats
import app.rafiq.data.weekSummary
import app.rafiq.domain.Act
import app.rafiq.domain.Goal
import app.rafiq.domain.GoalKind
import app.rafiq.domain.Prayer
import app.rafiq.domain.suggestedGoals
import app.rafiq.domain.weekOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class WeekTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val friday = LocalDate.of(2026, 12, 18)
    private val first = friday.toEpochDay()

    private fun <T> database(test: suspend (RafiqDatabase) -> T) {
        val db = Room.inMemoryDatabaseBuilder(app, RafiqDatabase::class.java).allowMainThreadQueries().build()
        try { runBlocking { test(db) } } finally { db.close() }
    }

    @Test fun `a week runs from friday to thursday`() {
        assertEquals(friday, weekOf(friday))
        assertEquals(friday, weekOf(LocalDate.of(2026, 12, 24)))
        assertEquals(LocalDate.of(2026, 12, 25), weekOf(LocalDate.of(2026, 12, 25)))
    }

    @Test fun `counts only what happened in the week`() = database { db ->
        val weeks = db.weeks()
        for (d in listOf(-1L, 0L, 6L, 7L)) db.journal().setLog(PrayerLog(first + d, Prayer.FAJR, PrayerStatus.ON_TIME))
        db.journal().setLog(PrayerLog(first, Prayer.DHUHR, PrayerStatus.CONGREGATION))
        db.journal().setLog(PrayerLog(first, Prayer.ASR, PrayerStatus.MISSED))
        db.journal().setLog(PrayerLog(first, Prayer.ISHA, PrayerStatus.EXCUSED))
        db.journal().addAct(ActDone(first + 2, Act.PRACTICE))
        weeks.setGoal(WeekGoal(first, GoalKind.ON_TIME, 5))
        val week = weeks.week(friday).first()
        assertEquals(3, week.prayed)
        assertEquals(3, week.done(GoalKind.ON_TIME))
        assertEquals(1, week.done(GoalKind.PRACTICE))
        assertEquals(Goal(GoalKind.ON_TIME, 5), week.goal)
        assertTrue(weeks.week(friday.minusWeeks(3)).first().isEmpty)
    }

    @Test fun `new verses count once, a recitation is a review`() = database { db ->
        val weeks = db.weeks()
        weeks.saveMemo(MemoRow(112, 1, 0, null), first)
        weeks.saveMemo(MemoRow(112, 3, 0, null), first)
        weeks.saveMemo(MemoRow(112, 3, 0, null), first)
        assertTrue(weeks.week(friday).first().reviews.isEmpty())
        weeks.saveMemo(MemoRow(112, 4, 0, first + 1), first + 1)
        weeks.saveMemo(MemoRow(112, 4, 1, first + 2), first + 1)
        val week = weeks.week(friday).first()
        assertEquals(mapOf(112 to 4), week.verses)
        assertEquals(setOf(112), week.reviews)
        weeks.forgetMemo(112)
        assertTrue(weeks.week(friday).first().isEmpty)
        assertTrue(db.memos().all().first().isEmpty())
    }

    @Test fun `the goal starts where nothing was done and stays reachable`() {
        assertEquals(Goal(GoalKind.ON_TIME, 5), suggestedGoals(emptyMap()).first())
        val busy = mapOf(GoalKind.ON_TIME to 35, GoalKind.VERSES to 4, GoalKind.LESSONS to 9, GoalKind.PRACTICE to 2)
        assertEquals(Goal(GoalKind.VERSES, 5), suggestedGoals(busy).first())
        assertEquals(Goal(GoalKind.LESSONS, 5), suggestedGoals(busy).first { it.kind == GoalKind.LESSONS })
        assertEquals(GoalKind.LESSONS, suggestedGoals(busy - GoalKind.LESSONS).first().kind)
        assertEquals(GoalKind.entries.size, suggestedGoals(busy).size)
    }

    @Test fun `the notification sums the week up`() {
        shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS")
        val week = WeekStats(prayers = mapOf(PrayerStatus.ON_TIME to 28, PrayerStatus.MISSED to 2), verses = mapOf(112 to 4), lessons = setOf("a"))
        Notifications.remindWeek(app, app.weekSummary(week))
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java)).getNotification(Notifications.reminderId(Act.WEEK_REVIEW))
        assertEquals(
            "28 prières accomplies, 4 versets appris, 1 leçon suivie. Touchez pour relire votre semaine et choisir un objectif.",
            shown.extras.getString(Notification.EXTRA_TEXT),
        )
        assertTrue(app.weekSummary(WeekStats()).startsWith("Une nouvelle semaine"))
    }

    /** Mise à jour depuis la 0.15 : le journal déjà enregistré doit rester. */
    @Test fun `an existing journal survives the update`() {
        val schema = JSONObject(File("schemas/app.rafiq.data.RafiqDatabase/3.json").readText()).getJSONObject("database")
        val file = app.getDatabasePath("ancien.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val tables = schema.getJSONArray("entities")
            for (i in 0 until tables.length()) tables.getJSONObject(i).let {
                old.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", it.getString("tableName")))
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) old.execSQL(setup.getString(i))
            old.execSQL("INSERT INTO MemoRow VALUES (112, 4, 1, $first)")
            old.execSQL("INSERT INTO PrayerLog VALUES ($first, 'FAJR', 'ON_TIME')")
            old.version = 3
        }
        val db = Room.databaseBuilder(app as Context, RafiqDatabase::class.java, "ancien.db").allowMainThreadQueries().build()
        try {
            runBlocking {
                assertEquals(listOf(MemoRow(112, 4, 1, first)), db.memos().all().first())
                assertEquals(1, db.weeks().week(friday).first().prayed)
            }
        } finally { db.close() }
    }
}
