package com.filelens.commander.ui.util

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/**
 * Asks for a Play rating once the user has clearly got value from the app.
 * Points come from finished inspections (1) and Safe Shares (3). The prompt is
 * attempted while the user looks at an inspection result, or, after a Safe
 * Share, the next time the main screen comes back to the front: never while a
 * share sheet covers the app. Play applies its own quota on top.
 *
 * The store-specific part lives in [ReviewLauncher], which has one
 * implementation per distribution flavour (src/play/ and src/fdroid/). In the
 * fdroid build it is a no-op and nothing is recorded.
 */
object InAppReview {

    private const val PREFS = "in_app_review"
    private const val KEY_POINTS = "points"
    private const val KEY_FIRST_SEEN = "first_seen"
    private const val KEY_LAST_ASKED = "last_asked"
    private const val KEY_ASK_ON_RETURN = "ask_on_return"

    const val POINTS_INSPECTION = 1
    const val POINTS_SAFE_SHARE = 3
    const val POINTS_NEEDED = 4
    const val MIN_AGE_MS = 1L * 24 * 60 * 60 * 1000
    const val REASK_AFTER_MS = 60L * 24 * 60 * 60 * 1000

    fun recordSafeShare(context: Context) {
        if (!ReviewLauncher.isAvailable) return
        addPoints(context, POINTS_SAFE_SHARE).edit { putBoolean(KEY_ASK_ON_RETURN, true) }
    }

    fun onInspectionCompleted(activity: Activity) {
        if (!ReviewLauncher.isAvailable) return
        maybeAsk(activity, addPoints(activity, POINTS_INSPECTION))
    }

    /** Main screen is back in front: follow up on a Safe Share made from the share sheet. */
    fun onAppResumed(activity: Activity) {
        if (!ReviewLauncher.isAvailable) return
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ASK_ON_RETURN, false)) maybeAsk(activity, prefs)
    }

    private fun maybeAsk(activity: Activity, prefs: SharedPreferences) {
        val now = System.currentTimeMillis()
        if (!shouldAsk(
                points = prefs.getInt(KEY_POINTS, 0),
                firstSeen = prefs.getLong(KEY_FIRST_SEEN, now),
                lastAsked = prefs.getLong(KEY_LAST_ASKED, 0L),
                now = now
            )
        ) return
        prefs.edit {
            putLong(KEY_LAST_ASKED, now)
            putInt(KEY_POINTS, 0)
            putBoolean(KEY_ASK_ON_RETURN, false)
        }
        ReviewLauncher.launch(activity)
    }

    fun shouldAsk(points: Int, firstSeen: Long, lastAsked: Long, now: Long): Boolean =
        points >= POINTS_NEEDED &&
            now - firstSeen >= MIN_AGE_MS &&
            (lastAsked == 0L || now - lastAsked >= REASK_AFTER_MS)

    private fun addPoints(context: Context, points: Int) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).also { prefs ->
            prefs.edit {
                if (!prefs.contains(KEY_FIRST_SEEN)) putLong(KEY_FIRST_SEEN, System.currentTimeMillis())
                putInt(KEY_POINTS, prefs.getInt(KEY_POINTS, 0) + points)
            }
        }
}
