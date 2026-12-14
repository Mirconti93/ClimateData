package com.climatedata.android

import android.app.Application
import com.climatedata.android.di.androidModule
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin

class ClimateApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@ClimateApplication)
            modules(androidModule())
        }
    }
}
