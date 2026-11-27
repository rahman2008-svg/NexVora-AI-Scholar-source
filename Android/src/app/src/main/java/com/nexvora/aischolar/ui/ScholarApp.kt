package com.nexvora.aischolar.ui

import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.google.ai.edge.gallery.ui.navigation.GalleryNavHost
import com.nexvora.aischolar.ui.screens.*
import com.nexvora.aischolar.ui.theme.*

object Route {
  const val SPLASH = "splash"; const val ONBOARD = "onboarding"
  const val HOME = "home"; const val CHAT = "chat"; const val MODELS = "models"; const val LIBRARY = "library"; const val SETTINGS = "settings"
  const val TOPIC = "topic"; const val NOTES = "notes"; const val NOTEGEN = "notegen"; const val NOTE = "note"
  const val QA = "qa"; const val REVISION = "revision"; const val QUIZ = "quiz"; const val FLASH = "flash"; const val PLANNER = "planner"
  const val PREMIUM = "premium"; const val PDF = "pdf"; const val IMAGE = "image"; const val VOICE = "voice"
  const val ABOUT = "about"; const val LEGAL = "legal"; const val PRIVACY = "privacy"; const val ADVANCED = "advanced"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
  Tab(Route.HOME, "Home", Icons.Filled.Home),
  Tab(Route.CHAT, "AI Chat", Icons.Filled.Chat),
  Tab(Route.MODELS, "Models", Icons.Filled.Memory),
  Tab(Route.LIBRARY, "Library", Icons.Filled.LibraryBooks),
  Tab(Route.SETTINGS, "Settings", Icons.Filled.Settings),
)

@Composable
fun ScholarApp(mvm: ModelManagerViewModel) {
  NexTheme {
    val vm: ScholarViewModel = hiltViewModel()
    remember(mvm) { vm.bind(mvm); true }
    val nav = rememberNavController()

    // Keep the download manager informed about foreground state (same as the original shell).
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
      val obs = LifecycleEventObserver { _, e ->
        when (e) {
          Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> mvm.setAppInForeground(true)
          Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_PAUSE -> mvm.setAppInForeground(false)
          else -> {}
        }
      }
      owner.lifecycle.addObserver(obs)
      onDispose { owner.lifecycle.removeObserver(obs) }
    }

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }

    fun go(r: String) = nav.navigate(r) { launchSingleTop = true }
    val back: () -> Unit = { nav.popBackStack() }

    Scaffold(
      containerColor = Nex.Bg,
      bottomBar = {
        if (showBar) NavigationBar(containerColor = Nex.Bg2, contentColor = Nex.Text) {
          tabs.forEach { t ->
            NavigationBarItem(
              selected = route == t.route,
              onClick = {
                nav.navigate(t.route) {
                  popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                  launchSingleTop = true; restoreState = true
                }
              },
              icon = { Icon(t.icon, t.label) }, label = { Text(t.label, maxLines = 1) },
              colors = NavigationBarItemDefaults.colors(
                selectedIconColor = Nex.Cyan, selectedTextColor = Nex.Cyan,
                unselectedIconColor = Nex.Text2, unselectedTextColor = Nex.Text2,
                indicatorColor = Nex.Purple.copy(alpha = 0.35f),
              ),
            )
          }
        }
      },
    ) { inner ->
      NavHost(
        nav, startDestination = Route.SPLASH,
        modifier = Modifier.padding(inner).consumeWindowInsets(inner),
        enterTransition = { fadeIn() }, exitTransition = { fadeOut() },
      ) {
        composable(Route.SPLASH) {
          SplashScreen(vm) { done ->
            nav.navigate(if (done) Route.HOME else Route.ONBOARD) { popUpTo(Route.SPLASH) { inclusive = true } }
          }
        }
        composable(Route.ONBOARD) {
          OnboardingScreen(vm) { nav.navigate(Route.HOME) { popUpTo(Route.ONBOARD) { inclusive = true } } }
        }
        composable(Route.HOME) { HomeScreen(vm, mvm, ::go) }
        composable(Route.CHAT) { ChatScreen(vm, mvm) { go(Route.MODELS) } }
        composable(Route.MODELS) { ModelCenterScreen(mvm, vm) { go(Route.ADVANCED) } }
        composable(Route.LIBRARY) { LibraryScreen(vm, ::go) }
        composable(Route.SETTINGS) { SettingsScreen(vm, mvm, ::go) }
        composable(Route.TOPIC) { TopicScreen(vm, mvm, back) { go(Route.MODELS) } }
        composable(Route.NOTES) { NotesScreen(vm, back, ::go) }
        composable(Route.NOTEGEN) { NoteGenerateScreen(vm, mvm, back) { go(Route.MODELS) } }
        composable(Route.NOTE + "/{id}", listOf(navArgument("id") { type = NavType.LongType })) {
          NoteEditorScreen(vm, it.arguments?.getLong("id") ?: 0L, back)
        }
        composable(Route.QA) { QaScreen(vm, mvm, back) { go(Route.MODELS) } }
        composable(Route.REVISION) { RevisionScreen(vm, mvm, back, ::go) { go(Route.MODELS) } }
        composable(Route.PLANNER) { PlannerScreen(vm, back) }
        composable(Route.PREMIUM) { PremiumScreen(vm, back, ::go) }
        composable(Route.PDF) { PdfScreen(vm, mvm, back) { go(Route.MODELS) } }
        composable(Route.IMAGE) { ImageScreen(vm, mvm, back) { go(Route.MODELS) } }
        composable(Route.VOICE) { VoiceScreen(vm, mvm, back) { go(Route.MODELS) } }
        composable(Route.ABOUT) { AboutScreen(back) { go(Route.LEGAL) } }
        composable(Route.LEGAL) { LegalScreen(back) }
        composable(Route.PRIVACY) { PrivacyScreen(back) }
        composable(Route.ADVANCED) { GalleryNavHost(navController = rememberNavController(), modelManagerViewModel = mvm) }
      }
    }
  }
}
