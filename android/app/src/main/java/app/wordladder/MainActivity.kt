package app.wordladder

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.wordladder.ui.WordLadderRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Let the paper background run under the 3-button nav bar instead of a white scrim.
        if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        setContent { WordLadderRoot() }
    }

    /** Back in the foreground: notice a model that was downloaded elsewhere (e.g. by another app). */
    override fun onStart() {
        super.onStart()
        app.wordladder.ai.Hybrid.recheck()
    }
}
