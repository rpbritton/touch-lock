package com.rpbritton.touchlock

import android.content.Context
import android.net.Uri
import android.provider.Settings

/**
 * Access to the system settings that decide whether Touch Lock may engage.
 *
 * The volume-key accessibility shortcut stores its targets in
 * [SETTING_KEY] as colon-separated flattened ComponentNames. The same list is
 * the safety interlock: if Touch Lock is not the shortcut target, the service
 * stays idle instead of covering the screen.
 */
object ShortcutTargets {

    const val SETTING_KEY = "accessibility_shortcut_target_service"
    const val DIALOG_SHOWN_KEY = "accessibility_shortcut_dialog_shown"
    const val TOUCH_EXPLORATION_GRANTED_KEY =
        "touch_exploration_granted_accessibility_services"

    val settingUri: Uri
        get() = Settings.Secure.getUriFor(SETTING_KEY)

    val dialogUri: Uri
        get() = Settings.Secure.getUriFor(DIALOG_SHOWN_KEY)

    val touchExplorationUri: Uri
        get() = Settings.Secure.getUriFor(TOUCH_EXPLORATION_GRANTED_KEY)

    fun isConfigured(context: Context): Boolean = componentListContains(
        Settings.Secure.getString(context.contentResolver, SETTING_KEY),
        context.packageName,
        TouchLockService::class.java.name,
    )

    fun isShortcutDialogShown(context: Context): Boolean =
        Settings.Secure.getInt(context.contentResolver, DIALOG_SHOWN_KEY, 0) == 1

    /**
     * Android shows a one-time warning dialog the first time the volume-key
     * shortcut is used. It is a TYPE_KEYGUARD_DIALOG, i.e. below our overlay, so
     * do not cover the screen until it has been accepted.
     */
    fun isReady(context: Context): Boolean =
        isConfigured(context) && isShortcutDialogShown(context)

    fun isTouchExplorationGranted(context: Context): Boolean = componentListContains(
        Settings.Secure.getString(
            context.contentResolver,
            TOUCH_EXPLORATION_GRANTED_KEY,
        ),
        context.packageName,
        TouchLockService::class.java.name,
    )

    fun isServiceEnabled(context: Context): Boolean {
        if (Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0,
            ) != 1
        ) {
            return false
        }
        return componentListContains(
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ),
            context.packageName,
            TouchLockService::class.java.name,
        )
    }

    /**
     * Matches both forms Android writes: `pkg/pkg.Class` and `pkg/.Class`.
     * Entries that are not ComponentNames are ignored.
     */
    fun componentListContains(
        value: String?,
        packageName: String,
        className: String,
    ): Boolean {
        if (value.isNullOrEmpty()) return false
        return value.split(':').any { entry ->
            val slash = entry.indexOf('/')
            if (slash <= 0 || slash == entry.lastIndex) return@any false

            val entryPackage = entry.substring(0, slash)
            var entryClass = entry.substring(slash + 1)
            if (entryClass.startsWith('.')) entryClass = entryPackage + entryClass

            entryPackage == packageName && entryClass == className
        }
    }
}
