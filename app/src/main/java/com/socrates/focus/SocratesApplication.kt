package com.socrates.focus

import android.app.Application
import com.socrates.focus.data.FocusContainer
import com.socrates.focus.service.FocusNotifications

class SocratesApplication : Application() {
    val container by lazy { FocusContainer(this) }

    override fun onCreate() {
        super.onCreate()
        FocusNotifications.ensureChannels(this)
        FocusNotifications.scheduleSundayRecap(this)
    }
}
