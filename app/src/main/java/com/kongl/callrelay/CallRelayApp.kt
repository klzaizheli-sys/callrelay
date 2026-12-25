package com.kongl.callrelay

import android.app.Application
import com.kongl.callrelay.tablet.TabletNotifier

class CallRelayApp : Application() {
    override fun onCreate() {
        super.onCreate()
        TabletNotifier.ensureChannels(this)
    }
}
