package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.VoiceLanguage
import com.example.ui.ActiveMicTarget
import com.example.ui.VoiceTranslatorViewModel
import com.example.ui.components.AboutDialog
import com.example.ui.components.ContactDialog
import com.example.ui.components.DownloadApkDialog
import com.example.ui.components.KhamVoiceDrawerContent
import com.example.ui.components.ThemeModeBottomSheet
import com.example.ui.components.UpdateAppDialog
import com.example.ui.components.copyApkLink
import com.example.ui.components.shareKhamVoiceApp
import com.example.ui.screens.ConversationScreen
import com.example.ui.screens.PhrasesScreen
import com.example.ui.screens.TranslateScreen
import com.example.ui.theme.KhamVoiceTheme
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.launch

enum class AppTab(
    val labelRes: Int,
    val icon: ImageVector,
    val tag: String
) {
    TRANSLATE(R.string.tab_translate, Icons.Rounded.Mic, "nav_translate"),
    CONVERSATION(R.string.tab_conversation, Icons.Rounded.Forum, "nav_conversation"),
    PHRASES(R.string.tab_phrases, Icons.Rounded.Bookmark, "nav_phrases")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before rendering UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            val viewModel: VoiceTranslatorViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

            KhamVoiceTheme(themeMode = themeMode) {
                KhamVoiceApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhamVoiceApp(
    viewModel: VoiceTranslatorViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    var currentTab by remember { mutableStateOf(AppTab.TRANSLATE) }
    var pendingMicTarget by remember { mutableStateOf<ActiveMicTarget?>(null) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showDownloadApkDialog by remember { mutableStateOf(false) }
    var showContactDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        val pending = pendingMicTarget
        pendingMicTarget = null
        if (granted && pending != null) {
            viewModel.toggleRecording(pending)
        }
    }

    fun handleMicRequest(target: ActiveMicTarget) {
        val grantedNow = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        hasMicPermission = grantedNow
        if (grantedNow) {
            viewModel.toggleRecording(target)
        } else {
            pendingMicTarget = target
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    BackHandler(enabled = drawerState.isOpen || currentTab != AppTab.TRANSLATE) {
        if (drawerState.isOpen) {
            scope.launch { drawerState.close() }
        } else {
            currentTab = AppTab.TRANSLATE
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sourceLanguage by viewModel.sourceLanguage.collectAsStateWithLifecycle()
    val targetLanguage by viewModel.targetLanguage.collectAsStateWithLifecycle()
    val autoSpeakEnabled by viewModel.autoSpeakEnabled.collectAsStateWithLifecycle()
    val showAllFour by viewModel.showAllFourLanguages.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val ttsErrorNotice by viewModel.ttsErrorNotice.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val personALanguage by viewModel.personALanguage.collectAsStateWithLifecycle()
    val personBLanguage by viewModel.personBLanguage.collectAsStateWithLifecycle()
    val conversationTurns by viewModel.conversationTurns.collectAsStateWithLifecycle()
    val activeMicTarget by viewModel.activeMicTarget.collectAsStateWithLifecycle()
    val playingItemId by viewModel.playingItemId.collectAsStateWithLifecycle()
    val synthesizingItemId by viewModel.synthesizingItemId.collectAsStateWithLifecycle()

    LaunchedEffect(ttsErrorNotice) {
        val msg = ttsErrorNotice
        if (!msg.isNullOrBlank()) {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearTtsNotice()
        }
    }

    fun activateDedicatedLanguage(language: VoiceLanguage) {
        viewModel.selectDedicatedLanguageMode(language)
        currentTab = AppTab.TRANSLATE
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            KhamVoiceDrawerContent(
                targetLanguage = targetLanguage,
                showAllFourLanguages = showAllFour,
                onSelectThaiOnly = { activateDedicatedLanguage(VoiceLanguage.THAI) },
                onSelectPaoOnly = { activateDedicatedLanguage(VoiceLanguage.PAO) },
                onSelectBurmeseOnly = { activateDedicatedLanguage(VoiceLanguage.BURMESE) },
                onSelectShanOnly = { activateDedicatedLanguage(VoiceLanguage.SHAN) },
                onSelectAllFour = {
                    viewModel.selectAllFourLanguagesMode()
                    currentTab = AppTab.TRANSLATE
                    scope.launch { drawerState.close() }
                },
                onCheckUpdate = {
                    scope.launch { drawerState.close() }
                    showUpdateDialog = true
                },
                onDownloadApk = {
                    scope.launch { drawerState.close() }
                    showDownloadApkDialog = true
                },
                onCopyApkLink = {
                    scope.launch { drawerState.close() }
                    copyApkLink(context, context.getString(R.string.direct_apk_download_url))
                },
                onShareApp = {
                    scope.launch { drawerState.close() }
                    shareKhamVoiceApp(context)
                },
                onOpenContact = {
                    scope.launch { drawerState.close() }
                    showContactDialog = true
                },
                onOpenAbout = {
                    scope.launch { drawerState.close() }
                    showAboutDialog = true
                }
            )
        }
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        FilledTonalIconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("open_menu_button"),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = stringResource(R.string.menu_open),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val modeSubtitle = if (showAllFour) {
                                "ရှမ်း · ပအိုဝ်း · မြန်မာ · ထိုင်း"
                            } else {
                                when (targetLanguage) {
                                    VoiceLanguage.THAI -> stringResource(R.string.menu_thai_only)
                                    VoiceLanguage.PAO -> stringResource(R.string.menu_pao_only)
                                    VoiceLanguage.BURMESE -> stringResource(R.string.menu_burmese_only)
                                    VoiceLanguage.SHAN -> stringResource(R.string.menu_shan_only)
                                    VoiceLanguage.AUTO -> "ရှမ်း · ပအိုဝ်း · မြန်မာ · ထိုင်း"
                                }
                            }
                            Text(
                                text = modeSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton(
                                onClick = { showThemePicker = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("theme_mode_button"),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            ) {
                                Icon(
                                    imageVector = when (themeMode) {
                                        ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                                    },
                                    contentDescription = stringResource(R.string.theme_title),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            FilledTonalIconButton(
                                onClick = { viewModel.toggleAutoSpeak() },
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("auto_speak_toggle"),
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = if (autoSpeakEnabled) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                            ) {
                                Icon(
                                    imageVector = if (autoSpeakEnabled) {
                                        Icons.AutoMirrored.Rounded.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Rounded.VolumeOff
                                    },
                                    contentDescription = stringResource(R.string.label_auto_speak),
                                    tint = if (autoSpeakEnabled) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    AppTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            modifier = Modifier.testTag(tab.tag),
                            icon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = stringResource(tab.labelRes)
                                )
                            },
                            label = {
                                Text(
                                    text = stringResource(tab.labelRes),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                when (currentTab) {
                    AppTab.TRANSLATE -> {
                        TranslateScreen(
                            uiState = uiState,
                            sourceLanguage = sourceLanguage,
                            targetLanguage = targetLanguage,
                            showAllFourLanguages = showAllFour,
                            history = history,
                            hasMicPermission = hasMicPermission,
                            playingItemId = playingItemId,
                            synthesizingItemId = synthesizingItemId,
                            onSelectSourceLanguage = viewModel::setSourceLanguage,
                            onSelectTargetLanguage = viewModel::setTargetLanguage,
                            onSwapLanguages = viewModel::swapLanguages,
                            onToggleShowAllFour = viewModel::toggleShowAllFour,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onMicClick = { handleMicRequest(ActiveMicTarget.MAIN) },
                            onCancelRecording = viewModel::cancelRecording,
                            onSpeakText = viewModel::speakText,
                            onSelectHistoryItem = viewModel::selectHistoryResult,
                            onClearHistory = viewModel::clearHistory,
                            onDismissError = viewModel::dismissError
                        )
                    }

                    AppTab.CONVERSATION -> {
                        ConversationScreen(
                            uiState = uiState,
                            activeMicTarget = activeMicTarget,
                            personALanguage = personALanguage,
                            personBLanguage = personBLanguage,
                            turns = conversationTurns,
                            playingItemId = playingItemId,
                            synthesizingItemId = synthesizingItemId,
                            onSelectPersonALanguage = viewModel::setPersonALanguage,
                            onSelectPersonBLanguage = viewModel::setPersonBLanguage,
                            onSpeakAsPersonA = { handleMicRequest(ActiveMicTarget.PERSON_A) },
                            onSpeakAsPersonB = { handleMicRequest(ActiveMicTarget.PERSON_B) },
                            onPlayTurn = viewModel::speakText,
                            onClearConversation = viewModel::clearConversation
                        )
                    }

                    AppTab.PHRASES -> {
                        PhrasesScreen(
                            playingItemId = playingItemId,
                            synthesizingItemId = synthesizingItemId,
                            onSpeakPhrase = viewModel::speakText
                        )
                    }
                }
            }
        }
    }

    if (showThemePicker) {
        ThemeModeBottomSheet(
            currentMode = themeMode,
            onSelectMode = viewModel::setThemeMode,
            onDismiss = { showThemePicker = false }
        )
    }

    if (showUpdateDialog) {
        UpdateAppDialog(onDismiss = { showUpdateDialog = false })
    }

    if (showDownloadApkDialog) {
        DownloadApkDialog(
            onShareApp = { shareKhamVoiceApp(context) },
            onDismiss = { showDownloadApkDialog = false }
        )
    }

    if (showContactDialog) {
        ContactDialog(onDismiss = { showContactDialog = false })
    }

    if (showAboutDialog) {
        AboutDialog(onDismiss = { showAboutDialog = false })
    }
}
