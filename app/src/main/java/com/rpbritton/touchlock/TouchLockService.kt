package com.rpbritton.touchlock

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.FrameLayout

/**
 * Turns the accessibility shortcut into a touch lock.
 *
 * The activity guard is the system shortcut itself: Touch Lock only engages
 * while the volume-key shortcut is assigned to this service. Pressing the
 * shortcut again disables the service, which tears this class down and restores
 * touch. There is deliberately no in-app lock button.
 */
class TouchLockService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var windowManager: WindowManager
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var powerManager: PowerManager

    private var overlay: View? = null
    private var listening = false
    private var engaged = false

    private val shortcutObserver = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) {
            when {
                !ShortcutTargets.isReady(this@TouchLockService) -> {
                    engaged = false
                    hideOverlay()
                }
                !engaged -> {
                    // Configured while this instance was already on. The next shortcut
                    // press starts a fresh instance that can lock immediately.
                    disableSelf()
                }
                else -> updateLock()
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> hideOverlay()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT ->
                    handler.postDelayed({ updateLock() }, SCREEN_ON_SETTLE_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        keyguardManager = getSystemService(KeyguardManager::class.java)
        powerManager = getSystemService(PowerManager::class.java)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_MULTI_FINGER_GESTURES
            }
        }
        engaged = ShortcutTargets.isReady(this)
        startListening()
        updateLock()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Re-evaluate on focus/window changes so the overlay returns after the
        // keyguard is dismissed, even when the screen broadcast is late.
        if (engaged) updateLock()
    }

    override fun onInterrupt() = Unit

    /** Back/Home/Recents are swallowed so the app in front cannot be navigated away. */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (overlay == null) return false
        return when (event.keyCode) {
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_ASSIST,
            KeyEvent.KEYCODE_VOICE_ASSIST -> true
            else -> false
        }
    }

    override fun onUnbind(intent: Intent?): Boolean {
        release()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun updateLock() {
        val canShow = engaged &&
            ShortcutTargets.isReady(this) &&
            powerManager.isInteractive &&
            !keyguardManager.isKeyguardLocked
        if (canShow) showOverlay() else hideOverlay()
    }

    private fun showOverlay() {
        if (overlay != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            title = "Touch Lock"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                fitInsetsTypes = 0
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val view = LayoutInflater.from(this)
            .inflate(R.layout.overlay_lock, FrameLayout(this), false)
        try {
            windowManager.addView(view, params)
            overlay = view
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TouchInterception.start(this, handler)
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unable to add the touch-blocking overlay", e)
        }
    }

    private fun hideOverlay() {
        val view = overlay ?: return
        overlay = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            TouchInterception.stop()
        }
        try {
            windowManager.removeView(view)
        } catch (_: IllegalArgumentException) {
            // The window token may already be gone during service teardown.
        }
    }

    private fun startListening() {
        if (listening) return
        contentResolver.registerContentObserver(ShortcutTargets.settingUri, false, shortcutObserver)
        contentResolver.registerContentObserver(ShortcutTargets.dialogUri, false, shortcutObserver)

        val filter = IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(screenReceiver, filter)
        }
        listening = true
    }

    private fun stopListening() {
        if (!listening) return
        contentResolver.unregisterContentObserver(shortcutObserver)
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver was never registered or the process is going away.
        }
        listening = false
    }

    private fun release() {
        // Cancel any delayed lock update before tearing down so it cannot re-add the
        // overlay after the service has been disabled by the shortcut.
        engaged = false
        handler.removeCallbacksAndMessages(null)
        hideOverlay()
        stopListening()
    }

    private companion object {
        const val TAG = "TouchLock"
        const val SCREEN_ON_SETTLE_MS = 300L
    }
}
