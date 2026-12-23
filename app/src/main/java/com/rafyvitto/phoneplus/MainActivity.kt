package com.rafyvitto.phoneplus

import android.content.Intent
import android.os.Bundle
import android.provider.CallLog
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rafyvitto.phoneplus.ui.DialerViewModel
import com.rafyvitto.phoneplus.ui.HomeTab
import com.rafyvitto.phoneplus.ui.PhonePlusApp
import com.rafyvitto.phoneplus.ui.holdFirstFrameUntil
import com.rafyvitto.phoneplus.ui.theme.PhonePlusTheme

class MainActivity : ComponentActivity() {

    private val vm: DialerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        val savedSettings = appContainer.settings.current
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val loaded by savedSettings.collectAsStateWithLifecycle()
            // Compose only once the view model holds the settings read from disk, so the first
            // frame already uses the saved design system instead of the default one.
            if (themeReady || (loaded != null && settings == loaded)) {
                SideEffect { themeReady = true }
                PhonePlusTheme(options = settings.theme) {
                    PhonePlusApp(vm)
                }
            }
        }
        holdFirstFrameUntil { themeReady }
    }

    /** Set once the UI has been composed with the saved settings; read by the first-frame gate. */
    @Volatile
    private var themeReady = false

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** DIAL / VIEW tel: intents open the dialpad prefilled; call log intents open Recents. */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        when {
            intent.getBooleanExtra(EXTRA_OPEN_VOICEMAIL, false) -> vm.openVoicemail()
            intent.getBooleanExtra(EXTRA_ADD_CALL, false) -> vm.openDialpad("")
            intent.data?.scheme == "tel" -> vm.openDialpad(intent.data?.schemeSpecificPart.orEmpty())
            intent.action == Intent.ACTION_DIAL -> vm.openDialpad("")
            intent.type == CallLog.Calls.CONTENT_TYPE -> {
                vm.backStack.retainAll { it == com.rafyvitto.phoneplus.ui.Route.Home }
                vm.tab = HomeTab.RECENTS
            }
        }
    }

    companion object {
        const val EXTRA_ADD_CALL = "com.rafyvitto.phoneplus.extra.ADD_CALL"
        /** From the voicemail notification: open the Voicemail screen. */
        const val EXTRA_OPEN_VOICEMAIL = "com.rafyvitto.phoneplus.extra.OPEN_VOICEMAIL"
    }
}
