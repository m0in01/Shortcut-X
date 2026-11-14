package com.example.shortcutmaker

import android.os.Bundle
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat

private enum class Screen {
    HOME,
    CREATE,
    SETTINGS
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val appViewModel: ShortcutMakerViewModel = viewModel()
            val themeMode by appViewModel.themeMode.collectAsState()
            ShortcutMakerTheme(themeMode) {
                val dark = when (themeMode) {
                    ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
                SideEffect {
                    window.statusBarColor = if (dark) {
                        android.graphics.Color.rgb(20, 18, 24)
                    } else {
                        android.graphics.Color.rgb(247, 245, 250)
                    }
                    window.navigationBarColor = window.statusBarColor
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !dark
                        isAppearanceLightNavigationBars = !dark
                    }
                }
                ShortcutMakerApp(appViewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShortcutMakerApp(viewModel: ShortcutMakerViewModel) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    var selectedApp by remember { mutableStateOf<AppEntry?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { messageId ->
            snackbarHostState.showSnackbar(context.getString(messageId))
        }
    }
    BackHandler(enabled = screen != Screen.HOME) {
        screen = Screen.HOME
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (screen) {
                            Screen.HOME -> stringResource(R.string.app_name)
                            Screen.CREATE -> selectedApp?.label.orEmpty()
                            Screen.SETTINGS -> stringResource(R.string.settings_title)
                        }
                    )
                },
                navigationIcon = {
                    if (screen != Screen.HOME) {
                        IconButton(onClick = { screen = Screen.HOME }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                    }
                },
                actions = {
                    if (screen == Screen.HOME) {
                        IconButton(onClick = { screen = Screen.SETTINGS }) {
                            Icon(
                                Icons.Filled.Settings,
                                contentDescription = stringResource(R.string.settings)
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        AnimatedContent(
            targetState = screen,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            label = "screen"
        ) { target ->
            when (target) {
                Screen.HOME -> HomeScreen(
                    viewModel = viewModel,
                    onSelectApp = { app ->
                        selectedApp = app
                        viewModel.clearCustomIcon()
                        screen = Screen.CREATE
                    }
                )
                Screen.CREATE -> selectedApp?.let { app ->
                    ShortcutCreationScreen(viewModel, app)
                } ?: HomeScreen(viewModel) {}
                Screen.SETTINGS -> SettingsScreen(viewModel)
            }
        }
    }
}

@Composable
private fun HomeScreen(
    viewModel: ShortcutMakerViewModel,
    onSelectApp: (AppEntry) -> Unit
) {
    val apps by viewModel.apps.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val loadFailed by viewModel.loadFailed.collectAsState()
    var search by rememberSaveable { mutableStateOf("") }
    val filteredApps = remember(apps, search) {
        val query = search.trim()
        if (query.isEmpty()) apps else apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            label = { Text(stringResource(R.string.search_apps)) },
            singleLine = true,
            shape = RoundedCornerShape(18.dp)
        )

        when {
            loading && apps.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            loadFailed && apps.isEmpty() -> EmptyState(
                message = stringResource(R.string.app_load_failed),
                action = {
                    TextButton(onClick = viewModel::refreshApps) {
                        Text(stringResource(R.string.retry))
                    }
                }
            )
            apps.isEmpty() -> EmptyState(stringResource(R.string.no_apps_available))
            filteredApps.isEmpty() -> EmptyState(stringResource(R.string.no_apps_found))
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 160.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filteredApps, key = { it.packageName }) { app ->
                    AppCard(viewModel, app = app, onClick = { onSelectApp(app) })
                }
            }
        }
    }
}

@Composable
private fun AppCard(viewModel: ShortcutMakerViewModel, app: AppEntry, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppIcon(viewModel, app, 56)
            Spacer(Modifier.height(8.dp))
            Text(
                app.label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Text(
                app.packageName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            if (app.isSystemApp) {
                Text(
                    stringResource(R.string.system_app),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            TextButton(onClick = onClick) {
                Text(stringResource(R.string.create_shortcut))
            }
        }
    }
}

@Composable
private fun AppIcon(viewModel: ShortcutMakerViewModel, app: AppEntry, size: Int) {
    val icon by produceState<Bitmap?>(null, viewModel, app.packageName) {
        value = viewModel.loadAppIcon(app)
    }

    val loadedIcon = icon
    if (loadedIcon != null) {
        androidx.compose.foundation.Image(
            bitmap = loadedIcon.asImageBitmap(),
            contentDescription = app.label,
            modifier = Modifier.size(size.dp),
            contentScale = ContentScale.Fit
        )
    } else {
        Box(
            modifier = Modifier
                .size(size.dp)
                .clip(RoundedCornerShape((size / 4).dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                app.label.firstOrNull()?.uppercase() ?: "?",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun ShortcutCreationScreen(viewModel: ShortcutMakerViewModel, app: AppEntry) {
    val context = LocalContext.current
    val customIcon by viewModel.customIcon.collectAsState()
    val cropSource by viewModel.cropSource.collectAsState()
    val loadingCropImage by viewModel.loadingCropImage.collectAsState()
    val appIcon by produceState<Bitmap?>(null, viewModel, app.packageName) {
        value = viewModel.loadAppIcon(app)
    }
    val shortcutIcon = customIcon ?: appIcon
    var shortcutName by rememberSaveable(app.packageName) { mutableStateOf(app.label) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
        onResult = { uri -> if (uri != null) viewModel.loadImageForCrop(uri) }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(R.string.shortcut_preview), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(12.dp))
        ShortcutPreview(shortcutName, shortcutIcon)
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = shortcutName,
            onValueChange = { shortcutName = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.shortcut_name)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            shape = RoundedCornerShape(16.dp)
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { imagePicker.launch("image/*") }) {
                Text(stringResource(R.string.choose_image))
            }
            if (customIcon != null) {
                TextButton(onClick = viewModel::clearCustomIcon) {
                    Text(stringResource(R.string.restore_app_icon))
                }
            }
            if (loadingCropImage) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = {
                val icon = shortcutIcon
                if (icon != null) {
                    when (requestPinnedShortcut(context, app, shortcutName, icon)) {
                        PinRequestResult.REQUESTED ->
                            viewModel.showMessage(R.string.shortcut_requested)
                        PinRequestResult.UNSUPPORTED ->
                            viewModel.showMessage(R.string.launcher_unsupported)
                        PinRequestResult.FAILED ->
                            viewModel.showMessage(R.string.shortcut_request_failed)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = shortcutIcon != null && !loadingCropImage
        ) {
            Text(stringResource(R.string.create_shortcut))
        }
        Spacer(Modifier.height(24.dp))
        Text(
            stringResource(R.string.package_name, app.packageName),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    cropSource?.let { source ->
        ImageCropDialog(
            source = source,
            onCancel = viewModel::cancelCrop,
            onApply = viewModel::applyCroppedIcon
        )
    }
}

@Composable
private fun ShortcutPreview(
    label: String,
    iconBitmap: Bitmap?
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            if (iconBitmap != null) {
                androidx.compose.foundation.Image(
                    bitmap = iconBitmap.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label.ifEmpty { stringResource(R.string.empty_label_preview) },
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1
        )
    }
}

@Composable
private fun SettingsScreen(viewModel: ShortcutMakerViewModel) {
    val selectedTheme by viewModel.themeMode.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text(stringResource(R.string.theme), style = MaterialTheme.typography.titleMedium)
        ThemeMode.entries.forEach { mode ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { viewModel.setThemeMode(mode) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = selectedTheme == mode,
                    onClick = { viewModel.setThemeMode(mode) }
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    when (mode) {
                        ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                        ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                        ThemeMode.DARK -> stringResource(R.string.theme_dark)
                    }
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(stringResource(R.string.about_shortcuts), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Card(shape = RoundedCornerShape(18.dp)) {
            Text(
                stringResource(R.string.about_shortcuts_text),
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun EmptyState(message: String, action: @Composable (() -> Unit)? = null) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge)
        action?.invoke()
    }
}
