package dev.yourname.tuner

import android.app.Application
import dev.yourname.tuner.di.AppContainer

class TunerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
