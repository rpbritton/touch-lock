package com.rpbritton.touchlock

import android.app.Activity
import android.content.Intent
import android.database.ContentObserver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView

class MainActivity : Activity() {

    private val settingsObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshStatus()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.open_accessibility_settings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    override fun onStart() {
        super.onStart()
        registerObservedSetting(ShortcutTargets.settingUri)
        registerObservedSetting(ShortcutTargets.dialogUri)
        registerObservedSetting(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED))
        registerObservedSetting(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
        )
        registerObservedSetting(
            Settings.Secure.getUriFor(TOUCH_EXPLORATION_GRANTED_ACCESSIBILITY_SERVICES),
        )
        refreshStatus()
    }

    override fun onStop() {
        contentResolver.unregisterContentObserver(settingsObserver)
        super.onStop()
    }

    private fun registerObservedSetting(uri: android.net.Uri) {
        contentResolver.registerContentObserver(uri, false, settingsObserver)
    }

    private fun refreshStatus() {
        val serviceOn = ShortcutTargets.isServiceEnabled(this)
        val shortcutSet = ShortcutTargets.isConfigured(this)
        val dialogShown = ShortcutTargets.isShortcutDialogShown(this)
        val ready = shortcutSet && dialogShown

        findViewById<TextView>(R.id.status_ready).apply {
            text = getString(
                when {
                    ready -> R.string.status_ready
                    shortcutSet -> R.string.status_confirm
                    else -> R.string.status_not_ready
                },
            )
            setTextColor(getColor(if (ready) R.color.accent else R.color.warning))
        }
        findViewById<TextView>(R.id.status_service).text = getString(
            if (serviceOn) R.string.status_service_on else R.string.status_service_off,
        )
        findViewById<TextView>(R.id.status_shortcut).text = getString(
            if (shortcutSet) R.string.status_shortcut_set else R.string.status_shortcut_unset,
        )
        findViewById<TextView>(R.id.status_hint).setText(
            when {
                !shortcutSet && serviceOn -> R.string.hint_service_idle
                !shortcutSet -> R.string.hint_start
                !dialogShown -> R.string.hint_confirm
                serviceOn -> R.string.hint_locked
                else -> R.string.hint_ready
            },
        )

        val touchExplorationGranted = ShortcutTargets.componentListContains(
            Settings.Secure.getString(
                contentResolver,
                TOUCH_EXPLORATION_GRANTED_ACCESSIBILITY_SERVICES,
            ),
            packageName,
            TouchLockService::class.java.name,
        )
        val gestureReady = serviceOn && touchExplorationGranted
        findViewById<TextView>(R.id.gesture_status).apply {
            text = getString(
                when {
                    gestureReady -> R.string.gesture_ready
                    serviceOn -> R.string.gesture_permission_needed
                    else -> R.string.gesture_service_off
                },
            )
            setTextColor(getColor(if (gestureReady) R.color.accent else R.color.warning))
        }
        findViewById<TextView>(R.id.pinning_note).visibility =
            if (serviceOn && !gestureReady) View.VISIBLE else View.GONE
    }

    private companion object {
        const val TOUCH_EXPLORATION_GRANTED_ACCESSIBILITY_SERVICES =
            "touch_exploration_granted_accessibility_services"
    }
}
