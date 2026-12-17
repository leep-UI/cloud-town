package com.example.cloudtown.p62c0a1b.platform

import android.app.Application
import com.pico.spatial.ui.foundation.dsl.launch
import com.example.cloudtown.p62c0a1b.mainApp

class SpatialApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        launch(::mainApp)
    }
}
