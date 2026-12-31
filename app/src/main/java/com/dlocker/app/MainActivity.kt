package com.dlocker.app

import android.content.Context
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import java.io.File
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dlocker.app.data.db.DocumentEntity
import com.dlocker.app.data.db.FolderWithCount
import com.dlocker.app.data.db.TagWithCount
import com.dlocker.app.ui.components.A4IdComposerDialog
import com.dlocker.app.ui.components.AmbientVaultBackground
import com.dlocker.app.ui.components.BatchOcriaScanDialog
import com.dlocker.app.ui.components.CreateTagDialog
import com.dlocker.app.ui.components.CustomizeHomeDialog
import com.dlocker.app.ui.components.DLockerBottomBar
import com.dlocker.app.ui.components.DocumentQuickViewDialog
import com.dlocker.app.ui.components.EditFolderAppearanceDialog
import com.dlocker.app.ui.components.ManageDocumentTagsDialog
import com.dlocker.app.ui.components.MoveDocumentDialog
import com.dlocker.app.ui.components.PersonalizeDisplayNameDialog
import com.dlocker.app.ui.components.PhotoEditorDialog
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
    private var suppressAutoLockForExternalFlow: Boolean = false

    fun markExternalFlowStarted() {
        suppressAutoLockForExternalFlow = true
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SUPPRESS_AUTO_LOCK, suppressAutoLockForExternalFlow)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        suppressAutoLockForExternalFlow =
            savedInstanceState?.getBoolean(KEY_SUPPRESS_AUTO_LOCK, false) ?: false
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
        if (!suppressAutoLockForExternalFlow) {
            backgroundTimestampMs = System.currentTimeMillis()
        }
    }

    override fun onStart() {
        super.onStart()
        if (suppressAutoLockForExternalFlow) {
            // Returning from ML Kit Scanner, Camera, File Picker, SAF, Share Sheet, or Google Sign-In:
            // never auto-lock the vault and ensure Master Vault Key stays loaded for immediate saving!
            suppressAutoLockForExternalFlow = false
            backgroundTimestampMs = 0L
            if (viewModel.isUnlocked.value) {
                viewModel.ensureMasterKeyLoadedIfUnlocked()
            }
            return
        }
        if (backgroundTimestampMs > 0L && viewModel.isUnlocked.value) {
            val elapsed = System.currentTimeMillis() - backgroundTimestampMs
            val threshold = viewModel.preferences.value.autoLockDuration.durationMs
            if (elapsed >= threshold) {
                viewModel.lockVault()
            } else {
                viewModel.ensureMasterKeyLoadedIfUnlocked()
            }
        }
    }

    companion object {
        private const val KEY_SUPPRESS_AUTO_LOCK = "dlocker_suppress_auto_lock"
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

private data class EditableFolderTarget(
    val id: Long,
    val name: String,
    val iconName: String,
    val accentColorHex: String,
    val isTagFolder: Boolean = false,
    val tagId: Long? = null
)

private sealed class PendingPhotoEdit {
    abstract val uri: Uri

    data class Upload(
        val folderId: Long,
        override val uri: Uri,
        val slot: String?
    ) : PendingPhotoEdit()

    data class A4Front(override val uri: Uri) : PendingPhotoEdit()
    data class A4Back(override val uri: Uri) : PendingPhotoEdit()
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
    val tagsWithCounts by viewModel.tagsWithCounts.collectAsStateWithLifecycle()
    val allFolders by viewModel.allFolders.collectAsStateWithLifecycle()
    val favoriteDocs by viewModel.favoriteDocs.collectAsStateWithLifecycle()
    val recentDocs by viewModel.recentDocs.collectAsStateWithLifecycle()
    val offlineDocs by viewModel.offlineDocs.collectAsStateWithLifecycle()
    val offlineCount by viewModel.offlineCount.collectAsStateWithLifecycle()
    val syncQueue by viewModel.syncQueue.collectAsStateWithLifecycle()
    val conflicts by viewModel.conflicts.collectAsStateWithLifecycle()
    val largestFiles by viewModel.largestFiles.collectAsStateWithLifecycle()
    val trashDocs by viewModel.trashDocs.collectAsStateWithLifecycle()
    val trashFolders by viewModel.trashFolders.collectAsStateWithLifecycle()
    val driveBytes by viewModel.driveTotalBytes.collectAsStateWithLifecycle()
    val offlineBytes by viewModel.offlineMirrorBytes.collectAsStateWithLifecycle()
    val localOnlyBytes by viewModel.localOnlyBytes.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isSigningInGoogle by viewModel.isSigningInGoogle.collectAsStateWithLifecycle()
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

    // Quick View, Personalize Name, Move, Tags, Folder Edit/Delete, Customize Home & Batch OCRia-nano Dialog States
    var pendingUploadForQuickView by remember { mutableStateOf<Triple<Long, Uri, String?>?>(null) }
    var activeQuickViewDocId by remember { mutableStateOf<Long?>(null) }
    var editingQuickViewDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var renamingDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var movingDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var managingTagsDoc by remember { mutableStateOf<DocumentEntity?>(null) }
    var managingTagsInitialIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showCustomizeHome by remember { mutableStateOf(false) }
    var editingFolderTarget by remember { mutableStateOf<EditableFolderTarget?>(null) }
    var deletingFolderConfirm by remember { mutableStateOf<FolderWithCount?>(null) }
    var deletingTagConfirm by remember { mutableStateOf<TagWithCount?>(null) }
    var showCreateTagDialog by remember { mutableStateOf(false) }
    var showCreateRootFolderDialog by remember { mutableStateOf(false) }
    var batchScanScope by remember { mutableStateOf<Pair<Long?, String>?>(null) }

    LaunchedEffect(managingTagsDoc?.id) {
        val doc = managingTagsDoc
        managingTagsInitialIds = if (doc != null) {
            viewModel.getDocumentTagIds(doc.id)
        } else {
            emptySet()
        }
    }

    fun fallbackFolderId(): Long? =
        rootFolders.firstOrNull()?.id ?: tagsWithCounts.firstOrNull()?.folderId ?: allFolders.firstOrNull()?.id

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

    // Track target folder & slot for file import / camera / scan / A4 ID composer (saveable across camera activity recreation)
    var pendingImportFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingImportSlot by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingUploadCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var a4ComposerFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingA4FrontUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingA4BackUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingA4FrontCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingA4BackCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    // Source chooser dialogs for Upload and Scan (Files + Camera + Smart Scanner)
    var uploadSourceTarget by remember { mutableStateOf<Pair<Long, String?>?>(null) }
    var scanSourceFolderId by remember { mutableStateOf<Long?>(null) }
    // Interactive Photo Editor (Crop / Rotate / Flip / Filters / Adjust) launched right after Camera capture
    var pendingPhotoEdit by remember { mutableStateOf<PendingPhotoEdit?>(null) }

    fun markExternalFlow() {
        (activity as? MainActivity)?.markExternalFlowStarted()
    }

    fun createCameraCaptureUri(prefix: String): Uri {
        val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
        // Clean up any stale captures older than 2 hours
        val cutoff = System.currentTimeMillis() - 2 * 60 * 60 * 1000L
        dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
        val photoFile = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            photoFile
        )
    }

    // File Picker -> opens UploadWithQuickViewDialog so user can scan & create/edit Quick View Card!
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val folderId = pendingImportFolderId ?: fallbackFolderId()
        if (uri != null && folderId != null) {
            pendingUploadForQuickView = Triple(folderId, uri, pendingImportSlot)
        }
        pendingImportSlot = null
    }

    // Camera Capture -> opens interactive PhotoEditorDialog (Crop / Rotate / Filters / Adjust) before UploadWithQuickViewDialog!
    val uploadCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val capturedUri = pendingUploadCameraUriString?.let { Uri.parse(it) }
        val folderId = pendingImportFolderId ?: fallbackFolderId()
        if (captured && capturedUri != null && folderId != null) {
            pendingPhotoEdit = PendingPhotoEdit.Upload(folderId, capturedUri, pendingImportSlot)
        }
        pendingUploadCameraUriString = null
        pendingImportSlot = null
    }

    fun launchFilePickerForFolder(folderId: Long, slot: String?) {
        pendingImportFolderId = folderId
        pendingImportSlot = slot
        markExternalFlow()
        filePickerLauncher.launch(arrayOf("*/*"))
    }

    fun launchCameraForFolder(folderId: Long, slot: String?) {
        runCatching {
            pendingImportFolderId = folderId
            pendingImportSlot = slot
            val captureUri = createCameraCaptureUri("Camera_Doc")
            pendingUploadCameraUriString = captureUri.toString()
            markExternalFlow()
            uploadCameraLauncher.launch(captureUri)
        }.onFailure {
            pendingUploadCameraUriString = null
            viewModel.showMessage("Camera unavailable: ${it.message}")
        }
    }

    // A4 ID Card Front + Back Pickers (Files + Camera) feeding interactive A4IdComposerDialog
    val a4BackPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { backUri ->
        if (backUri != null) {
            pendingA4BackUriString = backUri.toString()
        }
    }

    val a4FrontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { frontUri ->
        if (frontUri != null) {
            pendingA4FrontUriString = frontUri.toString()
        }
    }

    val a4FrontCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val capturedUri = pendingA4FrontCameraUriString?.let { Uri.parse(it) }
        if (captured && capturedUri != null) {
            pendingPhotoEdit = PendingPhotoEdit.A4Front(capturedUri)
        }
        pendingA4FrontCameraUriString = null
    }

    val a4BackCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured ->
        val capturedUri = pendingA4BackCameraUriString?.let { Uri.parse(it) }
        if (captured && capturedUri != null) {
            pendingPhotoEdit = PendingPhotoEdit.A4Back(capturedUri)
        }
        pendingA4BackCameraUriString = null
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
            markExternalFlow()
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
            val firstPageUri = scanResult?.pages?.firstOrNull()?.imageUri
            val targetFolderId = pendingImportFolderId ?: fallbackFolderId()
            if (targetFolderId != null) {
                when {
                    pdfUri != null -> viewModel.importScannedPdfToFolder(targetFolderId, pdfUri)
                    firstPageUri != null -> pendingUploadForQuickView = Triple(targetFolderId, firstPageUri, null)
                }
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
                markExternalFlow()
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
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (currentRoute is AppRoute.MainTabs) 82.dp else 8.dp)
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                when (val route = currentRoute) {
                    is AppRoute.MainTabs -> when (selectedTab) {
                        0 -> VaultHomeScreen(
                            tagsWithCounts = tagsWithCounts,
                            rootFolders = rootFolders,
                            favoriteDocs = favoriteDocs,
                            recentDocs = recentDocs,
                            offlineCount = offlineCount,
                            searchQuery = searchQuery,
                            searchResults = searchResults,
                            lastSyncTimeMillis = prefs.lastSyncTimeMillis,
                            isSyncing = isSyncing,
                            driveConnected = !prefs.driveAccountEmail.isNullOrBlank(),
                            batchScanStatus = batchScanStatus,
                            showSyncBanner = prefs.showHomeSyncBanner,
                            showOfflineTile = prefs.showHomeOfflineTile,
                            showFavorites = prefs.showHomeFavorites,
                            showRecentDocs = prefs.showHomeRecentDocs,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onQuickScanClick = {
                                val target = fallbackFolderId()
                                if (target != null) {
                                    scanSourceFolderId = target
                                } else {
                                    viewModel.showMessage("Create a folder first to scan or upload documents.")
                                }
                            },
                            onSyncNowClick = { startGoogleSignInOrSync() },
                            onQuickLockClick = { viewModel.lockVault() },
                            onCustomizeHomeClick = { showCustomizeHome = true },
                            onOpenTagFolder = { folderId -> navigateTo(AppRoute.FolderDetail(folderId)) },
                            onCreateTagClick = { showCreateTagDialog = true },
                            onEditTag = { tag ->
                                editingFolderTarget = EditableFolderTarget(
                                    id = tag.folderId ?: -1L,
                                    name = tag.name,
                                    iconName = tag.iconName,
                                    accentColorHex = tag.colorHex,
                                    isTagFolder = true,
                                    tagId = tag.id
                                )
                            },
                            onDeleteTag = { tag -> deletingTagConfirm = tag },
                            onOpenFolder = { id -> navigateTo(AppRoute.FolderDetail(id)) },
                            onEditFolder = { folder ->
                                editingFolderTarget = EditableFolderTarget(
                                    id = folder.id,
                                    name = folder.name,
                                    iconName = folder.iconName,
                                    accentColorHex = folder.accentColorHex,
                                    isTagFolder = false
                                )
                            },
                            onDeleteFolder = { folder -> deletingFolderConfirm = folder },
                            onOpenOfflineCollection = { navigateTo(AppRoute.OfflineCollection) },
                            onDocumentTap = ::handleDocumentTap,
                            onViewFullDocument = { docId -> navigateTo(AppRoute.InAppViewer(docId)) },
                            onPersonalizeName = { doc -> renamingDoc = doc },
                            onMoveDocument = { doc -> movingDoc = doc },
                            onManageDocumentTags = { doc -> managingTagsDoc = doc },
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
                            onCreateFolder = { name, mode, localEncrypt, iconName, colorHex, tpl, quickShow ->
                                viewModel.createFolder(
                                    name = name,
                                    parentId = null,
                                    storageMode = mode,
                                    localEncryptionEnabled = localEncrypt,
                                    iconName = iconName,
                                    accentColorHex = colorHex,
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
                            trashDocs = trashDocs,
                            trashFolders = trashFolders,
                            isSyncing = isSyncing,
                            onSyncNow = { startGoogleSignInOrSync() },
                            onCancelQueueItem = viewModel::cancelSyncQueueItem,
                            onResolveKeepLocal = viewModel::resolveConflictKeepLocal,
                            onResolveKeepServer = viewModel::resolveConflictKeepServer,
                            onResolveKeepBoth = viewModel::resolveConflictKeepBoth,
                            onOpenDocumentInApp = { docId -> navigateTo(AppRoute.InAppViewer(docId)) },
                            onRestoreDocument = viewModel::restoreDocument,
                            onDeleteDocumentForever = viewModel::permanentlyDeleteDocument,
                            onRestoreFolder = viewModel::restoreFolder,
                            onDeleteFolderForever = viewModel::permanentlyDeleteFolder
                        )
                        else -> SettingsScreen(
                            prefs = prefs,
                            keyFingerprint = viewModel.cryptoEngine.getKeyFingerprint(),
                            runtimeOAuthInfo = viewModel.getRuntimeOAuthSignatureInfo(),
                            biometricStatus = viewModel.biometricManager.getBiometricStatus(),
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
                                    markExternalFlow()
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
                            onPickSafFolder = {
                                markExternalFlow()
                                safPickerLauncher.launch(null)
                            },
                            onToggleWifiOnly = viewModel::setWifiOnlySync,
                            onTogglePauseSync = viewModel::setSyncPaused,
                            onToggleAutoNaming = viewModel::setAutoNaming,
                            onToggleQuickViewAllDocs = viewModel::setQuickViewEnabled,
                            onOpenBatchOcriaScan = { batchScanScope = null to "entire Vault" },
                            onGoogleSignInAndSync = { startGoogleSignInOrSync() },
                            onGoogleSignOut = viewModel::signOutGoogleAccount,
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
                            val owningTag = tagsWithCounts.firstOrNull { it.folderId == f.id }
                            FolderDetailScreen(
                                folder = f,
                                subfolders = subfolders,
                                documents = docs,
                                onBack = { navigateBack() },
                                onEditCurrentFolder = {
                                    editingFolderTarget = EditableFolderTarget(
                                        id = f.id,
                                        name = f.name,
                                        iconName = f.iconName,
                                        accentColorHex = f.accentColorHex,
                                        isTagFolder = f.isTagFolder,
                                        tagId = owningTag?.id
                                    )
                                },
                                onDeleteCurrentFolder = {
                                    if (owningTag != null) {
                                        viewModel.deleteTag(owningTag.id)
                                    } else {
                                        viewModel.deleteFolder(f.id)
                                    }
                                    navigateBack()
                                },
                                onOpenSubfolder = { subId -> navigateTo(AppRoute.FolderDetail(subId)) },
                                onEditSubfolder = { sub ->
                                    editingFolderTarget = EditableFolderTarget(
                                        id = sub.id,
                                        name = sub.name,
                                        iconName = sub.iconName,
                                        accentColorHex = sub.accentColorHex,
                                        isTagFolder = false
                                    )
                                },
                                onDeleteSubfolder = { sub ->
                                    viewModel.deleteFolder(sub.id)
                                },
                                onDocumentTap = ::handleDocumentTap,
                                onViewFullDocument = { docId -> navigateTo(AppRoute.InAppViewer(docId)) },
                                onPersonalizeName = { doc -> renamingDoc = doc },
                                onMoveDocument = { doc -> movingDoc = doc },
                                onManageDocumentTags = { doc -> managingTagsDoc = doc },
                                onToggleDocumentOffline = { doc, enabled ->
                                    viewModel.toggleDocumentOfflineAvailable(doc.id, enabled)
                                },
                                onOpenOrAddQuickView = ::handleOpenOrAddQuickView,
                                onEditQuickView = { doc -> editingQuickViewDoc = doc },
                                onScanDocWithOcria = viewModel::scanSingleDocumentWithOcria,
                                onDeleteQuickView = viewModel::deleteDocumentQuickView,
                                onBatchScanFolderWithOcria = { batchScanScope = f.id to "folder \"${f.name}\"" },
                                onImportFileClick = { slot ->
                                    uploadSourceTarget = f.id to slot
                                },
                                onScanDocumentClick = {
                                    scanSourceFolderId = f.id
                                },
                                onComposeA4IdCardClick = {
                                    a4ComposerFolderId = f.id
                                    pendingA4FrontUriString = null
                                    pendingA4BackUriString = null
                                },
                                onToggleOfflineMode = { enabled -> viewModel.toggleFolderOffline(f.id, enabled) },
                                onToggleLocalOnlyEncryption = { enabled ->
                                    viewModel.toggleLocalOnlyEncryption(f.id, enabled)
                                },
                                onCreateSubfolder = { name, mode, localEncrypt, iconName, colorHex, tpl, quickShow ->
                                    viewModel.createFolder(
                                        name = name,
                                        parentId = f.id,
                                        storageMode = mode,
                                        localEncryptionEnabled = localEncrypt,
                                        iconName = iconName,
                                        accentColorHex = colorHex,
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
                                onManageTags = { managingTagsDoc = d },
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
                                                markExternalFlow()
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
                        trashFolders = trashFolders,
                        onBack = { navigateBack() },
                        onRestore = viewModel::restoreDocument,
                        onDeleteForever = viewModel::permanentlyDeleteDocument,
                        onRestoreFolder = viewModel::restoreFolder,
                        onDeleteFolderForever = viewModel::permanentlyDeleteFolder
                    )

                    is AppRoute.OfflineCollection -> OfflineAvailableScreen(
                        offlineDocs = offlineDocs,
                        onBack = { navigateBack() },
                        onDocumentTap = ::handleDocumentTap,
                        onViewFullDocument = { docId -> navigateTo(AppRoute.InAppViewer(docId)) },
                        onPersonalizeName = { doc -> renamingDoc = doc },
                        onMoveDocument = { doc -> movingDoc = doc },
                        onManageDocumentTags = { doc -> managingTagsDoc = doc },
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

            if (currentRoute is AppRoute.MainTabs && pendingPhotoEdit == null) {
                Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                    DLockerBottomBar(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }

            // Full-Screen In-App Photo Editor rendered directly in the Activity window
            // so WindowInsets (status bar + navigation bar) are always accurate and bottom buttons never clip!
            pendingPhotoEdit?.let { editTask ->
                val editorTitle = when (editTask) {
                    is PendingPhotoEdit.Upload -> "Edit Captured Photo"
                    is PendingPhotoEdit.A4Front -> "Edit ID Card (Front)"
                    is PendingPhotoEdit.A4Back -> "Edit ID Card (Back)"
                }
                val defaultAspect = when (editTask) {
                    is PendingPhotoEdit.Upload -> null
                    is PendingPhotoEdit.A4Front,
                    is PendingPhotoEdit.A4Back -> 85.6f / 53.98f
                }
                fun commitUri(finalUri: Uri) {
                    when (editTask) {
                        is PendingPhotoEdit.Upload -> {
                            pendingUploadForQuickView = Triple(editTask.folderId, finalUri, editTask.slot)
                        }
                        is PendingPhotoEdit.A4Front -> {
                            pendingA4FrontUriString = finalUri.toString()
                        }
                        is PendingPhotoEdit.A4Back -> {
                            pendingA4BackUriString = finalUri.toString()
                        }
                    }
                    pendingPhotoEdit = null
                }
                PhotoEditorDialog(
                    sourceUri = editTask.uri,
                    title = editorTitle,
                    defaultAspectRatio = defaultAspect,
                    onRetake = {
                        pendingPhotoEdit = null
                        when (editTask) {
                            is PendingPhotoEdit.Upload -> launchCameraForFolder(editTask.folderId, editTask.slot)
                            is PendingPhotoEdit.A4Front -> runCatching {
                                val uri = createCameraCaptureUri("A4_ID_Front")
                                pendingA4FrontCameraUriString = uri.toString()
                                markExternalFlow()
                                a4FrontCameraLauncher.launch(uri)
                            }
                            is PendingPhotoEdit.A4Back -> runCatching {
                                val uri = createCameraCaptureUri("A4_ID_Back")
                                pendingA4BackCameraUriString = uri.toString()
                                markExternalFlow()
                                a4BackCameraLauncher.launch(uri)
                            }
                        }
                    },
                    onUseOriginal = { commitUri(editTask.uri) },
                    onDismiss = { pendingPhotoEdit = null },
                    onApplyEditedUri = { editedUri -> commitUri(editedUri) }
                )
            }
        }
    }

    // 1. Upload with Quick View Card Creation + Personalized Display Name + Tags Dialog
    pendingUploadForQuickView?.let { (folderId, uri, slot) ->
        val owningTagId = tagsWithCounts.firstOrNull { it.folderId == folderId }?.id
        UploadWithQuickViewDialog(
            uri = uri,
            defaultCreateQuickView = prefs.quickViewEnabled,
            availableTags = tagsWithCounts,
            initialSelectedTagIds = setOfNotNull(owningTagId),
            onQuickCreateTag = { tagName -> viewModel.createTagWithFolder(tagName) },
            previewScan = { viewModel.previewScanUriForQuickView(it) },
            onDismiss = { pendingUploadForQuickView = null },
            onConfirmUpload = { displayName, card, tagIds ->
                viewModel.importUriToFolder(folderId, uri, slot, displayName, card, tagIds)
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
                    onManageTags = {
                        activeQuickViewDocId = null
                        managingTagsDoc = doc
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

    // 4B. Manage Document Tags Dialog (Add / Edit / Delete any Tag + assign to document!)
    managingTagsDoc?.let { doc ->
        ManageDocumentTagsDialog(
            document = doc,
            allTags = tagsWithCounts,
            initialTagIds = managingTagsInitialIds,
            onQuickCreateTag = { tagName -> viewModel.createTagWithFolder(tagName) },
            onEditTag = { tag ->
                editingFolderTarget = EditableFolderTarget(
                    id = tag.folderId ?: -1L,
                    name = tag.name,
                    iconName = tag.iconName,
                    accentColorHex = tag.colorHex,
                    isTagFolder = true,
                    tagId = tag.id
                )
            },
            onDeleteTag = { tag -> deletingTagConfirm = tag },
            onDismiss = { managingTagsDoc = null },
            onSave = { selectedTagIds ->
                viewModel.setDocumentTags(doc.id, selectedTagIds)
                managingTagsDoc = null
            }
        )
    }

    // 5. Customize Home Page Dialog (Sections + Add/Edit/Delete Tags & Folders)
    if (showCustomizeHome) {
        CustomizeHomeDialog(
            prefs = prefs,
            tagsWithCounts = tagsWithCounts,
            rootFolders = rootFolders,
            onDismiss = { showCustomizeHome = false },
            onUpdateLayout = viewModel::updateHomeLayout,
            onCreateNewTag = { showCreateTagDialog = true },
            onEditTag = { tag ->
                editingFolderTarget = EditableFolderTarget(
                    id = tag.folderId ?: -1L,
                    name = tag.name,
                    iconName = tag.iconName,
                    accentColorHex = tag.colorHex,
                    isTagFolder = true,
                    tagId = tag.id
                )
            },
            onDeleteTag = { tag -> deletingTagConfirm = tag },
            onReorderFolder = viewModel::reorderRootFolder,
            onEditFolder = { folder ->
                editingFolderTarget = EditableFolderTarget(
                    id = folder.id,
                    name = folder.name,
                    iconName = folder.iconName,
                    accentColorHex = folder.accentColorHex,
                    isTagFolder = false
                )
            },
            onDeleteFolder = { folderId -> viewModel.deleteFolder(folderId) },
            onCreateNewFolder = { showCreateRootFolderDialog = true }
        )
    }

    // 5B. Edit ANY Folder, Subfolder, or Tag + Folder
    editingFolderTarget?.let { target ->
        EditFolderAppearanceDialog(
            initialName = target.name,
            initialIconName = target.iconName,
            initialColorHex = target.accentColorHex,
            dialogTitle = if (target.isTagFolder) "Edit Tag & Folder" else "Edit Folder",
            nameLabel = if (target.isTagFolder) "Tag / Folder Name" else "Folder Name",
            onDismiss = { editingFolderTarget = null },
            onSave = { newName, iconName, colorHex ->
                if (target.isTagFolder && target.tagId != null) {
                    viewModel.updateTag(target.tagId, newName, iconName, colorHex)
                } else {
                    viewModel.updateFolderAppearance(target.id, newName, iconName, colorHex)
                }
                editingFolderTarget = null
            }
        )
    }

    // 5C. Create New Tag (automatically creates its own individual folder)
    if (showCreateTagDialog) {
        CreateTagDialog(
            onDismiss = { showCreateTagDialog = false },
            onCreate = { name, iconName, colorHex, storageMode ->
                viewModel.createTagWithFolder(name, iconName, colorHex, storageMode)
                showCreateTagDialog = false
            }
        )
    }

    // 5D. Delete Folder Confirmation (from Home Bento Card)
    deletingFolderConfirm?.let { folder ->
        AlertDialog(
            onDismissRequest = { deletingFolderConfirm = null },
            title = { Text("Delete Folder \"${folder.name}\"?") },
            text = { Text("Move \"${folder.name}\" and its subfolders to the 30-day Trash Bin?") },
            confirmButton = {
                Button(onClick = {
                    val targetId = folder.id
                    deletingFolderConfirm = null
                    viewModel.deleteFolder(targetId)
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletingFolderConfirm = null }) { Text("Cancel") }
            }
        )
    }

    // 5E. Delete Tag Confirmation (from Home Tag Bento Card)
    deletingTagConfirm?.let { tag ->
        AlertDialog(
            onDismissRequest = { deletingTagConfirm = null },
            title = { Text("Delete Tag \"#${tag.name}\"?") },
            text = { Text("Remove tag #${tag.name} and move its tag folder to Trash? Files saved in other folders remain untouched.") },
            confirmButton = {
                Button(onClick = {
                    val targetTagId = tag.id
                    deletingTagConfirm = null
                    viewModel.deleteTag(targetTagId)
                }) { Text("Delete Tag") }
            },
            dismissButton = {
                TextButton(onClick = { deletingTagConfirm = null }) { Text("Cancel") }
            }
        )
    }

    if (showCreateRootFolderDialog) {
        com.dlocker.app.ui.screens.CreateFolderDialog(
            title = "Create New Folder",
            onDismiss = { showCreateRootFolderDialog = false },
            onConfirm = { name, mode, localEncrypt, iconName, colorHex, tpl, quickShow ->
                viewModel.createFolder(
                    name = name,
                    parentId = null,
                    storageMode = mode,
                    localEncryptionEnabled = localEncrypt,
                    iconName = iconName,
                    accentColorHex = colorHex,
                    template = tpl,
                    isQuickShow = quickShow
                )
                showCreateRootFolderDialog = false
            }
        )
    }

    // 5F. Interactive ID Card A4 Composer Dialog (hidden temporarily while Photo Editor is active on top!)
    if (pendingPhotoEdit == null) {
        a4ComposerFolderId?.let { targetFolderId ->
            val frontUri = pendingA4FrontUriString?.let { Uri.parse(it) }
            val backUri = pendingA4BackUriString?.let { Uri.parse(it) }
            A4IdComposerDialog(
                frontUri = frontUri,
                backUri = backUri,
                onPickFrontFile = {
                    markExternalFlow()
                    a4FrontPickerLauncher.launch("image/*")
                },
                onCaptureFrontCamera = {
                    runCatching {
                        val uri = createCameraCaptureUri("A4_ID_Front")
                        pendingA4FrontCameraUriString = uri.toString()
                        markExternalFlow()
                        a4FrontCameraLauncher.launch(uri)
                    }.onFailure {
                        pendingA4FrontCameraUriString = null
                        viewModel.showMessage("Camera unavailable: ${it.message}")
                    }
                },
                onEditFrontPhoto = {
                    frontUri?.let { pendingPhotoEdit = PendingPhotoEdit.A4Front(it) }
                },
                onPickBackFile = {
                    markExternalFlow()
                    a4BackPickerLauncher.launch("image/*")
                },
                onCaptureBackCamera = {
                    runCatching {
                        val uri = createCameraCaptureUri("A4_ID_Back")
                        pendingA4BackCameraUriString = uri.toString()
                        markExternalFlow()
                        a4BackCameraLauncher.launch(uri)
                    }.onFailure {
                        pendingA4BackCameraUriString = null
                        viewModel.showMessage("Camera unavailable: ${it.message}")
                    }
                },
                onEditBackPhoto = {
                    backUri?.let { pendingPhotoEdit = PendingPhotoEdit.A4Back(it) }
                },
                onDismiss = {
                    a4ComposerFolderId = null
                    pendingA4FrontUriString = null
                    pendingA4BackUriString = null
                },
                onGenerate = { title ->
                    if (frontUri != null && backUri != null) {
                        viewModel.saveA4IdCardPdf(targetFolderId, frontUri, backUri, title)
                        a4ComposerFolderId = null
                        pendingA4FrontUriString = null
                        pendingA4BackUriString = null
                    }
                }
            )
        }
    }

    // 5G. Upload Source Chooser (Upload from Files OR Capture by Camera)
    uploadSourceTarget?.let { (folderId, slot) ->
        DocumentSourceChooserDialog(
            title = if (slot != null) "Add $slot" else "Upload Document",
            subtitle = "Choose how you want to add your document",
            showSmartScanner = false,
            onDismiss = { uploadSourceTarget = null },
            onSmartScanner = {},
            onCaptureCamera = {
                uploadSourceTarget = null
                launchCameraForFolder(folderId, slot)
            },
            onPickFiles = {
                uploadSourceTarget = null
                launchFilePickerForFolder(folderId, slot)
            }
        )
    }

    // 5H. Scan Source Chooser (Smart Document Scanner, Capture by Camera, OR Upload from Files)
    scanSourceFolderId?.let { folderId ->
        DocumentSourceChooserDialog(
            title = "Scan Document",
            subtitle = "Scan multi-page PDF, snap a photo, or import from files",
            showSmartScanner = true,
            onDismiss = { scanSourceFolderId = null },
            onSmartScanner = {
                scanSourceFolderId = null
                launchDocumentScanner(folderId)
            },
            onCaptureCamera = {
                scanSourceFolderId = null
                launchCameraForFolder(folderId, null)
            },
            onPickFiles = {
                scanSourceFolderId = null
                launchFilePickerForFolder(folderId, null)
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

@Composable
private fun DocumentSourceChooserDialog(
    title: String,
    subtitle: String,
    showSmartScanner: Boolean,
    onDismiss: () -> Unit,
    onSmartScanner: () -> Unit,
    onCaptureCamera: () -> Unit,
    onPickFiles: () -> Unit
) {
    val colors = LocalDLockerColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Column {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (showSmartScanner) {
                    SourceOptionTile(
                        icon = Icons.Rounded.DocumentScanner,
                        title = "Smart Document Scanner",
                        description = "Auto-crop, cleanup & save multi-page PDF",
                        accent = colors.accent,
                        onClick = onSmartScanner
                    )
                }
                SourceOptionTile(
                    icon = Icons.Rounded.CameraAlt,
                    title = "Capture by Camera",
                    description = "Take a photo directly with your camera",
                    accent = colors.accent,
                    onClick = onCaptureCamera
                )
                SourceOptionTile(
                    icon = Icons.Rounded.UploadFile,
                    title = "Upload from Files",
                    description = "Pick PDF, image, Word, Excel, or any file",
                    accent = colors.accentSecondary,
                    onClick = onPickFiles
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.textSecondary)
            }
        }
    )
}

@Composable
private fun SourceOptionTile(
    icon: ImageVector,
    title: String,
    description: String,
    accent: Color,
    onClick: () -> Unit
) {
    val colors = LocalDLockerColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = description,
                    color = colors.textSecondary,
                    fontSize = 11.sp
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
