package app.rafiq

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.rafiq.ui.MainViewModel
import app.rafiq.ui.RafiqRoot
import app.rafiq.ui.RafiqTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels {
        viewModelFactory { initializer { MainViewModel(application) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RafiqTheme { RafiqRoot(model) } }
    }

    override fun onStart() {
        super.onStart()
        // Rattrape les alarmes que le système aurait effacées.
        lifecycleScope.launch { model.reschedule() }
    }
}
