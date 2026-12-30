package app.rafiq

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import app.rafiq.data.FastStatus
import app.rafiq.domain.Ramadan
import app.rafiq.ui.RafiqTheme
import app.rafiq.ui.RamadanCard
import app.rafiq.ui.RamadanScreen
import app.rafiq.ui.Remaining
import app.rafiq.ui.WeekCard
import app.rafiq.data.WeekStats
import java.time.LocalDate
import android.content.ComponentName
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.test.filter
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.edit
import androidx.test.platform.app.InstrumentationRegistry
import androidx.media3.session.MediaSessionService
import app.rafiq.data.dataStore
import app.rafiq.data.usageStore
import app.rafiq.audio.PlaybackService
import app.rafiq.domain.Act
import app.rafiq.domain.ReminderTime
import app.rafiq.domain.Settings
import android.os.Bundle
import android.os.Looper
import android.content.IntentFilter
import android.speech.RecognitionService
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import org.robolectric.shadows.ShadowTextToSpeech
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.io.File
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Parcourt l'application réelle ; les captures vont dans app/build/screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreensTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test @Config(sdk = [32], qualifiers = "fr-w400dp-h860dp-xhdpi")
    fun light() = walk("clair")

    @Test @Config(sdk = [32], qualifiers = "fr-w360dp-h700dp-night-xhdpi")
    fun dark() = walk("sombre")

    private fun shot(name: String) {
        ui.waitForIdle()
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        // La dernière racine est le dialogue ouvert, s'il y en a un.
        val root = ui.onAllNodes(isRoot()).onLast().fetchSemanticsNode().root as ViewRootForTest
        ui.runOnUiThread {
            val view = root.view.rootView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun waitFor(text: String, substring: Boolean = false) = ui.waitUntil(10_000) { ui.onAllNodes(hasText(text, substring)).fetchSemanticsNodes().isNotEmpty() }

    /** Le lecteur suit l'horloge simulée, qui n'avance pas seule quand rien ne bouge à l'écran. */
    private fun waitPlayer(condition: () -> Boolean) = ui.waitUntil(10_000) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
        condition()
    }

    private var player: ServiceController<PlaybackService>? = null

    @After fun stopPlayer() { player?.destroy() }

    /** Robolectric ne lance pas les services : on relie le vrai lecteur à la main. */
    private fun startPlayer() {
        val service = Robolectric.buildService(PlaybackService::class.java).create().also { player = it }.get()
        val name = ComponentName(service, PlaybackService::class.java)
        val bind = Intent(MediaSessionService.SERVICE_INTERFACE).setComponent(name)
        shadowOf(service.application).setComponentNameAndServiceForBindService(name, service.onBind(bind))
    }

    private fun walk(theme: String) {
        startPlayer()
        // DataStore reste en mémoire d'un test à l'autre.
        runBlocking {
            ui.activity.dataStore.edit { it.clear() }
            ui.activity.usageStore.edit { it.clear() }
            ui.activity.getSharedPreferences("tasbih", 0).edit().clear().commit()
            ui.activity.getSharedPreferences("jardin", 0).edit().clear().commit()
            ui.activity.rafiq.settings.update { Settings() }
        }
        waitFor("Continuer")
        shot("$theme-1-accueil")
        ui.onNodeWithText("Je pratique régulièrement").performScrollTo().performClick()
        ui.onNodeWithText("Continuer").performClick()
        shot("$theme-2-ecole")
        ui.onNodeWithText("Continuer").performClick()
        ui.onNodeWithText("Chercher une ville").performTextInput("bama")
        shot("$theme-3-lieu")
        ui.onNodeWithText("Bamako, Mali").performClick()
        ui.onNodeWithText("Activer les notifications").performClick()

        waitFor("Voulez-vous aider à améliorer Rafiq ?")
        shot("$theme-230-accord")
        ui.onNodeWithText("Oui").performClick()
        waitFor("Prochaine prière")
        shot("$theme-4-aujourdhui")
        path(theme)
        ui.onNodeWithText("Mon programme").performScrollTo()
        val read = hasContentDescription("Lire un peu de Coran")
        ui.onNode(read).performScrollTo().performClick()
        ui.waitUntil(10_000) { ui.onAllNodes(read and isOn()).fetchSemanticsNodes().isNotEmpty() }
        shot("$theme-5-programme")
        tasbih(theme)
        invocations(theme)
        course(theme)
        names(theme)
        ramadan(theme)
        quran(theme)
        memorize(theme)

        ui.onNodeWithText("Prière").performClick()
        shot("$theme-6-horaires")
        guide(theme)
        hajj(theme)
        ui.onNodeWithText("Invocations").performScrollTo().performClick()
        shot("$theme-60-invocations")
        learn(theme)
        ui.onNodeWithText("Le soir").performClick()
        ui.onNodeWithText("Version courte").performClick()
        waitFor("1 sur 6")
        repeat(2) { ui.onNodeWithContentDescription("Retour").performClick() }
        waitFor("Horaires")

        ui.onNodeWithText("Suivi").performClick()
        // Hier : les cinq prières sont passées.
        ui.onAllNodesWithText("0/5")[5].performScrollTo().performClick()
        ui.onAllNodesWithText("Fajr").onFirst().performScrollTo().performClick()
        shot("$theme-7-etat")
        ui.onNodeWithText("À l'heure, en groupe").performClick()
        // Fajr doit être enregistré, sinon la première prière « Non renseignée » est encore lui.
        waitFor("1/5")
        ui.onAllNodesWithText("Non renseignée").onFirst().performScrollTo().performClick()
        ui.onNodeWithText("À rattraper").performClick()
        waitFor("1/5")
        ui.waitUntil(10_000) { ui.onAllNodes(hasText("J'en ai rattrapé une") and isEnabled()).fetchSemanticsNodes().size == 1 }
        shot("$theme-8-suivi")

        week(theme)
        ui.onNodeWithText("Qibla").performClick()
        shot("$theme-9-qibla")

        ui.onNodeWithText("Aujourd'hui").performClick()
        mood(theme)
        garden(theme)
        ui.onNodeWithContentDescription("Réglages").performScrollTo().performClick()
        ui.onNodeWithText("Écouter l'adhan maintenant").performScrollTo()
        shot("$theme-195-adhan")
        ui.onNodeWithText("Voix de l'adhan").performScrollTo().performClick()
        ui.onNodeWithText("Un adhan enregistré sur votre téléphone").assertExists()
        shot("$theme-196-voix")
        ui.onAllNodesWithText("Aaqib Azeez").onLast().performClick()
        shot("$theme-10-reglages")
        ui.onNodeWithText("Méthode de calcul").performScrollTo().performClick()
        ui.onNodeWithText("Maroc (19°/17°)").performClick()
        waitFor("Maroc (19°/17°)")
        ui.onNodeWithText("Mon chemin du jour").performScrollTo()
        ui.onNodeWithText("Leçon du jour").performScrollTo()
        shot("$theme-162-reglages")
        improve(theme)
        reminders(theme)
        duringRamadan(theme)
    }

    private fun tasbih(theme: String) {
        fun tap(times: Int) = repeat(times) { ui.onNode(hasContentDescription("Touchez pour ajouter un", substring = true)).performClick() }
        fun open(group: String, title: String) {
            ui.onNodeWithText(group).performScrollTo().performClick()
            ui.onNodeWithText(title).performScrollTo().performClick()
        }
        fun back() = ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Tasbih").performScrollTo().performClick()
        waitFor("Compteur libre")
        shot("$theme-180-tasbih")
        ui.onNodeWithText("Après chaque prière").performScrollTo().performClick()
        shot("$theme-181-debut")
        tap(4)
        waitFor("Étape 3 sur 6")
        tap(20)
        shot("$theme-182-serie")
        tap(13 + 33 + 33 + 1)
        waitFor("Vous avez terminé", substring = true)
        shot("$theme-183-fin")
        back()
        open("À tout moment", "Un trésor du Paradis")
        tap(40)
        ui.onNode(hasContentDescription("Un trésor du Paradis : 7 sur 33", substring = true)).assertExists()
        shot("$theme-184-tours")
        ui.onNodeWithText("Mérite et réglages").performClick()
        shot("$theme-185-merite")
        ui.onNodeWithText("Fermer").performClick()
        back()
        waitFor("Aujourd'hui : 40")
        ui.onNodeWithText("Du Coran").performScrollTo().performClick()
        shot("$theme-186-coran")
        ui.onNodeWithText("Pour ma famille").performScrollTo().performClick()
        tap(6)
        shot("$theme-187-famille")
        back()
        open("Du Prophète ﷺ", "Ma religion, ma vie, mon au-delà")
        tap(9)
        shot("$theme-188-long")
        back()
        open("Cent fois", "Demander pardon")
        shot("$theme-240-pardon")
        tap(60)
        shot("$theme-241-pardon")
        tap(40)
        waitFor("C'est complet", substring = true)
        ui.waitForIdle()
        shot("$theme-242-pardon")
        ui.onNodeWithText("Mérite et réglages").performClick()
        ui.onNodeWithText("Animations calmes").performScrollTo().performClick()
        shot("$theme-243-calme")
        ui.onNodeWithText("Fermer").performClick()
        ui.onNodeWithText("Recommencer").performClick()
        tap(1)
        ui.onNode(hasContentDescription("Demander pardon : 1 sur 100", substring = true)).assertExists()
        ui.onNodeWithText("Mérite et réglages").performClick()
        ui.onNodeWithText("Animations calmes").performScrollTo().performClick()
        ui.onNodeWithText("Fermer").performClick()
        back()
        for ((i, scene) in listOf(Triple("Cent fois", "Gloire et louange", 100), Triple("À tout moment", "Deux paroles légères", 33)).withIndex()) {
            open(scene.first, scene.second)
            tap(scene.third / 2)
            shot("$theme-24${4 + 2 * i}-scene")
            tap(scene.third - scene.third / 2)
            waitFor("C'est complet", substring = true)
            shot("$theme-24${5 + 2 * i}-scene")
            back()
        }
        // Les autres scènes, puis une série qui passe de l'une à l'autre.
        val others = listOf(
            Triple("À tout moment", "Prier sur le Prophète ﷺ", 33), Triple("Du Coran", "La prière, pour moi et mes enfants", 10), Triple("Dans l'épreuve", "Pour les dettes", 10),
            Triple("Dans l'épreuve", "Allah nous suffit", 33), Triple("Du Coran", "Plus de science", 10), Triple("À tout moment", "Un trésor du Paradis", 33), Triple("À tout moment", "Les quatre paroles", 33),
        )
        for ((i, scene) in others.withIndex()) {
            open(scene.first, scene.second)
            tap(scene.third * 2 / 3)
            shot("$theme-tasbih-$i")
            if (i == 0) { ui.onNodeWithText("Mérite et réglages").performClick(); ui.onNodeWithText("Muslim 223", substring = true).assertExists(); ui.onNodeWithText("Fermer").performClick() }
            back()
        }
        open("Séries et wird", "Avant de dormir")
        tap(33 + 33 + 20)
        shot("$theme-tasbih-7")
        back()
        // Mon wird : un zikr de la liste, un autre écrit à la main, repris au même endroit.
        ui.onNodeWithText("Mon wird").performScrollTo().performClick()
        ui.onNodeWithText("Choisir un zikr").performClick()
        ui.onNodeWithText("Demander pardon").performScrollTo().performClick()
        ui.onNodeWithText("Écrire un autre zikr").performScrollTo().performClick()
        ui.onNode(hasSetTextAction() and hasText("Zikr")).performTextInput("Mon zikr")
        ui.onNodeWithText("Enregistrer").performClick()
        shot("$theme-189-composer")
        back()
        ui.onNodeWithText("Mon wird").performScrollTo().performClick()
        tap(30)
        back()
        ui.onNodeWithText("Mon wird").performScrollTo().performClick()
        ui.onNode(hasContentDescription("Mon wird : 30 sur 100", substring = true)).assertExists()
        shot("$theme-190-wird")
        repeat(2) { back() }
        waitFor("Prochaine prière")
    }

    /** Ouvre la série du coucher depuis le programme, la suit jusqu'au bout et vérifie que l'acte est coché. */
    private fun invocations(theme: String) {
        val title = "Invocations du coucher"
        ui.onNodeWithText(title).performScrollTo().performClick()
        for (page in 1..13) {
            waitFor("$page sur 13")
            ui.waitForIdle()
            if (page in listOf(1, 2, 5, 13)) shot("$theme-${40 + page}-coucher")
            val repeat = mapOf(6 to 33, 7 to 33, 8 to 34)[page] ?: 1
            if (repeat == 1) {
                ui.onNodeWithText(if (page == 13) "Terminer" else "Suivant").performClick()
            } else {
                for (n in 0 until repeat) {
                    ui.onNodeWithText("$n / $repeat").performClick()
                    if (n == 11) shot("$theme-${40 + page}-coucher")
                }
            }
        }
        val box = hasContentDescription(title)
        ui.waitUntil(10_000) { ui.onAllNodes(box and isOn()).fetchSemanticsNodes().isNotEmpty() }
        ui.onNode(box).performScrollTo().performClick()
        ui.waitUntil(10_000) { ui.onAllNodes(box and isOff()).fetchSemanticsNodes().isNotEmpty() }
        shot("$theme-59-programme")
    }

    /** Le bilan reprend ce que le parcours a noté ; l'objectif choisi arrive sur l'accueil. */
    private fun week(theme: String) {
        ui.onNodeWithText("Bilan de la semaine").performScrollTo().performClick()
        waitFor("La semaine dernière")
        waitFor("Mon objectif cette semaine")
        shot("$theme-170-passee")
        ui.onNodeWithContentDescription("Semaine suivante").performClick()
        waitFor("4 versets appris")
        waitFor("1 leçon suivie")
        ui.onNodeWithText("Al-Ikhlas (4)").assertExists()
        shot("$theme-171-bilan")
        ui.onNodeWithText("Apprendre 3 versets").performScrollTo().performClick()
        waitFor("Objectif atteint")
        shot("$theme-172-objectif")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Aujourd'hui").performClick()
        waitFor("Apprendre 3 versets : objectif atteint")
        ui.onNodeWithText("Apprendre 3 versets : objectif atteint").performScrollTo()
        shot("$theme-173-accueil")
        // La notification du vendredi ouvre la semaine qui vient de finir.
        ui.runOnUiThread {
            val notified = Intent().putExtra(MainActivity.OPEN_ACT, Act.WEEK_REVIEW.name)
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(ui.activity, notified)
        }
        waitFor("La semaine dernière")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Suivi").performClick()
    }

    private fun improve(theme: String) {
        ui.onNodeWithText("Statistiques anonymes").performScrollTo().performClick()
        waitFor("Jours d'utilisation : 1")
        ui.onNodeWithText("Mon jardin", substring = true).assertExists()
        // « Comment allez-vous ? » a été ouvert plus haut : il ne doit figurer dans aucun résumé.
        ui.onAllNodesWithText("Comment allez-vous", substring = true).assertCountEquals(1)
        shot("$theme-231-statistiques")
        ui.onNodeWithText("Arrêter et tout effacer").performScrollTo().performClick()
        waitFor("J'accepte")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Votre avis").performScrollTo().performClick()
        ui.onNodeWithText("Partager ma réponse").assertIsNotEnabled()
        ui.onNodeWithText("Votre réponse").performTextInput("Plus de leçons")
        ui.onNodeWithText("Partager ma réponse").assertIsEnabled()
        shot("$theme-232-avis")
        ui.onNodeWithContentDescription("Retour").performClick()
    }

    private fun mood(theme: String) {
        ui.onNodeWithText("Comment allez-vous ?").performScrollTo()
        shot("$theme-220-carte-coeur")
        ui.onNodeWithText("Comment allez-vous ?").performClick()
        waitFor("Votre choix n'est ni enregistré ni envoyé.")
        shot("$theme-221-coeur")
        ui.onNodeWithText("Jalousie, envie").performScrollTo()
        shot("$theme-222-coeur")
        ui.onNodeWithText("Tristesse").performScrollTo().performClick()
        waitFor("Sache qu’il n’est d’épreuve", substring = true)
        shot("$theme-223-triste")
        ui.onNodeWithText("Une invocation").performScrollTo()
        shot("$theme-224-triste")
        ui.onNodeWithText("Je l'ai fait").performScrollTo().performClick()
        waitFor("Qu'Allah l'accepte de vous.")
        ui.onNodeWithText("Demander de l'aide n'est pas un manque de foi", substring = true).performScrollTo()
        shot("$theme-225-triste")
        repeat(2) { ui.onNodeWithContentDescription("Retour").performClick() }
        waitFor("Prochaine prière")
    }

    /** Tout ce qui a été fait plus haut dans l'application doit se voir au jardin. */
    private fun garden(theme: String) {
        ui.onNodeWithText("Mon jardin").performScrollTo()
        shot("$theme-210-carte-jardin")
        ui.onNodeWithText("Mon jardin").performClick()
        waitFor("Voici ce que vous avez déjà fait pousser.")
        shot("$theme-211-jardin")
        ui.onNodeWithText("2 bonnes actions").performScrollTo()
        ui.onNodeWithText("1 prière").assertExists()
        ui.onNode(hasText("invocation", true) and hasText("Les fleurs")).assertExists()
        ui.onNodeWithText("Les palmiers dattiers").performScrollTo()
        shot("$theme-212-jardin")
        // Ce que l'on ouvre depuis le jardin y ramène.
        ui.onNodeWithText("Le chemin et ses lanternes").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Tout est là. La prochaine bonne action se verra ici.")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Prochaine prière")
    }

    private fun path(theme: String) {
        waitFor("Commencer Al-Fatiha")
        waitFor("0 sur 3")
        ui.onNodeWithText("Pratique du jour").performScrollTo().performClick()
        waitFor("Je l'ai fait")
        shot("$theme-160-pratique")
        ui.onNodeWithText("Je l'ai fait").performClick()
        waitFor("1 sur 3")
        ui.onNodeWithText("Mon chemin du jour").performScrollTo()
        shot("$theme-161-chemin")
        ui.runOnUiThread {
            val notified = Intent().putExtra(MainActivity.OPEN_ACT, Act.LEARN_LESSON.name)
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(ui.activity, notified)
        }
        waitFor("Une question que tout le monde se pose")
        // Le verset du widget s'ouvre par-dessus, dans sa sourate.
        ui.runOnUiThread {
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(ui.activity, Intent().putExtra(MainActivity.OPEN_VERSE, "94:6"))
        }
        waitFor("Oui, il n’est pas d’épreuve qui ne soit suivie d’une délivrance.", substring = true)
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Prochaine prière")
    }

    private fun course(theme: String) {
        ui.onNodeWithText("Apprendre l'islam").performScrollTo()
        shot("$theme-100-carte")
        ui.onNodeWithText("Apprendre l'islam").performClick()
        waitFor("Leçons suivies : 0 sur 63")
        shot("$theme-101-parcours")
        ui.onNodeWithText("Commencer").performClick()
        for (page in listOf("Une question que tout le monde se pose", "Adorer, c'est plus que prier", "La vie est un test")) {
            waitFor(page)
            ui.waitForIdle()
            if (page.startsWith("Une")) shot("$theme-102-lecon")
            ui.onNodeWithText("Suivant").performClick()
        }
        // Sans réponse, on ne passe pas à la suite.
        waitFor("Question 1 sur 2")
        ui.waitForIdle()
        ui.onNodeWithText("Suivant").assertIsNotEnabled()
        shot("$theme-103-question")
        ui.onNodeWithText("Sans raison particulière").performClick()
        waitFor("Pas tout à fait")
        shot("$theme-104-erreur")
        ui.onNodeWithText("Suivant").performClick()
        waitFor("Question 2 sur 2")
        ui.waitForIdle()
        ui.onNodeWithText("Oui, si on le fait pour Allah").performClick()
        waitFor("Bonne réponse")
        ui.onNodeWithText("Suivant").performClick()
        waitFor("Bonnes réponses : 1 sur 2")
        ui.waitForIdle()
        shot("$theme-105-bilan")
        ui.onNodeWithText("Leçon suivante").performClick()
        waitFor("Un mot simple")
        shot("$theme-106-suite")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Suivie · Le sens de la vie")
        shot("$theme-107-module")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Leçons suivies : 1 sur 63")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Prochaine leçon : Qu'est-ce que l'islam ?")
    }

    /** Même écran, un après-midi de Ramadan. */
    private fun duringRamadan(theme: String) {
        val settings = Settings(onboarded = true)
        val month = Ramadan.currentOrNext(LocalDate.of(2027, 1, 1), 0)
        val now = month.days[11].atTime(16, 0).atZone(settings.place.zone).toInstant()
        val fasts = month.days.take(11).withIndex().associate { (i, d) ->
            d.toEpochDay() to if (i in 4..5) FastStatus.TO_MAKE_UP else FastStatus.FASTED
        }
        var opened: LocalDate? = null
        ui.activity.runOnUiThread {
            ui.activity.setContent {
                RafiqTheme {
                    Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                        WeekCard(LocalDate.of(2026, 12, 25), WeekStats()) { opened = it }
                        RamadanCard(now, settings, 2) {}
                        RamadanScreen(now, settings, fasts, Remaining(2, 2), { _, _ -> }, {}, {}, {}, {}) {}
                    }
                }
            }
        }
        waitFor("Ramadan, jour 12")
        ui.onNodeWithText("Bilan de la semaine").performClick()
        ui.runOnIdle { assertEquals(LocalDate.of(2026, 12, 18), opened) }
        ui.waitForIdle()
        shot("$theme-125-pendant")
        ui.onNodeWithText("Jours jeûnés notés : 9").performScrollTo()
        shot("$theme-126-pendant")
    }

    private fun ramadan(theme: String) {
        // La carte n'apparaît qu'à l'approche du mois : on passe par le suivi, toujours disponible.
        ui.onNodeWithText("Suivi").performClick()
        ui.onNodeWithText("Ramadan et jeûne").performScrollTo().performClick()
        waitFor("Mes jours de jeûne")
        waitFor("Lire tout le Coran")
        shot("$theme-120-ramadan")
        ui.onNodeWithText("Calculer ma zakat").performClick()
        ui.onNodeWithText("Prix d'un gramme d'or").performTextInput("100")
        ui.onNodeWithText("Argent").performTextInput("10 000")
        waitFor("250")
        shot("$theme-121-zakat")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Horaires du mois").performClick()
        ui.waitForIdle()
        shot("$theme-122-horaires")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onAllNodes(hasContentDescription("non noté", substring = true))[0].performScrollTo().performClick()
        ui.onNodeWithText("Pas jeûné, à rattraper").performClick()
        waitFor("1 jour")
        ui.onNodeWithText("J'en ai rattrapé un").performScrollTo()
        shot("$theme-123-suivi")
        ui.onNodeWithText("J'en ai rattrapé un").performClick()
        waitFor("0 jour")
        ui.onNodeWithText("1 mois").performScrollTo().performClick()
        waitFor("Partie 1 sur 30")
        ui.onNodeWithText("J'ai lu cette partie").performScrollTo().performClick()
        waitFor("Partie 2 sur 30")
        ui.onNodeWithText("Lire").performScrollTo()
        shot("$theme-124-plan")
        ui.onNodeWithText("Lire").performClick()
        waitFor("Al-Baqarah")
        // Le retour de la sourate ramène au Ramadan, puis au suivi.
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Partie 2 sur 30")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Aujourd'hui").performClick()
        waitFor("Prochaine prière")
    }

    private fun hajj(theme: String) {
        ui.onNodeWithText("Hajj et Omra").performScrollTo().performClick()
        waitFor("Avant de partir")
        shot("$theme-140-hajj")
        ui.onNodeWithText("Entrer en ihram").performScrollTo().performClick()
        repeat(2) { ui.onNodeWithText("Suivant").performClick(); ui.waitForIdle() }
        waitFor("Étape 3 sur 6")
        shot("$theme-141-ihram")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Les tours de la Kaaba").performScrollTo().performClick()
        repeat(2) { ui.onNodeWithText("Suivant").performClick(); ui.waitForIdle() }
        waitFor("Étape 3 sur 6")
        for (n in 0..2) ui.onNodeWithContentDescription("Tours : $n sur 7", substring = true).performScrollTo().performClick()
        shot("$theme-142-tours")
        // Le compte survit à la fermeture du guide.
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Les tours de la Kaaba").performScrollTo().performClick()
        repeat(2) { ui.onNodeWithText("Suivant").performClick(); ui.waitForIdle() }
        ui.onNodeWithContentDescription("Tours : 3 sur 7", substring = true).assertExists()
        ui.onNodeWithText("Remettre à zéro").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Tours : 0 sur 7", substring = true).assertExists()
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Le 9 : Arafat").performScrollTo()
        shot("$theme-143-jours")
        ui.onNodeWithText("Le 10 : le jour de l'Aïd").performScrollTo().performClick()
        ui.waitForIdle()
        shot("$theme-144-cailloux")
        repeat(2) { ui.onNodeWithContentDescription("Retour").performClick() }
        waitFor("Horaires")
    }

    /** La sourate entière au micro : un mot faux, une pause, une interruption, puis la fin. */
    private fun recital(theme: String) {
        fun service() = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        fun bundle(text: String) = Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(text)) }
        shot("$theme-150-cache")
        ui.onNodeWithText("Réciter au micro").performClick()
        waitFor("Je vous écoute…")
        ui.runOnUiThread { service().triggerOnPartialResults(bundle("قل هو الله")) }
        ui.waitForIdle()
        shot("$theme-151-en-direct")
        val first = ShadowSpeechRecognizer.getLatestSpeechRecognizer()
        ui.runOnUiThread { service().triggerOnResults(bundle("قل هو الله أحد الله الصمد لم يلد ولم يوجد ولم")) }
        // L'écoute reprend seule après la pause.
        waitPlayer { ShadowSpeechRecognizer.getLatestSpeechRecognizer() !== first && ui.onAllNodes(hasText("Je vous écoute…")).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Arrêter le micro").performClick()
        ui.waitForIdle()
        ui.runOnUiThread { service().triggerOnError(SpeechRecognizer.ERROR_NO_MATCH) }
        waitFor("10 mots reconnus sur 11", substring = true)
        shot("$theme-152-pause")
        ui.onNodeWithText("Continuer au micro").performClick()
        waitFor("Je vous écoute…")
        ui.runOnUiThread { service().triggerOnResults(bundle("ولم يكن له كفوا أحد")) }
        waitFor("14 mots reconnus sur 15", substring = true)
        waitFor("Comment était-ce ?")
        shot("$theme-153-fin")
    }

    private fun voice(theme: String) {
        shadowOf(ui.activity.application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        fun service() = shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        fun hear(vararg texts: String) {
            val results = Bundle().apply { putStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION, arrayListOf(*texts)) }
            ui.runOnUiThread { service().triggerOnResults(results) }
            ui.waitForIdle()
        }
        ui.onNodeWithText("Réciter au micro").performScrollTo().performClick()
        waitFor("Utiliser le micro")
        shot("$theme-138-accord")
        ui.onNodeWithText("Continuer").performClick()
        // Sans service vocal, on le dit et l'enregistrement reste proposé.
        waitFor("Ce téléphone ne reconnaît pas l'arabe parlé", substring = true)
        val service = ComponentName("vocal", "vocal.Service")
        shadowOf(ui.activity.packageManager).run {
            addServiceIfNotPresent(service)
            addIntentFilterForService(service, IntentFilter(RecognitionService.SERVICE_INTERFACE))
        }
        ui.onNodeWithText("Réciter au micro").performScrollTo().performClick()
        waitFor("Je vous écoute…")
        // قل هو الله أحد, avec un mot mal dit.
        hear("قال هو الله أحد", "كل هو الله أحد")
        waitFor("3 mots reconnus sur 4", substring = true)
        ui.onNodeWithText("Réciter au micro").performScrollTo()
        shot("$theme-139-mots")
        ui.onNode(hasText("✗", substring = true) and hasClickAction()).performScrollTo().performClick()
        waitFor("Dites ce mot", substring = true)
        shot("$theme-139b-un-mot")
        ui.onNodeWithText("J'ai fini").performScrollTo().performClick()
        waitFor("Vérification…")
        hear("قل")
        waitFor("Tous les mots sont reconnus")
        ui.onNodeWithText("Réciter au micro").performScrollTo().performClick()
        waitFor("Je vous écoute…")
        ui.runOnUiThread { service().triggerOnError(SpeechRecognizer.ERROR_NO_MATCH) }
        waitFor("Je n'ai rien entendu", substring = true)
        ui.onNodeWithText("M'enregistrer").performScrollTo().performClick()
        waitFor("Enregistrement en cours…")
        ui.onNodeWithText("Arrêter").performScrollTo().performClick()
        waitFor("Écouter ma voix")
        ui.onNodeWithText("Écouter ma voix").performScrollTo()
        shot("$theme-139c-ma-voix")
    }

    /** Voix du téléphone, morceaux, micro, puis révision d'une invocation. */
    private fun learn(theme: String) {
        val speech = ui.activity.rafiq.speech
        fun engine() = ShadowTextToSpeech.getLastTextToSpeechInstance()
        fun answer() { shadowOf(engine()).onInitListener.onInit(TextToSpeech.SUCCESS); ui.waitForIdle() }
        ui.onNodeWithText("Le soir").performClick()
        ui.onNodeWithText("Version complète").performClick()
        val pager = ui.onAllNodes(hasScrollToIndexAction()).onLast()
        pager.performScrollToIndex(5)
        waitFor("Voix automatique du téléphone", substring = true)
        val page = ui.onAllNodes(hasText(" sur ", substring = true)).onFirst().fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        // Sans voix arabe, on explique comment l'ajouter.
        ShadowTextToSpeech.reset()
        ui.onAllNodes(hasText("Écouter") and hasClickAction()).onFirst().performScrollTo().performClick()
        answer()
        waitFor("Votre téléphone n'a pas encore de voix arabe", substring = true)
        shot("$theme-61-sans-voix")
        ShadowTextToSpeech.addLanguageAvailability(java.util.Locale.forLanguageTag("ar"))
        ui.onAllNodes(hasText("Écouter") and hasClickAction()).onFirst().performScrollTo().performClick()
        answer()
        assertEquals(1, shadowOf(engine()).spokenTextList.size)
        // Apprendre s'ouvre par-dessus, et le retour ramène à la même page.
        ui.onNodeWithText("Apprendre par cœur").performScrollTo().performClick()
        waitFor("Cacher")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor(page)
        ui.onNodeWithContentDescription("Retour").performClick()

        ui.onNodeWithText("Apprendre les invocations").performClick()
        waitFor("Voix automatique du téléphone", substring = true)
        shot("$theme-62-liste")
        val title = "La meilleure demande de pardon"
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(title))
        ui.onNodeWithText(title).performClick()
        waitFor("Morceau 1 sur 5")
        shot("$theme-63-morceau")
        val before = shadowOf(engine()).spokenTextList.size
        ui.onNodeWithText("Écouter ce morceau").performScrollTo().performClick()
        ui.waitForIdle()
        assertEquals(before + 3, shadowOf(engine()).spokenTextList.size)
        ui.onNodeWithText("Un mot sur deux").performScrollTo().performClick()
        shot("$theme-64-cache")
        ui.onNodeWithText("Je le sais").performClick()
        waitFor("Morceau 2 sur 5")
        ui.onNodeWithText("Je le sais").performClick()
        waitFor("Récitez les morceaux 1 à 2")
        repeat(2) { ui.onNodeWithText("Montrer le morceau suivant").performClick() }
        shot("$theme-65-reciter")
        ui.onNodeWithText("Morceau suivant").performClick()
        for (n in 3..5) {
            waitFor("Morceau $n sur 5")
            ui.onNodeWithText("Je le sais").performClick()
            repeat(n) { ui.onNodeWithText("Montrer le morceau suivant").performClick() }
            if (n < 5) ui.onNodeWithText("Morceau suivant").performClick()
        }
        waitFor("Comment était-ce ?")
        shot("$theme-66-revision")
        ui.onNodeWithText("Sans erreur").performClick()
        waitFor("Apprises")
        shot("$theme-67-apprise")
        // Un verset renvoie à la récitation de sa sourate, jamais à la voix du téléphone.
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Rabbi zidnî ʿilmâ", substring = true))
        ui.onNode(hasText("Rabbi zidnî ʿilmâ", substring = true)).performClick()
        waitFor("Ce verset s'écoute dans la récitation", substring = true)
        assertEquals(0, ui.onAllNodesWithText("Écouter ce morceau").fetchSemanticsNodes().size)
        shot("$theme-68-verset")
        repeat(2) { ui.onNodeWithContentDescription("Retour").performClick() }
        speech.stop()
    }

    private fun memorize(theme: String) {
        val playback = ui.activity.rafiq.playback
        ui.onNodeWithContentDescription("Effacer la recherche").performClick()
        waitFor("Mémoriser le Coran")
        shot("$theme-130-coran")
        ui.onNodeWithText("Mémoriser le Coran").performClick()
        waitFor("Choisir une sourate")
        shot("$theme-131-liste")
        val list = ui.onNode(hasScrollToNodeAction())
        // Sourate à télécharger : le verset seul, dès que le téléphone connaît ses limites.
        list.performScrollToNode(hasText("Quraysh"))
        ui.onNodeWithText("Quraysh").performClick()
        waitFor("à télécharger une seule fois", substring = true)
        ui.onAllNodesWithText("Écouter", substring = true).filter(hasClickAction()).assertCountEquals(0)
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Choisir une sourate")
        val audio = ui.activity.getExternalFilesDir("coran")!!.resolve("106.ogg")
        ui.activity.assets.open("coran/112.ogg").use { from -> audio.outputStream().use { from.copyTo(it) } }
        ui.activity.filesDir.resolve("reperes").apply { mkdirs() }.resolve("106-${audio.length()}").writeText("7000 11300\n12100 20000\n21100 27200\n28500 41800")
        list.performScrollToNode(hasText("Quraysh"))
        ui.onNodeWithText("Quraysh").performClick()
        waitFor("Écouter ce verset")
        ui.onNodeWithText("Écouter ce verset").performScrollTo().performClick()
        waitPlayer { playback.duration in 4250L..4350L }
        shot("$theme-138-verset-seul")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Choisir une sourate")
        ui.waitUntil(10_000) { playback.current == null }
        audio.delete()
        list.performScrollToNode(hasText("Al-Ikhlas"))
        ui.onNodeWithText("Al-Ikhlas").performClick()
        waitFor("Verset 1 sur 4")
        ui.onNodeWithText("Écouter ce verset").performScrollTo().performClick()
        // Le lecteur ne charge que ce verset, pas la sourate.
        waitPlayer { playback.duration in 3600L..3750L }
        shot("$theme-132-apprendre")
        voice(theme)
        ui.onNodeWithText("Un mot sur deux").performScrollTo().performClick()
        ui.waitForIdle()
        shot("$theme-133-moitie")
        ui.onNodeWithText("Je le sais").performClick()
        waitFor("Verset 2 sur 4")
        ui.waitUntil(10_000) { playback.current == null }
        for (n in 2..4) {
            ui.onNodeWithText("Je le sais").performClick()
            waitFor(if (n < 4) "Récitez les versets 1 à $n" else "Récitez toute la sourate")
            if (n == 3) shot("$theme-134-enchainer")
            repeat(n) { ui.onNodeWithText("Montrer le verset suivant").performClick() }
            if (n < 4) ui.onNodeWithText("Verset suivant").performClick()
        }
        waitFor("Comment était-ce ?")
        shot("$theme-135-reciter")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("À réviser aujourd'hui")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Aujourd'hui").performClick()
        waitFor("Ensuite : Réviser Al-Ikhlas")
        ui.onNodeWithText("Mon chemin du jour").performScrollTo()
        shot("$theme-136-carte")
        ui.onNodeWithText("Ensuite : Réviser Al-Ikhlas").performScrollTo().performClick()
        waitFor("Récitez toute la sourate")
        recital(theme)
        ui.onNodeWithText("Sans erreur").performClick()
        waitFor("Apprises")
        ui.onNodeWithText("Prochaine révision", substring = true).assertExists()
        shot("$theme-137-apprises")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Prochaine prière")
    }

    private fun names(theme: String) {
        val today = hasText("Nom du jour", substring = true)
        ui.onNode(today).performScrollTo()
        shot("$theme-110-nom-carte")
        ui.onNode(today).performClick()
        waitFor("Je le connais")
        waitFor("À vivre aujourd'hui")
        ui.waitForIdle()
        shot("$theme-111-nom")
        ui.onNodeWithText("Je le connais").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Noms connus : 1 sur 99")
        shot("$theme-112-noms")
        ui.onNodeWithText("Cacher le sens").performClick()
        ui.waitForIdle()
        shot("$theme-113-cacher")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Prochaine prière")
    }

    private fun quran(theme: String) {
        ui.onNodeWithText("Lire un peu de Coran").performScrollTo().performClick()
        waitFor("Mémoriser le Coran")
        shot("$theme-90-coran")
        ui.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Al-Fatiha"))
        ui.onNodeWithText("Al-Fatiha").performClick()
        ui.waitUntil(10_000) { ui.onAllNodes(hasContentDescription("Écouter")).fetchSemanticsNodes().isNotEmpty() }
        shot("$theme-91-fatiha")
        val playback = ui.activity.rafiq.playback
        ui.onNodeWithContentDescription("Écouter").performClick()
        waitPlayer { playback.duration > 0 }
        // Toucher un verset le surligne et y place la lecture (3e verset : 20,25 s).
        ui.onNode(hasText("3. le Tout Miséricordieux", substring = true) and hasClickAction()).performScrollTo().performClick()
        waitPlayer { playback.position in 20_000L..24_000L }
        waitPlayer { ui.onAllNodes(isSelected() and hasText("Tout Miséricordieux", substring = true)).fetchSemanticsNodes().size == 1 }
        shot("$theme-95-lecture")
        // Quand l'audio avance, le surlignage le suit.
        ui.runOnUiThread { playback.seekTo(37_500) }
        waitPlayer { ui.onAllNodes(isSelected() and hasText("droit chemin", substring = true)).fetchSemanticsNodes().size == 1 }
        shot("$theme-96-suivi")
        ui.onNodeWithContentDescription("Vitesse de lecture : ×1").performClick()
        waitFor("×1,25")
        shot("$theme-97-vitesse")
        ui.onNodeWithText("×0,75").performClick()
        ui.onNodeWithContentDescription("Vitesse de lecture : ×0,75").assertExists()
        assertEquals(.75f, playback.speed)
        ui.onNodeWithContentDescription("Retour").performClick()

        val search = "Nom ou numéro de sourate"
        ui.onNodeWithText(search).performTextInput("baqara")
        ui.onNodeWithText("Al-Baqarah").performClick()
        waitFor("Télécharger l'audio (environ 106 Mo)")
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(254)
        shot("$theme-92-baqara")
        ui.onAllNodesWithText("Lire les notes").onFirst().performScrollTo().performClick()
        shot("$theme-96-notes")
        ui.onNodeWithText("Français").performClick()
        ui.waitUntil(10_000) { ui.onAllNodes(hasText("255. Allah", substring = true)).fetchSemanticsNodes().isEmpty() }
        ui.onNodeWithText("Français").performClick()
        ui.onNode(hasScrollToIndexAction()).performScrollToIndex(254)
        ui.onNodeWithText("Télécharger l'audio (environ 106 Mo)").performClick()
        waitFor("Téléchargement…")
        shot("$theme-93-telechargement")
        ui.onNodeWithText("Annuler").performClick()
        waitFor("Télécharger l'audio (environ 106 Mo)")
        ui.onNodeWithContentDescription("Retour").performClick()

        ui.onNodeWithContentDescription("Effacer la recherche").performClick()
        waitFor("Al-Baqarah, verset 255")
        shot("$theme-94-reprise")
        ui.onNodeWithText(search).performTextInput("28")
        ui.onNodeWithText("Al-Qasas").performClick()
        waitFor("Pas encore de récitation libre de droits pour cette sourate.")
        ui.onNodeWithContentDescription("Retour").performClick()
    }

    private fun reminders(theme: String) {
        ui.onNodeWithText("Invocations du soir").performScrollTo().performClick()
        shot("$theme-61-choix")
        ui.onNodeWithText("20 min après Maghrib").performClick()
        waitFor("20 min après Maghrib")
        ui.onNodeWithText("Invocations du coucher").performScrollTo().performClick()
        ui.onNodeWithText("Désactivé").performClick()
        waitFor("Désactivé")
        shot("$theme-62-rappels")
        val saved = runBlocking { ui.activity.rafiq.settings.current() }
        assertEquals(ReminderTime.MAGHRIB_20, saved.reminder(Act.EVENING_ADHKAR))
        assertEquals(null, saved.reminder(Act.SLEEP))

        // Toucher la notification quitte les réglages et ouvre la bonne série.
        ui.runOnUiThread {
            InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(
                ui.activity, Intent().putExtra(MainActivity.OPEN_ACT, Act.EVENING_ADHKAR.name),
            )
        }
        waitFor("Le soir")
        ui.onNodeWithContentDescription("Retour").performClick()
        waitFor("Prochaine prière")
    }

    private fun guide(theme: String) {
        ui.onNodeWithText("Apprendre à prier").performScrollTo().performClick()
        shot("$theme-20-guide")
        ui.onNodeWithText("La prière pas à pas").performScrollTo().performClick()
        for (page in 1..15) {
            waitFor("Étape $page sur 15")
            ui.waitForIdle()
            if (page in listOf(2, 3, 5, 7, 8, 12, 13, 14, 15)) shot("$theme-${20 + page}-etape")
            ui.onNodeWithText("Suivant").performClick()
        }
        ui.onNodeWithText("À retenir").assertExists()
        ui.onNodeWithText("Terminer").performClick()
        ui.onNodeWithText("Les ablutions").performScrollTo().performClick()
        for (page in 1..10) {
            waitFor("Étape $page sur 10")
            ui.waitForIdle()
            shot("$theme-${70 + page}-ablutions")
            ui.onNodeWithText("Suivant").performClick()
        }
        ui.onNodeWithText("Terminer").performClick()
        for ((n, title) in listOf("Avant de prier", "Ce qui annule les ablutions", "Le grand lavage", "Les cinq prières").withIndex()) {
            ui.onNodeWithText(title).performScrollTo().performClick()
            shot("$theme-${81 + n}-dessins")
            ui.onNodeWithContentDescription("Retour").performClick()
        }
        ui.onNodeWithText("Sans eau : le tayammum").performScrollTo().performClick()
        ui.onNodeWithText("Suivant").performClick()
        waitFor("Étape 2 sur 5")
        ui.waitForIdle()
        ui.onNodeWithText("Suivant").performClick()
        waitFor("Étape 3 sur 5")
        shot("$theme-85-tayammum")
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Textes à apprendre").performScrollTo().performClick()
        ui.onAllNodesWithText("Écouter").onFirst().performScrollTo()
        shot("$theme-86-ecouter")
        ui.onAllNodesWithText("Télécharger l'audio (environ 1 Mo)").onFirst().performScrollTo()
        shot("$theme-87-telecharger")
        ui.onAllNodesWithText("Écouter").onFirst().performClick()
        ui.onNodeWithContentDescription("Retour").performClick()
        ui.onNodeWithText("Erreurs et oublis").performScrollTo().performClick()
        shot("$theme-40-oublis")
        repeat(2) { ui.onNodeWithContentDescription("Retour").performClick() }
        waitFor("Horaires")
    }
}
