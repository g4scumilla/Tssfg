package com.example

import android.app.Application
import com.example.data.PreferencesRepository
import com.example.telecom.CallNotificationHelper

class KuafiPhoneApp : Application() {
    lateinit var preferencesRepository: PreferencesRepository
        private set

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(this)
        CallNotificationHelper.createNotificationChannels(this)
    }
}
