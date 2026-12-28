package com.mangotini.plaintimer

import android.app.Application
import android.content.Context
import androidx.room.Room
import com.mangotini.plaintimer.data.AppDatabase
import com.mangotini.plaintimer.data.HistoryRepository
import com.mangotini.plaintimer.data.TimerStore
import com.mangotini.plaintimer.timer.CompletionNotifier
import com.mangotini.plaintimer.timer.TimerController
import com.mangotini.plaintimer.updates.UpdateManager

/** The few objects the app shares. There is no server and no account. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database = Room.databaseBuilder(appContext, AppDatabase::class.java, AppDatabase.NAME).build()
    private val store = TimerStore(appContext)
    val historyRepository = HistoryRepository(database.focusSessionDao())
    val controller = TimerController(store, historyRepository)
    val updateManager = UpdateManager(appContext)
    val updatePreferences = store
    val databaseInstance: AppDatabase get() = database
}

class PlainTimerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CompletionNotifier.ensureChannels(this)
    }
}
