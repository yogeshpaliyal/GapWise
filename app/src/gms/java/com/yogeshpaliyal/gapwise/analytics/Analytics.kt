package com.yogeshpaliyal.gapwise.analytics

import android.content.Context
import android.os.Bundle
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.analytics.FirebaseAnalytics
import com.yogeshpaliyal.gapwise.BuildConfig
import com.yogeshpaliyal.gapwise.app

/**
 * Anonymous usage stats for the GitHub and Play builds (Firebase Analytics). Events say which
 * features get used, never what anyone tracks: no event names, notes, dates or numbers. No
 * advertising ID. People can turn it off in Settings. The F-Droid build has a no-op twin.
 */
object Analytics {
    /** Configured for this build (the CI secrets were set). Without them it does nothing. */
    val available: Boolean get() = BuildConfig.FIREBASE_APP_ID.isNotBlank()

    private var firebase: FirebaseAnalytics? = null

    fun init(context: Context) {
        if (!available || firebase != null) return
        val options = FirebaseOptions.Builder()
            .setApplicationId(BuildConfig.FIREBASE_APP_ID)
            .setApiKey(BuildConfig.FIREBASE_API_KEY)
            .setProjectId(BuildConfig.FIREBASE_PROJECT_ID)
            .build()
        runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) FirebaseApp.initializeApp(context, options)
            firebase = FirebaseAnalytics.getInstance(context).apply {
                setAnalyticsCollectionEnabled(context.app.prefs.analyticsOn)
            }
        }
    }

    fun setEnabled(context: Context, on: Boolean) {
        context.app.prefs.analyticsOn = on
        firebase?.setAnalyticsCollectionEnabled(on)
        if (!on) firebase?.resetAnalyticsData()
    }

    /** [params] values must be counts, flags or fixed labels, never anything a person typed. */
    fun event(name: String, vararg params: Pair<String, Any?>) {
        val fa = firebase ?: return
        val bundle = Bundle()
        params.forEach { (k, v) ->
            when (v) {
                is Boolean -> bundle.putString(k, v.toString())
                is Int -> bundle.putLong(k, v.toLong())
                is Long -> bundle.putLong(k, v)
                is String -> bundle.putString(k, v)
                null -> Unit
                else -> bundle.putString(k, v.toString())
            }
        }
        runCatching { fa.logEvent(name, bundle) }
    }
}
