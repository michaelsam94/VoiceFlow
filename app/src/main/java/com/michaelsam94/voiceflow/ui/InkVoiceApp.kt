package com.michaelsam94.voiceflow.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.michaelsam94.voiceflow.data.local.NoteMode
import com.michaelsam94.voiceflow.ui.screens.CaptureBottomSheet
import com.michaelsam94.voiceflow.ui.screens.LedgerScreen
import com.michaelsam94.voiceflow.ui.screens.NoteDetailScreen
import com.michaelsam94.voiceflow.ui.screens.NotebookScreen
import com.michaelsam94.voiceflow.ui.screens.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable
object NotebookRoute

@Serializable
object LedgerRoute

@Serializable
object SettingsRoute

@Serializable
data class NoteDetailRoute(val noteId: Long)

private enum class TopTab(
    val label: String,
    val route: Any
) {
    NOTEBOOK("Notebook", NotebookRoute),
    LEDGER("Ledger", LedgerRoute),
    SETTINGS("Engine", SettingsRoute)
}

@Composable
fun InkVoiceApp(
    viewModel: InkVoiceViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val notes by viewModel.filteredNotes.collectAsStateWithLifecycle()
    val allNotes by viewModel.allNotes.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val events by viewModel.events.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val noteFilter by viewModel.noteFilter.collectAsStateWithLifecycle()
    val routerSettings by viewModel.routerSettings.collectAsStateWithLifecycle()
    val nanoStatus by viewModel.nanoStatus.collectAsStateWithLifecycle()

    val captureMode by viewModel.captureMode.collectAsStateWithLifecycle()
    val captureInputType by viewModel.captureInputType.collectAsStateWithLifecycle()
    val captureState by viewModel.captureState.collectAsStateWithLifecycle()
    val pipelineState by viewModel.pipelineState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val isReprocessing by viewModel.isReprocessingNote.collectAsStateWithLifecycle()
    val transientMessage by viewModel.transientMessage.collectAsStateWithLifecycle()

    var showCaptureSheet by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(transientMessage) {
        val msg = transientMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearTransientMessage()
        }
    }

    val isDetailRoute = currentDestination?.hasRoute<NoteDetailRoute>() == true

    fun navigateToTopTab(tab: TopTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !isDetailRoute) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        TopTab.entries.forEach { tab ->
                            val selected = when (tab) {
                                TopTab.NOTEBOOK -> currentDestination?.hasRoute<NotebookRoute>() == true
                                TopTab.LEDGER -> currentDestination?.hasRoute<LedgerRoute>() == true
                                TopTab.SETTINGS -> currentDestination?.hasRoute<SettingsRoute>() == true
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopTab(tab) },
                                icon = { TabIcon(tab = tab, selected = selected) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (!isDetailRoute) {
                    ExtendedFloatingActionButton(
                        onClick = { showCaptureSheet = true },
                        icon = { Icon(Icons.Filled.Mic, contentDescription = null) },
                        text = { Text("Capture") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_capture_voice")
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !isDetailRoute) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        header = {
                            Spacer(modifier = Modifier.height(8.dp))
                            FloatingActionButton(
                                onClick = { showCaptureSheet = true },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("rail_capture_voice")
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = "Capture Voice")
                            }
                        }
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        TopTab.entries.forEach { tab ->
                            val selected = when (tab) {
                                TopTab.NOTEBOOK -> currentDestination?.hasRoute<NotebookRoute>() == true
                                TopTab.LEDGER -> currentDestination?.hasRoute<LedgerRoute>() == true
                                TopTab.SETTINGS -> currentDestination?.hasRoute<SettingsRoute>() == true
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopTab(tab) },
                                icon = { TabIcon(tab = tab, selected = selected) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = NotebookRoute,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 840.dp)
                        .align(Alignment.Top)
                ) {
                    composable<NotebookRoute> {
                        NotebookScreen(
                            notes = notes,
                            searchQuery = searchQuery,
                            activeFilter = noteFilter,
                            routerSettings = routerSettings,
                            nanoStatus = nanoStatus,
                            onSearchChange = viewModel::setSearchQuery,
                            onFilterChange = viewModel::setNoteFilter,
                            onOpenNote = { noteId ->
                                navController.navigate(NoteDetailRoute(noteId))
                            },
                            onOpenEngineSettings = { navigateToTopTab(TopTab.SETTINGS) },
                            onTrySample = { mode, sampleText ->
                                viewModel.prefillSamplePrompt(mode, sampleText)
                                showCaptureSheet = true
                            },
                            onOpenCapture = { mode ->
                                viewModel.setCaptureMode(mode)
                                showCaptureSheet = true
                            }
                        )
                    }

                    composable<LedgerRoute> {
                        LedgerScreen(
                            expenses = expenses,
                            tasks = tasks,
                            events = events,
                            defaultCurrency = routerSettings.defaultCurrency,
                            onToggleTask = viewModel::toggleTaskCompleted,
                            onDeleteTask = viewModel::deleteTask,
                            onAddTask = viewModel::addManualTask,
                            onDeleteExpense = viewModel::deleteExpense,
                            onAddExpense = viewModel::addManualExpense,
                            onDeleteEvent = viewModel::deleteEvent,
                            onAddEvent = viewModel::addManualEvent
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsScreen(
                            routerSettings = routerSettings,
                            nanoStatus = nanoStatus,
                            noteCount = allNotes.size,
                            onSelectRoutingMode = viewModel::setRoutingMode,
                            onToggleOfflineSpeech = viewModel::setPreferOfflineSpeech,
                            onSelectCurrency = viewModel::setDefaultCurrency,
                            onRefreshNanoStatus = viewModel::refreshNanoCapability,
                            onDownloadNano = viewModel::downloadGeminiNano,
                            onExportMarkdown = viewModel::buildFullNotebookMarkdown
                        )
                    }

                    composable<NoteDetailRoute> { entry ->
                        val route = entry.toRoute<NoteDetailRoute>()
                        val noteFlow = remember(route.noteId) {
                            viewModel.getNoteWithItemsFlow(route.noteId)
                        }
                        val noteWithItems by noteFlow.collectAsStateWithLifecycle(initialValue = null)

                        NoteDetailScreen(
                            noteWithItems = noteWithItems,
                            playbackState = playbackState,
                            isReprocessing = isReprocessing,
                            onBack = { navController.popBackStack() },
                            onToggleAudio = viewModel::toggleAudioPlayback,
                            onSeekAudio = viewModel::seekAudio,
                            onToggleTask = viewModel::toggleTaskCompleted,
                            onReprocess = viewModel::reprocessSavedNote,
                            onDeleteNote = { note ->
                                viewModel.deleteNote(note) {
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCaptureSheet) {
        CaptureBottomSheet(
            captureMode = captureMode,
            inputType = captureInputType,
            captureState = captureState,
            pipelineState = pipelineState,
            onDismiss = {
                if (captureState.isRecording) {
                    viewModel.stopVoiceCapture()
                }
                showCaptureSheet = false
            },
            onModeChange = viewModel::setCaptureMode,
            onInputTypeChange = viewModel::setCaptureInputType,
            onStartCapture = viewModel::startVoiceCapture,
            onStopCapture = viewModel::stopVoiceCapture,
            onTranscriptChange = viewModel::updateTranscriptText,
            onProcess = viewModel::processCurrentCapture,
            onUpdateDraft = viewModel::updateDraft,
            onSaveDraft = {
                viewModel.saveReviewedDraft { savedId ->
                    showCaptureSheet = false
                    navController.navigate(NoteDetailRoute(savedId))
                }
            },
            onSaveRaw = { text, audioPath, durationMs, mode ->
                viewModel.saveRawNoteLocally(text, audioPath, durationMs, mode) { savedId ->
                    showCaptureSheet = false
                    navController.navigate(NoteDetailRoute(savedId))
                }
            },
            onSwitchHybridAndRetry = viewModel::switchToHybridAndRetry,
            onDownloadNano = viewModel::downloadGeminiNano
        )
    }
}

@Composable
private fun TabIcon(tab: TopTab, selected: Boolean) {
    val vector = when (tab) {
        TopTab.NOTEBOOK -> if (selected) Icons.AutoMirrored.Filled.MenuBook else Icons.AutoMirrored.Outlined.MenuBook
        TopTab.LEDGER -> if (selected) Icons.Filled.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
        TopTab.SETTINGS -> if (selected) Icons.Filled.Tune else Icons.Outlined.Tune
    }
    Icon(imageVector = vector, contentDescription = tab.label)
}
