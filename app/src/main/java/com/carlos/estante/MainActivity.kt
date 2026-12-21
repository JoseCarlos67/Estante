package com.carlos.estante

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.History
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.path
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.carlos.estante.data.backup.AutoDriveBackupCoordinator
import com.carlos.estante.data.backup.GoogleDriveBackupClient
import com.carlos.estante.data.local.AppColorPalette
import com.carlos.estante.data.local.AppThemeMode
import com.carlos.estante.data.remote.BookLookupService
import com.carlos.estante.data.repository.BookRepository
import com.carlos.estante.ui.components.tactileClickable
import com.carlos.estante.ui.characters.CharacterMapScreen
import com.carlos.estante.ui.detail.BookDetailScreen
import com.carlos.estante.ui.library.LibraryScreen
import com.carlos.estante.ui.manual.ManualBookScreen
import com.carlos.estante.ui.scanner.BarcodeScannerScreen
import com.carlos.estante.ui.search.SearchBookScreen
import com.carlos.estante.ui.settings.SettingsScreen
import com.carlos.estante.ui.share.PostGeneratorScreen
import com.carlos.estante.ui.stats.StatsScreen
import com.carlos.estante.ui.theme.AppIconManager
import com.carlos.estante.ui.theme.EstanteTheme
import com.carlos.estante.ui.theme.EstanteThemeColors
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as EstanteApplication
        val initialBookId = intent?.getLongExtra(
            com.carlos.estante.widget.EstanteReadingWidgetProvider.EXTRA_OPEN_BOOK_ID,
            -1L
        )?.takeIf { it > 0L }
        setContent {
            val themeMode by app.bookRepository.themeMode
                .collectAsStateWithLifecycle(initialValue = app.bookRepository.initialThemeMode)
            val colorPalette by app.bookRepository.colorPalette
                .collectAsStateWithLifecycle(initialValue = app.bookRepository.initialColorPalette)

            val isDark = when (themeMode) {
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }
            val view = LocalView.current
            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }

            EstanteTheme(themeMode = themeMode, colorPalette = colorPalette) {
                EstanteApp(
                    repository = app.bookRepository,
                    lookupService = app.bookLookupService,
                    driveBackupClient = app.driveBackupClient,
                    autoDriveBackupCoordinator = app.autoDriveBackupCoordinator,
                    themeMode = themeMode,
                    colorPalette = colorPalette,
                    initialBookId = initialBookId
                )
            }
        }
    }
}

private object Routes {
    const val LIBRARY = "library"
    const val STATS = "stats"
    const val SETTINGS = "settings"
    const val SEARCH = "search?isbn={isbn}"
    const val SCANNER = "scanner"
    const val DETAIL = "detail/{bookId}"
    const val CHARACTERS = "characters/{bookId}"
    const val POST_GENERATOR = "post/{bookId}"
    const val MANUAL_ADD = "manual?isbn={isbn}"
    const val MANUAL_EDIT = "manual/edit/{bookId}"

    fun search(isbn: String? = null): String =
        if (isbn.isNullOrBlank()) "search" else "search?isbn=${android.net.Uri.encode(isbn)}"

    fun detail(bookId: Long): String = "detail/$bookId"

    fun characters(bookId: Long): String = "characters/$bookId"

    fun postGenerator(bookId: Long): String = "post/$bookId"

    fun manualAdd(isbn: String? = null): String =
        if (isbn.isNullOrBlank()) "manual" else "manual?isbn=${android.net.Uri.encode(isbn)}"

    fun manualEdit(bookId: Long): String = "manual/edit/$bookId"
}

@Composable
private fun EstanteApp(
    repository: BookRepository,
    lookupService: BookLookupService,
    driveBackupClient: GoogleDriveBackupClient,
    autoDriveBackupCoordinator: AutoDriveBackupCoordinator,
    themeMode: AppThemeMode,
    colorPalette: AppColorPalette,
    initialBookId: Long? = null
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val scope = rememberCoroutineScope()

    LaunchedEffect(initialBookId) {
        if (initialBookId != null && initialBookId > 0L) {
            navController.navigate(Routes.detail(initialBookId)) {
                launchSingleTop = true
            }
        }
    }

    fun popBackSafely() {
        if (navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }

    val showBottomBar = currentRoute == Routes.LIBRARY ||
        currentRoute == Routes.STATS ||
        currentRoute == Routes.DETAIL

    fun cycleTheme() {
        scope.launch {
            val current = repository.themeMode.first()
            val next = when (current) {
                AppThemeMode.SYSTEM -> AppThemeMode.DARK
                AppThemeMode.DARK -> AppThemeMode.LIGHT
                AppThemeMode.LIGHT -> AppThemeMode.SYSTEM
            }
            repository.setThemeMode(next)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                EstanteBottomBar(
                    isLibrarySelected = currentRoute == Routes.LIBRARY || currentRoute == Routes.DETAIL,
                    isHistorySelected = currentRoute == Routes.STATS,
                    onLibraryClick = {
                        if (currentRoute != Routes.LIBRARY) {
                            navController.navigate(Routes.LIBRARY) {
                                popUpTo(Routes.LIBRARY) { inclusive = false }
                                launchSingleTop = true
                            }
                        }
                    },
                    onAddClick = {
                        navController.navigate(Routes.search())
                    },
                    onHistoryClick = {
                        if (currentRoute != Routes.STATS) {
                            navController.navigate(Routes.STATS) {
                                popUpTo(Routes.LIBRARY)
                                launchSingleTop = true
                            }
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.LIBRARY,
            enterTransition = {
                if (targetState.destination.route == Routes.LIBRARY || targetState.destination.route == Routes.STATS) {
                    fadeIn(animationSpec = tween(160))
                } else {
                    slideInHorizontally(
                        initialOffsetX = { it / 6 },
                        animationSpec = tween(190)
                    ) + fadeIn(animationSpec = tween(160))
                }
            },
            exitTransition = {
                if (targetState.destination.route == Routes.LIBRARY || targetState.destination.route == Routes.STATS) {
                    fadeOut(animationSpec = tween(130))
                } else {
                    slideOutHorizontally(
                        targetOffsetX = { -it / 10 },
                        animationSpec = tween(170)
                    ) + fadeOut(animationSpec = tween(130))
                }
            },
            popEnterTransition = {
                slideInHorizontally(
                    initialOffsetX = { -it / 8 },
                    animationSpec = tween(190)
                ) + fadeIn(animationSpec = tween(160))
            },
            popExitTransition = {
                slideOutHorizontally(
                    targetOffsetX = { it / 6 },
                    animationSpec = tween(170)
                ) + fadeOut(animationSpec = tween(130))
            },
            modifier = Modifier
                .padding(bottom = innerPadding.calculateBottomPadding())
                .consumeWindowInsets(
                    androidx.compose.foundation.layout.PaddingValues(
                        bottom = innerPadding.calculateBottomPadding()
                    )
                )
        ) {
            composable(Routes.LIBRARY) {
                val liveThemeMode by repository.themeMode
                    .collectAsStateWithLifecycle(initialValue = themeMode)
                LibraryScreen(
                    repository = repository,
                    themeMode = liveThemeMode,
                    onToggleTheme = { cycleTheme() },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onBookClick = { bookId -> navController.navigate(Routes.detail(bookId)) },
                    onScanBarcodeClick = { navController.navigate(Routes.SCANNER) }
                )
            }

            composable(Routes.STATS) {
                val liveThemeMode by repository.themeMode
                    .collectAsStateWithLifecycle(initialValue = themeMode)
                StatsScreen(
                    repository = repository,
                    themeMode = liveThemeMode,
                    onToggleTheme = { cycleTheme() },
                    onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                    onBookClick = { bookId -> navController.navigate(Routes.detail(bookId)) }
                )
            }

            composable(Routes.SETTINGS) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val liveThemeMode by repository.themeMode
                    .collectAsStateWithLifecycle(initialValue = themeMode)
                val liveColorPalette by repository.colorPalette
                    .collectAsStateWithLifecycle(initialValue = colorPalette)
                val liveIconStyle by repository.appIconStyle
                    .collectAsStateWithLifecycle(initialValue = repository.initialAppIconStyle)
                SettingsScreen(
                    repository = repository,
                    lookupService = lookupService,
                    driveBackupClient = driveBackupClient,
                    themeMode = liveThemeMode,
                    colorPalette = liveColorPalette,
                    iconStyle = liveIconStyle,
                    onSelectTheme = { mode -> scope.launch { repository.setThemeMode(mode) } },
                    onSelectPalette = { palette ->
                        scope.launch {
                            repository.setColorPalette(palette)
                            AppIconManager.applyIcon(context, palette, liveIconStyle)
                        }
                    },
                    onSelectIconStyle = { style ->
                        scope.launch {
                            repository.setAppIconStyle(style)
                            AppIconManager.applyIcon(context, liveColorPalette, style)
                        }
                    },
                    onNavigateBack = { popBackSafely() }
                )
            }

            composable(
                route = Routes.SEARCH,
                arguments = listOf(
                    navArgument("isbn") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val isbn = entry.arguments?.getString("isbn")
                SearchBookScreen(
                    lookupService = lookupService,
                    repository = repository,
                    initialQuery = isbn,
                    onNavigateBack = { popBackSafely() },
                    onOpenScanner = { navController.navigate(Routes.SCANNER) },
                    onOpenManualAdd = { prefill -> navController.navigate(Routes.manualAdd(prefill)) },
                    onBookAdded = { newBookId ->
                        navController.navigate(Routes.detail(newBookId)) {
                            popUpTo(Routes.LIBRARY)
                        }
                    }
                )
            }

            composable(Routes.SCANNER) {
                BarcodeScannerScreen(
                    onBarcodeScanned = { scannedIsbn ->
                        navController.navigate(Routes.search(scannedIsbn)) {
                            popUpTo(Routes.SCANNER) { inclusive = true }
                        }
                    },
                    onManualEntry = {
                        navController.navigate(Routes.manualAdd()) {
                            popUpTo(Routes.SCANNER) { inclusive = true }
                        }
                    },
                    onNavigateBack = { popBackSafely() }
                )
            }

            composable(
                route = Routes.DETAIL,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                BookDetailScreen(
                    bookId = bookId,
                    repository = repository,
                    onNavigateBack = { popBackSafely() },
                    onEditBook = { id -> navController.navigate(Routes.manualEdit(id)) },
                    onGeneratePost = { id -> navController.navigate(Routes.postGenerator(id)) },
                    onOpenCharacterMap = { id -> navController.navigate(Routes.characters(id)) }
                )
            }

            composable(
                route = Routes.CHARACTERS,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                CharacterMapScreen(
                    bookId = bookId,
                    repository = repository,
                    onNavigateBack = { popBackSafely() }
                )
            }

            composable(
                route = Routes.POST_GENERATOR,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                PostGeneratorScreen(
                    bookId = bookId,
                    repository = repository,
                    onNavigateBack = { popBackSafely() }
                )
            }

            composable(
                route = Routes.MANUAL_ADD,
                arguments = listOf(
                    navArgument("isbn") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { entry ->
                val isbn = entry.arguments?.getString("isbn")
                ManualBookScreen(
                    repository = repository,
                    bookId = null,
                    prefillIsbn = isbn,
                    onNavigateBack = { popBackSafely() },
                    onSaved = { newBookId ->
                        navController.navigate(Routes.detail(newBookId)) {
                            popUpTo(Routes.LIBRARY)
                        }
                    }
                )
            }

            composable(
                route = Routes.MANUAL_EDIT,
                arguments = listOf(navArgument("bookId") { type = NavType.LongType })
            ) { entry ->
                val bookId = entry.arguments?.getLong("bookId") ?: return@composable
                ManualBookScreen(
                    repository = repository,
                    bookId = bookId,
                    prefillIsbn = null,
                    onNavigateBack = { popBackSafely() },
                    onSaved = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun EstanteBottomBar(
    isLibrarySelected: Boolean,
    isHistorySelected: Boolean,
    onLibraryClick: () -> Unit,
    onAddClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    val ext = EstanteThemeColors.extended
    Surface(
        color = ext.cardBackground,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = ext.cardBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavIconItem(
                    icon = BookshelfNavIcon,
                    label = "Estante",
                    selected = isLibrarySelected,
                    onClick = onLibraryClick
                )

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .tactileClickable(pressedScale = 0.94f, onClick = onAddClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Adicionar",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                BottomNavIconItem(
                    icon = Icons.Rounded.History,
                    label = "Histórico",
                    selected = isHistorySelected,
                    onClick = onHistoryClick
                )
            }
        }
    }
}

private val BookshelfNavIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "BookshelfNavIcon",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Outer bookcase frame + two shelves + books on top and bottom shelves
        path(fill = SolidColor(Color.Black)) {
            // Left vertical post
            moveTo(3f, 3f)
            lineTo(5f, 3f)
            lineTo(5f, 21f)
            lineTo(3f, 21f)
            close()
            // Right vertical post
            moveTo(19f, 3f)
            lineTo(21f, 3f)
            lineTo(21f, 21f)
            lineTo(19f, 21f)
            close()
            // Top bar
            moveTo(3f, 3f)
            lineTo(21f, 3f)
            lineTo(21f, 5f)
            lineTo(3f, 5f)
            close()
            // Middle shelf
            moveTo(3f, 11.5f)
            lineTo(21f, 11.5f)
            lineTo(21f, 13.5f)
            lineTo(3f, 13.5f)
            close()
            // Bottom shelf
            moveTo(3f, 19f)
            lineTo(21f, 19f)
            lineTo(21f, 21f)
            lineTo(3f, 21f)
            close()
            // Top shelf books (3 standing books)
            moveTo(6.5f, 6.2f)
            lineTo(9.2f, 6.2f)
            lineTo(9.2f, 11.5f)
            lineTo(6.5f, 11.5f)
            close()
            moveTo(10.2f, 7.2f)
            lineTo(12.8f, 7.2f)
            lineTo(12.8f, 11.5f)
            lineTo(10.2f, 11.5f)
            close()
            moveTo(13.8f, 6.5f)
            lineTo(16.6f, 6.5f)
            lineTo(16.6f, 11.5f)
            lineTo(13.8f, 11.5f)
            close()
            // Bottom shelf books (2 standing + 1 leaning)
            moveTo(6.5f, 14.5f)
            lineTo(9.5f, 14.5f)
            lineTo(9.5f, 19f)
            lineTo(6.5f, 19f)
            close()
            moveTo(10.5f, 15.2f)
            lineTo(13.2f, 15.2f)
            lineTo(13.2f, 19f)
            lineTo(10.5f, 19f)
            close()
            moveTo(14.5f, 14.4f)
            lineTo(17.2f, 14.9f)
            lineTo(16.3f, 19f)
            lineTo(13.6f, 18.5f)
            close()
        }
    }.build()
}

@Composable
private fun BottomNavIconItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint = if (selected) MaterialTheme.colorScheme.primary else EstanteThemeColors.extended.mutedText
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .tactileClickable(pressedScale = 0.92f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}
