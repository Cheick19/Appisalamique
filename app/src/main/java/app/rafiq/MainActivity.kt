package app.rafiq

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.rafiq.data.VersePlace
import app.rafiq.domain.Reminders
import app.rafiq.ui.MainViewModel
import app.rafiq.ui.RafiqRoot
import app.rafiq.ui.RafiqTheme
import app.rafiq.widget.DayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(application) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Une rotation ou un retour depuis les applis récentes ne doit pas rouvrir la série.
        if (savedInstanceState == null) openFrom(intent)
        setContent { RafiqTheme { RafiqRoot(model) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFrom(intent)
    }

    private fun openFrom(intent: Intent) {
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        intent.getStringExtra(OPEN_VERSE)?.split(':')?.let { (surah, verse) -> model.open(VersePlace(surah.toInt(), verse.toInt())) }
        Reminders.acts.firstOrNull { it.name == intent.getStringExtra(OPEN_ACT) }?.let(model::open)
    }

    override fun onStart() {
        super.onStart()
        // Rattrape les alarmes que le système aurait effacées.
        lifecycleScope.launch { model.reschedule() }
    }

    override fun onStop() {
        super.onStop()
        // Une prière notée ou une étape faite doit se voir sur l'écran d'accueil. Plus long que la vie de cet écran.
        CoroutineScope(Dispatchers.Default).launch { DayWidget.refresh(applicationContext) }
    }

    companion object {
        const val OPEN_ACT = "open_act"
        /** « sourate:verset » */
        const val OPEN_VERSE = "open_verse"
    }
}
