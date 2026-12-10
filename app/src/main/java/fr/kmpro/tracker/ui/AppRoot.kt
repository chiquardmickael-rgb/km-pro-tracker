package fr.kmpro.tracker.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import fr.kmpro.tracker.data.Trip
import fr.kmpro.tracker.domain.Dates
import fr.kmpro.tracker.domain.Money
import fr.kmpro.tracker.gps.TrackStatus
import fr.kmpro.tracker.gps.TrackingService
import fr.kmpro.tracker.gps.TrackingState
import fr.kmpro.tracker.ui.components.LocalParallax
import fr.kmpro.tracker.ui.components.LocalUndo
import fr.kmpro.tracker.ui.components.NeonBackground
import fr.kmpro.tracker.ui.components.UndoController
import fr.kmpro.tracker.ui.components.neonGlow
import fr.kmpro.tracker.ui.components.rememberParallaxState
import fr.kmpro.tracker.ui.screens.BackupScreen
import fr.kmpro.tracker.ui.screens.ClientsScreen
import fr.kmpro.tracker.ui.screens.DashboardScreen
import fr.kmpro.tracker.ui.screens.ExpenseEditScreen
import fr.kmpro.tracker.ui.screens.ExpensesScreen
import fr.kmpro.tracker.ui.screens.FavoritesScreen
import fr.kmpro.tracker.ui.screens.GpsScreen
import fr.kmpro.tracker.ui.screens.MoreScreen
import fr.kmpro.tracker.ui.screens.ReportsScreen
import fr.kmpro.tracker.ui.screens.ScalesScreen
import fr.kmpro.tracker.ui.screens.SearchScreen
import fr.kmpro.tracker.ui.screens.SettingsScreen
import fr.kmpro.tracker.ui.screens.TrashScreen
import fr.kmpro.tracker.ui.screens.TripEditScreen
import fr.kmpro.tracker.ui.screens.TripsScreen
import fr.kmpro.tracker.ui.screens.VehicleEditScreen
import fr.kmpro.tracker.ui.screens.VehiclesScreen
import fr.kmpro.tracker.ui.theme.KmProTheme
import fr.kmpro.tracker.ui.theme.LocalGyroEnabled
import fr.kmpro.tracker.ui.theme.LocalNeon
import fr.kmpro.tracker.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("dashboard", "Accueil", Icons.Filled.Dashboard),
    Tab("trips", "Trajets", Icons.Filled.Timeline),
    Tab("gps", "GPS", Icons.Filled.MyLocation),
    Tab("expenses", "Frais", Icons.Filled.ReceiptLong),
    Tab("more", "Plus", Icons.Filled.Apps),
)

@Composable
fun AppRoot(openGps: MutableState<Boolean>) {
    val vm: MainViewModel = viewModel(factory = MainViewModel.Factory)
    val settings by vm.settings.collectAsState()
    KmProTheme(settings.themeMode, settings.reduceAnimations, settings.gyroParallax) {
        val parallax = rememberParallaxState(LocalGyroEnabled.current)
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val undo = remember { UndoController(snackbar, scope) }
        CompositionLocalProvider(LocalParallax provides parallax, LocalUndo provides undo) {
            NeonBackground {
                AppNav(vm, openGps, snackbar)
            }
        }
    }
}

@Composable
private fun AppNav(vm: MainViewModel, openGps: MutableState<Boolean>, snackbar: SnackbarHostState) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val reduce = LocalReduceMotion.current
    val ctx = LocalContext.current
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route ?: "dashboard"
    val showBar = tabs.any { it.route == route }

    fun newTrip() = scope.launch { val id = vm.repo.newTrip(); nav.navigate("trip/$id?new=true") }
    fun openTrip(id: Long) = nav.navigate("trip/$id?new=false")
    fun openExpense(id: Long, new: Boolean = false) = nav.navigate("expense/$id?new=$new")

    LaunchedEffect(openGps.value) {
        if (openGps.value) { openGps.value = false; nav.navigate("gps") { launchSingleTop = true } }
    }

    // Trajet GPS interrompu (application arrêtée pendant l'enregistrement)
    var interrupted by remember { mutableStateOf<Trip?>(null) }
    LaunchedEffect(Unit) {
        if (TrackingState.ui.value.status == TrackStatus.IDLE) interrupted = vm.repo.db.trips().currentRecording()
    }

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduce) fadeIn(tween(120)) else fadeIn(tween(260)) + scaleIn(tween(320), initialScale = 0.9f)
    }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduce) fadeOut(tween(120)) else fadeOut(tween(200)) + scaleOut(tween(320), targetScale = 1.08f)
    }
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduce) fadeIn(tween(120)) else fadeIn(tween(260)) + scaleIn(tween(320), initialScale = 1.08f)
    }
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduce) fadeOut(tween(120)) else fadeOut(tween(200)) + scaleOut(tween(320), targetScale = 0.9f)
    }

    Box(Modifier.fillMaxSize()) {
        NavHost(
            nav, startDestination = "dashboard", modifier = Modifier.fillMaxSize(),
            enterTransition = enter, exitTransition = exit, popEnterTransition = popEnter, popExitTransition = popExit,
        ) {
            composable("dashboard") {
                DashboardScreen(
                    vm, onStartGps = { nav.navigate("gps") }, onOpenTrip = ::openTrip, onNewTrip = { newTrip() },
                    onSettings = { nav.navigate("settings") }, onSearch = { nav.navigate("search") },
                    onTrips = { navigateTab(nav, "trips") }, onVehicles = { nav.navigate("vehicles") },
                )
            }
            composable("trips") { TripsScreen(vm, onOpen = ::openTrip, onNew = { newTrip() }, onFavorites = { nav.navigate("favorites") }) }
            composable("gps") {
                GpsScreen(vm, onBack = { nav.popBackStack() }, onOpenTrip = { id ->
                    nav.navigate("trip/$id?new=false") { popUpTo("gps") { inclusive = true } }
                }, onManual = { newTrip() })
            }
            composable("expenses") { ExpensesScreen(vm, onOpen = { openExpense(it, false) }) }
            composable("more") { MoreScreen(onNavigate = { nav.navigate(it) }) }
            composable(
                "trip/{id}?new={new}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }, navArgument("new") { type = NavType.BoolType; defaultValue = false }),
            ) { e ->
                val id = e.arguments?.getLong("id") ?: 0L
                TripEditScreen(
                    vm, id, e.arguments?.getBoolean("new") ?: false, onBack = { nav.popBackStack() },
                    onOpenExpense = { openExpense(it, true) },
                    onOpenTrip = { nav.navigate("trip/$it?new=false") { popUpTo("trip/{id}?new={new}") { inclusive = true } } },
                )
            }
            composable(
                "expense/{id}?new={new}",
                arguments = listOf(navArgument("id") { type = NavType.LongType }, navArgument("new") { type = NavType.BoolType; defaultValue = false }),
            ) { e ->
                ExpenseEditScreen(
                    vm, e.arguments?.getLong("id") ?: 0L, e.arguments?.getBoolean("new") ?: false, onBack = { nav.popBackStack() },
                    onOpenExpense = { nav.navigate("expense/$it?new=false") { popUpTo("expense/{id}?new={new}") { inclusive = true } } },
                )
            }
            composable("reports") { ReportsScreen(vm, onBack = { nav.popBackStack() }) }
            composable("vehicles") { VehiclesScreen(vm, onBack = { nav.popBackStack() }, onOpen = { nav.navigate("vehicle/$it") }) }
            composable("vehicle/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                VehicleEditScreen(vm, e.arguments?.getLong("id") ?: 0L, onBack = { nav.popBackStack() })
            }
            composable("clients") { ClientsScreen(vm, onBack = { nav.popBackStack() }) }
            composable("favorites") { FavoritesScreen(vm, onBack = { nav.popBackStack() }, onOpenTrip = ::openTrip) }
            composable("scales") { ScalesScreen(vm, onBack = { nav.popBackStack() }) }
            composable("settings") {
                SettingsScreen(vm, onBack = { nav.popBackStack() }, onBackup = { nav.navigate("backup") }, onTrash = { nav.navigate("trash") }, onScales = { nav.navigate("scales") })
            }
            composable("backup") { BackupScreen(vm, onBack = { nav.popBackStack() }) }
            composable("trash") { TrashScreen(vm, onBack = { nav.popBackStack() }) }
            composable("search") { SearchScreen(vm, onBack = { nav.popBackStack() }, onOpenTrip = ::openTrip, onOpenExpense = { openExpense(it) }) }
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            SnackbarHost(snackbar, Modifier.padding(horizontal = 12.dp)) { data ->
                val n = LocalNeon.current
                Snackbar(data, containerColor = n.bg2, contentColor = n.text, actionColor = n.cyan, dismissActionContentColor = n.textMuted)
            }
            if (showBar) NeonBottomBar(route) { navigateTab(nav, it) }
        }
    }

    interrupted?.let { t ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Trajet GPS interrompu") },
            text = {
                Text(
                    "Un enregistrement du ${Dates.formatEpochDay(t.date)} n'a pas été terminé (application arrêtée ou GPS coupé). " +
                        "Distance sauvegardée : ${Money.formatKm(t.baseKm)}. Aucune donnée n'est perdue.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    interrupted = null
                    TrackingService.send(ctx, TrackingService.ACTION_START, t.id)
                    nav.navigate("gps")
                }) { Text("Reprendre") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        interrupted = null
                        scope.launch {
                            TrackingService.finalizeTrip(ctx, t.id, null, null)
                            vm.repo.trip(t.id)?.let { vm.repo.saveTrip(it.copy(mode = fr.kmpro.tracker.domain.TripMode.MANUAL)) }
                            openTrip(t.id)
                        }
                    }) { Text("Compléter manuellement") }
                    TextButton(onClick = {
                        interrupted = null
                        scope.launch { TrackingService.finalizeTrip(ctx, t.id, null, null); openTrip(t.id) }
                    }) { Text("Terminer") }
                }
            },
        )
    }
}

private fun navigateTab(nav: NavHostController, route: String) {
    nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun NeonBottomBar(current: String, onSelect: (String) -> Unit) {
    val n = LocalNeon.current
    val tracking by TrackingState.ui.collectAsState()
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.verticalGradient(listOf(n.bg2.copy(alpha = 0.92f), n.bg.copy(alpha = 0.96f))))
                .border(1.dp, Brush.horizontalGradient(listOf(n.cyan.copy(alpha = 0.7f), n.violet.copy(alpha = 0.5f), n.magenta.copy(alpha = 0.7f))), RoundedCornerShape(24.dp)),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { t ->
                val selected = current == t.route
                if (t.route == "gps") {
                    Box(Modifier.size(64.dp))
                } else {
                    Column(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSelect(t.route) }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(t.icon, t.label, tint = if (selected) n.cyan else n.textMuted, modifier = Modifier.size(24.dp))
                        Text(t.label, style = MaterialTheme.typography.labelSmall, color = if (selected) n.cyan else n.textMuted)
                    }
                }
            }
        }
        // bouton central GPS surélevé
        val recording = tracking.status != TrackStatus.IDLE
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-18).dp)
                .size(64.dp)
                .neonGlow(if (recording) n.magenta else n.cyan, 32.dp, 12.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(if (recording) listOf(n.magenta, n.violet) else listOf(n.cyan, n.violet)))
                .border(2.dp, n.bg, CircleShape)
                .clickable { onSelect("gps") },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MyLocation, "GPS", tint = n.bg, modifier = Modifier.size(30.dp))
        }
    }
}
