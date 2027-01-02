package com.example

import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.app.Application
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.annotation.ExperimentalCoilApi
import coil.imageLoader
import com.example.network.NetworkMonitor
import com.example.security.SecurityBlockedScreen
import com.example.security.SecurityGuard
import com.example.security.SecurityReport
import com.example.ui.AppTab
import com.example.ui.StalkUiState
import com.example.ui.StalkViewModel
import com.example.ui.AuthState
import com.example.ui.AuthViewModel
import com.example.ui.SubScreen
import com.example.ui.components.ActiveProfileMiniBar
import com.example.ui.components.LiquidNavItem
import com.example.ui.components.LiquidNavigationBar
import com.example.ui.components.LiquidNavigationRail
import com.example.ui.components.LaunchSplashOverlay
import com.example.ui.components.NoInternetScreen
import com.example.ui.components.SkinDetailBottomSheet
import com.example.ui.components.StartupToastOverlay
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ContactMailScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.OWNER_CONTACT_URL
import com.example.ui.screens.OwnerPanelScreen
import com.example.ui.screens.openOwnerContact
import com.example.ui.screens.planLabel
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SkinsScreen
import com.example.ui.screens.StalkScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.theme.ArchiveStalkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val appDestinations = listOf(
    NavDestination(AppTab.HOME, R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(AppTab.SEARCH, R.string.nav_search, Icons.Rounded.Apps, Icons.Outlined.Apps),
    NavDestination(AppTab.NOKOS, R.string.nav_nokos, Icons.Rounded.Sms, Icons.Outlined.Sms),
    NavDestination(AppTab.CHAT, R.string.nav_chat, Icons.Rounded.Forum, Icons.Outlined.Forum),
    NavDestination(AppTab.HISTORY, R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History),
    NavDestination(AppTab.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
)

class MainActivity : ComponentActivity() {
    private var securityReport by mutableStateOf<SecurityReport?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        refreshSecurityCheck()

        val app = application as MlFinderApplication

        setContent {
            val viewModel: StalkViewModel = viewModel(
                factory = StalkViewModel.Factory(
                    repository = app.repository,
                    preferences = app.preferences,
                    coordinator = app.coordinator,
                ),
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val settingsLoaded by viewModel.settingsLoaded.collectAsStateWithLifecycle()

            ArchiveStalkTheme(
                themeMode = settings.themeMode,
                colorPalette = settings.colorPalette,
                dynamicColor = settings.dynamicColor,
            ) {
                val activeSecurityReport = securityReport
                if (activeSecurityReport?.isBlocked == true) {
                    SecurityBlockedScreen(
                        report = activeSecurityReport,
                        onRecheck = { refreshSecurityCheck() },
                        onExit = { finishAffinity() },
                    )
                    return@ArchiveStalkTheme
                }

                var manualOnlineOverride by remember { mutableStateOf<Boolean?>(null) }
                val observedOnline by remember { NetworkMonitor.observeOnline(this@MainActivity) }
                    .collectAsStateWithLifecycle(initialValue = NetworkMonitor.isOnline(this@MainActivity))
                val isOnline = manualOnlineOverride ?: observedOnline

                LaunchedEffect(observedOnline) {
                    manualOnlineOverride = null
                }

                if (!isOnline) {
                    NoInternetScreen(
                        onRetry = {
                            manualOnlineOverride = NetworkMonitor.isOnline(this@MainActivity)
                        },
                    )
                    return@ArchiveStalkTheme
                }

                var showLaunchSplash by remember { mutableStateOf(!viewModel.hasActiveOrFinishedSession()) }
                var autoToastChecked by remember { mutableStateOf(false) }
                var showStartupToasts by remember { mutableStateOf(false) }
                val rootSnackbarHost = remember { SnackbarHostState() }
                val rootScope = rememberCoroutineScope()

                LaunchedEffect(showLaunchSplash, settingsLoaded) {
                    if (!showLaunchSplash && settingsLoaded && !autoToastChecked) {
                        autoToastChecked = true
                        if (System.currentTimeMillis() >= settings.toastSnoozeUntilMillis) {
                            delay(240L)
                            showStartupToasts = true
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    MlFinderApp(
                        viewModel = viewModel,
                        snackbarHostState = rootSnackbarHost,
                        onOpenStartupToasts = {
                            viewModel.resetStartupToastSnooze()
                            showStartupToasts = true
                        },
                    )
                    LaunchSplashOverlay(
                        visible = showLaunchSplash,
                        onFinished = { showLaunchSplash = false },
                    )
                    StartupToastOverlay(
                        visible = showStartupToasts,
                        onDismiss = { showStartupToasts = false },
                        onSnoozeFiveDays = {
                            viewModel.snoozeStartupToasts(5)
                            showStartupToasts = false
                        },
                        onShowFeedback = { message ->
                            rootScope.launch {
                                rootSnackbarHost.currentSnackbarData?.dismiss()
                                rootSnackbarHost.showSnackbar(message)
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSecurityCheck()
    }

    private fun refreshSecurityCheck() {
        securityReport = SecurityGuard.inspect(this)
    }
}

@OptIn(ExperimentalCoilApi::class)
@Composable
private fun MlFinderApp(
    viewModel: StalkViewModel,
    snackbarHostState: SnackbarHostState,
    onOpenStartupToasts: () -> Unit,
) {
    val context = LocalContext.current
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val subScreen by viewModel.subScreen.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val lastSuccessState by viewModel.lastSuccessState.collectAsStateWithLifecycle()
    val loadingElapsedSeconds by viewModel.loadingElapsedSeconds.collectAsStateWithLifecycle()
    val userIdInput by viewModel.userIdInput.collectAsStateWithLifecycle()
    val zoneInput by viewModel.zoneInput.collectAsStateWithLifecycle()
    val inputError by viewModel.inputError.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchZoneInput by viewModel.searchZoneInput.collectAsStateWithLifecycle()
    val searchPage by viewModel.searchPage.collectAsStateWithLifecycle()
    val searchUiState by viewModel.searchUiState.collectAsStateWithLifecycle()
    val skinSearchQuery by viewModel.skinSearchQuery.collectAsStateWithLifecycle()
    val selectedSkin by viewModel.selectedSkin.collectAsStateWithLifecycle()
    val allHistory by viewModel.allHistory.collectAsStateWithLifecycle()
    val filteredHistory by viewModel.filteredHistory.collectAsStateWithLifecycle()
    val historyFavOnly by viewModel.historyFavOnly.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    val authViewModel: AuthViewModel = viewModel(factory = AuthViewModel.Factory(context.applicationContext as Application))
    val authState by authViewModel.state.collectAsStateWithLifecycle()
    val authed = authState is AuthState.LoggedIn
    var showOwnerPanel by rememberSaveable { mutableStateOf(false) }
    var showAccountManage by rememberSaveable { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ -> }

    val requestNotificationPermissionIfNeeded: () -> Unit = {
        if (!askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val showToast: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val activeResponse = (uiState as? StalkUiState.Success)?.response
    val activeProfile = activeResponse?.profile
    val miniBarProfile = lastSuccessState?.response?.profile
    val showMiniBar = miniBarProfile != null && (
        currentTab == AppTab.SEARCH ||
            currentTab == AppTab.HISTORY
        )
    val currentFavorite = remember(allHistory, activeProfile) {
        if (activeProfile == null) false
        else allHistory.firstOrNull {
            it.accountKey == "${activeProfile.id}_${activeProfile.zone}"
        }?.isFavorite ?: false
    }
    val favoriteAccounts = remember(allHistory) { allHistory.filter { it.isFavorite } }
    val statsSubtitle = remember(favoriteAccounts) {
        if (favoriteAccounts.isNotEmpty()) {
            "${favoriteAccounts.size} akun favorit siap dilihat"
        } else {
            "Tandai akun favorit untuk melihat statistiknya"
        }
    }

    if (showOwnerPanel) BackHandler { showOwnerPanel = false }
    if (showAccountManage) BackHandler { showAccountManage = false }

    when {
        subScreen != SubScreen.NONE -> BackHandler { viewModel.navigateBackSubScreen() }
        currentTab == AppTab.HOME && uiState !is StalkUiState.Idle -> BackHandler { viewModel.returnToHomeIdle() }
        currentTab != AppTab.HOME -> BackHandler { viewModel.selectTab(AppTab.HOME) }
    }

    selectedSkin?.let { skin ->
        SkinDetailBottomSheet(
            skin = skin,
            onDismiss = viewModel::closeSkinDetail,
            onCopied = showToast,
        )
    }

    val expired = authState as? AuthState.Expired
    if (expired != null) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Masa akun telah habis") },
            text = { Text("Masa akun ${expired.username} (${planLabel(expired.plan)}) telah habis. Silakan contact owner untuk perpanjangan.") },
            confirmButton = {
                if (OWNER_CONTACT_URL.isNotBlank()) {
                    TextButton({ openOwnerContact(context) }) { Text("Hubungi Owner") }
                }
            },
            dismissButton = {
                TextButton({ authViewModel.logout() }) { Text("Keluar") }
            },
        )
    }

    val showNavChrome = subScreen == SubScreen.NONE

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp
        val showBottomBar = !useRail && showNavChrome && authed

        val pageColor = MaterialTheme.colorScheme.background
        val navBackdrop = rememberLayerBackdrop {
            drawRect(pageColor)
            drawContent()
        }

        var navCompact by remember { mutableStateOf(false) }
        LaunchedEffect(currentTab, subScreen) { navCompact = false }
        val navScroll = remember {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (available.y < -4f) navCompact = true else if (available.y > 4f) navCompact = false
                    return Offset.Zero
                }
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.navigationBars,
            // Navigasi liquid: bar kaca mengambang (bukan lagi bar penuh
            // selebar layar) — lihat LiquidNavigationBar.kt.
            bottomBar = {
                if (showBottomBar) {
                    Column(Modifier.navigationBarsPadding()) {
                        AnimatedVisibility(visible = showMiniBar) {
                            miniBarProfile?.let { profile ->
                                ActiveProfileMiniBar(
                                    profile = profile,
                                    onOpenProfile = viewModel::restoreActiveProfileFromMiniBar,
                                    onRefresh = viewModel::refreshMiniBarProfile,
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp),
                                )
                            }
                        }
                        LiquidNavigationBar(
                            items = liquidNavItems(currentTab, viewModel::selectTab),
                            backdrop = navBackdrop,
                            compact = navCompact,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
                        )
                    }
                }
            },
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = MaterialTheme.shapes.medium,
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                        actionColor = MaterialTheme.colorScheme.inversePrimary,
                    )
                }
            },
        ) { innerPadding ->
            // Without a bottom bar each screen's own Scaffold applies the system inset instead.
            val barPadding = PaddingValues(
                bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp,
            )
            androidx.compose.runtime.CompositionLocalProvider(
                com.example.ui.components.LocalNavSpace provides barPadding.calculateBottomPadding(),
            ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(navBackdrop)
                    .nestedScroll(navScroll)
                    .consumeWindowInsets(barPadding),
            ) {
                if (useRail && showNavChrome && authed) {
                    LiquidNavigationRail(
                        items = liquidNavItems(currentTab, viewModel::selectTab, rail = true),
                        modifier = Modifier
                            .fillMaxHeight()
                            .statusBarsPadding()
                            .padding(top = 16.dp, bottom = 16.dp, start = 12.dp),
                    )
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 880.dp)

                    AnimatedContent(
                        targetState = subScreen to currentTab,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "screen_content",
                        modifier = contentModifier,
                    ) { (sub, tab) ->
                        when (sub) {
                            SubScreen.STATS -> StatsScreen(
                                favoriteAccounts = favoriteAccounts,
                                parseSnapshot = viewModel::parseHistorySnapshot,
                                onOpenFavoriteInHome = viewModel::openFromHistory,
                                onBack = viewModel::navigateBackSubScreen,
                                onGoToHome = viewModel::goHome,
                            )

                            SubScreen.SKINS -> SkinsScreen(
                                response = activeResponse,
                                searchQuery = skinSearchQuery,
                                zoomEffect = settings.skinCardZoomEffect,
                                skinViewMode = settings.skinViewMode,
                                showAccountAge = settings.showAccountAge,
                                onSkinViewModeChange = viewModel::setSkinViewMode,
                                onQueryChange = viewModel::updateSkinSearchQuery,
                                onSkinClick = viewModel::openSkinDetail,
                                onBack = viewModel::navigateBackSubScreen,
                                onGoToHome = viewModel::goHome,
                                onShowToast = showToast,
                            )

                            SubScreen.CONTACT_MAIL -> ContactMailScreen(
                                onBack = viewModel::navigateBackSubScreen,
                                onShowToast = showToast,
                            )

                            SubScreen.NONE -> when (tab) {
                                AppTab.HOME -> StalkScreen(
                                    uiState = uiState,
                                    loadingElapsedSeconds = loadingElapsedSeconds,
                                    userIdInput = userIdInput,
                                    zoneInput = zoneInput,
                                    inputError = inputError,
                                    recentHistory = allHistory,
                                    recentSearchQueries = settings.recentSearchQueries,
                                    isCurrentFavorite = currentFavorite,
                                    showPlayerBio = settings.showPlayerBio,
                                    showLatencyBadge = settings.showLatencyBadge,
                                    skinZoomEffect = settings.skinCardZoomEffect,
                                    showAccountAge = settings.showAccountAge,
                                    showAffinitySection = settings.showAffinitySection,
                                    showAlbumSection = settings.showAlbumSection,
                                    showAlbumStats = settings.showAlbumStats,
                                    appIconStyle = settings.appIconStyle,
                                    skinViewMode = settings.skinViewMode,
                                    onSkinViewModeChange = viewModel::setSkinViewMode,
                                    onUserIdChange = viewModel::onUserIdChange,
                                    onZoneChange = viewModel::onZoneChange,
                                    onClearInputs = viewModel::clearStalkInputs,
                                    onSubmitLookup = {
                                        requestNotificationPermissionIfNeeded()
                                        viewModel.submitDirectStalk()
                                    },
                                    onRefresh = {
                                        requestNotificationPermissionIfNeeded()
                                        viewModel.refreshCurrent()
                                    },
                                    onBackToHome = viewModel::returnToHomeIdle,
                                    onToggleFavorite = { uid, zone ->
                                        viewModel.toggleFavorite(uid, zone, currentFavorite)
                                    },
                                    onGoToSearch = {
                                        com.example.ui.screens.ToolsNav.open = "search"
                                        viewModel.selectTab(AppTab.SEARCH)
                                    },
                                    onSearchQueryChipClick = { query ->
                                        requestNotificationPermissionIfNeeded()
                                        com.example.ui.screens.ToolsNav.open = "search"
                                        viewModel.searchFromHistoryChip(query)
                                    },
                                    onRemoveSearchQuery = viewModel::removeRecentSearchQuery,
                                    onClearSearchQueries = viewModel::clearRecentSearchQueries,
                                    onOpenHistoryEntry = viewModel::openFromHistory,
                                    onViewAllHistory = { viewModel.selectTab(AppTab.HISTORY) },
                                    onViewAllSkins = viewModel::openSkinsSubScreen,
                                    onOpenStats = viewModel::openStatsSubScreen,
                                    onSkinClick = viewModel::openSkinDetail,
                                    onShowToast = showToast,
                                )

                                AppTab.NOKOS -> com.example.ui.screens.NokosScreen()
                                AppTab.CHAT -> com.example.ui.screens.GlobalChatScreen()
                                AppTab.SEARCH -> com.example.ui.screens.ToolsScreen {
                                    SearchScreen(
                                    query = searchQuery,
                                    zoneInput = searchZoneInput,
                                    currentPage = searchPage,
                                    showPlayerBio = settings.showPlayerBio,
                                    showLatencyBadge = settings.showLatencyBadge,
                                    uiState = searchUiState,
                                    recentSearchQueries = settings.recentSearchQueries,
                                    onQueryChange = viewModel::onSearchQueryChange,
                                    onZoneChange = viewModel::onSearchZoneChange,
                                    onPageChange = viewModel::setSearchPage,
                                    onSubmit = {
                                        requestNotificationPermissionIfNeeded()
                                        viewModel.submitSearchOrStalk()
                                    },
                                    onPlayerClick = { player ->
                                        requestNotificationPermissionIfNeeded()
                                        viewModel.inspectSearchedPlayer(player)
                                    },
                                    onRecentQueryClick = { query ->
                                        requestNotificationPermissionIfNeeded()
                                        com.example.ui.screens.ToolsNav.open = "search"
                                        viewModel.searchFromHistoryChip(query)
                                    },
                                    onRemoveRecentQuery = viewModel::removeRecentSearchQuery,
                                    onClearRecentQueries = viewModel::clearRecentSearchQueries,
                                )
                                }

                                AppTab.HISTORY -> HistoryScreen(
                                    items = filteredHistory,
                                    favOnly = historyFavOnly,
                                    totalCount = allHistory.size,
                                    onSetFavOnly = viewModel::setHistoryFavOnly,
                                    onOpenEntry = viewModel::openFromHistory,
                                    onToggleFavorite = { entry ->
                                        viewModel.toggleFavorite(entry.userId, entry.zone, entry.isFavorite)
                                    },
                                    onDeleteEntry = viewModel::deleteHistory,
                                    onClearAll = viewModel::clearAllHistory,
                                    onGoToSearch = {
                                        com.example.ui.screens.ToolsNav.open = "search"
                                        viewModel.selectTab(AppTab.SEARCH)
                                    },
                                )

                                AppTab.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    statsSubtitle = statsSubtitle,
                                    historyCount = allHistory.size,
                                    onOpenStats = viewModel::openStatsSubScreen,
                                    onOpenContactMail = viewModel::openContactMailSubScreen,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetColorPalette = viewModel::setColorPalette,
                                    onSetDynamicColor = viewModel::setDynamicColor,
                                    onSetShowPlayerBio = viewModel::setShowPlayerBio,
                                    onSetShowLatencyBadge = viewModel::setShowLatencyBadge,
                                    onSetSaveHistoryEnabled = viewModel::setSaveHistoryEnabled,
                                    onSetSkinCardZoomEffect = viewModel::setSkinCardZoomEffect,
                                    onSetShowAccountAge = viewModel::setShowAccountAge,
                                    onSetShowAffinitySection = viewModel::setShowAffinitySection,
                                    onSetShowAlbumSection = viewModel::setShowAlbumSection,
                                    onSetShowAlbumStats = viewModel::setShowAlbumStats,
                                    onSetAppIconStyle = { style ->
                                        viewModel.setAppIconStyle(style)
                                        com.example.ui.components.AppIconManager.applyAppIcon(context, style)
                                        showToast("Ikon diubah ke ${style.label}")
                                    },
                                    onClearImageCache = {
                                        context.imageLoader.memoryCache?.clear()
                                        context.imageLoader.diskCache?.clear()
                                        showToast("Cache gambar dibersihkan")
                                    },
                                    onClearAllHistory = {
                                        viewModel.clearAllHistory()
                                        showToast("Semua riwayat dihapus")
                                    },
                                    onResetSettings = {
                                        viewModel.resetSettings()
                                        com.example.ui.components.AppIconManager.applyAppIcon(
                                            context,
                                            com.example.ui.components.AppIconStyle.DEFAULT,
                                        )
                                        showToast("Pengaturan dikembalikan ke bawaan")
                                    },
                                    onShowStartupToasts = onOpenStartupToasts,
                                    authState = authState,
                                    onOpenOwnerPanel = { showOwnerPanel = true },
                                    onOpenAccountManage = { showAccountManage = true },
                                    onLogout = { authViewModel.logout() },
                                )
                            }
                        }
                    }
                }
            }
            }
        }
        // Jangan tampilkan layar login saat sesi masih dicek (Checking):
        // dulu AuthScreen langsung muncul sekilas tiap buka aplikasi, lalu
        // hilang saat restore() selesai — user mengira sesi tidak tersimpan
        // dan sempat mengetik di layar yang akan tertutup sendiri.
        if (authState is AuthState.Checking) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.foundation.layout.Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
                ) {
                    androidx.compose.material3.CircularProgressIndicator()
                    Text("Memuat sesi...", color = MaterialTheme.colorScheme.onBackground)
                }
            }
        } else if (!authed) {
            AuthScreen(authViewModel = authViewModel)
        } else if (showOwnerPanel) {
            OwnerPanelScreen(authViewModel = authViewModel, onClose = { showOwnerPanel = false })
        } else if (showAccountManage) {
            com.example.ui.screens.AccountManageScreen(
                authState = authState,
                onClose = { showAccountManage = false },
            )
        }
    }
}

// Item navigasi liquid — dipakai bar bawah & rail (testTag dipertahankan:
// "nav_<route>" untuk bar bawah, "rail_<route>" untuk rail).
@Composable
private fun liquidNavItems(
    currentTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    rail: Boolean = false,
): List<LiquidNavItem> = appDestinations.map { dest ->
    LiquidNavItem(
        label = stringResource(dest.labelRes),
        selectedIcon = dest.selectedIcon,
        unselectedIcon = dest.unselectedIcon,
        selected = currentTab == dest.tab,
        testTag = if (rail) "rail_${dest.tab.route}" else "nav_${dest.tab.route}",
        onClick = {
            if (dest.tab == AppTab.SEARCH) com.example.ui.screens.ToolsNav.open = null
            onSelectTab(dest.tab)
        },
    )
}
