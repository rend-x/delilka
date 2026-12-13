package com.example.delilka

import android.app.Application
import com.example.delilka.di.appModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class DelilkaApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@DelilkaApp)
            modules(appModule)
        }
    }
}