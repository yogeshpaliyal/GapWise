package com.yogeshpaliyal.gapwise

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import com.yogeshpaliyal.gapwise.data.GapwiseDatabase
import com.yogeshpaliyal.gapwise.data.GapwiseRepository
import com.yogeshpaliyal.gapwise.notify.Nudges

class GapwiseApp : Application(), Configuration.Provider {
    /** WorkManager initialises on demand from this, rather than at startup. */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    val database: GapwiseDatabase by lazy { GapwiseDatabase.create(this) }
    val repository: GapwiseRepository by lazy { GapwiseRepository(this, database) }
    val prefs: Prefs by lazy { Prefs(this) }

    override fun onCreate() {
        super.onCreate()
        L10n.init(this)
        com.yogeshpaliyal.gapwise.analytics.Analytics.init(this)
        Nudges.createChannel(this)
        Nudges.schedule(this)
        com.yogeshpaliyal.gapwise.backup.DriveBackupWorker.schedule(this)
    }
}

val Context.app: GapwiseApp get() = applicationContext as GapwiseApp

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("gapwise", Context.MODE_PRIVATE)

    var gridView: Boolean
        get() = sp.getBoolean("grid", true)
        set(v) = sp.edit().putBoolean("grid", v).apply()

    var sort: String
        get() = sp.getString("sort", "due") ?: "due"
        set(v) = sp.edit().putString("sort", v).apply()

    var nudgesOn: Boolean
        get() = sp.getBoolean("nudges", true)
        set(v) = sp.edit().putBoolean("nudges", v).apply()

    var driveAutoBackup: Boolean
        get() = sp.getBoolean("drive_auto", false)
        set(v) = sp.edit().putBoolean("drive_auto", v).apply()

    /** When this phone last backed up to Drive (ms), 0 if never. */
    var lastDriveBackupAt: Long
        get() = sp.getLong("drive_last", 0L)
        set(v) = sp.edit().putLong("drive_last", v).apply()

    /** Ask for the phone's fingerprint, face or screen lock to open the app. */
    var appLock: Boolean
        get() = sp.getBoolean("app_lock", false)
        set(v) = sp.edit().putBoolean("app_lock", v).apply()

    /** How long the app can be in the background before it locks again (ms). */
    var lockAfterMs: Long
        get() = sp.getLong("lock_after", 0L)
        set(v) = sp.edit().putLong("lock_after", v).apply()

    /** The item the Quick Settings tile logs, 0 if none. */
    var quickTileEventId: Long
        get() = sp.getLong("qs_tile_event", 0L)
        set(v) = sp.edit().putLong("qs_tile_event", v).apply()

    /** Anonymous usage stats (GitHub and Play builds only). On unless turned off in Settings. */
    var analyticsOn: Boolean
        get() = sp.getBoolean("analytics_on", true)
        set(v) = sp.edit().putBoolean("analytics_on", v).apply()

    var welcomeSeen: Boolean
        get() = sp.getBoolean("welcome_seen", false)
        set(v) = sp.edit().putBoolean("welcome_seen", v).apply()
}
