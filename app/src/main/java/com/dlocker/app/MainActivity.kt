package com.dlocker.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.graphics.Color as AndroidColor
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderWithCount
import com.dlocker.app.ui.components.AmbientVaultBackground
import com.dlocker.app.ui.components.BatchOcriaScanDialog
import com.dlocker.app.ui.components.CustomizeHomeDialog
import com.dlocker.app.ui.components.DLockerBottomBar
import com.dlocker.app.ui.components.DocumentQuickViewDialog
import com.dlocker.app.ui.components.EditFolderAppearanceDialog
import com.dlocker.app.ui.components.MoveDocumentDialog
import com.dlocker.app.ui.components.PersonalizeDisplayNameDialog
import com.dlocker.app.ui.components.QuickViewEditorDialog
import com.dlocker.app.ui.components.UploadWithQuickViewDialog
import com.dlocker.app.ui.screens.AnimatedSplashScreen
import com.dlocker.app.ui.screens.FolderDetailScreen
import com.dlocker.app.ui.screens.InAppViewerScreen
import com.dlocker.app.ui.screens.LockScreen
import com.dlocker.app.ui.screens.OfflineAvailableScreen
import com.dlocker.app.ui.screens.SettingsScreen
import com.dlocker.app.ui.screens.SyncHubScreen
import com.dlocker.app.ui.screens.TrashBinScreen
import com.dlocker.app.ui.screens.VaultHomeScreen
import com.dlocker.app.ui.theme.DLockerTheme
import com.dlocker.app.ui.theme.LocalDLockerColors
import com.dlocker.app.ui.viewmodel.DLockerViewModel
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private val viewModel: DLockerViewModel by viewModels()
    private var backgroundTimestampMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()

            // Enforce FLAG_SECURE reactively whenever preference changes
            LaunchedEffect(prefs.flagSecureEnabled) {
                if (prefs.flagSecureEnabled) {
                    window.setFlags(
                        WindowManager.LayoutParams.FLAG_SECURE,
                        WindowManager.LayoutParams.FLAG_SECURE
                    )
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            DLockerTheme(
                themeId = prefs.themeId,
                themeMode = prefs.themeMode,
                highContrast = prefs.highContrast
            ) {
                val isLightTheme = LocalDLockerColors.current.isLight
                LaunchedEffect(isLightTheme) {
                    val barStyle = if (isLightTheme) {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    }
                    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                }

                DLockerAppRoot(
                    activity = this,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    override fun onStop() {
        super.onStop()
        backgroundTimestampMs = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (backgroundTimestampMs > 0L && viewModel.isUnlocked.value) {
            val elapsed = System.currentTimeMillis() - backgroundTimestampMs
            val threshold = viewModel.preferences.value.autoLockDuration.durationMs
            if (elapsed >= threshold) {
                viewModel.lockVault()
            }
        }
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent == null) return
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (uri != null) uris.add(uri)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (list != null) uris.addAll(list)
            }
        }
        if (uris.isNotEmpty()) {
            viewModel.enqueueIncomingSharedUris(uris)
        }
    }
}

private sealed class AppRoute {
    data object MainTabs : AppRoute()
    data class FolderDetail(val folderId: Long) : AppRoute()
    data class InAppViewer(val documentId: Long) : AppRoute()
    data object TrashBin : AppRoute()
    data object OfflineCollection : AppRoute()
}

@Composable
private fun DLockerAppRoot(
    activity: FragmentActivity,
    viewModel: DLockerViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val rootFolders by viewModel.rootFolders.collectAsStateWithLifecycle()
    val allFolders by viewModel.allFolders.collectAsStateWithLifecycle()
    val favoriteDocs by viewModel.favoriteDocs.collectAsStateWithLifecycle()
    val recentDocs by viewModel.recentDocs.collectAsStateWithLifecycle()
    val offlineDocs by viewModel.offlineDocs.collectAsStateWithLifecycle()
    val offlineCount by viewModel.offlineCount.collectAsStateWithLifecycle()
    val syncQueue by viewModel.syncQueue.collectAsStateWithLifecycle()
    val conflicts by viewModel.conflicts.collectAsStateWithLifecycle()
    val largestFiles by viewModel.largestFiles.collectAsStateWithLifecycle()
    val trashDocs by viewModel.trashDocs.collectAsStateWithLifecycle()
    val driveBytes by viewModel.driveTotalBytes.collectAsStateWithLifecycle()
    val offlineBytes by viewModel.offlineMirrorBytes.collectAsStateWithLifecycle()
    val localOnlyBytes by viewModel.localOnlyBytes.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isSigningInGoogle by viewModel.isSigningInGoogle.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val updateDownloadProgress by viewModel.updateDownloadProgress.collectAsStateWithLifecycle()
    val batchScanStatus by viewModel.batchScanStatus.collectAsStateWithLifecycle()
    val incomingSharedUris by viewModel.incomingSharedUris.collectAsStateWithLifecycle()

    var showAnimatedSplash by rememberSaveable { mutableStateOf(true) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var routeStack by remember { mutableStateOf<List<AppRoute>>(listOf(AppRoute.MainTabs)) }
    val currentRoute = routeStack.last()

    if (showAnimatedSplash) {
        AnimatedSplashScreen(
            onFinished = { showAnimatedSplash = false }
        )
        return
    }

    // Quick View, Personalize Name, Move, Customize Home & Batch OCRia-nano Dialog States
    var pendingUploadForQuickView by remember { mutableStateOf<Triple<Long, Uri, String?>?>(null) }
    var activeQuickViewDocId by remember { mutableStateOf<Long?>(null) }
    var editingQuickViewDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var renamingDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var movingDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var showCustomizeHome by remember { mutableStateOf(false) }
    var editingFolderAppearance by remember { mutableStateOf<FolderWithCount?>(null) }
    var showCreateRootFolderDialog by remember { mutableStateOf(false) }
    var batchScanScope by remember { mutableStateOf<Pair<Long?, String>?>(null) }

    fun navigateTo(route: AppRoute) {
        routeStack = routeStack + route
    }

    fun navigateBack() {
        if (routeStack.size > 1) {
            routeStack = routeStack.dropLast(1)
        } else if (selectedTab != 0) {
            selectedTab = 0
        }
    }

    // Intercept Android System Back Button/Gesture so pressing Back ALWAYS returns to previous screen / App Home Page
    // instead of exiting straight to the mobile phone home screen!
    val canHandleBackInApp = routeStack.size > 1 || selectedTab != 0 || searchQuery.isNotBlank()
    BackHandler(enabled = canHandleBackInApp) {
        when {
            routeStack.size > 1 -> routeStack = routeStack.dropLast(1)
            selectedTab != 0 -> selectedTab = 0
            searchQuery.isNotBlank() -> viewModel.setSearchQuery("")
        }
    }

    fun handleDocumentTap(doc: DocumentEntity) {
        if (prefs.quickViewEnabled && !doc.quickViewJson.isNullOrBlank()) {
            activeQuickViewDocId = doc.id
        } else {
            navigateTo(AppRoute.InAppViewer(doc.id))
        }
    }

    fun handleOpenOrAddQuickView(doc: DocumentEntity) {
        if (!doc.quickViewJson.isNullOrBlank()) {
            activeQuickViewDocId = doc.id
        } else {
            editingQuickViewDoc = doc
        }
    }

    // Track target folder & slot for file import / scan / A4 ID composer
    var pendingImportFolderId by remember { mutableStateOf<Long?>(null) }
    var pendingImportSlot by remember { mutableStateOf<String?>(null) }
    var pendingA4FrontUri by remember { mutableStateOf<Uri?>(null) }

    // File Picker -> opens UploadWithQuickViewDialog so user can scan & create/edit Quick View Card!
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val folderId = pendingImportFolderId ?: rootFolders.firstOrNull()?.id
        if (uri != null && folderId != null) {
            pendingUploadForQuickView = Triple(folderId, uri, pendingImportSlot)
        }
        pendingImportSlot = null
    }

    // A4 ID Card Front + Back Image Picker
    val a4BackPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { backUri ->
        val frontUri = pendingA4FrontUri
        val folderId = pendingImportFolderId ?: rootFolders.firstOrNull()?.id
        if (frontUri != null && backUri != null && folderId != null) {
            viewModel.saveA4IdCardPdf(folderId, frontUri, backUri, "ID_Card")
        }
        pendingA4FrontUri = null
    }

    val a4FrontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { frontUri ->
        if (frontUri != null) {
            pendingA4FrontUri = frontUri
            viewModel.showMessage("Front selected — now choose Back side of ID Card")
            a4BackPickerLauncher.launch("image/*")
        }
    }

    // SAF Directory Picker (`ACTION_OPEN_DOCUMENT_TREE`)
    val safPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            viewModel.setSafTreeUri(treeUri.toString())
        }
    }

    // Native Google Sign-In & Drive OAuth2 Authorization Launcher
    val googleAuthLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.handleGoogleAuthResult(activity, result.resultCode, result.data)
    }

    fun startGoogleSignInOrSync() {
        viewModel.initiateGoogleSignInAndSync(activity) { intentSenderReq ->
            googleAuthLauncher.launch(intentSenderReq)
        }
    }

    // ML Kit Document Scanner (SCANNER_MODE_FULL with on-device AI cleanup)
    val scannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pdfUri = scanResult?.pdf?.uri
            val targetFolderId = pendingImportFolderId ?: rootFolders.firstOrNull()?.id
            if (pdfUri != null && targetFolderId != null) {
                viewModel.importScannedPdfToFolder(targetFolderId, pdfUri)
            }
        }
    }

    fun launchDocumentScanner(targetFolderId: Long?) {
        pendingImportFolderId = targetFolderId
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(20)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF,
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
            .getStartScanIntent(activity)
            .addOnSuccessListener { intentSender ->
                scannerLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
            .addOnFailureListener {
                viewModel.showMessage("Scanner unavailable on this device: ${it.message}")
            }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeStatusMessage()
        }
    }

    if (!isUnlocked) {
        val biometricStatus = viewModel.biometricManager.getBiometricStatus()
        LockScreen(
            isSetupComplete = prefs.vaultSetupComplete,
            biometricStatus = biometricStatus,
            biometricEnabled = prefs.biometricEnabled,
            pinLoginEnabled = prefs.pinLoginEnabled,
            hasPinSet = !prefs.pinHash.isNullOrBlank(),
            statusMessage = statusMessage,
            onSetupVault = { passphrase, pin, enableBio ->
                viewModel.setupNewVault(passphrase, pin, enableBio)
            },
            onImportQrKey = { qr, pin, enableBio ->
                viewModel.importVaultKeyFromQrPayload(qr, pin, enableBio)
            },
            onBiometricUnlock = {
                viewModel.biometricManager.promptBiometric(
                    activity = activity,
                    onSuccess = { viewModel.unlockAfterBiometricSuccess() },
                    onError = { viewModel.showMessage(it) }
                )
            },
            onEnrollBiometric = {
                runCatching {
                    context.startActivity(viewModel.biometricManager.buildBiometricEnrollIntent())
                }.onFailure {
                    viewModel.showMessage("Open Android Settings → Security to enroll Fingerprint / Face.")
                }
            },
            onPinUnlock = { pin -> viewModel.unlockWithPin(pin) },
            onPassphraseUnlock = { pass -> viewModel.unlockWithMasterPassphrase(pass) }
        )
        return
    }

    AmbientVaultBackground {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (currentRoute is AppRoute.MainTabs) {
                    DLockerBottomBar(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (val route = currentRoute) {
                    is AppRoute.MainTabs -> when (selectedTab) {
                        0 -> VaultHomeScreen(
                            rootFolders = rootFolders,
                            favoriteDocs = favoriteDocs,
                            recentDocs = recentDocs,
                            offlineCount = offlineCount,
                            searchQuery = searchQuery,
                            searchResults = searchResults,
                            lastSyncTimeMillis = prefs.lastSyncTimeMillis,
                            isSyncing = isSyncing,
                            driveConnected = !prefs.driveAccountEmail.isNullOrBlank(),
                            availableUpdate = prefs.availableUpdate,
                            updateDownloadProgress = updateDownloadProgress,
                            batchScanStatus = batchScanStatus,
                            showSyncBanner = prefs.showHomeSyncBanner,
                            showOfflineTile = prefs.showHomeOfflineTile,
                            showFavorites = prefs.showHomeFavorites,
                            showRecentDocs = prefs.showHomeRecentDocs,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onQuickScanClick = { launchDocumentScanner(rootFolders.firstOrNull()?.id) },
                            onSyncNowClick = { startGoogleSignInOrSync() },
                            onQuickLockClick = { viewModel.lockVault() },
                            onCustomizeHomeClick = { showCustomizeHome = true },
                            onDownloadUpdateClick = {
                                viewModel.downloadAndInstallAvailableUpdate { intent ->
                                    context.startActivity(intent)
                                }
                            },
                            onOpenFolder = { id -> navigateTo(AppRoute.FolderDetail(id)) },
                            onOpenOfflineCollection = { navigateTo(AppRoute.OfflineCollection) },
                            onDocumentTap = ::handleDocumentTap,
                            onViewFullDocument = { docId -> navigateTo(AppRoute.InAppViewer(docId)) },
                            onPersonalizeName = { doc -> renamingDoc = doc },
                            onMoveDocument = { doc -> movingDoc = doc },
                            onToggleDocumentOffline = { doc, enabled ->
                                viewModel.toggleDocumentOfflineAvailable(doc.id, enabled)
                            },
                            onOpenOrAddQuickView = ::handleOpenOrAddQuickView,
                            onEditQuickView = { doc -> editingQuickViewDoc = doc },
                            onScanDocWithOcria = viewModel::scanSingleDocumentWithOcria,
                            onDeleteQuickView = viewModel::deleteDocumentQuickView,
                            onBatchScanAllDocs = { batchScanScope = null to "entire Vault" },
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDeleteDocument = viewModel::softDeleteDocument,
                            onOpenTrash = { navigateTo(AppRoute.TrashBin) },
                            onCreateFolder = { name, mode, localEncrypt, tpl, quickShow ->
                                viewModel.createFolder(
                                    name = name,
                                    parentId = null,
                                    storageMode = mode,
                                    localEncryptionEnabled = localEncrypt,
                                    iconName = tpl.defaultIcon,
                                    accentColorHex = tpl.defaultAccentHex,
                                    template = tpl,
                                    isQuickShow = quickShow
                                )
                            }
                        )
                        1 -> SyncHubScreen(
                            driveTotalBytes = driveBytes,
                            offlineMirrorBytes = offlineBytes,
                            localOnlyBytes = localOnlyBytes,
                            syncQueue = syncQueue,
                            conflicts = conflicts,
                            largestFiles = largestFiles,
                            isSyncing = isSyncing,
                            onSyncNow = { startGoogleSignInOrSync() },
                            onCancelQueueItem = viewModel::cancelSyncQueueItem,
                            onResolveKeepLocal = viewModel::resolveConflictKeepLocal,
                            onResolveKeepServer = viewModel::resolveConflictKeepServer,
                            onResolveKeepBoth = viewModel::resolveConflictKeepBoth,
                            onOpenDocumentInApp = { docId -> navigateTo(AppRoute.InAppViewer(docId)) }
                        )
                        else -> SettingsScreen(
                            prefs = prefs,
                            keyFingerprint = viewModel.cryptoEngine.getKeyFingerprint(),
                            runtimeOAuthInfo = viewModel.getRuntimeOAuthSignatureInfo(),
                            biometricStatus = viewModel.biometricManager.getBiometricStatus(),
                            isCheckingUpdate = isCheckingUpdate,
                            updateDownloadProgress = updateDownloadProgress,
                            isSigningInGoogle = isSigningInGoogle,
                            isOcriaBundled = viewModel.isInbuiltOcriaReady(),
                            batchScanStatus = batchScanStatus,
                            generateQrBitmap = { runCatching { viewModel.cryptoEngine.generateVaultKeyQrBitmap() }.getOrNull() },
                            exportQrPayload = { runCatching { viewModel.cryptoEngine.exportQrTransferPayload() }.getOrNull() },
                            onSelectTheme = viewModel::setTheme,
                            onSelectThemeMode = viewModel::setThemeMode,
                            onToggleHighContrast = viewModel::setHighContrast,
                            onToggleBlurFx = viewModel::setEncryptedBlurFx,
                            onToggleFlagSecure = viewModel::setFlagSecure,
                            onToggleBiometric = viewModel::setBiometricEnabled,
                            onEnrollOrAddBiometric = {
                                runCatching {
                                    context.startActivity(viewModel.biometricManager.buildBiometricEnrollIntent())
                                }.onFailure {
                                    viewModel.showMessage("Open Android Settings → Security to add or remove biometrics.")
                                }
                            },
                            onRemoveBiometric = viewModel::removeBiometricLogin,
                            onTogglePinLogin = viewModel::setPinLoginEnabled,
                            onAddOrChangePin = viewModel::addOrUpdatePin,
                            onRemovePin = viewModel::removePin,
                            onSelectAutoLock = viewModel::setAutoLockDuration,
                            onPickSafFolder = { safPickerLauncher.launch(null) },
                            onToggleWifiOnly = viewModel::setWifiOnlySync,
                            onTogglePauseSync = viewModel::setSyncPaused,
                            onToggleAutoNaming = viewModel::setAutoNaming,
                            onToggleQuickViewAllDocs = viewModel::setQuickViewEnabled,
                            onOpenBatchOcriaScan = { batchScanScope = null to "entire Vault" },
                            onGoogleSignInAndSync = { startGoogleSignInOrSync() },
                            onGoogleSignOut = viewModel::signOutGoogleAccount,
                            onToggleDailyAutoUpdate = viewModel::setDailyAutoUpdateEnabled,
                            onCheckUpdatesNow = viewModel::checkForUpdatesNow,
                            onDownloadAndInstallUpdate = {
                                viewModel.downloadAndInstallAvailableUpdate { intent ->
                                    context.startActivity(intent)
                                }
                            },
                            onOpenTrashBin = { navigateTo(AppRoute.TrashBin) },
                            onShowMessage = viewModel::showMessage
                        )
                    }

                    is AppRoute.FolderDetail -> {
                        val folder by viewModel.observeFolder(route.folderId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val subfolders by viewModel.observeChildFolders(route.folderId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())
                        val docs by viewModel.observeFolderDocuments(route.folderId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())

                        folder?.let { f ->
                            FolderDetailScreen(
                                folder = f,
                                subfolders = subfolders,
                                documents = docs,
                                onBack = { navigateBack() },
                                onOpenSubfolder = { subId -> navigateTo(AppRoute.FolderDetail(subId)) },
                                onDocumentTap = ::handleDocumentTap,
                                onViewFullDocument = { docId -> navigateTo(AppRoute.InAppViewer(docId)) },
                                onPersonalizeName = { doc -> renamingDoc = doc },
                                onMoveDocument = { doc -> movingDoc = doc },
                                onToggleDocumentOffline = { doc, enabled ->
                                    viewModel.toggleDocumentOfflineAvailable(doc.id, enabled)
                                },
                                onOpenOrAddQuickView = ::handleOpenOrAddQuickView,
                                onEditQuickView = { doc -> editingQuickViewDoc = doc },
                                onScanDocWithOcria = viewModel::scanSingleDocumentWithOcria,
                                onDeleteQuickView = viewModel::deleteDocumentQuickView,
                                onBatchScanFolderWithOcria = { batchScanScope = f.id to "folder \"${f.name}\"" },
                                onImportFileClick = { slot ->
                                    pendingImportFolderId = f.id
                                    pendingImportSlot = slot
                                    filePickerLauncher.launch(arrayOf("*/*"))
                                },
                                onScanDocumentClick = { launchDocumentScanner(f.id) },
                                onComposeA4IdCardClick = {
                                    pendingImportFolderId = f.id
                                    viewModel.showMessage("Select Front side of ID Card")
                                    a4FrontPickerLauncher.launch("image/*")
                                },
                                onToggleOfflineMode = { enabled -> viewModel.toggleFolderOffline(f.id, enabled) },
                                onToggleLocalOnlyEncryption = { enabled ->
                                    viewModel.toggleLocalOnlyEncryption(f.id, enabled)
                                },
                                onCreateSubfolder = { name, mode, localEncrypt, tpl, quickShow ->
                                    viewModel.createFolder(
                                        name = name,
                                        parentId = f.id,
                                        storageMode = mode,
                                        localEncryptionEnabled = localEncrypt,
                                        iconName = tpl.defaultIcon,
                                        accentColorHex = tpl.defaultAccentHex,
                                        template = tpl,
                                        isQuickShow = quickShow
                                    )
                                },
                                onSaveMetadata = { fields, cn -> viewModel.saveFolderMetadata(f.id, fields, cn) },
                                onToggleFavorite = viewModel::toggleFavorite,
                                onDeleteDocument = viewModel::softDeleteDocument,
                                onShowMessage = viewModel::showMessage
                            )
                        }
                    }

                    is AppRoute.InAppViewer -> {
                        val doc by viewModel.observeDocument(route.documentId)
                            .collectAsStateWithLifecycle(initialValue = null)
                        val versions by viewModel.observeDocumentVersions(route.documentId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())

                        doc?.let { d ->
                            InAppViewerScreen(
                                document = d,
                                versions = versions,
                                loadBytes = { viewModel.loadDecryptedDocumentBytes(d) },
                                onBack = { navigateBack() },
                                onPersonalizeName = { renamingDoc = d },
                                onMoveToFolder = { movingDoc = d },
                                onToggleOfflineAvailable = { enabled ->
                                    viewModel.toggleDocumentOfflineAvailable(d.id, enabled)
                                },
                                onOpenQuickView = { handleOpenOrAddQuickView(d) },
                                onPrint = { decrypted ->
                                    viewModel.exportManager.printDocument(
                                        context = context,
                                        originalFileName = d.fileName,
                                        mimeType = d.mimeType,
                                        decryptedBytes = decrypted
                                    )
                                },
                                onShareExport = { options ->
                                    scope.launch {
                                        viewModel.prepareShareIntent(d, options)
                                            .onSuccess { shareIntent ->
                                                context.startActivity(
                                                    Intent.createChooser(shareIntent, "Share ${d.fileName}")
                                                )
                                            }
                                            .onFailure {
                                                viewModel.showMessage("Share failed: ${it.message}")
                                            }
                                    }
                                },
                                onShowMessage = viewModel::showMessage
                            )
                        }
                    }

                    is AppRoute.TrashBin -> TrashBinScreen(
                        trashDocs = trashDocs,
                        onBack = { navigateBack() },
                        onRestore = viewModel::restoreDocument,
                        onDeleteForever = viewModel::permanentlyDeleteDocument
                    )

                    is AppRoute.OfflineCollection -> OfflineAvailableScreen(
                        offlineDocs = offlineDocs,
                        onBack = { navigateBack() },
                        onDocumentTap = ::handleDocumentTap,
                        onViewFullDocument = { docId -> navigateTo(AppRoute.InAppViewer(docId)) },
                        onPersonalizeName = { doc -> renamingDoc = doc },
                        onMoveDocument = { doc -> movingDoc = doc },
                        onToggleDocumentOffline = { doc, enabled ->
                            viewModel.toggleDocumentOfflineAvailable(doc.id, enabled)
                        },
                        onOpenOrAddQuickView = ::handleOpenOrAddQuickView,
                        onEditQuickView = { doc -> editingQuickViewDoc = doc },
                        onScanDocWithOcria = viewModel::scanSingleDocumentWithOcria,
                        onDeleteQuickView = viewModel::deleteDocumentQuickView,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onDeleteDocument = viewModel::softDeleteDocument
                    )
                }
            }
        }
    }

    // 1. Upload with Quick View Card Creation + Personalized Display Name Dialog
    pendingUploadForQuickView?.let { (folderId, uri, slot) ->
        UploadWithQuickViewDialog(
            uri = uri,
            defaultCreateQuickView = prefs.quickViewEnabled,
            previewScan = { viewModel.previewScanUriForQuickView(it) },
            onDismiss = { pendingUploadForQuickView = null },
            onConfirmUpload = { displayName, card ->
                viewModel.importUriToFolder(folderId, uri, slot, displayName, card)
                pendingUploadForQuickView = null
            }
        )
    }

    // 1B. Personalize Document Display Name Dialog (keeps backend filename untouched!)
    renamingDoc?.let { doc ->
        PersonalizeDisplayNameDialog(
            document = doc,
            onDismiss = { renamingDoc = null },
            onSave = { newDisplayName, syncQuickViewTitle ->
                viewModel.updateDocumentDisplayName(doc.id, newDisplayName, syncQuickViewTitle)
                renamingDoc = null
            }
        )
    }

    // 2. Active Document Quick View Card Dialog (Live-observed so OCRia re-scans refresh immediately!)
    activeQuickViewDocId?.let { qvDocId ->
        val observedDoc by viewModel.observeDocument(qvDocId)
            .collectAsStateWithLifecycle(initialValue = null)
        observedDoc?.let { doc ->
            val parsedCard = viewModel.parseQuickView(doc.quickViewJson)
            if (parsedCard != null) {
                DocumentQuickViewDialog(
                    document = doc,
                    card = parsedCard,
                    onDismiss = { activeQuickViewDocId = null },
                    onViewFullDocument = {
                        activeQuickViewDocId = null
                        navigateTo(AppRoute.InAppViewer(doc.id))
                    },
                    onToggleOfflineAvailable = { enabled ->
                        viewModel.toggleDocumentOfflineAvailable(doc.id, enabled)
                    },
                    onMoveToFolder = {
                        activeQuickViewDocId = null
                        movingDoc = doc
                    },
                    onEditQuickView = {
                        activeQuickViewDocId = null
                        editingQuickViewDoc = doc
                    },
                    onRescanWithOcria = {
                        viewModel.scanSingleDocumentWithOcria(doc.id)
                    },
                    onDeleteQuickView = {
                        activeQuickViewDocId = null
                        viewModel.deleteDocumentQuickView(doc.id)
                    },
                    onShowMessage = viewModel::showMessage
                )
            }
        }
    }

    // 3. Add / Edit Quick View Card Dialog (Manual fields + 1-tap Inbuilt OCRia-nano scan)
    editingQuickViewDoc?.let { doc ->
        QuickViewEditorDialog(
            document = doc,
            initialCard = viewModel.parseQuickView(doc.quickViewJson),
            onAutoScanExisting = { id -> viewModel.scanExistingDocumentForQuickView(id) },
            onDismiss = { editingQuickViewDoc = null },
            onSave = { updatedCard ->
                viewModel.saveDocumentQuickView(doc.id, updatedCard)
                editingQuickViewDoc = null
            },
            onDeleteQuickView = if (!doc.quickViewJson.isNullOrBlank()) {
                {
                    viewModel.deleteDocumentQuickView(doc.id)
                    editingQuickViewDoc = null
                }
            } else null
        )
    }

    // 4. Move Document to Another Folder Dialog
    movingDoc?.let { doc ->
        MoveDocumentDialog(
            document = doc,
            allFolders = allFolders,
            onDismiss = { movingDoc = null },
            onMoveToFolder = { targetFolder ->
                viewModel.moveDocumentToFolder(doc.id, targetFolder.id, targetFolder.name)
                movingDoc = null
            }
        )
    }

    // 5. Customize Home Page Dialog (Sections + Reorder/Edit/Delete Folders)
    if (showCustomizeHome) {
        CustomizeHomeDialog(
            prefs = prefs,
            rootFolders = rootFolders,
            onDismiss = { showCustomizeHome = false },
            onUpdateLayout = viewModel::updateHomeLayout,
            onReorderFolder = viewModel::reorderRootFolder,
            onEditFolder = { folder -> editingFolderAppearance = folder },
            onDeleteFolder = { folderId -> viewModel.deleteFolder(folderId) },
            onCreateNewFolder = { showCreateRootFolderDialog = true }
        )
    }

    editingFolderAppearance?.let { folder ->
        EditFolderAppearanceDialog(
            folder = folder,
            onDismiss = { editingFolderAppearance = null },
            onSave = { newName, iconName, colorHex ->
                viewModel.updateFolderAppearance(folder.id, newName, iconName, colorHex)
                editingFolderAppearance = null
            }
        )
    }

    if (showCreateRootFolderDialog) {
        com.dlocker.app.ui.screens.CreateFolderDialog(
            title = "Create Custom Folder",
            onDismiss = { showCreateRootFolderDialog = false },
            onConfirm = { name, mode, localEncrypt, tpl, quickShow ->
                viewModel.createFolder(
                    name = name,
                    parentId = null,
                    storageMode = mode,
                    localEncryptionEnabled = localEncrypt,
                    iconName = tpl.defaultIcon,
                    accentColorHex = tpl.defaultAccentHex,
                    template = tpl,
                    isQuickShow = quickShow
                )
                showCreateRootFolderDialog = false
            }
        )
    }

    // 6. Batch Scan Already-Uploaded Documents with Inbuilt OCRia-nano Dialog
    batchScanScope?.let { (folderId, scopeLabel) ->
        BatchOcriaScanDialog(
            scopeLabel = scopeLabel,
            isOcriaBundled = viewModel.isInbuiltOcriaReady(),
            onDismiss = { batchScanScope = null },
            onScanAll = { onlyMissing ->
                batchScanScope = null
                viewModel.scanAllUploadedDocumentsWithOcria(
                    folderId = folderId,
                    onlyMissingQuickView = onlyMissing
                )
            }
        )
    }

    // Android Share-Sheet Receiver Dialog ("Save to D Locker")
    if (incomingSharedUris.isNotEmpty() && allFolders.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { viewModel.clearIncomingSharedUris() },
            title = { Text("Save ${incomingSharedUris.size} file(s) to D Locker") },
            text = {
                Column {
                    Text("Choose destination folder (saved in original format):")
                    allFolders.take(8).forEach { folder ->
                        TextButton(
                            onClick = {
                                incomingSharedUris.forEach { uri ->
                                    viewModel.importUriToFolder(folder.id, uri)
                                }
                                viewModel.clearIncomingSharedUris()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(folder.name)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { viewModel.clearIncomingSharedUris() }) { Text("Cancel") }
            }
        )
    }
}
