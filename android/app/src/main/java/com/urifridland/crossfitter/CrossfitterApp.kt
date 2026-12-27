package com.urifridland.crossfitter

import android.app.Application
import android.content.Context

class CrossfitterApp : Application() {
    lateinit var model: AppModel
        private set

    override fun onCreate() {
        super.onCreate()
        model = AppModel(this)
        model.start()
    }
}

val Context.appModel: AppModel get() = (applicationContext as CrossfitterApp).model
