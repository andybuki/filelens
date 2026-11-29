package com.filelens.commander.ui.util

import android.app.Activity

/**
 * F-Droid build: there is no Play In-App Review, and the app never nags for a
 * rating. Kept as a no-op so shared code does not need flavour checks.
 */
object ReviewLauncher {

    const val isAvailable = false

    @Suppress("UNUSED_PARAMETER")
    fun launch(activity: Activity) = Unit
}
