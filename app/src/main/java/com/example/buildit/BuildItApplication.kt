package com.example.buildit

import android.app.Application

class BuildItApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.repository.onScheduleChanged = container.scheduler::reschedule
    }
}
