package com.rafyvitto.phoneplus

import android.app.Application
import android.content.Context
import com.rafyvitto.phoneplus.data.BlockedNumbersRepository
import com.rafyvitto.phoneplus.data.CallLogRepository
import com.rafyvitto.phoneplus.data.ContactsRepository
import com.rafyvitto.phoneplus.data.SettingsRepository
import com.rafyvitto.phoneplus.telecom.CallNotifier

/** Manual dependency container shared by the UI, the InCallService and notification receivers. */
class AppContainer(context: Context) {
    val contacts = ContactsRepository(context)
    val callLog = CallLogRepository(context)
    val blocked = BlockedNumbersRepository(context)
    val settings = SettingsRepository(context)
    val places = com.rafyvitto.phoneplus.data.NearbyPlacesRepository(context)
}

class PhonePlusApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CallNotifier.createChannels(this)
        com.rafyvitto.phoneplus.telecom.VoicemailNotifier.createChannel(this)
        com.rafyvitto.phoneplus.telecom.MissedCallNotifier.createChannel(this)
        com.rafyvitto.phoneplus.telecom.CoverScreenDisplay.startHingeTracking(this)
        com.rafyvitto.phoneplus.recording.CallRecorder.init(this)
    }
}

val Context.appContainer: AppContainer
    get() = (applicationContext as PhonePlusApplication).container
