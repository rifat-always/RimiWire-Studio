package com.example

import android.app.Application
import com.example.data.local.seedDefaultStudioIfEmpty
import com.example.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CueCastApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val bootstrapScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        bootstrapScope.launch {
            seedDefaultStudioIfEmpty(container.database)
        }
    }
}
