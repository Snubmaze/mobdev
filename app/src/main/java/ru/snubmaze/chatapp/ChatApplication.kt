package ru.snubmaze.chatapp

import android.app.Application
import ru.snubmaze.chatapp.db.AppDatabase
import ru.snubmaze.chatapp.network.NetworkMonitor

class ChatApplication : Application() {

    lateinit var networkMonitor: NetworkMonitor
        private set

    lateinit var database: AppDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        networkMonitor = NetworkMonitor(this)
        database = AppDatabase.getInstance(this)
    }
}
