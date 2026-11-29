package com.filelens.commander.ui.util

import android.app.Activity
import com.google.android.play.core.review.ReviewManagerFactory

/** Google Play build: shows the Play In-App Review sheet. */
object ReviewLauncher {

    const val isAvailable = true

    fun launch(activity: Activity) {
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { request ->
            if (request.isSuccessful && !activity.isFinishing) {
                manager.launchReviewFlow(activity, request.result)
            }
        }
    }
}
