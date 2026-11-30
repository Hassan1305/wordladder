package app.wordladder

import android.app.Application
import app.wordladder.audio.Speech
import app.wordladder.library.Library

class WordLadderApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Fb.init(this)
        Library.init(this)
        Speech.init(this)
        app.wordladder.data.HintHistory.init(this)
        app.wordladder.ui.ModelBannerPrefs.init(this)
    }
}
