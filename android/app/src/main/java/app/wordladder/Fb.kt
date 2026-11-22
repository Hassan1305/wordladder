package app.wordladder

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/** Firebase bootstrap: App Check -> Auth -> Firestore/Remote Config -> AI Logic. */
object Fb {
    private const val TAG = "Fb"

    fun init(context: Context) {
        val options = FirebaseOptions.Builder()
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .setGcmSenderId(BuildConfig.FIREBASE_SENDER_ID)
            .setStorageBucket(BuildConfig.FIREBASE_STORAGE_BUCKET)
            .build()
        val app = FirebaseApp.initializeApp(context, options)

        // App Check must be installed before other services make requests. A sideloaded APK
        // cannot pass Play Integrity, so builds use the debug provider with a token that is
        // registered in the Firebase console (App Check > Apps > Manage debug tokens).
        if (BuildConfig.APPCHECK_DEBUG_TOKEN.isNotEmpty()) {
            context.getSharedPreferences("com.google.firebase.appcheck.debug.store.${app.persistenceKey}", Context.MODE_PRIVATE)
                .edit().putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", BuildConfig.APPCHECK_DEBUG_TOKEN).apply()
        }
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())

        Firebase.remoteConfig.apply {
            setConfigSettingsAsync(remoteConfigSettings { minimumFetchIntervalInSeconds = if (BuildConfig.DEBUG) 60 else 3600 })
            setDefaultsAsync(RC_DEFAULTS)
        }
    }

    val auth get() = Firebase.auth
    val db get() = Firebase.firestore

    private val RC_DEFAULTS = mapOf<String, Any>(
        "cloud_text_model" to "gemini-3.5-flash-lite",
        "confidence_threshold" to 0.6,
        "max_deck_size" to 8L,
        "cloud_photo_fallback" to true,
        "use_os_tts" to true,
    )

    object rc {
        fun str(k: String) = Firebase.remoteConfig.getString(k)
        fun num(k: String) = Firebase.remoteConfig.getDouble(k)
        fun bool(k: String) = Firebase.remoteConfig.getBoolean(k)
    }

    suspend fun initRemoteConfig() {
        runCatching { Firebase.remoteConfig.fetchAndActivate().await() }
            .onFailure { Log.w(TAG, "Remote Config fetch failed, using defaults", it) }
    }

    private val signInLock = Mutex()

    /** One shared anonymous sign-in. Works offline once the user exists on this phone. */
    suspend fun ensureSignedIn(): FirebaseUser = signInLock.withLock {
        auth.currentUser ?: auth.signInAnonymously().await().user!!
    }

    /** Sign out; the next start creates a new anonymous user (Settings > Start over). */
    fun signOut() = auth.signOut()
}
