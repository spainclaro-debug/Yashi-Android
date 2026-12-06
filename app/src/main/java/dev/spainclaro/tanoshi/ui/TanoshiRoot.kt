package dev.spainclaro.tanoshi.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.spainclaro.tanoshi.R
import dev.spainclaro.tanoshi.server.RunState
import dev.spainclaro.tanoshi.server.ServerStateRepository
import dev.spainclaro.tanoshi.server.TanhoshiService
import dev.spainclaro.tanoshi.updates.UpdateManager
import dev.spainclaro.tanoshi.updates.YashiClientManager
import dev.spainclaro.tanoshi.settings.AppSettings
import dev.spainclaro.tanoshi.ui.components.GlassNavPill
import dev.spainclaro.tanoshi.ui.screens.BrowserScreen
import dev.spainclaro.tanoshi.ui.screens.ExtensionsScreen
import dev.spainclaro.tanoshi.ui.screens.LogsScreen
import dev.spainclaro.tanoshi.ui.screens.ServerScreen
import dev.spainclaro.tanoshi.ui.screens.SettingsScreen
import dev.spainclaro.tanoshi.ui.theme.GlassShape
import dev.spainclaro.tanoshi.ui.theme.ThemeMode
import dev.spainclaro.tanoshi.ui.theme.ambientBackgroundBrush
import dev.spainclaro.tanoshi.ui.theme.glassSurface
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

private enum class RootTab(val labelRes: Int, val icon: ImageVector) {
    SERVER(R.string.nav_server, Icons.Filled.Dns),
    SOURCES(R.string.nav_sources, Icons.Filled.Extension),
    LOGS(R.string.nav_logs, Icons.AutoMirrored.Filled.Article),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings),
}

/**
 * App shell: Material3 [Scaffold], bottom navigation, the one-shot notification
 * permission prompt and the first-run admin dialog. Screen selection is a plain
 * [RootTab] enum kept in [rememberSaveable] - the app deliberately avoids a
 * navigation dependency.
 */
@Composable
fun TanoshiRoot(
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    viewModel: ServerViewModel = viewModel(),
) {
    val context = LocalContext.current
    val snapshot by ServerStateRepository.state.collectAsStateWithLifecycle()
    val logs by ServerStateRepository.logs.collectAsStateWithLifecycle()
    val adminDialog by viewModel.adminDialog.collectAsStateWithLifecycle()
    val extensionsViewModel: ExtensionsViewModel = viewModel()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var selectedTabName by rememberSaveable { mutableStateOf(RootTab.SERVER.name) }
    val selectedTab = RootTab.entries.firstOrNull { it.name == selectedTabName } ?: RootTab.SERVER
    var browserVisible by rememberSaveable { mutableStateOf(false) }
    val yashiManager = remember(context) { YashiClientManager(context) }
    val updateManager = remember(context) { UpdateManager(context) }
    var yashiPromptVisible by remember { mutableStateOf(false) }
    var yashiDownloading by remember { mutableStateOf(false) }

    val showMessage: (String) -> Unit = { message ->
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    // "Open in app" now opens the Yashi client. If it is missing, offer to
    // download the latest Yashi alpha APK from this repository and let the
    // system installer prompt for installation.
    val openYashiInApp: () -> Unit = {
        val url = "http://127.0.0.1:${snapshot.port}"
        if (!yashiManager.open(url)) {
            yashiPromptVisible = true
        }
    }
    val downloadYashi: () -> Unit = {
        yashiPromptVisible = false
        if (!updateManager.canInstallPackages()) {
            updateManager.openUnknownSourcesSettings()
            showMessage(context.getString(R.string.server_yashi_install_permission))
        } else {
            yashiDownloading = true
            scope.launch {
                val result = yashiManager.downloadLatest()
                yashiDownloading = false
                result.fold(
                    onSuccess = { apk ->
                        showMessage(context.getString(R.string.server_yashi_install_started))
                        updateManager.installUpdate(apk) { outcome ->
                            outcome.onFailure { error ->
                                showMessage(
                                    context.getString(
                                        R.string.server_yashi_install_failed,
                                        error.message ?: context.getString(R.string.settings_unknown_error),
                                    ),
                                )
                            }
                        }
                    },
                    onFailure = { error ->
                        showMessage(
                            context.getString(
                                R.string.server_yashi_download_failed,
                                error.message ?: context.getString(R.string.settings_unknown_error),
                            ),
                        )
                    },
                )
            }
        }
    }

    // One-shot POST_NOTIFICATIONS request (Android 13+). The flag is written
    // before launching so a process death mid-prompt never re-asks on launch.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        AppSettings.notificationsRequested = true
        showMessage(
            context.getString(
                if (granted) R.string.notification_permission_granted
                else R.string.notification_permission_denied,
            ),
        )
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !AppSettings.notificationsRequested
        ) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            AppSettings.notificationsRequested = true
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message -> showMessage(message) }
    }

    val startServer: () -> Unit = {
        runCatching { TanhoshiService.start(context) }.onFailure { error ->
            showMessage(
                context.getString(
                    R.string.server_start_failed,
                    error.message ?: context.getString(R.string.settings_unknown_error),
                ),
            )
        }
    }
    val stopServer: () -> Unit = {
        runCatching { TanhoshiService.stop(context) }.onFailure { error ->
            showMessage(
                context.getString(
                    R.string.server_stop_failed,
                    error.message ?: context.getString(R.string.settings_unknown_error),
                ),
            )
        }
    }
    val restartServer: () -> Unit = {
        runCatching { TanhoshiService.restart(context) }.onFailure { error ->
            showMessage(
                context.getString(
                    R.string.extensions_restart_failed,
                    error.message ?: context.getString(R.string.settings_unknown_error),
                ),
            )
        }
    }

    // Extension installs/removals only take effect after the server restarts, so
    // offer the restart inline in a snackbar action.
    LaunchedEffect(extensionsViewModel) {
        extensionsViewModel.events.collect { event ->
            when (event) {
                is ExtensionsEvent.ShowMessage -> showMessage(event.text)

                ExtensionsEvent.RestartRequired -> {
                    val running = ServerStateRepository.state.value.state == RunState.RUNNING
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.extensions_restart_snackbar),
                        actionLabel = context.getString(
                            if (running) {
                                R.string.extensions_restart_action
                            } else {
                                R.string.extensions_start_action
                            },
                        ),
                        withDismissAction = true,
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        if (running) restartServer() else startServer()
                    }
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ambientBackgroundBrush(themeMode)),
    ) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!browserVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    androidx.compose.foundation.layout.Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassSurface(GlassShape)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        RootTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            GlassNavPill(
                                icon = tab.icon,
                                label = stringResource(tab.labelRes),
                                selected = selected,
                                onClick = { selectedTabName = tab.name },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (browserVisible) {
                BrowserScreen(
                    port = snapshot.port,
                    isRunning = snapshot.state == RunState.RUNNING,
                    adminCreated = AppSettings.adminCreated,
                    onExit = { browserVisible = false },
                    onStartServer = startServer,
                    onShowMessage = showMessage,
                )
            } else {
                when (selectedTab) {
                    RootTab.SERVER -> ServerScreen(
                        snapshot = snapshot,
                        exposeOnLan = AppSettings.exposeOnLan,
                        onStart = startServer,
                        onStop = stopServer,
                        onOpenInApp = openYashiInApp,
                        onViewLogs = { selectedTabName = RootTab.LOGS.name },
                        onShowMessage = showMessage,
                    )

                    RootTab.SOURCES -> ExtensionsScreen(
                        viewModel = extensionsViewModel,
                        serverRunning = snapshot.state == RunState.RUNNING,
                        onStartServer = startServer,
                        onRestartServer = restartServer,
                    )

                    RootTab.LOGS -> LogsScreen(
                        logs = logs,
                        onClearLogs = {
                            ServerStateRepository.clearLogs()
                            showMessage(context.getString(R.string.logs_cleared))
                        },
                        onShowMessage = showMessage,
                    )

                    RootTab.SETTINGS -> SettingsScreen(
                        viewModel = viewModel,
                        serverRunning = snapshot.state == RunState.RUNNING,
                        themeMode = themeMode,
                        onThemeChange = onThemeChange,
                        onShowMessage = showMessage,
                    )
                }
            }
        }
    }
    }

    if (yashiPromptVisible) {
        AlertDialog(
            onDismissRequest = { yashiPromptVisible = false },
            title = { Text(stringResource(R.string.server_yashi_missing_title)) },
            text = { Text(stringResource(R.string.server_yashi_missing_body)) },
            confirmButton = {
                TextButton(onClick = downloadYashi) {
                    Text(stringResource(R.string.server_yashi_download))
                }
            },
            dismissButton = {
                TextButton(onClick = { yashiPromptVisible = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    if (yashiDownloading) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.server_yashi_downloading)) },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.server_yashi_downloading))
                }
            },
            confirmButton = {},
        )
    }

    val dialogState = adminDialog
    if (dialogState != null) {
        FirstRunAdminDialog(
            state = dialogState,
            onSubmit = viewModel::submitAdminAccount,
            onSkip = viewModel::skipAdminSetup,
            onDismiss = viewModel::dismissAdminDialog,
        )
    }
}

/**
 * Asks for the first admin account. Tanoshi cannot create an admin once users
 * exist, so this is only offered while the server reports no activated user;
 * GraphQL failures from [AdminBootstrap] are surfaced in the dialog body.
 */
@Composable
private fun FirstRunAdminDialog(
    state: AdminDialogState,
    onSubmit: (String, String) -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    var username by rememberSaveable { mutableStateOf("admin") }
    var password by rememberSaveable { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val busy = state.checking || state.submitting
    val usernameError = stringResource(R.string.admin_error_username)
    val passwordError = stringResource(R.string.admin_error_password)

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.admin_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.admin_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.checking) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.admin_checking),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = username,
                        onValueChange = { input ->
                            username = input
                            localError = null
                        },
                        label = { Text(stringResource(R.string.admin_username)) },
                        singleLine = true,
                        enabled = !state.submitting,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { input ->
                            password = input
                            localError = null
                        },
                        label = { Text(stringResource(R.string.admin_password)) },
                        singleLine = true,
                        enabled = !state.submitting,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val error = localError ?: state.error
                    if (error != null) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (state.submitting) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.admin_creating),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanUsername = username.trim()
                    localError = when {
                        cleanUsername.length < 3 -> usernameError
                        password.length < 8 -> passwordError
                        else -> null
                    }
                    if (localError == null) {
                        onSubmit(cleanUsername, password)
                    }
                },
                enabled = !busy,
            ) {
                Text(stringResource(R.string.admin_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip, enabled = !busy) {
                Text(stringResource(R.string.admin_skip))
            }
        },
    )
}
