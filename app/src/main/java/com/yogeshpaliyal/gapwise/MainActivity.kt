package com.yogeshpaliyal.gapwise

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import com.yogeshpaliyal.gapwise.lock.AppLock
import com.yogeshpaliyal.gapwise.lock.LockScreen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.yogeshpaliyal.gapwise.ui.detail.DetailScreen
import com.yogeshpaliyal.gapwise.ui.edit.EditScreen
import com.yogeshpaliyal.gapwise.ui.home.HomeScreen
import com.yogeshpaliyal.gapwise.ui.settings.SettingsScreen
import com.yogeshpaliyal.gapwise.ui.theme.GapwiseTheme
import com.yogeshpaliyal.gapwise.ui.welcome.IntroScreen
import com.yogeshpaliyal.gapwise.ui.welcome.WelcomeScreen
import com.yogeshpaliyal.gapwise.update.AppUpdater
import com.yogeshpaliyal.gapwise.update.LocalUpdater
import com.yogeshpaliyal.gapwise.update.Updaters
import androidx.compose.runtime.CompositionLocalProvider

// A FragmentActivity because the system's fingerprint and PIN prompt (app lock) needs one.
class MainActivity : FragmentActivity() {

    /** Store-specific updates: GitHub releases or Google Play, depending on the flavor. */
    private lateinit var updater: AppUpdater

    /** Set when opened from a nudge, widget or shortcut that targets a screen. */
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        updater = Updaters.create(this).also { it.attach(this) }

        val start = if (app.prefs.welcomeSeen) Routes.HOME else Routes.INTRO

        setContent {
            CompositionLocalProvider(LocalUpdater provides updater) {
            GapwiseTheme {
              Box {
                val nav = rememberNavController()
                LaunchedEffect(pendingRoute.value) {
                    pendingRoute.value?.let {
                        nav.navigate(it)
                        pendingRoute.value = null
                    }
                }
                NavHost(navController = nav, startDestination = start) {
                    composable(Routes.INTRO) {
                        IntroScreen(onDone = {
                            nav.navigate(Routes.WELCOME) { popUpTo(Routes.INTRO) { inclusive = true } }
                        })
                    }
                    composable(Routes.WELCOME) {
                        WelcomeScreen(onDone = {
                            app.prefs.welcomeSeen = true
                            nav.navigate(Routes.HOME) { popUpTo(Routes.WELCOME) { inclusive = true } }
                        })
                    }
                    composable(Routes.TOUR) {
                        WelcomeScreen(onDone = { nav.popBackStack() })
                    }
                    composable(Routes.HOME) {
                        HomeScreen(
                            onOpen = { nav.navigate(Routes.detail(it)) },
                            onAdd = { nav.navigate(Routes.edit(0)) },
                            onSettings = { nav.navigate(Routes.SETTINGS) },
                            onArchived = { nav.navigate(Routes.ARCHIVED) },
                        )
                    }
                    composable(Routes.ARCHIVED) {
                        com.yogeshpaliyal.gapwise.ui.home.ArchivedScreen(
                            onBack = { nav.popBackStack() },
                            onOpen = { nav.navigate(Routes.detail(it)) },
                        )
                    }
                    composable(
                        Routes.DETAIL,
                        arguments = listOf(navArgument("id") { type = NavType.LongType }),
                    ) {
                        DetailScreen(
                            onBack = { nav.popBackStack() },
                            onEdit = { id -> nav.navigate(Routes.edit(id)) },
                        )
                    }
                    composable(
                        Routes.EDIT,
                        arguments = listOf(navArgument("id") { type = NavType.LongType }),
                    ) {
                        EditScreen(onDone = { nav.popBackStack() })
                    }
                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            onBack = { nav.popBackStack() },
                            onOpenTour = { nav.navigate(Routes.TOUR) },
                        )
                    }
                }
                val locked by AppLock.locked
                if (locked) {
                    // Back leaves the app rather than reaching what's behind the lock.
                    BackHandler { finish() }
                    LockScreen(onUnlock = { AppLock.prompt(this@MainActivity) })
                }
              }
            }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        AppLock.onStart(this)
    }

    override fun onResume() {
        super.onResume()
        AppLock.prompt(this) // only asks when locked
    }

    override fun onStop() {
        super.onStop()
        AppLock.onStop(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val eventId = intent.getLongExtra(EXTRA_EVENT_ID, 0L)
        when {
            intent.action == ACTION_ADD_EVENT -> pendingRoute.value = Routes.edit(0)
            eventId > 0 -> pendingRoute.value = Routes.detail(eventId)
        }
    }

    companion object {
        const val EXTRA_EVENT_ID = "event_id"
        const val ACTION_ADD_EVENT = "com.yogeshpaliyal.gapwise.ADD_EVENT"
    }
}

object Routes {
    const val INTRO = "intro"
    const val WELCOME = "welcome"
    const val TOUR = "tour"
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ARCHIVED = "archived"
    const val DETAIL = "detail/{id}"
    const val EDIT = "edit/{id}"
    fun detail(id: Long) = "detail/$id"
    fun edit(id: Long) = "edit/$id"
}
