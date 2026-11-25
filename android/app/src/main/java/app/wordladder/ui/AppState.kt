package app.wordladder.ui

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.wordladder.Fb
import app.wordladder.data.Prefs
import app.wordladder.data.Profile
import app.wordladder.data.Store
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Screen { HOME, STUCK, DESCRIBE, PRACTICE, WALL, SETTINGS, MY_WORDS }

sealed interface Boot {
    data object Loading : Boot
    data class Failed(val message: String) : Boot
    data class Onboard(val uid: String) : Boot
    data object Ready : Boot
}

class AppState : ViewModel() {
    var boot by mutableStateOf<Boot>(Boot.Loading)
        private set
    var profile by mutableStateOf<Profile?>(null)
        private set
    var screen by mutableStateOf(Screen.HOME)

    init { start() }

    fun start() {
        boot = Boot.Loading
        viewModelScope.launch {
            try {
                val rc = async { Fb.initRemoteConfig() }
                launch { app.wordladder.ai.Hybrid.checkDevice() }
                val user = Fb.ensureSignedIn()
                // A brand-new anonymous user can race Firestore's auth token; retry once.
                val p = try {
                    Store.loadProfile(user.uid)
                } catch (e: FirebaseFirestoreException) {
                    if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) throw e
                    delay(800)
                    Store.loadProfile(user.uid)
                }
                rc.await()
                profile = p
                boot = if (p == null) Boot.Onboard(user.uid) else Boot.Ready
                if (p != null) launch { Store.warmCache(p.circleId) }
            } catch (e: Exception) {
                Log.w("AppState", "start", e)
                boot = Boot.Failed(e.message ?: e.toString())
            }
        }
    }

    fun ready(p: Profile) {
        profile = p
        screen = Screen.HOME
        boot = Boot.Ready
    }

    fun setPrefs(prefs: Prefs) {
        val p = profile ?: return
        profile = p.copy(prefs = prefs)
        Store.savePrefs(p.uid, prefs)
    }

    /** Forget this account on this phone and start again from onboarding. */
    fun startOver() {
        Fb.signOut()
        profile = null
        screen = Screen.HOME
        start()
    }
}

val LocalApp = staticCompositionLocalOf<AppState> { error("no AppState") }
