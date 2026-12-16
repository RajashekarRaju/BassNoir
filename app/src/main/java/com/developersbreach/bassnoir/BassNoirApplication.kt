package com.developersbreach.bassnoir

import android.app.Application
import com.developersbreach.bassnoir.di.createBassNoirGraph
import org.koin.core.KoinApplication

class BassNoirApplication : Application() {

    internal lateinit var graph: KoinApplication
        private set
    internal val dependencies get() = graph.koin

    override fun onCreate() {
        super.onCreate()
        graph = createBassNoirGraph(context = this)
    }
}
