package com.sanya.pixelcalc

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        ThemeManager.applyNightMode(this)
    }
}
