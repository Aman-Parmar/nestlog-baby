package com.singhsec.nestlog

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.singhsec.nestlog.core.ChildData
import com.singhsec.nestlog.core.EntryData
import com.singhsec.nestlog.core.EntryType
import com.singhsec.nestlog.core.ExportFormat
import com.singhsec.nestlog.export.PdfSummary
import com.singhsec.nestlog.ui.Actions
import com.singhsec.nestlog.ui.AppViewModel
import com.singhsec.nestlog.ui.ChartsScreen
import com.singhsec.nestlog.ui.ChildDialog
import com.singhsec.nestlog.ui.ChildHeader
import com.singhsec.nestlog.ui.ConfirmDialog
import com.singhsec.nestlog.ui.EditEntryDialog
import com.singhsec.nestlog.ui.GrowthDialog
import com.singhsec.nestlog.ui.GrowthScreen
import com.singhsec.nestlog.ui.LogDialog
import com.singhsec.nestlog.ui.MoreScreen
import com.singhsec.nestlog.ui.NesthavenTheme
import com.singhsec.nestlog.ui.OnboardingScreen
import com.singhsec.nestlog.ui.PumpStopDialog
import com.singhsec.nestlog.ui.PaywallScreen
import com.singhsec.nestlog.ui.TimelineScreen
import com.singhsec.nestlog.ui.TodayScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab(val label: String, val icon: ImageVector) {
    TODAY("Today", Icons.Filled.Home),
    TIMELINE("Timeline", Icons.Filled.Timeline),
    CHARTS("Charts", Icons.Filled.BarChart),
    GROWTH("Growth", Icons.Filled.ChildCare),
    MORE("More", Icons.Filled.Menu)
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = viewModel()
            val state by vm.state.collectAsState()
            NesthavenTheme(state.settings.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NesthavenRoot(vm, this)
                }
            }
        }
    }
}

@Composable
private fun NesthavenRoot(vm: AppViewModel, activity: FragmentActivity) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
    var showPaywall by remember { mutableStateOf(false) }
    var logType by remember { mutableStateOf<EntryType?>(null) }
    var editEntry by remember { mutableStateOf<EntryData?>(null) }
    var childDialogFor by remember { mutableStateOf<ChildData?>(null) }
    var showAddChild by remember { mutableStateOf(false) }
    var showGrowthDialog by remember { mutableStateOf(false) }
    var deleteChildCandidate by remember { mutableStateOf<ChildData?>(null) }
    var pumpStopEntry by remember { mutableStateOf<EntryData?>(null) }
    var unlocked by remember { mutableStateOf(false) }
    var prompting by remember { mutableStateOf(false) }
    var backgroundedAt by remember { mutableStateOf(0L) }
    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> backgroundedAt = System.currentTimeMillis()
                Lifecycle.Event.ON_START -> {
                    // Re-lock after a minute in the background (brief SAF/billing
                    // trips do not force a re-auth).
                    if (unlocked && backgroundedAt > 0 &&
                        System.currentTimeMillis() - backgroundedAt > 60_000L
                    ) {
                        unlocked = false
                    }
                }
                else -> Unit
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.toast) {
        state.toast?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            vm.toast(null)
        }
    }

    // ---- SAF launchers ----
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                val bundle = vm.exportBundle()
                val json = ExportFormat.toJson(bundle, System.currentTimeMillis())
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Could not open destination")
                    out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess { vm.toast("Backup exported.") }
                .onFailure { vm.toast("Export failed: ${it.message}") }
        }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                val bundle = vm.exportBundle()
                val csv = ExportFormat.entriesToCsv(
                    bundle.entries, bundle.children.associate { it.id to it.name }
                )
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Could not open destination")
                    out.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess { vm.toast("CSV exported.") }
                .onFailure { vm.toast("Export failed: ${it.message}") }
        }
    }
    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri: Uri? ->
        val child = state.selectedChild
        if (uri != null && child != null) scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: throw IllegalStateException("Could not open destination")
                    out.use {
                        PdfSummary.write(
                            it, child, state.entries, state.growth,
                            state.settings.imperial
                        )
                    }
                }
            }.onSuccess { vm.toast("Summary PDF saved.") }
                .onFailure { vm.toast("PDF failed: ${it.message}") }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) scope.launch {
            runCatching {
                val text = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("Could not read file")
                    // Cap import size so a huge/malformed file cannot OOM the app.
                    val maxBytes = 25 * 1024 * 1024
                    val bytes = input.use { stream ->
                        val buffer = ByteArray(64 * 1024)
                        val out = java.io.ByteArrayOutputStream()
                        while (true) {
                            val read = stream.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            if (out.size() > maxBytes) {
                                throw IllegalStateException("File is too large to import")
                            }
                        }
                        out.toByteArray()
                    }
                    String(bytes, Charsets.UTF_8)
                }
                if (text.trimStart().startsWith("{")) {
                    vm.importBundle(ExportFormat.fromJson(text)) { vm.toast(it) }
                } else {
                    vm.importCsvEntries(ExportFormat.entriesFromCsv(text)) { vm.toast(it) }
                }
            }.onFailure { vm.toast("Import failed: ${it.message}") }
        }
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) vm.toast("Notifications off — reminders won't show. Enable in system settings anytime.")
    }

    val actions = Actions(
        onSelectChild = { vm.selectChild(it) },
        onAddChildClick = {
            if (!state.isPro && state.children.isNotEmpty()) showPaywall = true
            else showAddChild = true
        },
        onLogType = { logType = it },
        onQuickDiaper = { subtype ->
            state.selectedChild?.let { child ->
                vm.log(
                    EntryData(
                        childId = child.id, type = EntryType.DIAPER,
                        startMs = System.currentTimeMillis(), subtype = subtype
                    )
                )
                vm.toast("Diaper logged.")
            }
        },
        onStopTimer = { if (it.type == EntryType.PUMP) pumpStopEntry = it else vm.stopTimer(it) },
        onSwitchSide = { vm.switchBreastSide(it) },
        onEditEntry = { editEntry = it },
        onOpenPaywall = { showPaywall = true },
        onToggleMilestone = { key, done -> vm.toggleMilestone(key, done) },
        onAddGrowthClick = { showGrowthDialog = true },
        onDeleteGrowth = { id ->
            state.growth.firstOrNull { it.id == id }?.let { vm.deleteGrowth(it) }
        },
        onUpdateSettings = { vm.updateSettings(it) },
        onExportCsv = { exportCsvLauncher.launch("nesthaven-entries.csv") },
        onExportJson = { exportJsonLauncher.launch("nesthaven-backup.json") },
        onImport = {
            importLauncher.launch(arrayOf("application/json", "text/csv", "text/plain", "*/*"))
        },
        onExportPdf = {
            val safeName = (state.selectedChild?.name ?: "baby")
                .replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "baby" }
            exportPdfLauncher.launch("nesthaven-$safeName-summary.pdf")
        },
        onPurchase = { vm.billing.purchase(activity, it) },
        onRestore = {
            vm.billing.start()
            scope.launch {
                vm.billing.refresh()
                vm.toast(
                    if (vm.state.value.isPro) "Pro restored. Welcome back!"
                    else "No previous Pro purchase found for this Google account."
                )
            }
        },
        onSeedDemo = { vm.seedDemoData() },
        onCreateChild = { name, birthDay -> vm.addChild(name, birthDay) },
        onRenameChild = { childDialogFor = it },
        onDeleteChild = { deleteChildCandidate = it },
        onOpenUrl = { url ->
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }.onFailure { vm.toast("Could not open link.") }
        },
        onRequestNotifications = {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        },
        onSetReminder = { enabled, hours -> vm.setReminder(enabled, hours) },
        onSetAppLock = { enabled ->
            if (!enabled) {
                vm.updateSettings { it.copy(appLock = false) }
            } else {
                val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                val canAuth = BiometricManager.from(activity).canAuthenticate(authenticators)
                if (canAuth == BiometricManager.BIOMETRIC_SUCCESS) {
                    vm.updateSettings { it.copy(appLock = true) }
                } else {
                    vm.toast(
                        "Set a device PIN or fingerprint first — app lock needs one to unlock."
                    )
                }
            }
        }
    )

    if (!state.loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    fun requestUnlock() {
        if (prompting) return
        prompting = true
        promptBiometric(activity) { success ->
            prompting = false
            if (success) unlocked = true
        }
    }
    if (state.settings.appLock && !unlocked) {
        LockScreen(onUnlockRequest = { requestUnlock() })
        LaunchedEffect(Unit) { requestUnlock() }
        return
    }

    if (state.children.isEmpty()) {
        OnboardingScreen(state, actions)
        return
    }

    BackHandler(enabled = showPaywall) { showPaywall = false }

    Scaffold(
        topBar = { ChildHeader(state, actions) },
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t && !showPaywall,
                        onClick = { tab = t; showPaywall = false },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            if (showPaywall) {
                PaywallScreen(state, actions)
            } else when (tab) {
                Tab.TODAY -> TodayScreen(state, actions)
                Tab.TIMELINE -> TimelineScreen(state, actions)
                Tab.CHARTS -> ChartsScreen(state, actions)
                Tab.GROWTH -> GrowthScreen(state, actions)
                Tab.MORE -> MoreScreen(state, actions)
            }
        }
    }

    logType?.let { type ->
        LogDialog(
            type = type,
            state = state,
            onDismiss = { logType = null },
            onLog = { vm.log(it) },
            onStartTimer = { t, side -> vm.startTimer(t, side) }
        )
    }
    editEntry?.let { entry ->
        EditEntryDialog(
            entry = entry,
            state = state,
            onDismiss = { editEntry = null },
            onSave = { vm.updateEntry(it) },
            onDelete = { vm.deleteEntry(it) }
        )
    }
    if (showAddChild) {
        ChildDialog(
            existing = null,
            onDismiss = { showAddChild = false },
            onSave = { name, birthDay -> vm.addChild(name, birthDay) }
        )
    }
    childDialogFor?.let { child ->
        ChildDialog(
            existing = child,
            onDismiss = { childDialogFor = null },
            onSave = { name, birthDay -> vm.renameChild(child, name, birthDay) }
        )
    }
    if (showGrowthDialog) {
        GrowthDialog(
            state = state,
            onDismiss = { showGrowthDialog = false },
            onSave = { vm.addGrowth(it) }
        )
    }
    pumpStopEntry?.let { entry ->
        PumpStopDialog(
            state = state,
            onDismiss = { pumpStopEntry = null },
            onStop = { amount -> vm.stopTimer(entry, amount) }
        )
    }
    deleteChildCandidate?.let { child ->
        ConfirmDialog(
            title = "Delete ${child.name}?",
            body = "This permanently deletes ${child.name}'s profile and every entry on " +
                "this phone. Export a backup first if you might want the records. " +
                "This cannot be undone.",
            confirmLabel = "Delete",
            onDismiss = { deleteChildCandidate = null },
            onConfirm = { vm.deleteChild(child) }
        )
    }
}

@Composable
private fun LockScreen(onUnlockRequest: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(80.dp))
        Icon(
            Icons.Filled.Lock, contentDescription = null,
            modifier = Modifier.height(48.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(16.dp))
        Text("Nesthaven is locked", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            "Your baby's logbook stays private on this phone.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onUnlockRequest) { Text("Unlock") }
    }
}

private fun promptBiometric(activity: FragmentActivity, onResult: (Boolean) -> Unit) {
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    val canAuth = BiometricManager.from(activity).canAuthenticate(authenticators)
    if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
        // No biometric/PIN enrolled: don't lock the parent out of their own logbook.
        onResult(true)
        return
    }
    val prompt = BiometricPrompt(
        activity,
        ContextCompat.getMainExecutor(activity),
        object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(
                result: BiometricPrompt.AuthenticationResult
            ) {
                onResult(true)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                onResult(false)
            }
        }
    )
    val info = BiometricPrompt.PromptInfo.Builder()
        .setTitle("Unlock Nesthaven")
        .setSubtitle("Confirm it's you to open the logbook")
        .setAllowedAuthenticators(authenticators)
        .build()
    prompt.authenticate(info)
}
