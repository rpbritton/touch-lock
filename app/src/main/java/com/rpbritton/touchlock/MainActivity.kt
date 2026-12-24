package com.rpbritton.touchlock

import android.app.Activity
import android.content.Intent
import android.database.ContentObserver
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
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
        applySystemBarInsets(findViewById(R.id.root))

        findViewById<Button>(R.id.open_accessibility_settings).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
    }

    /** Android 15 draws app content behind the system bars; keep it clear of them. */
    private fun applySystemBarInsets(root: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        root.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }
    }

    override fun onStart() {
        super.onStart()
        registerObservedSetting(ShortcutTargets.settingUri)
        registerObservedSetting(ShortcutTargets.dialogUri)
        registerObservedSetting(ShortcutTargets.touchExplorationUri)
        registerObservedSetting(Settings.Secure.getUriFor(Settings.Secure.ACCESSIBILITY_ENABLED))
        registerObservedSetting(
            Settings.Secure.getUriFor(Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES),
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

        val gestureSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val gestureReady =
            gestureSupported && ShortcutTargets.isTouchExplorationGranted(this)
        findViewById<TextView>(R.id.gesture_status).apply {
            text = getString(
                when {
                    !gestureSupported -> R.string.gesture_unsupported
                    gestureReady -> R.string.gesture_ready
                    else -> R.string.gesture_permission_needed
                },
            )
            setTextColor(getColor(if (gestureReady) R.color.accent else R.color.warning))
        }
        findViewById<TextView>(R.id.gesture_note).visibility =
            if (gestureSupported && !gestureReady) View.VISIBLE else View.GONE
    }
}
