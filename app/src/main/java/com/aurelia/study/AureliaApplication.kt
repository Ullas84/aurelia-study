package com.aurelia.study

import android.app.Application
import com.aurelia.study.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class AureliaApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@AureliaApplication)
            modules(appModule)
        }
    }
}
