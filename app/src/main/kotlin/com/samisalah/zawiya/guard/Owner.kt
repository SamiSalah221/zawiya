package com.samisalah.zawiya.guard

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.UserManager
import android.util.Log
import com.samisalah.zawiya.App

class OwnerAdmin : DeviceAdminReceiver()

/**
 * Device owner powers, once set from a computer. With them, feed apps vanish during a lock and
 * Zawiya can't be uninstalled, force stopped, or skipped by booting into safe mode.
 * Factory reset is left alone on purpose, as the last way out.
 */
object Owner {
    private fun dpm(c: Context) = c.getSystemService(DevicePolicyManager::class.java)
    private fun me(c: Context) = ComponentName(c, OwnerAdmin::class.java)
    fun active(c: Context): Boolean = dpm(c).isDeviceOwnerApp(c.packageName)

    private inline fun safe(what: String, f: () -> Unit) {
        try { f() } catch (e: Exception) { Log.w("Zawiya", "owner: $what", e) }
    }

    fun harden(c: Context, on: Boolean) {
        if (!active(c)) return
        val d = dpm(c); val a = me(c)
        safe("uninstall") { d.setUninstallBlocked(a, c.packageName, on) }
        safe("force stop") { d.setUserControlDisabledPackages(a, if (on) listOf(c.packageName) else emptyList()) }
        safe("safe mode") {
            if (on) d.addUserRestriction(a, UserManager.DISALLOW_SAFE_BOOT)
            else d.clearUserRestriction(a, UserManager.DISALLOW_SAFE_BOOT)
        }
    }

    /** Makes feed apps disappear, or grey out, while [closed]. Safe to call as often as you like. */
    fun feeds(c: Context, closed: Boolean) {
        if (!active(c)) return
        val d = dpm(c); val a = me(c)
        val hide = closed && App.prefs.hideFeeds
        val grey = closed && !App.prefs.hideFeeds
        for (pkg in App.prefs.feeds) {
            if (!installed(c, pkg)) continue
            safe("hide $pkg") { if (d.isApplicationHidden(a, pkg) != hide) d.setApplicationHidden(a, pkg, hide) }
            if (!hide) safe("suspend $pkg") {
                if (d.isPackageSuspended(a, pkg) != grey) d.setPackagesSuspended(a, arrayOf(pkg), grey)
            }
        }
    }

    private fun installed(c: Context, pkg: String): Boolean = try {
        @Suppress("DEPRECATION")
        c.packageManager.getApplicationInfo(pkg, android.content.pm.PackageManager.MATCH_UNINSTALLED_PACKAGES); true
    } catch (e: Exception) { false }

    /** Gives everything back: apps, safe mode, uninstall, and the owner role itself. */
    fun release(c: Context) {
        if (!active(c)) return
        feeds(c, false)
        harden(c, false)
        @Suppress("DEPRECATION")
        safe("clear") { dpm(c).clearDeviceOwnerApp(c.packageName) }
    }
}

/** adb shell am broadcast -n com.samisalah.zawiya/.guard.RecoverReceiver */
class RecoverReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        App.prefs.exitUntil = App.now() + 60 * 60_000L
        App.prefs.scrollUntil = 0L
        Trial.end()
        Engine.release()
        GuardService.poke()
    }
}
