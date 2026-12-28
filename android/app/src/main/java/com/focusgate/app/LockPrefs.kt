package com.focusgate.app

import android.content.Context

object LockPrefs {
    private const val PREF_NAME = "focusgate_native_prefs"
    private const val KEY_LOCKED_PKGS = "locked_packages"
    private const val PREFIX_UNLOCK_UNTIL = "unlock_until_"

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun getLockedPackages(ctx: Context): Set<String> {
        return prefs(ctx).getStringSet(KEY_LOCKED_PKGS, emptySet())?.toSet() ?: emptySet()
    }

    fun setPackageLocked(ctx: Context, pkg: String, locked: Boolean) {
        val current = getLockedPackages(ctx).toMutableSet()
        if (locked) current.add(pkg) else current.remove(pkg)
        prefs(ctx).edit().putStringSet(KEY_LOCKED_PKGS, current).apply()
    }

    fun getUnlockUntil(ctx: Context, pkg: String): Long {
        return prefs(ctx).getLong(PREFIX_UNLOCK_UNTIL + pkg, 0L)
    }

    fun isLockedNow(ctx: Context, pkg: String): Boolean {
        if (pkg.isBlank() || pkg == ctx.packageName) return false
        val locked = getLockedPackages(ctx)
        if (!locked.contains(pkg)) return false
        val until = getUnlockUntil(ctx, pkg)
        return System.currentTimeMillis() >= until
    }

    fun grantUnlock(ctx: Context, pkg: String, minutes: Int) {
        val safeMins = minutes.coerceIn(1, 180)
        val until = System.currentTimeMillis() + safeMins * 60_000L
        prefs(ctx).edit().putLong(PREFIX_UNLOCK_UNTIL + pkg, until).apply()
    }

    fun lockAllNow(ctx: Context) {
        val editor = prefs(ctx).edit()
        for (pkg in getLockedPackages(ctx)) {
            editor.remove(PREFIX_UNLOCK_UNTIL + pkg)
        }
        editor.apply()
    }
}
