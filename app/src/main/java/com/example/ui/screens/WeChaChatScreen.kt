package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.UiConversation
import com.example.data.model.UserSession
import com.example.data.model.WeatherSnapshot
import com.example.data.remote.AuthManager
import com.example.notifications.TaskNotificationHelper
import com.example.ui.components.ChatInputBar
import com.example.ui.components.GoogleSignInSheet
import com.example.ui.components.MessageBubble
import com.example.ui.components.SideDrawerContent
import com.example.ui.components.WeChaGlowingLogo
import com.example.ui.components.WeChaWordmark
import com.example.ui.components.WeatherSheet
import com.example.ui.theme.BorderGray
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.ui.theme.WeChaOrange
import com.example.ui.viewmodel.ChatViewModel
import com.example.utils.ImageFileUtils
import kotlinx.coroutines.launch
import java.io.File

private data class QuickSuggestion(
    val textRes: Int,
    val icon: ImageVector,
    val tag: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeChaChatScreen(
    viewModel: ChatViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()

    val session by viewModel.session.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val attachedImageUri by viewModel.attachedImageUri.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val showImageQuotaDialog by viewModel.showImageQuotaDialog.collectAsStateWithLifecycle()
    val showGuestSyncPrompt by viewModel.showGuestSyncPrompt.collectAsStateWithLifecycle()
    val imagesUsedToday by viewModel.imagesUsedToday.collectAsStateWithLifecycle()
    val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showSignInSheet by remember { mutableStateOf(false) }
    var showWeatherSheet by remember { mutableStateOf(false) }
    var showSettingsScreen by remember { mutableStateOf(false) }
    var conversationPendingDelete by remember { mutableStateOf<UiConversation?>(null) }
    var previewImagePath by remember { mutableStateOf<String?>(null) }
    var askedNotificationOnce by remember { mutableStateOf(false) }

    // Android zero-permission Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.setAttachedImage(uri)
        }
    }

    // Speech-to-Text voice recognition launcher
    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim()
            if (!spoken.isNullOrEmpty()) {
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            }
        }
    }

    // Location runtime permission launcher (requested only when user needs live weather)
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.fetchWeather()
        } else {
            viewModel.setWeatherPermissionRequired()
        }
    }

    // Notifications runtime permission launcher (API 33+)
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setNotificationsEnabled(granted)
    }

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    fun openWeatherFlow() {
        showWeatherSheet = true
        if (hasLocationPermission()) {
            viewModel.fetchWeather()
        } else {
            viewModel.setWeatherPermissionRequired()
        }
    }

    fun openMapsForWeather(snapshot: WeatherSnapshot) {
        val encodedLabel = Uri.encode(snapshot.cityName)
        val geoUri = Uri.parse("geo:${snapshot.latitude},${snapshot.longitude}?q=${snapshot.latitude},${snapshot.longitude}($encodedLabel)")
        val intent = Intent(Intent.ACTION_VIEW, geoUri)
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${snapshot.latitude},${snapshot.longitude}")
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
        }
    }

    fun maybePromptNotificationsPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationOnce &&
            notificationsEnabled &&
            !TaskNotificationHelper.hasNotificationPermission(context)
        ) {
            askedNotificationOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun sendNow(textToSend: String) {
        maybePromptNotificationsPermission()
        viewModel.sendMessage(
            rawText = textToSend,
            requestWeatherCheckIfPermitted = { openWeatherFlow() }
        )
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    LaunchedEffect(messages.lastOrNull()?.text?.length) {
        val last = messages.lastOrNull()
        if (last != null && last.isStreaming) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    if (showSettingsScreen) {
        SettingsScreen(
            session = session,
            imagesUsedToday = imagesUsedToday,
            notificationsEnabled = notificationsEnabled,
            onBack = { showSettingsScreen = false },
            onOpenSignIn = { showSignInSheet = true },
            onSignOut = {
                AuthManager.signOut(context, scope) {
                    viewModel.showMessage("تم تسجيل الخروج بنجاح")
                }
            },
            onToggleNotifications = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !TaskNotificationHelper.hasNotificationPermission(context)) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.setNotificationsEnabled(enabled)
                }
            },
            onOpenWeather = {
                showSettingsScreen = false
                openWeatherFlow()
            },
            onClearGuestHistory = { viewModel.clearGuestHistory() },
            onCopyText = { txt ->
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("WE CHA AI", txt))
                viewModel.showMessage(context.getString(R.string.copied))
            }
        )
        if (showSignInSheet) {
            GoogleSignInSheet(
                onDismiss = { showSignInSheet = false },
                onSignedIn = { signedIn ->
                    viewModel.showMessage("مرحباً يا ${signedIn.displayName}! تم تفعيل المزامنة السحابية.")
                }
            )
        }
        return
    }

    val suggestions = remember {
        listOf(
            QuickSuggestion(R.string.chip_story, Icons.Outlined.AutoStories, "chip_story"),
            QuickSuggestion(R.string.chip_lesson, Icons.Outlined.Lightbulb, "chip_lesson"),
            QuickSuggestion(R.string.chip_image, Icons.Outlined.Palette, "chip_image"),
            QuickSuggestion(R.string.chip_translate, Icons.Outlined.Translate, "chip_translate")
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            SideDrawerContent(
                session = session,
                conversations = conversations,
                activeConversationId = activeConversationId,
                onNewChat = {
                    scope.launch { drawerState.close() }
                    viewModel.startNewChat()
                },
                onSelectConversation = { id ->
                    scope.launch { drawerState.close() }
                    viewModel.selectConversation(id)
                },
                onLongPressDelete = { convo ->
                    conversationPendingDelete = convo
                },
                onOpenSignIn = {
                    scope.launch { drawerState.close() }
                    showSignInSheet = true
                },
                onSignOut = {
                    scope.launch { drawerState.close() }
                    AuthManager.signOut(context, scope) {
                        viewModel.showMessage("تم تسجيل الخروج بنجاح")
                    }
                },
                onOpenWeather = {
                    scope.launch { drawerState.close() }
                    openWeatherFlow()
                },
                onOpenSettings = {
                    scope.launch { drawerState.close() }
                    showSettingsScreen = true
                }
            )
        }
    ) {
        Scaffold(
            containerColor = PureWhite,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite)
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Start (Right in RTL): Menu icon ☰
                        IconButton(
                            onClick = { scope.launch { drawerState.open() } },
                            modifier = Modifier.testTag("top_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = stringResource(R.string.menu_cd),
                                tint = TextPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        // Center: small W logo + WE CHA AI ordered strictly LTR
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WeChaGlowingLogo(size = 28.dp, animateGlow = false)
                                WeChaWordmark(fontSize = 18.sp)
                            }
                        }

                        // End (Left in RTL): New Chat icon
                        IconButton(
                            onClick = { viewModel.startNewChat() },
                            modifier = Modifier.testTag("top_new_chat_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.EditNote,
                                contentDescription = stringResource(R.string.new_chat_cd),
                                tint = TextPrimary,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = BorderSubtle, thickness = 0.8.dp)
                }
            },
            bottomBar = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite)
                        .navigationBarsPadding()
                        .imePadding(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ChatInputBar(
                            value = inputText,
                            onValueChange = { inputText = it },
                            attachedImageUri = attachedImageUri,
                            isBusy = isBusy,
                            onPickImage = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            onRemoveImage = { viewModel.setAttachedImage(null) },
                            onVoiceInput = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "تحدث الآن...")
                                }
                                try {
                                    speechLauncher.launch(intent)
                                } catch (_: Exception) {
                                    viewModel.showMessage("ميزة تحويل الصوت إلى نص غير متوفرة على هذا الجهاز.")
                                }
                            },
                            onSend = {
                                val pending = inputText
                                inputText = ""
                                sendNow(pending)
                            }
                        )
                        Text(
                            text = stringResource(R.string.disclaimer_text),
                            color = TextTertiary,
                            fontFamily = CairoFontFamily,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                if (messages.isEmpty()) {
                    // Clean Empty Welcome State matching attached visual style
                    Column(
                        modifier = Modifier
                            .widthIn(max = 560.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        WeChaGlowingLogo(size = 116.dp, animateGlow = true)

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = stringResource(R.string.welcome_title),
                            color = TextPrimary,
                            fontFamily = CairoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 28.sp,
                            textAlign = TextAlign.Center
                        )
                        WeChaWordmark(fontSize = 30.sp)

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = stringResource(R.string.welcome_subtitle),
                            color = TextSecondary,
                            fontFamily = CairoFontFamily,
                            fontSize = 16.sp,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(28.dp))

                        // 4 rounded suggestion pills with light gray border and orange icons
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            maxItemsInEachRow = 2
                        ) {
                            suggestions.forEach { item ->
                                val label = stringResource(item.textRes)
                                Surface(
                                    onClick = { sendNow(label) },
                                    shape = CircleShape,
                                    color = PureWhite,
                                    border = BorderStroke(1.dp, BorderGray),
                                    shadowElevation = 1.dp,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag(item.tag)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = null,
                                            tint = WeChaOrange,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Text(
                                            text = label,
                                            color = TextPrimary,
                                            fontFamily = CairoFontFamily,
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 13.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 12.dp)
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            MessageBubble(
                                message = msg,
                                onCopyText = { txt ->
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("WE CHA AI", txt))
                                    viewModel.showMessage(context.getString(R.string.copied))
                                },
                                onSaveImage = { path ->
                                    scope.launch {
                                        val ok = ImageFileUtils.saveImageToGallery(context, path)
                                        viewModel.showMessage(
                                            if (ok) context.getString(R.string.image_saved)
                                            else "تعذر حفظ الصورة"
                                        )
                                    }
                                },
                                onImageClick = { path -> previewImagePath = path },
                                onOpenMap = { snap -> openMapsForWeather(snap) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheet: Google Sign-In
    if (showSignInSheet) {
        GoogleSignInSheet(
            onDismiss = { showSignInSheet = false },
            onSignedIn = { signedIn ->
                viewModel.showMessage("مرحباً يا ${signedIn.displayName}! تم تسجيل الدخول وحفظ المحادثات سحابياً.")
            }
        )
    }

    // Bottom Sheet: Live GPS Weather
    if (showWeatherSheet) {
        WeatherSheet(
            state = weatherState,
            onDismiss = { showWeatherSheet = false },
            onRequestPermission = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            },
            onRefresh = {
                if (hasLocationPermission()) {
                    viewModel.fetchWeather()
                } else {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            },
            onOpenMap = { snap -> openMapsForWeather(snap) },
            onSendToChat = { snap -> viewModel.insertWeatherCardIntoChat(snap) }
        )
    }

    // Long-press Delete Confirmation Dialog
    conversationPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { conversationPendingDelete = null },
            containerColor = PureWhite,
            title = {
                Text(
                    text = stringResource(R.string.delete_chat_title),
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "${stringResource(R.string.delete_chat_message)}\n\"${target.title}\"",
                    fontFamily = CairoFontFamily,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteConversation(target.id)
                        conversationPendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite),
                    modifier = Modifier.testTag("confirm_delete_conversation_button")
                ) {
                    Text(stringResource(R.string.delete), fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { conversationPendingDelete = null }) {
                    Text(stringResource(R.string.cancel), fontFamily = CairoFontFamily, color = TextSecondary)
                }
            }
        )
    }

    // Daily 5-Image Limit Reached Dialog
    if (showImageQuotaDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissImageQuotaDialog() },
            containerColor = PureWhite,
            title = {
                Text(
                    text = stringResource(R.string.image_limit_reached_title),
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                val extra = if (session is UserSession.Guest) {
                    "\n\nسجّل دخولك بحساب Google لحفظ محادثاتك وصورك سحابياً ومزامنتها."
                } else ""
                Text(
                    text = stringResource(R.string.image_limit_reached_body) + extra,
                    fontFamily = CairoFontFamily,
                    color = TextSecondary
                )
            },
            confirmButton = {
                if (session is UserSession.Guest) {
                    Button(
                        onClick = {
                            viewModel.dismissImageQuotaDialog()
                            showSignInSheet = true
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite)
                    ) {
                        Text(stringResource(R.string.google_sign_in_title), fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { viewModel.dismissImageQuotaDialog() },
                        colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite)
                    ) {
                        Text("حسناً", fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                if (session is UserSession.Guest) {
                    TextButton(onClick = { viewModel.dismissImageQuotaDialog() }) {
                        Text(stringResource(R.string.close), fontFamily = CairoFontFamily, color = TextSecondary)
                    }
                }
            }
        )
    }

    // Guest Cloud Sync Nudge Dialog
    if (showGuestSyncPrompt) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissGuestSyncPrompt() },
            containerColor = PureWhite,
            title = {
                Text(
                    text = "مزامنة سحابية آمنة",
                    fontFamily = CairoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.guest_cloud_sync_prompt),
                    fontFamily = CairoFontFamily,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissGuestSyncPrompt()
                        showSignInSheet = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WeChaOrange, contentColor = PureWhite)
                ) {
                    Text(stringResource(R.string.google_sign_in_title), fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissGuestSyncPrompt() }) {
                    Text(stringResource(R.string.cancel), fontFamily = CairoFontFamily, color = TextSecondary)
                }
            }
        )
    }

    // Fullscreen Image Preview Dialog
    previewImagePath?.let { path ->
        Dialog(
            onDismissRequest = { previewImagePath = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TextPrimary.copy(alpha = 0.94f))
                    .clickable { previewImagePath = null }
            ) {
                AsyncImage(
                    model = File(path),
                    contentDescription = "معاينة الصورة",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                val ok = ImageFileUtils.saveImageToGallery(context, path)
                                viewModel.showMessage(if (ok) context.getString(R.string.image_saved) else "تعذر حفظ الصورة")
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = stringResource(R.string.save_image), tint = PureWhite)
                    }
                    IconButton(onClick = { previewImagePath = null }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close), tint = PureWhite)
                    }
                }
            }
        }
    }
}
