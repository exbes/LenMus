package com.lenmus.player

import android.app.Application
import android.content.Context
import com.lenmus.player.data.MusicRepository
import com.lenmus.player.data.SettingsStore
import com.lenmus.player.data.db.LenMusDatabase
import com.lenmus.player.playback.PlaybackConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database: LenMusDatabase = LenMusDatabase.build(appContext)
    val settings = SettingsStore(appContext)
    val repository = MusicRepository(appContext, database)
    val playback = PlaybackConnection(appContext, applicationScope, repository, settings)
}

class LenMusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        Language.english = getSharedPreferences("interface", MODE_PRIVATE).getBoolean("english", false)
        container = AppContainer(this)
    }
}
