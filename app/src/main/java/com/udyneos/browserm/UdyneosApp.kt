package com.udyneos.browserm

import android.app.Application

class UdyneosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Engine.init(this)
    }
}
