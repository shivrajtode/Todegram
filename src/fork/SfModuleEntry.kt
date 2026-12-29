package com.shivrajtode.todegram

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import androidx.annotation.Keep

/**
 * Entry point for hosting Todegram inside Super Flasher.
 *
 * Super Flasher downloads Todegram.apk, loads it with a DexClassLoader in its
 * own process and calls [launch] reflectively.
 *
 * Honest limit: the full Telegram UI cannot truly run hosted in another app's
 * process without a plugin framework. LaunchActivity, the ApplicationLoader
 * Application subclass, the manifest-declared activities/providers/services
 * and Todegram's resources all belong to Todegram's own installed package;
 * Android will not instantiate another package's manifest components inside
 * Super Flasher's process, and resource IDs from this APK do not resolve
 * against the host's resource table. So this entry point does the best-effort
 * guarded thing instead of faking a working hosted UI:
 *
 *  - If we are running as Todegram itself, it starts the real LaunchActivity.
 *  - If we are hosted inside another app (Super Flasher), it wires up
 *    ApplicationLoader.applicationContext if it is still null, then tells the
 *    user plainly, in a dialog, that the module loaded but full in-process
 *    UI hosting still needs plugin-framework work.
 *
 * Every path is guarded: this must never crash the host app.
 *
 * [Keep] is load-bearing: nothing inside Todegram references this class (the
 * host loads it by name), so without it R8 would shrink/rename it away.
 */
@Keep
object SfModuleEntry {

    private const val TODEGRAM_PACKAGE = "com.shivrajtode.todegram"
    private const val LAUNCH_ACTIVITY = "org.telegram.ui.LaunchActivity"
    private const val APPLICATION_LOADER = "org.telegram.messenger.ApplicationLoader"

    /**
     * Called by Super Flasher after DexClassLoader-loading this APK.
     *
     * @return a short machine-readable status string describing what happened.
     */
    @Keep
    @JvmStatic
    fun launch(activity: Activity): String {
        return try {
            if (activity.packageName == TODEGRAM_PACKAGE) {
                launchOwnUi(activity)
            } else {
                launchHosted(activity)
            }
        } catch (t: Throwable) {
            "error: ${t.javaClass.simpleName}: ${t.message}"
        }
    }

    /** Running as Todegram itself: start the real main activity. */
    private fun launchOwnUi(activity: Activity): String {
        return try {
            val cls = Class.forName(LAUNCH_ACTIVITY)
            activity.startActivity(Intent(activity, cls))
            "launched"
        } catch (t: Throwable) {
            "error: could not start LaunchActivity: ${t.javaClass.simpleName}: ${t.message}"
        }
    }

    /**
     * Hosted inside another app's process (Super Flasher). Best effort only:
     * initialise what can be initialised safely, then explain the limit.
     */
    private fun launchHosted(activity: Activity): String {
        val contextNote = initApplicationLoaderContext(activity)
        return try {
            AlertDialog.Builder(activity)
                .setTitle("Todegram module")
                .setMessage(
                    "The Todegram module loaded inside Super Flasher, but the full " +
                        "Telegram UI cannot run hosted in another app's process yet. " +
                        "Todegram's activities, providers and resources belong to its " +
                        "own package, so hosting the complete UI here needs " +
                        "plugin-framework work that is not done yet.\n\n" +
                        "For now, please open the installed Todegram app to use Telegram."
                )
                .setPositiveButton("OK", null)
                .show()
            "hosted: module loaded, full UI hosting not available yet ($contextNote)"
        } catch (t: Throwable) {
            "hosted: module loaded, dialog failed: ${t.javaClass.simpleName}: ${t.message} ($contextNote)"
        }
    }

    /**
     * If ApplicationLoader.applicationContext is still null, point it at the
     * host's application context so any code that only needs a Context works.
     * Reflection keeps this file compile-safe without coupling to Telegram
     * internals. Returns a short note for the status string; never throws.
     */
    private fun initApplicationLoaderContext(activity: Activity): String {
        return try {
            val loader = Class.forName(APPLICATION_LOADER)
            val field = loader.getField("applicationContext")
            if (field.get(null) == null) {
                field.set(null, activity.applicationContext)
                "applicationContext set to host"
            } else {
                "applicationContext already set"
            }
        } catch (t: Throwable) {
            "applicationContext init skipped: ${t.javaClass.simpleName}"
        }
    }
}
