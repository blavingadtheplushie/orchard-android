package ink.blavingad.orchard.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.R
import ink.blavingad.orchard.data.Account
import ink.blavingad.orchard.data.AccountRepository
import ink.blavingad.orchard.data.AppPrefs
import ink.blavingad.orchard.data.ThemeMode
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.ui.CollectMessages
import ink.blavingad.orchard.ui.ConfirmDialog
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.SectionHeader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

// ==================================================================== login

data class LoginUiState(val busy: Boolean = false, val error: String? = null)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val apiFactory: ApiFactory,
    private val accounts: AccountRepository,
) : OrchardViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state

    fun login(baseUrl: String, token: String, onDone: () -> Unit) {
        val url = baseUrl.trim()
        val t = token.trim()
        if (url.isBlank() || t.isBlank()) {
            _state.value = LoginUiState(error = "Enter your instance URL and a token.")
            return
        }
        _state.value = LoginUiState(busy = true)
        viewModelScope.launch {
            try {
                val me = apiFactory.validate(url, t)
                accounts.addAccount(url, t, me)
                _state.value = LoginUiState()
                onDone()
            } catch (e: Exception) {
                val msg = when ((e as? retrofit2.HttpException)?.code()) {
                    401, 403 -> "That token was rejected. Check that it's complete and hasn't expired."
                    404 -> "No Orchard API at that address. Check the URL."
                    else -> e.friendly()
                }
                _state.value = LoginUiState(error = msg)
            }
        }
    }
}

private const val DEFAULT_INSTANCE = "https://orchard.hackclub.com"

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoginScreen(onCancel: (() -> Unit)? = null, viewModel: LoginViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var url by rememberSaveable { mutableStateOf(DEFAULT_INSTANCE) }
    var token by rememberSaveable { mutableStateOf("") }
    var reveal by rememberSaveable { mutableStateOf(false) }
    val submit = { viewModel.login(url, token) { onCancel?.invoke() } }

    Scaffold(contentWindowInsets = WindowInsets.systemBars) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (onCancel != null) {
                Row(Modifier.fillMaxWidth()) {
                    IconButton(onClick = onCancel) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                }
            } else Spacer(Modifier.height(48.dp))
            Spacer(Modifier.height(24.dp))
            Box(
                Modifier.size(112.dp).clip(MaterialShapes.Cookie9Sided.toShape()),
                contentAlignment = Alignment.Center,
            ) {
                Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxSize()) {}
                Image(
                    painterResource(R.drawable.logo),
                    null,
                    Modifier.size(64.dp),
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                )
            }
            Spacer(Modifier.height(24.dp))
            Text(
                if (onCancel == null) "Welcome to Orchard" else "Add an account",
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Deploy, watch and fix your apps from your phone.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))

            OutlinedTextField(
                value = url,
                onValueChange = { url = it.trim() },
                label = { Text("Instance") },
                leadingIcon = { Icon(Icons.Outlined.Public, null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = token,
                onValueChange = { token = it.trim() },
                label = { Text("API token") },
                placeholder = { Text("orch_…") },
                leadingIcon = { Icon(Icons.Outlined.Key, null) },
                trailingIcon = {
                    Row {
                        if (token.isEmpty()) {
                            IconButton(onClick = {
                                scope.launch {
                                    val clip = clipboard.getClipEntry()?.clipData
                                    val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                                    if (!text.isNullOrBlank()) token = text.trim()
                                }
                            }) { Icon(Icons.Outlined.ContentPaste, "Paste") }
                        } else {
                            IconButton(onClick = { reveal = !reveal }) {
                                Icon(if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (reveal) "Hide" else "Show")
                            }
                        }
                    }
                },
                singleLine = true,
                isError = state.error != null,
                visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth(),
            )
            AnimatedVisibility(state.error != null) {
                Text(
                    state.error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            TextButton(
                onClick = { runCatching { uri.openUri(url.trimEnd('/').let { if (it.startsWith("http")) it else "https://$it" } + "/user/settings") } },
                modifier = Modifier.align(Alignment.Start),
            ) {
                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Create a token in your account settings")
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = submit,
                enabled = !state.busy && token.isNotBlank() && url.isNotBlank(),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                if (state.busy) LoadingIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.onPrimary)
                else Text("Sign in", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "The token is encrypted with the Android Keystore and never leaves this device except to talk to your instance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

// ================================================================= settings

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val accounts: AccountRepository,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    val all: StateFlow<List<Account>> = accounts.accounts.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val active: StateFlow<Account?> = accounts.activeAccount.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val prefs: StateFlow<AppPrefs> = accounts.prefs.stateIn(viewModelScope, SharingStarted.Eagerly, AppPrefs())

    fun switchTo(a: Account) = viewModelScope.launch { accounts.setActive(a.id) }
    fun remove(a: Account) = viewModelScope.launch {
        apiFactory.forget(a)
        accounts.removeAccount(a.id)
    }
    fun setTheme(m: ThemeMode) = viewModelScope.launch { accounts.setThemeMode(m) }
    fun setDynamic(b: Boolean) = viewModelScope.launch { accounts.setDynamicColor(b) }
    fun setWrap(b: Boolean) = viewModelScope.launch { accounts.setWrapLogs(b) }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(onAddAccount: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val all by viewModel.all.collectAsStateWithLifecycle()
    val active by viewModel.active.collectAsStateWithLifecycle()
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val uri = LocalUriHandler.current
    val context = LocalContext.current
    var removing by remember { mutableStateOf<Account?>(null) }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { LargeFlexibleTopAppBar(title = { Text("Settings") }) },
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            active?.let { a ->
                item(key = "me") {
                    // A primaryContainer can be light even in a dark Material You
                    // scheme. Provide its matching content colour explicitly.
                    CompositionLocalProvider(
                        LocalContentColor provides MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        OrchardCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Avatar(a, 56)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        a.displayName ?: a.username ?: "You",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        listOfNotNull(a.email ?: a.username, a.host).joinToString(" · "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            FilledTonalButton(onClick = { runCatching { uri.openUri(a.baseUrl) } }, shapes = ButtonDefaults.shapes()) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open dashboard")
                            }
                        }
                    }
                }
            }

            item(key = "acc-h") { SectionHeader("Accounts") }
            items(all, key = { it.id + it.baseUrl }) { a ->
                val isActive = a.id == active?.id && a.baseUrl == active?.baseUrl
                ListItem(
                    headlineContent = { Text(a.displayName ?: a.username ?: a.id) },
                    supportingContent = { Text(a.host) },
                    leadingContent = { Avatar(a, 40) },
                    trailingContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isActive) Icon(Icons.Outlined.CheckCircle, "Active", tint = MaterialTheme.colorScheme.primary)
                            IconButton(onClick = { removing = a }) { Icon(Icons.AutoMirrored.Outlined.Logout, "Sign out") }
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .then(if (!isActive) Modifier.clickableNoRipple { viewModel.switchTo(a) } else Modifier),
                )
            }
            item(key = "acc-add") {
                OutlinedButton(onClick = onAddAccount, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.PersonAdd, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Add account")
                }
            }

            item(key = "look-h") { SectionHeader("Appearance") }
            item(key = "theme") {
                OrchardCard {
                    Text("Theme", style = MaterialTheme.typography.titleSmall)
                    val modes = ThemeMode.entries
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { i, m ->
                            SegmentedButton(
                                selected = prefs.themeMode == m,
                                onClick = { viewModel.setTheme(m) },
                                shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                                icon = {
                                    Icon(
                                        when (m) {
                                            ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                                            ThemeMode.LIGHT -> Icons.Outlined.LightMode
                                            ThemeMode.DARK -> Icons.Outlined.DarkMode
                                        },
                                        null,
                                        Modifier.size(18.dp),
                                    )
                                },
                            ) { Text(m.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        }
                    }
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        SwitchRow("Wallpaper colors", "Use Material You colors instead of Orchard red", prefs.dynamicColor, viewModel::setDynamic)
                    }
                }
            }

            item(key = "about-h") { SectionHeader("About") }
            item(key = "about") {
                OrchardCard {
                    Text("Orchard for Android $version", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "An unofficial client for Orchard, Hack Club's hosting platform.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { runCatching { uri.openUri("https://github.com/blavingadtheplushie/orchard-android") } }) { Text("Source code") }
                        TextButton(onClick = { runCatching { uri.openUri("https://github.com/hackclub/orchard") } }) { Text("Orchard") }
                    }
                }
            }
        }
    }

    removing?.let { a ->
        ConfirmDialog(
            title = "Sign out of ${a.host}?",
            text = "The token for ${a.displayName ?: a.username ?: "this account"} is removed from this device.",
            confirmLabel = "Sign out",
            destructive = true,
            icon = Icons.AutoMirrored.Outlined.Logout,
            onConfirm = { removing = null; viewModel.remove(a) },
            onDismiss = { removing = null },
        )
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
