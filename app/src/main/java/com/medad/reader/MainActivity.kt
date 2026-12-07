package com.medad.reader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.medad.reader.reader.ReaderScreen
import com.medad.reader.reader.ReaderViewModel
import com.medad.reader.ui.AnnotationsScreen
import com.medad.reader.ui.AppViewModel
import com.medad.reader.ui.FavoritesScreen
import com.medad.reader.ui.LibraryScreen
import com.medad.reader.ui.RecentScreen
import com.medad.reader.ui.SettingsScreen
import com.medad.reader.ui.theme.MedadTheme

class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            val settings by appViewModel.settings.collectAsStateWithLifecycle()
            MedadTheme(settings.theme) {
                // The interface is Arabic-first, so RTL is the default layout direction.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Surface(Modifier.fillMaxSize()) { MedadRoot(appViewModel) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND -> IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
            else -> null
        }
        if (uri != null) appViewModel.importUris(listOf(uri), openFirst = true)
    }
}

private const val ROUTE_LIBRARY = "library"
private const val ROUTE_FAVORITES = "favorites"
private const val ROUTE_RECENT = "recent"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_READER = "reader/{id}?pos={pos}"
private const val ROUTE_ANNOTATIONS = "annotations"

private data class TabItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
)

private val tabs = listOf(
    TabItem(ROUTE_LIBRARY, R.string.nav_library, Icons.Outlined.LibraryBooks),
    TabItem(ROUTE_FAVORITES, R.string.nav_favorites, Icons.Outlined.FavoriteBorder),
    TabItem(ROUTE_RECENT, R.string.nav_recent, Icons.Outlined.History),
    TabItem(ROUTE_SETTINGS, R.string.nav_settings, Icons.Outlined.Settings),
)

@Composable
private fun MedadRoot(vm: AppViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = route in tabs.map { it.route }

    LaunchedEffect(vm) {
        vm.events.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(vm) {
        vm.openRequests.collect { id -> nav.navigate("reader/$id?pos=-1") { launchSingleTop = true } }
    }

    val openDoc: (Long) -> Unit = { id -> nav.navigate("reader/$id?pos=-1") { launchSingleTop = true } }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    if (tab.route == ROUTE_FAVORITES && route == ROUTE_FAVORITES) Icons.Filled.Favorite else tab.icon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            NavHost(navController = nav, startDestination = ROUTE_LIBRARY) {
                composable(ROUTE_LIBRARY) { LibraryScreen(vm, openDoc, onAnnotations = { nav.navigate(ROUTE_ANNOTATIONS) { launchSingleTop = true } }) }
                composable(ROUTE_FAVORITES) { FavoritesScreen(vm, openDoc) }
                composable(ROUTE_RECENT) { RecentScreen(vm, openDoc) }
                composable(ROUTE_SETTINGS) { SettingsScreen(vm) }
                composable(ROUTE_ANNOTATIONS) {
                    AnnotationsScreen(
                        vm = vm,
                        onBack = { nav.popBackStack() },
                        onOpenAt = { docId, pos -> nav.navigate("reader/$docId?pos=$pos") { launchSingleTop = true } },
                    )
                }
                composable(
                    route = ROUTE_READER,
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType },
                        navArgument("pos") { type = NavType.IntType; defaultValue = -1 },
                    ),
                ) { entry ->
                    val id = entry.arguments?.getLong("id") ?: -1L
                    val pos = entry.arguments?.getInt("pos") ?: -1
                    val readerVm: ReaderViewModel = viewModel(key = "reader-$id", factory = ReaderViewModel.factory(id))
                    ReaderScreen(readerVm, startPosition = pos, onBack = { nav.popBackStack() })
                }
            }
        }
    }
}
