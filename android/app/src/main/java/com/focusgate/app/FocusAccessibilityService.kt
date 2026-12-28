package com.focusgate.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

class FocusAccessibilityService : AccessibilityService() {

    private var lastLaunchTs: Long = 0L
    private var lastLaunchedPkg: String = ""

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        if (!LockPrefs.isLockedNow(this, pkg)) return

        val now = System.currentTimeMillis()
        // Prevent rapid relaunch loop within 1.5s for same package
        if (pkg == lastLaunchedPkg && now - lastLaunchTs < 1500L) return

        lastLaunchedPkg = pkg
        lastLaunchTs = now

        val appLabel = try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg
        }

        val intent = Intent(this, LockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            )
            putExtra(LockActivity.EXTRA_TARGET_PKG, pkg)
            putExtra(LockActivity.EXTRA_TARGET_NAME, appLabel)
        }
        startActivity(intent)
    }

    override fun onInterrupt() {
        // No-op
    }
}
