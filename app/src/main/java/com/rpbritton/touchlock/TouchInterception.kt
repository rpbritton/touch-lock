package com.rpbritton.touchlock

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.TouchInteractionController
import android.annotation.TargetApi
import android.os.Build
import android.os.Handler
import android.view.Display
import android.view.MotionEvent
import java.util.concurrent.Executor

/**
 * The same mechanism TalkBack uses to take over touch gestures.
 *
 * While the overlay is displayed, every new touch is classified as touch
 * exploration. The framework then converts it into hover events, so the
 * system navigation gesture monitors never receive a swipe. The callback is
 * only registered while the overlay is up; the keyguard and normal use are
 * untouched.
 */
@TargetApi(Build.VERSION_CODES.TIRAMISU)
object TouchInterception {

    private var controller: TouchInteractionController? = null

    private val callback = object : TouchInteractionController.Callback {
        override fun onMotionEvent(event: MotionEvent) {
            if (event.actionMasked != MotionEvent.ACTION_DOWN) return
            try {
                controller?.requestTouchExploration()
            } catch (_: IllegalStateException) {
                // The interaction already transitioned.
            }
        }

        override fun onStateChanged(state: Int) = Unit
    }

    fun start(service: AccessibilityService, handler: Handler) {
        if (controller != null) return
        try {
            val c = service.getTouchInteractionController(Display.DEFAULT_DISPLAY)
            c.registerCallback(Executor { handler.post(it) }, callback)
            controller = c
        } catch (_: Throwable) {
            // The controller is unavailable; the overlay fallback still works.
        }
    }

    fun stop() {
        controller?.unregisterAllCallbacks()
        controller = null
    }
}
