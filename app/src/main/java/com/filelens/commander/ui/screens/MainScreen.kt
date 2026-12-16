package com.filelens.commander.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.com.filelens.R
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.filelens.commander.ui.util.ShareFiles
import com.filelens.commander.ui.components.BatchScanDialog
import com.filelens.commander.ui.components.FolderDashboardDialog
import com.filelens.commander.ui.components.CommanderToolbar
import com.filelens.commander.ui.components.CopyMoveDialog
import com.filelens.commander.ui.components.DeleteConfirmDialog
import com.filelens.commander.ui.components.FileListPanel
import com.filelens.commander.ui.components.InspectorPanel
import com.filelens.commander.ui.components.NewFolderDialog
import com.filelens.commander.ui.components.RenameDialog
import com.filelens.commander.ui.components.BatchRenameDialog
import com.filelens.commander.ui.components.HashVerifyDialog
import com.filelens.commander.ui.components.SearchInsideDialog
import com.filelens.commander.ui.components.SelectionBar
import com.filelens.commander.viewmodel.BatchScanViewModel
import com.filelens.commander.viewmodel.FolderDashboardViewModel
import com.filelens.commander.viewmodel.CommanderViewModel
import com.filelens.commander.viewmodel.DialogType
import com.filelens.commander.viewmodel.FileListState
import com.filelens.commander.viewmodel.FileListViewModel
import com.filelens.commander.viewmodel.InspectorState
import com.filelens.commander.viewmodel.InspectorViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun MainScreen(
    initialPath: String? = null,
    initialCategory: com.filelens.commander.domain.model.HomeCategory? = null,
    initialInspectPath: String? = null,
    initialRemoteId: String? = null,
    onOpenSettings: () -> Unit = {},
    onCompare: (String, String) -> Unit = { _, _ -> },
    onBrowseSqlite: (String) -> Unit = {},
    onOpenHome: () -> Unit = {},
    fileListViewModel: FileListViewModel = hiltViewModel(),
    inspectorViewModel: InspectorViewModel = hiltViewModel(),
    commanderViewModel: CommanderViewModel = hiltViewModel(),
    batchScanViewModel: BatchScanViewModel = hiltViewModel(),
    folderDashboardViewModel: FolderDashboardViewModel = hiltViewModel(),
    bookmarksViewModel: com.filelens.commander.viewmodel.BookmarksViewModel = hiltViewModel(),
    recentsViewModel: com.filelens.commander.viewmodel.RecentsViewModel = hiltViewModel(),
    remoteOpenBus: com.filelens.commander.data.RemoteOpenBus = androidx.hilt.navigation.compose.hiltViewModel<com.filelens.commander.viewmodel.RemoteOpenBusHolder>().bus
) {
    val fileListState by fileListViewModel.state.collectAsStateWithLifecycle()
    val inspectorState by inspectorViewModel.state.collectAsStateWithLifecycle()
    val commanderState by commanderViewModel.state.collectAsStateWithLifecycle()
    val batchScanState by batchScanViewModel.state.collectAsStateWithLifecycle()
    val folderDashboardState by folderDashboardViewModel.state.collectAsStateWithLifecycle()
    val bookmarks by bookmarksViewModel.bookmarks.collectAsStateWithLifecycle()
    val recentFiles by recentsViewModel.recentFiles.collectAsStateWithLifecycle()
    val frequentFolders by recentsViewModel.frequentFolders.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val mainScope = rememberCoroutineScope()
    val mainSettingsViewModel: com.filelens.commander.viewmodel.SettingsViewModel = hiltViewModel()
    val mainSettings by mainSettingsViewModel.settings.collectAsStateWithLifecycle()
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showRecentsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(remoteOpenBus) {
        remoteOpenBus.events.collect { id -> fileListViewModel.openRemoteConnection(id) }
    }

    // Connect to a remote server passed via navigation argument. We wait
    // for the ViewModel's init to finish (currentPath non-empty, not
    // loading) so the remote navigation cleanly replaces the default.
    var consumedRemote by remember { mutableStateOf(false) }
    LaunchedEffect(initialRemoteId) {
        if (consumedRemote || initialRemoteId.isNullOrBlank()) return@LaunchedEffect
        fileListViewModel.state.first { it.currentPath.isNotEmpty() && !it.isLoading }
        fileListViewModel.openRemoteConnection(initialRemoteId)
        consumedRemote = true
    }

    // Fire the initial Home-tab intent exactly once per navigation entry.
    // We wait until the VM's init coroutine has settled (currentPath set,
    // not loading) so our navigation isn't clobbered by the default
    // "land at home root" navigation that runs on first construction.
    var consumedInitial by remember { mutableStateOf(false) }
    LaunchedEffect(initialPath, initialCategory, initialInspectPath) {
        if (consumedInitial) return@LaunchedEffect
        if (initialCategory == null && initialPath.isNullOrBlank() && initialInspectPath.isNullOrBlank()) {
            return@LaunchedEffect
        }
        // A failed first listing (e.g. no storage access yet when a file was
        // shared in) leaves currentPath empty, so settle on the error too.
        fileListViewModel.state.first { (it.currentPath.isNotEmpty() || it.error != null) && !it.isLoading }
        when {
            initialCategory != null -> fileListViewModel.browseCategory(initialCategory)
            !initialPath.isNullOrBlank() -> fileListViewModel.navigateTo(initialPath)
        }
        if (!initialInspectPath.isNullOrBlank()) {
            // Wait for the listing of the parent folder to land so we have an
            // accurate FileItem to feed the inspector. If the file isn't
            // present (e.g. removed since the caller built the intent) we
            // synthesise a minimal item — the inspector handles missing
            // files gracefully.
            fileListViewModel.state.first { !it.isLoading }
            val file = java.io.File(initialInspectPath)
            val ext = file.extension
            val item = fileListViewModel.state.value.files.firstOrNull { it.path == initialInspectPath }
                ?: com.filelens.commander.domain.model.FileItem(
                    name = file.name,
                    path = initialInspectPath,
                    nodeType = com.filelens.commander.vfs.NodeType.FILE,
                    size = if (file.exists()) file.length() else null,
                    lastModified = if (file.exists()) file.lastModified() else null,
                    isReadable = file.canRead(),
                    fileCategory = com.filelens.commander.domain.model.classifyByExtension(ext),
                    extension = ext
                )
            inspectorViewModel.selectFile(item)
        }
        consumedInitial = true
    }

    val inspectedPath = inspectorState.info?.path
    val inspectionDone = inspectorState.result != null && !inspectorState.isAnalyzing
    LaunchedEffect(inspectedPath, inspectionDone) {
        if (inspectedPath == null || !inspectionDone) return@LaunchedEffect
        // Let the result settle on screen before any rating prompt.
        kotlinx.coroutines.delay(1500)
        (context as? android.app.Activity)?.let {
            com.filelens.commander.ui.util.InAppReview.onInspectionCompleted(it)
        }
    }

    LaunchedEffect(fileListState.remoteNotice) {
        val notice = fileListState.remoteNotice
        if (!notice.isNullOrBlank()) {
            mainScope.launch { snackbarHostState.showSnackbar(notice) }
            fileListViewModel.clearRemoteNotice()
        }
    }

    val bookmarkCurrentFolder: () -> Unit = {
        val path = fileListState.currentPath
        if (path.isNotEmpty()) {
            bookmarksViewModel.add(
                path = path,
                displayName = path.substringAfterLast('/').ifEmpty { "/" }
            )
            mainScope.launch { snackbarHostState.showSnackbar(context.getString(R.string.main_bookmark_added)) }
        }
    }

    if (showBookmarksSheet) {
        com.filelens.commander.ui.components.BookmarksSheet(
            bookmarks = bookmarks,
            onOpen = { bookmark ->
                showBookmarksSheet = false
                fileListViewModel.navigateTo(bookmark.path)
            },
            onRemove = { bookmarksViewModel.remove(it.path) },
            onDismiss = { showBookmarksSheet = false }
        )
    }

    if (showRecentsSheet) {
        com.filelens.commander.ui.components.RecentsSheet(
            recentFiles = recentFiles,
            frequentFolders = frequentFolders,
            onOpenFile = { recent ->
                showRecentsSheet = false
                val parent = recent.path.substringBeforeLast('/', "")
                if (parent.isNotEmpty()) fileListViewModel.navigateTo(parent)
                val item = com.filelens.commander.domain.model.FileItem(
                    name = recent.displayName,
                    path = recent.path,
                    nodeType = com.filelens.commander.vfs.NodeType.FILE,
                    size = null,
                    lastModified = null,
                    isReadable = true,
                    fileCategory = com.filelens.commander.domain.model.classifyByExtension(
                        recent.displayName.substringAfterLast('.', "")
                    ),
                    extension = recent.displayName.substringAfterLast('.', "")
                )
                inspectorViewModel.selectFile(item)
            },
            onOpenFolder = { folder ->
                showRecentsSheet = false
                fileListViewModel.navigateTo(folder.path)
            },
            onClearAll = { recentsViewModel.clear() },
            onDismiss = { showRecentsSheet = false }
        )
    }

    if (batchScanState.active) {
        BatchScanDialog(
            state = batchScanState,
            onCleanAndShareRisky = { batchScanViewModel.cleanAndShareRisky() },
            onShareCleanedZip = { zipPath ->
                val zipFile = File(zipPath)
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    zipFile
                )
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.main_chooser_share_cleaned_files)))
            },
            onClearCleanedZip = { batchScanViewModel.clearCleanedZip() },
            onDismiss = { batchScanViewModel.dismiss() }
        )
    }

    if (folderDashboardState.active) {
        FolderDashboardDialog(
            state = folderDashboardState,
            onDismiss = { folderDashboardViewModel.dismiss() }
        )
    }

    var hashVerifyTarget by remember { mutableStateOf<Pair<String, String>?>(null) }
    hashVerifyTarget?.let { (path, name) ->
        HashVerifyDialog(
            filePath = path,
            fileName = name,
            onDismiss = { hashVerifyTarget = null }
        )
    }

    var showSearchInsideDialog by remember { mutableStateOf(false) }
    if (showSearchInsideDialog) {
        SearchInsideDialog(
            initialQuery = inspectorState.searchQuery,
            hits = inspectorState.searchHits,
            isSearching = inspectorState.isSearching,
            onSearch = { q -> inspectorViewModel.searchInside(q) },
            onDismiss = {
                showSearchInsideDialog = false
                inspectorViewModel.clearSearch()
            }
        )
    }

    LaunchedEffect(Unit) {
        commanderViewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val activity = context as? android.app.Activity
    val windowSizeClass = activity?.let { calculateWindowSizeClass(it) }
    val isExpandedScreen = windowSizeClass?.widthSizeClass == WindowWidthSizeClass.Expanded

    val onOpenWith: () -> Unit = {
        inspectorState.info?.let { info ->
            val file = File(info.path)
            if (file.exists()) {
                try {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, info.mimeType ?: "*/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, context.getString(R.string.main_chooser_open_with)))
                } catch (_: Exception) {
                }
            }
        }
    }

    val onViewOnMap: (Double, Double) -> Unit = { lat, lon ->
        try {
            val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon")
            val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
            context.startActivity(mapIntent)
        } catch (_: Exception) {
        }
    }

    val refreshCurrentDir = { fileListViewModel.refresh() }
    // Honour the "ask before delete" preference: skip the confirm sheet when
    // the user has turned it off. Files still go to .trash/ either way, so
    // even the silent path is fully recoverable from the Trash screen.
    val requestDelete: () -> Unit = {
        if (mainSettings.askBeforeDelete) {
            commanderViewModel.showDialog(DialogType.DELETE)
        } else {
            commanderViewModel.deleteSelected(refreshCurrentDir)
        }
    }
    val onBatchScan = { batchScanViewModel.startScan(fileListState.currentPath) }
    val onFolderDashboard = { folderDashboardViewModel.analyze(fileListState.currentPath) }
    var duplicatesRoot by remember { mutableStateOf<String?>(null) }
    val onFindDuplicatesLocal = { duplicatesRoot = fileListState.currentPath }

    duplicatesRoot?.let { root ->
        com.filelens.commander.ui.components.DuplicatesDialog(
            rootPath = root,
            onDismiss = { duplicatesRoot = null }
        )
    }

    val coroutineScope = rememberCoroutineScope()
    val onShareCleaned: () -> Unit = {
        val path = inspectorState.info?.path
        if (path != null) {
            coroutineScope.launch {
                commanderViewModel.createCleanedCopyAndShare(path) { cleanedPath ->
                    val file = File(cleanedPath)
                    try {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.fileprovider",
                            file
                        )
                        val mime = android.webkit.MimeTypeMap.getSingleton()
                            .getMimeTypeFromExtension(file.extension) ?: "*/*"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = mime
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, context.getString(R.string.main_chooser_share_cleaned)))
                        com.filelens.commander.ui.util.InAppReview.recordSafeShare(context)
                    } catch (_: Exception) {}
                }
            }
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val shortcutsViewModel: com.filelens.commander.viewmodel.ShortcutsViewModel = hiltViewModel()
    val shortcuts by shortcutsViewModel.shortcuts.collectAsStateWithLifecycle()

    val selectedNames = fileListState.files
        .filter { it.path in commanderState.selectedPaths }
        .map { it.name }

    when (commanderState.activeDialog) {
        DialogType.NEW_FOLDER -> NewFolderDialog(
            onConfirm = { name -> commanderViewModel.createFolder(fileListState.currentPath, name, refreshCurrentDir) },
            onDismiss = { commanderViewModel.dismissDialog() }
        )
        DialogType.RENAME -> {
            val selected = commanderState.selectedPaths.firstOrNull()
            val currentName = fileListState.files.find { it.path == selected }?.name ?: ""
            if (selected != null) {
                RenameDialog(
                    currentName = currentName,
                    onConfirm = { newName -> commanderViewModel.rename(selected, newName, refreshCurrentDir) },
                    onDismiss = { commanderViewModel.dismissDialog() }
                )
            }
        }
        DialogType.DELETE -> DeleteConfirmDialog(
            fileNames = selectedNames,
            onConfirm = { commanderViewModel.deleteSelected(refreshCurrentDir) },
            onDismiss = { commanderViewModel.dismissDialog() }
        )
        DialogType.COPY, DialogType.MOVE -> {
            val op = if (commanderState.activeDialog == DialogType.COPY) stringResource(R.string.cmd_copy) else stringResource(R.string.cmd_move)
            CopyMoveDialog(
                operation = op,
                fileNames = selectedNames,
                targetPath = fileListState.currentPath,
                onConfirm = {
                    if (commanderState.activeDialog == DialogType.COPY) {
                        commanderViewModel.copySelected(fileListState.currentPath, refreshCurrentDir)
                    } else {
                        commanderViewModel.moveSelected(fileListState.currentPath, refreshCurrentDir)
                    }
                },
                onDismiss = { commanderViewModel.dismissDialog() }
            )
        }
        DialogType.NONE -> {}
    }

    BackHandler(enabled = !fileListState.isRoot || commanderState.selectedPaths.isNotEmpty() || fileListState.isSearchActive) {
        if (commanderState.selectedPaths.isNotEmpty()) {
            commanderViewModel.clearSelection()
        } else {
            fileListViewModel.navigateUp()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Delete and Tab stay hardcoded — Delete is a universal "remove"
                // alias for the configurable delete binding, Tab is reserved
                // by the focus system.
                if (event.key == Key.Tab) return@onPreviewKeyEvent true
                val triggered = matchShortcut(event, shortcuts)
                if (triggered == null) {
                    // F8 explicitly aliases the delete key in the default map,
                    // but if the user remapped Delete somewhere else we still
                    // want the hardware key to remove the selection.
                    if (event.key == Key.Delete && commanderState.selectedPaths.isNotEmpty()) {
                        requestDelete()
                        return@onPreviewKeyEvent true
                    }
                    return@onPreviewKeyEvent false
                }
                when (triggered) {
                    com.filelens.commander.domain.model.ShortcutAction.VIEW -> {
                        val first = commanderState.selectedPaths.firstOrNull()
                        val item = fileListState.files.find { it.path == first }
                        if (item != null) inspectorViewModel.selectFile(item)
                    }
                    com.filelens.commander.domain.model.ShortcutAction.COPY ->
                        commanderViewModel.showDialog(DialogType.COPY)
                    com.filelens.commander.domain.model.ShortcutAction.MOVE ->
                        commanderViewModel.showDialog(DialogType.MOVE)
                    com.filelens.commander.domain.model.ShortcutAction.NEW_FOLDER ->
                        commanderViewModel.showDialog(DialogType.NEW_FOLDER)
                    com.filelens.commander.domain.model.ShortcutAction.DELETE -> {
                        if (commanderState.selectedPaths.isNotEmpty()) {
                            requestDelete()
                        }
                    }
                    com.filelens.commander.domain.model.ShortcutAction.RENAME ->
                        commanderViewModel.showDialog(DialogType.RENAME)
                    com.filelens.commander.domain.model.ShortcutAction.NAVIGATE_UP ->
                        fileListViewModel.navigateUp()
                    com.filelens.commander.domain.model.ShortcutAction.SELECT_ALL ->
                        commanderViewModel.selectAll(fileListState.files)
                    com.filelens.commander.domain.model.ShortcutAction.REFRESH ->
                        refreshCurrentDir()
                    com.filelens.commander.domain.model.ShortcutAction.UNDO -> {
                        commanderViewModel.restoreLast()
                        refreshCurrentDir()
                    }
                }
                true
            }
    ) {
        if (isExpandedScreen) {
            ExpandedLayout(
                fileListState = fileListState,
                inspectorState = inspectorState,
                commanderState = commanderState,
                fileListViewModel = fileListViewModel,
                inspectorViewModel = inspectorViewModel,
                commanderViewModel = commanderViewModel,
                onOpenWith = onOpenWith,
                onViewOnMap = onViewOnMap,
                onShareCleaned = onShareCleaned,
                onVerifyHash = {
                    val info = inspectorState.info
                    if (info != null) hashVerifyTarget = info.path to info.name
                },
                onBrowseSqlite = {
                    val info = inspectorState.info
                    if (info != null) onBrowseSqlite(info.path)
                },
                onBatchScan = onBatchScan,
                onFolderDashboard = onFolderDashboard,
                onFindDuplicates = onFindDuplicatesLocal,
                onOpenSettings = onOpenSettings,
                onOpenHome = onOpenHome,
                onBookmarkFolder = bookmarkCurrentFolder,
                onShowBookmarks = { showBookmarksSheet = true },
                onShowRecents = { showRecentsSheet = true },
                onRefresh = refreshCurrentDir,
                onSearchInside = { showSearchInsideDialog = true },
                onCompare = onCompare,
                onRequestDelete = requestDelete
            )
        } else {
            CompactLayout(
                fileListState = fileListState,
                inspectorState = inspectorState,
                commanderState = commanderState,
                fileListViewModel = fileListViewModel,
                inspectorViewModel = inspectorViewModel,
                commanderViewModel = commanderViewModel,
                onOpenWith = onOpenWith,
                onViewOnMap = onViewOnMap,
                onShareCleaned = onShareCleaned,
                onVerifyHash = {
                    val info = inspectorState.info
                    if (info != null) hashVerifyTarget = info.path to info.name
                },
                onBrowseSqlite = {
                    val info = inspectorState.info
                    if (info != null) onBrowseSqlite(info.path)
                },
                onBatchScan = onBatchScan,
                onFolderDashboard = onFolderDashboard,
                onFindDuplicates = onFindDuplicatesLocal,
                onOpenSettings = onOpenSettings,
                onOpenHome = onOpenHome,
                onBookmarkFolder = bookmarkCurrentFolder,
                onShowBookmarks = { showBookmarksSheet = true },
                onShowRecents = { showRecentsSheet = true },
                onSearchInside = { showSearchInsideDialog = true },
                onCompare = onCompare,
                onRefresh = refreshCurrentDir,
                onRequestDelete = requestDelete
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactLayout(
    fileListState: FileListState,
    inspectorState: InspectorState,
    commanderState: com.filelens.commander.viewmodel.CommanderState,
    fileListViewModel: FileListViewModel,
    inspectorViewModel: InspectorViewModel,
    commanderViewModel: CommanderViewModel,
    onOpenWith: () -> Unit,
    onViewOnMap: (Double, Double) -> Unit,
    onShareCleaned: () -> Unit,
    onVerifyHash: () -> Unit,
    onBrowseSqlite: () -> Unit,
    onBatchScan: () -> Unit,
    onFolderDashboard: () -> Unit,
    onFindDuplicates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHome: () -> Unit,
    onBookmarkFolder: () -> Unit,
    onShowBookmarks: () -> Unit,
    onShowRecents: () -> Unit,
    onSearchInside: () -> Unit,
    onCompare: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val bottomSheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.Hidden,
        skipHiddenState = false
    )
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = bottomSheetState)

    // Auto-expand the sheet when an inspector target is set programmatically
    // (e.g. App Manager → "Inspect APK" deep link). User taps in the file
    // list already expand the sheet inline; this just catches the deep-link
    // path where there is no tap.
    LaunchedEffect(inspectorState.info?.path) {
        val path = inspectorState.info?.path
        if (path != null && bottomSheetState.currentValue == SheetValue.Hidden) {
            bottomSheetState.expand()
        }
    }

    val selectedItems = fileListState.files.filter { it.path in commanderState.selectedPaths }
    val canCompare = selectedItems.size == 2 && selectedItems.map { it.nodeType }.toSet().size == 1
    val canSingleRename = selectedItems.size == 1
    val canBatchRename = selectedItems.size >= 2 && selectedItems.all { it.nodeType == com.filelens.commander.vfs.NodeType.FILE }
    val canMoveToVault = selectedItems.isNotEmpty() && selectedItems.all { it.nodeType == com.filelens.commander.vfs.NodeType.FILE }
    val triggerCompare = {
        if (selectedItems.size == 2) {
            onCompare(selectedItems[0].path, selectedItems[1].path)
        }
    }
    val triggerMoveToVault = {
        commanderViewModel.moveSelectedToVault { fileListViewModel.refresh() }
    }
    val triggerSingleRename = { commanderViewModel.showDialog(DialogType.RENAME) }
    val canShareSelection = canMoveToVault && !fileListState.isRemote
    val canDeleteSelection = selectedItems.isNotEmpty() && !fileListState.isRemote
    val shareContext = LocalContext.current
    val triggerShare = { ShareFiles.share(shareContext, selectedItems.map { it.path }); Unit }

    var batchRenameTargetsCompact by remember { mutableStateOf<List<String>>(emptyList()) }
    if (batchRenameTargetsCompact.isNotEmpty()) {
        BatchRenameDialog(
            sourcePaths = batchRenameTargetsCompact,
            onDismiss = { batchRenameTargetsCompact = emptyList() },
            onApplied = {
                batchRenameTargetsCompact = emptyList()
                fileListViewModel.refresh()
                commanderViewModel.clearSelection()
            }
        )
    }
    val triggerBatchRename = { batchRenameTargetsCompact = selectedItems.map { it.path } }

    Column(modifier = Modifier.fillMaxSize()) {
        BottomSheetScaffold(
            scaffoldState = scaffoldState,
            sheetPeekHeight = 0.dp,
            sheetContent = {
                InspectorPanel(
                    info = inspectorState.info,
                    result = inspectorState.result,
                    isAnalyzing = inspectorState.isAnalyzing,
                    onOpenWith = onOpenWith,
                    onViewOnMap = onViewOnMap,
                    onShareCleaned = onShareCleaned,
                    onVerifyHash = onVerifyHash,
                    onBrowseSqlite = onBrowseSqlite,
                    onDismiss = {
                        scope.launch { bottomSheetState.hide() }
                        inspectorViewModel.clearSelection()
                    },
                    ignoredRiskIds = ignoredIdsFor(inspectorState),
                    onIgnoreRisk = { risk ->
                        inspectorState.selectedFile?.path?.let { path ->
                            inspectorViewModel.ignoreRisk(path, risk.id)
                        }
                    },
                    onRestoreIgnored = { inspectorViewModel.restoreIgnoredRisks() },
                    onOpenAs = { cat -> inspectorViewModel.openAs(cat) },
                    onReinspect = { inspectorViewModel.reinspect() },
                    onSearchInside = onSearchInside,
                    forcedCategory = inspectorState.forcedCategory,
                    detectedCategory = inspectorState.detectedCategory,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            modifier = Modifier.weight(1f)
        ) {
            FileListPanel(
                currentPath = fileListState.currentPath,
                homePath = fileListState.homePath,
                files = fileListState.files,
                isLoading = fileListState.isLoading,
                isRoot = fileListState.isRoot,
                selectedFilePath = inspectorState.selectedFile?.path,
                selectedPaths = commanderState.selectedPaths,
                sortOrder = fileListState.sortOrder,
                showHidden = fileListState.showHidden,
                errorMessage = fileListState.error,
                isSearchActive = fileListState.isSearchActive,
                searchQuery = fileListState.searchQuery,
                isSearching = fileListState.isSearching,
                onFileClick = { item ->
                    if (commanderState.selectedPaths.isNotEmpty()) {
                        commanderViewModel.toggleSelection(item.path)
                    } else {
                        val navigated = fileListViewModel.onFileClick(item)
                        if (!navigated) {
                            inspectorViewModel.selectFile(item)
                            scope.launch { bottomSheetState.expand() }
                        }
                    }
                },
                onFileLongClick = { item -> commanderViewModel.toggleSelection(item.path) },
                canCompareSelection = canCompare,
                canSingleRename = canSingleRename,
                canBatchRename = canBatchRename,
                canMoveToVault = canMoveToVault,
                canShareSelection = canShareSelection,
                canDeleteSelection = canDeleteSelection,
                onClearSelection = { commanderViewModel.clearSelection() },
                onCompareSelection = triggerCompare,
                onSingleRenameSelection = triggerSingleRename,
                onBatchRenameSelection = triggerBatchRename,
                onMoveToVaultSelection = triggerMoveToVault,
                onShareSelection = triggerShare,
                onDeleteSelection = onRequestDelete,
                onNavigateUp = { fileListViewModel.navigateUp() },
                onSortChanged = { fileListViewModel.setSortOrder(it) },
                onToggleHidden = { fileListViewModel.toggleHiddenFiles() },
                onSearchActiveChanged = { fileListViewModel.setSearchActive(it) },
                onSearchQueryChanged = { fileListViewModel.onSearchQueryChanged(it) },
                onSearchRecursive = { fileListViewModel.searchRecursive(it) },
                onRefresh = onRefresh,
                onBatchScan = onBatchScan,
                onFolderDashboard = onFolderDashboard,
                onFindDuplicates = onFindDuplicates,
                onOpenSettings = onOpenSettings,
                onOpenHome = onOpenHome,
                onBookmarkFolder = onBookmarkFolder,
                onShowBookmarks = onShowBookmarks,
                onShowRecents = onShowRecents,
                onNavigateToPath = { path -> fileListViewModel.navigateTo(path) },
                isRemote = fileListState.isRemote,
                remoteServerLabel = fileListState.remoteServerLabel,
                modifier = Modifier.fillMaxSize()
            )
        }

        CommanderToolbar(
            hasSelection = commanderState.selectedPaths.isNotEmpty(),
            canCompare = canCompare,
            onView = {
                val firstSelected = commanderState.selectedPaths.firstOrNull()
                val item = fileListState.files.find { it.path == firstSelected }
                if (item != null) {
                    inspectorViewModel.selectFile(item)
                    scope.launch { bottomSheetState.expand() }
                }
            },
            onCopy = { commanderViewModel.showDialog(DialogType.COPY) },
            onMove = { commanderViewModel.showDialog(DialogType.MOVE) },
            onNewFolder = { commanderViewModel.showDialog(DialogType.NEW_FOLDER) },
            onDelete = onRequestDelete,
            onRename = {
                if (commanderState.selectedPaths.size >= 2) triggerBatchRename()
                else commanderViewModel.showDialog(DialogType.RENAME)
            },
            onCompare = triggerCompare
        )
    }
}

private fun ignoredIdsFor(state: InspectorState): Set<String> {
    val path = state.selectedFile?.path ?: return emptySet()
    val prefix = "$path::"
    return state.ignoredRiskKeys
        .asSequence()
        .filter { it.startsWith(prefix) }
        .map { it.removePrefix(prefix) }
        .toSet()
}

@Composable
private fun ExpandedLayout(
    fileListState: FileListState,
    inspectorState: InspectorState,
    commanderState: com.filelens.commander.viewmodel.CommanderState,
    fileListViewModel: FileListViewModel,
    inspectorViewModel: InspectorViewModel,
    commanderViewModel: CommanderViewModel,
    onOpenWith: () -> Unit,
    onViewOnMap: (Double, Double) -> Unit,
    onShareCleaned: () -> Unit,
    onVerifyHash: () -> Unit,
    onBrowseSqlite: () -> Unit,
    onBatchScan: () -> Unit,
    onFolderDashboard: () -> Unit,
    onFindDuplicates: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHome: () -> Unit,
    onBookmarkFolder: () -> Unit,
    onShowBookmarks: () -> Unit,
    onShowRecents: () -> Unit,
    onRefresh: () -> Unit,
    onSearchInside: () -> Unit,
    onCompare: (String, String) -> Unit,
    onRequestDelete: () -> Unit
) {
    val settingsViewModel: com.filelens.commander.viewmodel.SettingsViewModel = hiltViewModel()
    val settings by settingsViewModel.settings.collectAsStateWithLifecycle()
    var dualPanel by remember(settings.defaultPanelMode) {
        mutableStateOf(settings.defaultPanelMode == com.filelens.commander.domain.model.PanelMode.DUAL_FILES)
    }
    var activeLeft by remember { mutableStateOf(true) }
    val rightViewModel: FileListViewModel = hiltViewModel(key = "rightPanel")
    val rightState by rightViewModel.state.collectAsStateWithLifecycle()

    val activeFiles = if (activeLeft) fileListState.files else rightState.files
    val selectedItems = activeFiles.filter { it.path in commanderState.selectedPaths }
    val canCompare = selectedItems.size == 2 && selectedItems.map { it.nodeType }.toSet().size == 1
    val canSingleRename = selectedItems.size == 1
    val canBatchRename = selectedItems.size >= 2 && selectedItems.all { it.nodeType == com.filelens.commander.vfs.NodeType.FILE }
    val canMoveToVault = selectedItems.isNotEmpty() && selectedItems.all { it.nodeType == com.filelens.commander.vfs.NodeType.FILE }
    val triggerCompare = {
        if (selectedItems.size == 2) {
            onCompare(selectedItems[0].path, selectedItems[1].path)
        }
    }
    val triggerMoveToVault = {
        commanderViewModel.moveSelectedToVault {
            if (activeLeft) fileListViewModel.refresh() else rightViewModel.refresh()
        }
    }
    val triggerSingleRename = { commanderViewModel.showDialog(DialogType.RENAME) }
    val activeIsRemote = if (activeLeft) fileListState.isRemote else rightState.isRemote
    val canShareSelection = canMoveToVault && !activeIsRemote
    val canDeleteSelection = selectedItems.isNotEmpty() && !activeIsRemote
    val shareContext = LocalContext.current
    val triggerShare = { ShareFiles.share(shareContext, selectedItems.map { it.path }); Unit }

    var batchRenameTargetsExpanded by remember { mutableStateOf<List<String>>(emptyList()) }
    if (batchRenameTargetsExpanded.isNotEmpty()) {
        BatchRenameDialog(
            sourcePaths = batchRenameTargetsExpanded,
            onDismiss = { batchRenameTargetsExpanded = emptyList() },
            onApplied = {
                batchRenameTargetsExpanded = emptyList()
                if (activeLeft) fileListViewModel.refresh() else rightViewModel.refresh()
                commanderViewModel.clearSelection()
            }
        )
    }
    val triggerBatchRename = { batchRenameTargetsExpanded = selectedItems.map { it.path } }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.weight(1f)) {
            FileListPanel(
                currentPath = fileListState.currentPath,
                homePath = fileListState.homePath,
                files = fileListState.files,
                isLoading = fileListState.isLoading,
                isRoot = fileListState.isRoot,
                selectedFilePath = inspectorState.selectedFile?.path,
                selectedPaths = commanderState.selectedPaths,
                sortOrder = fileListState.sortOrder,
                showHidden = fileListState.showHidden,
                errorMessage = fileListState.error,
                isSearchActive = fileListState.isSearchActive,
                searchQuery = fileListState.searchQuery,
                isSearching = fileListState.isSearching,
                onFileClick = { item ->
                    activeLeft = true
                    if (commanderState.selectedPaths.isNotEmpty()) {
                        commanderViewModel.toggleSelection(item.path)
                    } else {
                        val navigated = fileListViewModel.onFileClick(item)
                        if (!navigated) {
                            inspectorViewModel.selectFile(item)
                        }
                    }
                },
                onFileLongClick = { item -> commanderViewModel.toggleSelection(item.path) },
                canCompareSelection = canCompare && activeLeft,
                canSingleRename = canSingleRename && activeLeft,
                canBatchRename = canBatchRename && activeLeft,
                canMoveToVault = canMoveToVault && activeLeft,
                canShareSelection = canShareSelection && activeLeft,
                canDeleteSelection = canDeleteSelection && activeLeft,
                onClearSelection = { commanderViewModel.clearSelection() },
                onCompareSelection = triggerCompare,
                onSingleRenameSelection = triggerSingleRename,
                onBatchRenameSelection = triggerBatchRename,
                onMoveToVaultSelection = triggerMoveToVault,
                onShareSelection = triggerShare,
                onDeleteSelection = onRequestDelete,
                onNavigateUp = { fileListViewModel.navigateUp() },
                onSortChanged = { fileListViewModel.setSortOrder(it) },
                onToggleHidden = { fileListViewModel.toggleHiddenFiles() },
                onSearchActiveChanged = { fileListViewModel.setSearchActive(it) },
                onSearchQueryChanged = { fileListViewModel.onSearchQueryChanged(it) },
                onSearchRecursive = { fileListViewModel.searchRecursive(it) },
                onRefresh = onRefresh,
                onBatchScan = onBatchScan,
                onFolderDashboard = onFolderDashboard,
                onFindDuplicates = onFindDuplicates,
                onOpenSettings = onOpenSettings,
                onOpenHome = onOpenHome,
                onBookmarkFolder = onBookmarkFolder,
                onShowBookmarks = onShowBookmarks,
                onShowRecents = onShowRecents,
                onNavigateToPath = { path -> fileListViewModel.navigateTo(path) },
                isActive = activeLeft || !dualPanel,
                isRemote = fileListState.isRemote,
                remoteServerLabel = fileListState.remoteServerLabel,
                modifier = Modifier.weight(1f)
            )

            VerticalDivider()

            if (dualPanel) {
                FileListPanel(
                    currentPath = rightState.currentPath,
                    homePath = rightState.homePath,
                    files = rightState.files,
                    isLoading = rightState.isLoading,
                    isRoot = rightState.isRoot,
                    selectedFilePath = inspectorState.selectedFile?.path,
                    selectedPaths = commanderState.selectedPaths,
                    sortOrder = rightState.sortOrder,
                    showHidden = rightState.showHidden,
                    errorMessage = rightState.error,
                    isSearchActive = rightState.isSearchActive,
                    searchQuery = rightState.searchQuery,
                    isSearching = rightState.isSearching,
                    onFileClick = { item ->
                        activeLeft = false
                        if (commanderState.selectedPaths.isNotEmpty()) {
                            commanderViewModel.toggleSelection(item.path)
                        } else {
                            val navigated = rightViewModel.onFileClick(item)
                            if (!navigated) {
                                inspectorViewModel.selectFile(item)
                            }
                        }
                    },
                    onFileLongClick = { item -> commanderViewModel.toggleSelection(item.path) },
                    canCompareSelection = canCompare && !activeLeft,
                    canSingleRename = canSingleRename && !activeLeft,
                    canBatchRename = canBatchRename && !activeLeft,
                    canMoveToVault = canMoveToVault && !activeLeft,
                    canShareSelection = canShareSelection && !activeLeft,
                    canDeleteSelection = canDeleteSelection && !activeLeft,
                    onClearSelection = { commanderViewModel.clearSelection() },
                    onCompareSelection = triggerCompare,
                    onSingleRenameSelection = triggerSingleRename,
                    onBatchRenameSelection = triggerBatchRename,
                    onMoveToVaultSelection = triggerMoveToVault,
                    onShareSelection = triggerShare,
                    onDeleteSelection = onRequestDelete,
                    onNavigateUp = { rightViewModel.navigateUp() },
                    onSortChanged = { rightViewModel.setSortOrder(it) },
                    onToggleHidden = { rightViewModel.toggleHiddenFiles() },
                    onSearchActiveChanged = { rightViewModel.setSearchActive(it) },
                    onSearchQueryChanged = { rightViewModel.onSearchQueryChanged(it) },
                    onSearchRecursive = { rightViewModel.searchRecursive(it) },
                    onRefresh = { rightViewModel.refresh() },
                    onOpenSettings = onOpenSettings,
                    onOpenHome = onOpenHome,
                    onBookmarkFolder = onBookmarkFolder,
                    onShowBookmarks = onShowBookmarks,
                    onShowRecents = onShowRecents,
                    onNavigateToPath = { path -> rightViewModel.navigateTo(path) },
                    isActive = !activeLeft,
                    modifier = Modifier.weight(1f)
                )
            } else {
                InspectorPanel(
                    info = inspectorState.info,
                    result = inspectorState.result,
                    isAnalyzing = inspectorState.isAnalyzing,
                    onOpenWith = onOpenWith,
                    onViewOnMap = onViewOnMap,
                    onShareCleaned = onShareCleaned,
                    onVerifyHash = onVerifyHash,
                    onBrowseSqlite = onBrowseSqlite,
                    ignoredRiskIds = ignoredIdsFor(inspectorState),
                    onIgnoreRisk = { risk ->
                        inspectorState.selectedFile?.path?.let { path ->
                            inspectorViewModel.ignoreRisk(path, risk.id)
                        }
                    },
                    onRestoreIgnored = { inspectorViewModel.restoreIgnoredRisks() },
                    onOpenAs = { cat -> inspectorViewModel.openAs(cat) },
                    onReinspect = { inspectorViewModel.reinspect() },
                    onSearchInside = onSearchInside,
                    forcedCategory = inspectorState.forcedCategory,
                    detectedCategory = inspectorState.detectedCategory,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        androidx.compose.material3.HorizontalDivider()
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            androidx.compose.material3.FilterChip(
                selected = dualPanel,
                onClick = {
                    dualPanel = !dualPanel
                    settingsViewModel.setDefaultPanelMode(
                        if (dualPanel) com.filelens.commander.domain.model.PanelMode.DUAL_FILES
                        else com.filelens.commander.domain.model.PanelMode.INSPECTOR
                    )
                },
                label = { androidx.compose.material3.Text(stringResource(if (dualPanel) R.string.main_panel_dual else R.string.main_panel_inspector)) }
            )
        }

        CommanderToolbar(
            hasSelection = commanderState.selectedPaths.isNotEmpty(),
            canCompare = canCompare,
            onView = {
                val firstSelected = commanderState.selectedPaths.firstOrNull()
                val item = fileListState.files.find { it.path == firstSelected }
                if (item != null) inspectorViewModel.selectFile(item)
            },
            onCopy = { commanderViewModel.showDialog(DialogType.COPY) },
            onMove = { commanderViewModel.showDialog(DialogType.MOVE) },
            onNewFolder = { commanderViewModel.showDialog(DialogType.NEW_FOLDER) },
            onDelete = onRequestDelete,
            onRename = {
                if (commanderState.selectedPaths.size >= 2) triggerBatchRename()
                else commanderViewModel.showDialog(DialogType.RENAME)
            },
            onCompare = triggerCompare
        )
    }
}

/**
 * Translate a KeyDown event into a ShortcutAction by walking the binding map.
 * Returns null when nothing matches so the caller can fall through to its
 * default handling (e.g. the Delete hardware key alias).
 */
private fun matchShortcut(
    event: KeyEvent,
    shortcuts: com.filelens.commander.domain.model.ShortcutMap
): com.filelens.commander.domain.model.ShortcutAction? {
    val eventKeyName = event.key.toString().substringAfter(':').substringBefore('(').trim()
    for ((action, binding) in shortcuts) {
        if (binding.ctrl != event.isCtrlPressed) continue
        if (binding.shift != event.isShiftPressed) continue
        if (binding.alt != event.isAltPressed) continue
        if (binding.key.equals(eventKeyName, ignoreCase = true)) return action
    }
    return null
}
