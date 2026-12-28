package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ai.WeChaAiService
import com.example.data.ai.WeChaPersona
import com.example.data.local.AppDatabase
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageEntity
import com.example.data.local.PreferencesStore
import com.example.data.model.MessageRole
import com.example.data.model.UiConversation
import com.example.data.model.UiMessage
import com.example.data.model.UserSession
import com.example.data.model.WeatherSnapshot
import com.example.data.model.WeatherUiState
import com.example.data.remote.AuthManager
import com.example.data.remote.FirestoreChatRepository
import com.example.data.weather.WeatherService
import com.example.notifications.TaskNotificationHelper
import com.example.utils.ImageFileUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "ChatViewModel"

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val chatDao = AppDatabase.getInstance(context).chatDao()
    private val prefs = PreferencesStore(context)
    private val firestoreRepo = FirestoreChatRepository(context)
    private val aiService = WeChaAiService(context)
    private val weatherService = WeatherService(context)

    private val _session = MutableStateFlow<UserSession>(AuthManager.currentSession(context))
    val session: StateFlow<UserSession> = _session.asStateFlow()

    private val _conversations = MutableStateFlow<List<UiConversation>>(emptyList())
    val conversations: StateFlow<List<UiConversation>> = _conversations.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _messages = MutableStateFlow<List<UiMessage>>(emptyList())
    val messages: StateFlow<List<UiMessage>> = _messages.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _attachedImageUri = MutableStateFlow<Uri?>(null)
    val attachedImageUri: StateFlow<Uri?> = _attachedImageUri.asStateFlow()

    private val _weatherState = MutableStateFlow<WeatherUiState>(WeatherUiState.Idle)
    val weatherState: StateFlow<WeatherUiState> = _weatherState.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _showImageQuotaDialog = MutableStateFlow(false)
    val showImageQuotaDialog: StateFlow<Boolean> = _showImageQuotaDialog.asStateFlow()

    private val _showGuestSyncPrompt = MutableStateFlow(false)
    val showGuestSyncPrompt: StateFlow<Boolean> = _showGuestSyncPrompt.asStateFlow()

    private val _isAppInBackground = MutableStateFlow(false)

    val imagesUsedToday: StateFlow<Int> = prefs.imagesUsedToday.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    val notificationsEnabled: StateFlow<Boolean> = prefs.notificationsEnabled.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    private var conversationsJob: Job? = null
    private var messagesJob: Job? = null
    private var activeGenerationJob: Job? = null
    private var removeAuthListener: (() -> Unit)? = null
    private var cachedImagePaths: Map<String, String> = emptyMap()

    init {
        viewModelScope.launch {
            cachedImagePaths = prefs.getLocalImagePathMap()
        }
        removeAuthListener = AuthManager.registerAuthListener(context) { newSession ->
            val previousUid = (_session.value as? UserSession.SignedIn)?.uid
            val nextUid = (newSession as? UserSession.SignedIn)?.uid
            _session.value = newSession
            if (previousUid != nextUid || conversationsJob == null) {
                if (previousUid != null && nextUid == null) {
                    // User signed out: reset active conversation cleanly
                    _activeConversationId.value = null
                    _messages.value = emptyList()
                }
                observeConversationsForCurrentSession()
                _activeConversationId.value?.let { observeMessagesForConversation(it) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        removeAuthListener?.invoke()
    }

    fun setAppInBackground(inBackground: Boolean) {
        _isAppInBackground.value = inBackground
    }

    fun setAttachedImage(uri: Uri?) {
        _attachedImageUri.value = uri
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun dismissImageQuotaDialog() {
        _showImageQuotaDialog.value = false
    }

    fun dismissGuestSyncPrompt() {
        _showGuestSyncPrompt.value = false
    }

    fun requestCloudSyncOrPrompt() {
        if (_session.value is UserSession.Guest) {
            _showGuestSyncPrompt.value = true
        } else {
            _snackbarMessage.value = "محادثاتك متزامنة سحابياً بالفعل ✅"
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setNotificationsEnabled(enabled)
        }
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    private fun currentUserName(): String? {
        return (_session.value as? UserSession.SignedIn)?.displayName
    }

    private fun observeConversationsForCurrentSession() {
        conversationsJob?.cancel()
        val current = _session.value
        conversationsJob = viewModelScope.launch {
            when (current) {
                is UserSession.Guest -> {
                    chatDao.observeConversations()
                        .map { list ->
                            list.map {
                                UiConversation(
                                    id = it.id,
                                    title = it.title,
                                    updatedAtMillis = it.updatedAtMillis,
                                    createdAtMillis = it.createdAtMillis,
                                    isCloudSynced = false
                                )
                            }
                        }
                        .collectLatest { _conversations.value = it }
                }

                is UserSession.SignedIn -> {
                    firestoreRepo.observeConversations(current.uid)
                        .map { list ->
                            list.map {
                                UiConversation(
                                    id = it.id,
                                    title = it.title,
                                    updatedAtMillis = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                    createdAtMillis = it.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                    isCloudSynced = true
                                )
                            }
                        }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            Log.e(TAG, "Cloud conversations observation failed", firestoreError ?: error)
                            _snackbarMessage.value = "تعذر تحديث المحادثات السحابية مؤقتاً."
                        }
                        .collectLatest { _conversations.value = it }
                }
            }
        }
    }

    private fun observeMessagesForConversation(conversationId: String) {
        messagesJob?.cancel()
        val current = _session.value
        messagesJob = viewModelScope.launch {
            cachedImagePaths = prefs.getLocalImagePathMap()
            when (current) {
                is UserSession.Guest -> {
                    chatDao.observeMessages(conversationId)
                        .map { list ->
                            list.map {
                                UiMessage(
                                    id = it.id,
                                    conversationId = it.conversationId,
                                    role = if (it.role == "USER") MessageRole.USER else MessageRole.MODEL,
                                    text = it.text,
                                    localImagePath = it.localImagePath ?: cachedImagePaths[it.id],
                                    hasImage = it.hasImage,
                                    imageCaption = it.imageCaption,
                                    createdAtMillis = it.createdAtMillis,
                                    isError = it.isError,
                                    isRefusal = it.isRefusal
                                )
                            }
                        }
                        .collectLatest { remoteOrLocal ->
                            // Avoid overwriting an actively streaming message buffer
                            if (!_isBusy.value) {
                                _messages.value = remoteOrLocal
                            }
                        }
                }

                is UserSession.SignedIn -> {
                    firestoreRepo.observeMessages(current.uid, conversationId)
                        .map { list ->
                            list.map {
                                UiMessage(
                                    id = it.id,
                                    conversationId = conversationId,
                                    role = if (it.role == "USER") MessageRole.USER else MessageRole.MODEL,
                                    text = it.text,
                                    localImagePath = cachedImagePaths[it.id],
                                    hasImage = it.hasImage,
                                    imageCaption = it.imageCaption,
                                    createdAtMillis = it.createdAt?.toDate()?.time ?: System.currentTimeMillis(),
                                    isError = it.hasError,
                                    isRefusal = it.hasRefusal
                                )
                            }
                        }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            Log.e(TAG, "Cloud messages observation failed", firestoreError ?: error)
                        }
                        .collectLatest { list ->
                            if (!_isBusy.value) {
                                _messages.value = list
                            }
                        }
                }
            }
        }
    }

    fun startNewChat() {
        activeGenerationJob?.cancel()
        messagesJob?.cancel()
        _isBusy.value = false
        _activeConversationId.value = null
        _messages.value = emptyList()
        _attachedImageUri.value = null
    }

    fun selectConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId && _messages.value.isNotEmpty()) return
        activeGenerationJob?.cancel()
        _isBusy.value = false
        _activeConversationId.value = conversationId
        _messages.value = emptyList()
        observeMessagesForConversation(conversationId)
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            when (_session.value) {
                is UserSession.Guest -> chatDao.deleteConversation(conversationId)
                is UserSession.SignedIn -> {
                    val res = firestoreRepo.deleteConversation(conversationId)
                    if (res.isFailure) {
                        _snackbarMessage.value = "تعذر حذف المحادثة السحابية."
                        return@launch
                    }
                }
            }
            if (_activeConversationId.value == conversationId) {
                startNewChat()
            }
            _snackbarMessage.value = "تم حذف المحادثة"
        }
    }

    fun clearGuestHistory() {
        viewModelScope.launch {
            chatDao.clearAllConversations()
            if (_session.value is UserSession.Guest) {
                startNewChat()
            }
            _snackbarMessage.value = "تم مسح المحادثات المحلية"
        }
    }

    fun sendMessage(rawText: String, requestWeatherCheckIfPermitted: () -> Unit = {}) {
        val text = rawText.trim()
        val pickedUri = _attachedImageUri.value
        if (text.isEmpty() && pickedUri == null) return
        if (_isBusy.value) return

        val promptText = text.ifEmpty { "ساعدني في تعديل وتحسين هذه الصورة." }
        _attachedImageUri.value = null

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _isBusy.value = true
            try {
                val isFirstTurnInChat = _activeConversationId.value == null || _messages.value.isEmpty()
                val convId = _activeConversationId.value ?: createNewConversationId().also { newId ->
                    _activeConversationId.value = newId
                    val title = buildConversationTitle(promptText)
                    persistConversationHeader(newId, title)
                }

                // Decode & persist attached user image locally if present
                var attachedBitmap: Bitmap? = null
                var userLocalImagePath: String? = null
                if (pickedUri != null) {
                    attachedBitmap = ImageFileUtils.decodeScaledBitmapFromUri(context, pickedUri)
                    if (attachedBitmap != null) {
                        userLocalImagePath = ImageFileUtils.saveBitmapToAppStorage(context, attachedBitmap)
                    }
                }

                val now = System.currentTimeMillis()
                val userMsgId = "msg-${UUID.randomUUID().toString().replace("-", "").take(20)}"
                if (userLocalImagePath != null) {
                    prefs.saveLocalImagePath(userMsgId, userLocalImagePath)
                    cachedImagePaths = cachedImagePaths + (userMsgId to userLocalImagePath)
                }

                val userMsg = UiMessage(
                    id = userMsgId,
                    conversationId = convId,
                    role = MessageRole.USER,
                    text = promptText,
                    localImagePath = userLocalImagePath,
                    hasImage = userLocalImagePath != null,
                    createdAtMillis = now
                )

                val historyBeforeThisTurn = _messages.value
                _messages.value = historyBeforeThisTurn + userMsg
                persistMessage(convId, userMsg, isUpdate = false)

                val modelMsgId = "msg-${UUID.randomUUID().toString().replace("-", "").take(20)}"
                val userName = currentUserName()

                // 1) Explicit safety refusal check (immediate & polite)
                if (WeChaPersona.isUnsafeRequest(promptText)) {
                    val refusalText = WeChaPersona.buildPoliteRefusal(promptText)
                    val refusalMsg = UiMessage(
                        id = modelMsgId,
                        conversationId = convId,
                        role = MessageRole.MODEL,
                        text = refusalText,
                        createdAtMillis = System.currentTimeMillis(),
                        isRefusal = true
                    )
                    _messages.value = _messages.value + refusalMsg
                    persistMessage(convId, refusalMsg, isUpdate = false)
                    return@launch
                }

                // 2) Explicit developer identity question check
                if (WeChaPersona.isDeveloperIdentityQuestion(promptText)) {
                    val replyMsg = UiMessage(
                        id = modelMsgId,
                        conversationId = convId,
                        role = MessageRole.MODEL,
                        text = WeChaPersona.DEVELOPER_IDENTITY_REPLY,
                        createdAtMillis = System.currentTimeMillis()
                    )
                    _messages.value = _messages.value + replyMsg
                    persistMessage(convId, replyMsg, isUpdate = false)
                    return@launch
                }

                // 3) Check if user asks for live weather
                if (WeChaPersona.isWeatherQuery(promptText) && pickedUri == null) {
                    requestWeatherCheckIfPermitted()
                }

                // 4) Image generation / editing flow
                if (WeChaPersona.isImageGenerationOrEditRequest(promptText, attachedBitmap != null)) {
                    if (WeChaPersona.needsMoreImageDetails(promptText, attachedBitmap != null)) {
                        val questionText = WeChaPersona.buildImageDetailsQuestion(
                            userName = userName,
                            hasAttachedImage = attachedBitmap != null
                        )
                        val askMsg = UiMessage(
                            id = modelMsgId,
                            conversationId = convId,
                            role = MessageRole.MODEL,
                            text = questionText,
                            createdAtMillis = System.currentTimeMillis()
                        )
                        _messages.value = _messages.value + askMsg
                        persistMessage(convId, askMsg, isUpdate = false)
                        return@launch
                    }

                    val remaining = prefs.getRemainingImagesToday()
                    if (remaining <= 0) {
                        _showImageQuotaDialog.value = true
                        val limitMsg = UiMessage(
                            id = modelMsgId,
                            conversationId = convId,
                            role = MessageRole.MODEL,
                            text = "لقد استخدمت الحد المجاني اليومي لإنشاء وتعديل الصور (5 صور يومياً). يتجدد الرصيد تلقائياً غداً، ويمكنك الاستمرار في المحادثة النصية مجاناً بلا حدود! 😊",
                            createdAtMillis = System.currentTimeMillis()
                        )
                        _messages.value = _messages.value + limitMsg
                        persistMessage(convId, limitMsg, isUpdate = false)
                        return@launch
                    }

                    val loadingMsg = UiMessage(
                        id = modelMsgId,
                        conversationId = convId,
                        role = MessageRole.MODEL,
                        text = "جارٍ تصميم الصورة بعناية... 🎨",
                        createdAtMillis = System.currentTimeMillis(),
                        isGeneratingImage = true
                    )
                    _messages.value = _messages.value + loadingMsg

                    try {
                        val generatedBitmap = aiService.generateOrEditImage(
                            promptText = promptText,
                            inputBitmap = attachedBitmap
                        )
                        val savedPath = ImageFileUtils.saveBitmapToAppStorage(context, generatedBitmap)
                        prefs.saveLocalImagePath(modelMsgId, savedPath)
                        cachedImagePaths = cachedImagePaths + (modelMsgId to savedPath)
                        val leftAfter = prefs.consumeImageQuota()

                        val doneText = buildString {
                            if (isFirstTurnInChat) {
                                append(WeChaPersona.buildGreeting(userName))
                                append("\n\n")
                            }
                            append(
                                if (attachedBitmap != null) {
                                    "تم تعديل وتحسين صورتك بنجاح! ✨ (المتبقي لك اليوم: $leftAfter من 5 صور)"
                                } else {
                                    "تم تصميم صورتك بنجاح! 🎨 (المتبقي لك اليوم: $leftAfter من 5 صور)"
                                }
                            )
                        }
                        val finalMsg = UiMessage(
                            id = modelMsgId,
                            conversationId = convId,
                            role = MessageRole.MODEL,
                            text = doneText,
                            localImagePath = savedPath,
                            hasImage = true,
                            imageCaption = promptText.take(200),
                            createdAtMillis = System.currentTimeMillis(),
                            isGeneratingImage = false
                        )
                        replaceMessageInMemory(modelMsgId, finalMsg)
                        persistMessage(convId, finalMsg, isUpdate = false)

                        maybeNotifyCompletion(isImageTask = true, preview = "تم تجهيز صورتك بنجاح داخل WE CHA AI.")
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Image generation/edit failed", e)
                        val errText = formatAiErrorMessage(
                            raw = e.localizedMessage.orEmpty(),
                            fallback = "تعذر تنفيذ الصورة الآن: حدث خطأ مؤقت، حاول مجدداً.",
                            prefix = "تعذر تنفيذ الصورة الآن: "
                        )
                        val errMsg = UiMessage(
                            id = modelMsgId,
                            conversationId = convId,
                            role = MessageRole.MODEL,
                            text = errText,
                            createdAtMillis = System.currentTimeMillis(),
                            isError = true
                        )
                        replaceMessageInMemory(modelMsgId, errMsg)
                        persistMessage(convId, errMsg, isUpdate = false)
                    }
                    return@launch
                }

                // 5) Fast Streaming Chat Response
                val greetingPrefix = if (isFirstTurnInChat) {
                    WeChaPersona.buildGreeting(userName) + "\n\n"
                } else ""

                val placeholder = UiMessage(
                    id = modelMsgId,
                    conversationId = convId,
                    role = MessageRole.MODEL,
                    text = greetingPrefix,
                    createdAtMillis = System.currentTimeMillis(),
                    isStreaming = true
                )
                _messages.value = _messages.value + placeholder

                try {
                    val streamedReply = aiService.streamChatReply(
                        historyMessages = historyBeforeThisTurn,
                        userPrompt = promptText,
                        attachedBitmap = attachedBitmap,
                        userName = userName,
                        onChunk = { accumulated ->
                            val combined = greetingPrefix + accumulated
                            replaceMessageInMemory(
                                modelMsgId,
                                placeholder.copy(text = combined, isStreaming = true)
                            )
                        }
                    )
                    val finalText = greetingPrefix + streamedReply
                    val finalMsg = placeholder.copy(text = finalText, isStreaming = false)
                    replaceMessageInMemory(modelMsgId, finalMsg)
                    persistMessage(convId, finalMsg, isUpdate = false)
                    touchConversationTimestamp(convId)

                    if (finalText.length > 140) {
                        maybeNotifyCompletion(isImageTask = false, preview = streamedReply)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Streaming chat failed", e)
                    val friendly = formatAiErrorMessage(
                        raw = e.localizedMessage.orEmpty(),
                        fallback = "تعذر الاتصال بـ WE CHA AI حالياً. تأكد من الإنترنت وحاول مجدداً."
                    )
                    val errMsg = UiMessage(
                        id = modelMsgId,
                        conversationId = convId,
                        role = MessageRole.MODEL,
                        text = friendly,
                        createdAtMillis = System.currentTimeMillis(),
                        isError = true
                    )
                    replaceMessageInMemory(modelMsgId, errMsg)
                    persistMessage(convId, errMsg, isUpdate = false)
                }
            } finally {
                _isBusy.value = false
                // Re-attach observer if this was a brand-new conversation
                _activeConversationId.value?.let { convId ->
                    if (messagesJob?.isActive != true) {
                        observeMessagesForConversation(convId)
                    }
                }
            }
        }
    }

    fun fetchWeather() {
        viewModelScope.launch {
            _weatherState.value = WeatherUiState.Loading
            try {
                val snapshot = weatherService.fetchLiveWeather()
                _weatherState.value = WeatherUiState.Success(snapshot)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Weather fetch failed", e)
                _weatherState.value = WeatherUiState.Error(
                    e.localizedMessage ?: "تعذر جلب حالة الطقس الآن."
                )
            }
        }
    }

    fun setWeatherPermissionRequired() {
        _weatherState.value = WeatherUiState.PermissionRequired
    }

    fun insertWeatherCardIntoChat(snapshot: WeatherSnapshot) {
        viewModelScope.launch {
            val convId = _activeConversationId.value ?: createNewConversationId().also { newId ->
                _activeConversationId.value = newId
                persistConversationHeader(newId, "الطقس في ${snapshot.cityName}")
            }
            val msgId = "msg-${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val summary = "النشرة الجوية الحالية في ${snapshot.cityName}: ${snapshot.conditionAr}، درجة الحرارة ${snapshot.temperatureC.toInt()}°م (الإحساس ${snapshot.feelsLikeC.toInt()}°م)، الرطوبة ${snapshot.humidityPercent}%، والرياح ${snapshot.windSpeedKmh.toInt()} كم/س."
            val weatherMsg = UiMessage(
                id = msgId,
                conversationId = convId,
                role = MessageRole.MODEL,
                text = summary,
                createdAtMillis = System.currentTimeMillis(),
                weatherSnapshot = snapshot
            )
            _messages.value = _messages.value + weatherMsg
            persistMessage(convId, weatherMsg, isUpdate = false)
        }
    }

    private fun maybeNotifyCompletion(isImageTask: Boolean, preview: String) {
        if (_isAppInBackground.value && notificationsEnabled.value) {
            TaskNotificationHelper.notifyTaskComplete(
                context = context,
                isImageTask = isImageTask,
                previewText = preview
            )
        }
    }

    private fun replaceMessageInMemory(targetId: String, updated: UiMessage) {
        _messages.value = _messages.value.map { msg ->
            if (msg.id == targetId) updated else msg
        }
    }

    private fun createNewConversationId(): String {
        return "conv-${UUID.randomUUID().toString().replace("-", "").take(20)}"
    }

    private fun buildConversationTitle(prompt: String): String {
        val clean = prompt.replace("\n", " ").trim()
        return if (clean.length <= 42) clean else clean.take(42) + "..."
    }

    private suspend fun persistConversationHeader(conversationId: String, title: String) {
        val now = System.currentTimeMillis()
        when (_session.value) {
            is UserSession.Guest -> {
                chatDao.upsertConversation(
                    ConversationEntity(
                        id = conversationId,
                        title = title,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
            }

            is UserSession.SignedIn -> {
                firestoreRepo.createConversation(conversationId, title)
            }
        }
    }

    private suspend fun touchConversationTimestamp(conversationId: String) {
        val now = System.currentTimeMillis()
        when (_session.value) {
            is UserSession.Guest -> chatDao.touchConversation(conversationId, now)
            is UserSession.SignedIn -> firestoreRepo.touchConversation(conversationId)
        }
    }

    private suspend fun persistMessage(conversationId: String, message: UiMessage, isUpdate: Boolean) {
        when (_session.value) {
            is UserSession.Guest -> {
                chatDao.upsertMessage(
                    MessageEntity(
                        id = message.id,
                        conversationId = conversationId,
                        role = message.role.name,
                        text = message.text,
                        localImagePath = message.localImagePath,
                        hasImage = message.hasImage,
                        imageCaption = message.imageCaption,
                        createdAtMillis = message.createdAtMillis,
                        isError = message.isError,
                        isRefusal = message.isRefusal
                    )
                )
                chatDao.touchConversation(conversationId, System.currentTimeMillis())
            }

            is UserSession.SignedIn -> {
                firestoreRepo.upsertMessage(
                    conversationId = conversationId,
                    messageId = message.id,
                    role = message.role.name,
                    text = message.text,
                    hasImage = message.hasImage,
                    hasError = message.isError,
                    hasRefusal = message.isRefusal,
                    imageCaption = message.imageCaption,
                    isUpdate = isUpdate
                )
            }
        }
    }

    private fun formatAiErrorMessage(
        raw: String,
        fallback: String,
        prefix: String = ""
    ): String {
        val isAppCheckError = raw.contains("App Check", ignoreCase = true) ||
            raw.contains("attestation", ignoreCase = true)
        return if (isAppCheckError) {
            "رمز الأمان (Firebase App Check) غير مسجل لهذه النسخة.\n\nإذا كنت تستخدم نسخة Debug APK خارج المعاينة، انسخ رمز Debug Token من الزر بالأسفل وأضفه في Firebase Console ← App Check ← Manage debug tokens ثم أعد المحاولة."
        } else if (raw.isBlank()) {
            fallback
        } else {
            "$prefix$raw"
        }
    }
}
