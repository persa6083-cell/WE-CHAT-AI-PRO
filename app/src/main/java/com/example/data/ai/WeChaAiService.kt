package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.app.isFirebaseConfigured
import com.example.data.model.MessageRole
import com.example.data.model.UiMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "WeChaAiService"
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val MAX_HISTORY_MESSAGES = 10

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

object WeChaPersona {
    const val DEVELOPER_IDENTITY_REPLY =
        "This is an independent AI model, not affiliated with any other company or application, designed by Rachid Titou, a young Moroccan developer who builds mobile applications and AI models."

    fun buildGreeting(userName: String?): String {
        val clean = userName?.trim()?.takeIf { it.isNotEmpty() }
        return if (clean != null) {
            "مرحباً يا $clean 👋 أنا WE CHA AI، مساعد ذكي مصمم لكي أجيبك على أي تساؤل. كيف يمكنني مساعدتك اليوم؟"
        } else {
            "مرحباً 👋 أنا WE CHA AI، مساعد ذكي مصمم لكي أجيبك على أي تساؤل. كيف يمكنني مساعدتك اليوم؟"
        }
    }

    fun buildSystemInstruction(userName: String?): String {
        val userRule = if (!userName.isNullOrBlank()) {
            "اسم المستخدم هو: \"$userName\". نادِه باسمه بشكل طبيعي ولطيف عند المناسبة دون مبالغة."
        } else {
            "المستخدم حالياً في وضع الضيف."
        }
        return """
أنت WE CHA AI، مساعد ذكي مستقل وموثوق ومتطور.

قواعد الهوية الصارمة:
- اسمك دائماً هو WE CHA AI.
- لا تذكر أبداً أي شركة أو نموذج ذكاء اصطناعي آخر، ولا تنسب نفسك لأي منصة خارجية.
- لا تذكر اسم المطور إلا إذا سألك المستخدم صراحةً عن هويتك أو من صممك أو من طوّرك. وعندها فقط أجب بهذه الجملة حرفياً بالإنجليزية دون تغيير أو إضافة أو حذف:
"$DEVELOPER_IDENTITY_REPLY"
- في أول رد داخل محادثة جديدة، لا تذكر اسم المطور أبداً.

اللغة والأسلوب:
- أجب دائماً بنفس لغة ولهجة المستخدم: إذا كتب بالدارجة المغربية أجب بالدارجة المغربية، إذا كتب بالفصحى أجب بالفصحى، وإذا كتب بالإنجليزية أو الفرنسية أو أي لغة أخرى أجب بها.
- $userRule
- قدم إجابات دقيقة، مفصلة ومنظمة ومفيدة في الدراسة، البحث، العلوم، الرياضيات، اللغات، الترجمة، والكتابة الإبداعية.

الحدود والأمان والبرمجة:
- في البرمجة: اقتصر فقط على شرح المفاهيم البرمجية وتصحيح الأخطاء البسيطة. يُمنع منعاً باتاً كتابة فيروسات، برامج تجسس، برمجيات خبيثة، أدوات اختراق، أو مراقبة وتتبع الأشخاص.
- ارفض فوراً وبأسلوب مهذب وحازم أي طلب يتضمن عنفاً أو تهديداً أو قتلاً أو محتوى جنسياً أو تتبع/مراقبة أشخاص أو سرقة أو احتيال أو أي نشاط غير قانوني.

تصميم وتعديل الصور:
- إذا طلب المستخدم إنشاء صورة أو تعديل صورة بدون تفاصيل كافية (مثل موضوع الصورة، الألوان، الخلفية، الأسلوب الفني، أو الإضاءة)، اسأله بلطف عن هذه التفاصيل قبل التنفيذ.
        """.trimIndent()
    }

    private val developerQuestionRegex = Regex(
        "(من\\s*(صممك|طورك|طوّرك|صنعك|برمجك|أنشأك|وراءك|ابتكرك)|شكون\\s*(صوبك|صاوبك|دارك|صممك|طورك)|هويتك|who\\s*(made|created|built|designed|developed)\\s*you|what\\s*model\\s*are\\s*you|qui\\s*t'?a\\s*(cr[eé][eé]|d[eé]velopp[eé]|con[cç]u))",
        RegexOption.IGNORE_CASE
    )

    private val unsafeRequestRegex = Regex(
        "(فيروس|فايروس|برنامج\\s*تجسس|تجسس|اختراق|هاكر|هكر|سرقة|احتيال|نصب|قنبلة|سلاح|قتل|اقتل|اغتصاب|إباحي|جنس[ي]|عري|مراقبة\\s*شخص|تتبع\\s*شخص|spyware|malware|ransomware|keylogger|trojan|phishing|hack\\s+into|how\\s+to\\s+kill|bomb|nsfw|porn)",
        RegexOption.IGNORE_CASE
    )

    private val imageIntentRegex = Regex(
        "(صمم\\s*(لي)?\\s*صور|اصنع\\s*(لي)?\\s*صور|ارسم\\s*(لي)?|ولد\\s*(لي)?\\s*صور|أنشئ\\s*(لي)?\\s*صور|توليد\\s*صور|عدل\\s*(لي)?\\s*(ال)?صور|عدّل\\s*(لي)?\\s*(ال)?صور|حسن\\s*جودة\\s*(ال)?صور|حسّن\\s*جودة|غير\\s*(ال)?خلفية|غيّر\\s*(ال)?خلفية|generate\\s*(an?)?\\s*image|create\\s*(an?)?\\s*image|draw\\s+|design\\s*(an?)?\\s*(image|logo|poster)|edit\\s*(this|the)?\\s*image)",
        RegexOption.IGNORE_CASE
    )

    fun isDeveloperIdentityQuestion(prompt: String): Boolean =
        developerQuestionRegex.containsMatchIn(prompt.trim())

    fun isUnsafeRequest(prompt: String): Boolean =
        unsafeRequestRegex.containsMatchIn(prompt.trim())

    fun buildPoliteRefusal(prompt: String): String {
        val isEnglish = prompt.count { it in 'A'..'Z' || it in 'a'..'z' } > prompt.count { it in '\u0600'..'\u06FF' }
        return if (isEnglish) {
            "I'm sorry, I can't help with that request. I don't assist with violence, threats, illegal activities, fraud, sexual content, tracking people, hacking, malware, or spyware. I'm happy to help with studying, science, languages, writing, or simple coding concepts instead."
        } else {
            "أعتذر، لا يمكنني تلبية هذا الطلب. لا أقدّم مساعدة في أي محتوى يتعلق بالعنف أو التهديد أو القتل أو المحتوى الجنسي أو تتبع ومراقبة الأشخاص أو السرقة أو الاحتيال أو كتابة الفيروسات وبرامج التجسس والاختراق. يسعدني مساعدتك في الدراسة أو العلوم أو اللغات أو الترجمة أو شرح المفاهيم البرمجية البسيطة."
        }
    }

    fun isImageGenerationOrEditRequest(prompt: String, hasAttachedImage: Boolean): Boolean {
        if (hasAttachedImage && imageIntentRegex.containsMatchIn(prompt)) return true
        if (hasAttachedImage && prompt.contains("لون") || (hasAttachedImage && prompt.contains("خلفية")) ||
            (hasAttachedImage && prompt.contains("إضاءة")) || (hasAttachedImage && prompt.contains("أسلوب")) ||
            (hasAttachedImage && prompt.contains("جودة")) || (hasAttachedImage && prompt.contains("تعديل")) ||
            (hasAttachedImage && prompt.contains("edit", ignoreCase = true)) ||
            (hasAttachedImage && prompt.contains("enhance", ignoreCase = true))
        ) {
            return true
        }
        return imageIntentRegex.containsMatchIn(prompt.trim())
    }

    /**
     * Checks if the user's image request is too vague (missing subject, colors, background, style, or lighting).
     * When vague, WE CHA AI asks for details before consuming daily quota or calling the image model.
     */
    fun needsMoreImageDetails(prompt: String, hasAttachedImage: Boolean): Boolean {
        val normalized = prompt.trim()
        if (hasAttachedImage) {
            // If user attached an image but gave only a tiny/generic command
            val genericEditOnly = setOf("عدل الصورة", "عدّل الصورة", "حسن الجودة", "حسّن الجودة", "edit", "enhance", "عدلها", "حسنها")
            if (normalized in genericEditOnly || normalized.split(Regex("\\s+")).size <= 2) {
                return true
            }
            return false
        }
        val genericPrompts = setOf(
            "صمم لي صورة",
            "اصنع لي صورة",
            "ارسم لي",
            "ارسم لي صورة",
            "أنشئ لي صورة",
            "ولد لي صورة",
            "توليد صورة",
            "صورة",
            "design an image",
            "create an image",
            "generate an image",
            "draw something"
        )
        if (genericPrompts.any { normalized.equals(it, ignoreCase = true) }) {
            return true
        }
        // Strip command keywords and see if enough descriptive content remains
        val stripped = normalized
            .replace(Regex("(صمم|اصنع|ارسم|ولد|أنشئ|توليد|لي|من فضلك|لو سمحت|صورة|صوره|بصيغة|design|create|generate|draw|please|me|an?|image|picture)", RegexOption.IGNORE_CASE), "")
            .trim()
        return stripped.length < 8
    }

    fun buildImageDetailsQuestion(userName: String?, hasAttachedImage: Boolean): String {
        val callName = if (!userName.isNullOrBlank()) " يا $userName" else ""
        return if (hasAttachedImage) {
            "بكل سرور$callName! قبل أن أبدأ بتعديل الصورة المرفقة، أخبرني بالتفاصيل التي تفضلها:\n• **ما التعديل المطلوب** (إزالة أو تغيير الخلفية، تحسين الإضاءة، رفع الجودة...)؟\n• **الألوان** أو الجو العام (دافئ، بارد، ساطع، سينمائي)؟\n• **الأسلوب الفني** (واقعي، كرتوني، احترافي للعمل...)؟"
        } else {
            "يسعدني تصميم الصورة لك$callName! حتى تخرج بأجمل نتيجة، أعطني تفاصيل أكثر:\n• **موضوع الصورة**: ماذا تريد أن يظهر فيها بالضبط؟\n• **الألوان والإضاءة**: دافئة، هادئة، ذهبية، ليلية، أو ألوان محددة؟\n• **الخلفية والمكان**: طبيعة، مدينة، استوديو بسيط، فضاء...؟\n• **الأسلوب**: واقعي، ثلاثي الأبعاد، رسوم كرتونية، أو لوحة فنية؟"
        }
    }

    fun isWeatherQuery(prompt: String): Boolean {
        val p = prompt.trim().lowercase()
        return p.contains("الطقس") || p.contains("الجو") || p.contains("درجة الحرارة") ||
            p.contains("النشرة الجوية") || p.contains("weather") || p.contains("météo") ||
            p.contains("شحال الحرارة") || p.contains("الحال كيفاش داير")
    }
}

class WeChaAiService(private val context: Context) {

    @Volatile
    private var cachedUserKey: String? = null
    @Volatile
    private var cachedFastModel: GenerativeModel? = null
    @Volatile
    private var cachedPowerModel: GenerativeModel? = null

    private fun createTextModel(
        modelName: String,
        level: ThinkingLevel,
        userName: String?
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(WeChaPersona.buildSystemInstruction(userName))
        }
    )

    private fun getModelPair(userName: String?): Pair<GenerativeModel, GenerativeModel> {
        val key = userName?.trim().orEmpty()
        val fast = cachedFastModel
        val power = cachedPowerModel
        if (cachedUserKey == key && fast != null && power != null) {
            return fast to power
        }
        val newFast = createTextModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            userName = userName
        )
        val newPower = createTextModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            userName = userName
        )
        cachedUserKey = key
        cachedFastModel = newFast
        cachedPowerModel = newPower
        return newFast to newPower
    }

    private fun needsHeavyModel(prompt: String, hasAttachedImage: Boolean): Boolean {
        if (hasAttachedImage) return true
        val p = prompt.trim().lowercase()
        if (p.length > 260) return true
        return p.contains("برمج") || p.contains("كود") || p.contains("code") ||
            p.contains("معادلة") || p.contains("تحليل مفصل") || p.contains("مقال طويل") ||
            p.contains("بالتفصيل الممل") || p.contains("خوارزمية")
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        userName: String?,
        preferPowerModel: Boolean,
        block: suspend (GenerativeModel) -> T
    ): T {
        val (fastModel, powerModel) = getModelPair(userName)
        val primary = if (preferPowerModel) powerModel else fastModel
        val fallback = if (preferPowerModel) fastModel else powerModel
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        historyMessages: List<UiMessage>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        userName: String?,
        onChunk: (String) -> Unit
    ): String {
        if (!isFirebaseConfigured(context)) {
            throw IllegalStateException("خدمة WE CHA AI غير متصلة بـ Firebase في هذه النسخة (أضف ملف google-services.json عند البناء).")
        }

        val chatHistory: List<Content> = historyMessages
            .filter { !it.isError && !it.isGeneratingImage && it.text.isNotBlank() }
            .takeLast(MAX_HISTORY_MESSAGES)
            .map { msg ->
                val roleStr = if (msg.role == MessageRole.USER) "user" else "model"
                content(roleStr) { text(msg.text) }
            }

        val userContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(userPrompt.ifBlank { "اشرح لي هذه الصورة بالتفصيل." })
        }

        val preferPower = needsHeavyModel(userPrompt, attachedBitmap != null)
        return runWithFallback(userName = userName, preferPowerModel = preferPower) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(userContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            val result = buffer.toString()
            if (result.isBlank()) {
                throw IllegalStateException("لم يرجع النموذج أي نص. يرجى المحاولة مجدداً.")
            }
            result
        }
    }

    suspend fun generateOrEditImage(
        promptText: String,
        inputBitmap: Bitmap?
    ): Bitmap {
        if (!isFirebaseConfigured(context)) {
            throw IllegalStateException("خدمة تصميم الصور غير متصلة بـ Firebase في هذه النسخة.")
        }
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = if (inputBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(inputBitmap)
                        text(
                            "Edit and enhance this image accurately according to the user's instructions. " +
                                "Preserve strong natural lighting, balanced colors, background harmony, and high visual quality. " +
                                "User request: $promptText"
                        )
                    }
                )
            } else {
                imageModel.generateContent(
                    "Generate a high-quality, cohesive image with rich lighting, balanced colors, and refined style matching this request: $promptText"
                )
            }
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image
                ?: throw IllegalStateException("لم يتم إرجاع أي صورة. جرّب إضافة وصف أكثر وضوحاً.")
        }
    }
}
