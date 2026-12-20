package io.horizontalsystems.walletkit.modules.ai

import android.content.Context
import android.content.res.Resources
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import io.horizontalsystems.walletkit.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

internal data class ZerekScreenContext(
    val screenKey: String,
    val screenTitle: String,
    val badgeText: String,
    val contextSummary: String,
)

internal data class ContextChatMessage(
    val isUser: Boolean,
    val text: String,
    val verified: Boolean = false,
    val actionCards: List<ZerekActionCard> = emptyList(),
)

internal data class ContextAiCacheEntry(
    val apiMessages: List<NearAiMessage>,
    val visibleMessages: List<ContextChatMessage>,
    val verifiedReports: Int,
)

internal object ZerekContextAiCache {
    private const val MAX_ENTRIES = 24
    private val entries = LinkedHashMap<String, ContextAiCacheEntry>(MAX_ENTRIES, 0.75f, true)

    fun keyFor(context: ZerekScreenContext, localeTag: String = Locale.getDefault().toLanguageTag()): String =
        "${context.screenKey}|${context.contextSummary.hashCode()}|$localeTag"

    @Synchronized
    fun get(key: String): ContextAiCacheEntry? = entries[key]

    @Synchronized
    fun put(key: String, entry: ContextAiCacheEntry) {
        entries[key] = entry
        while (entries.size > MAX_ENTRIES) {
            val eldest = entries.entries.iterator().next().key
            entries.remove(eldest)
        }
    }

    @Synchronized
    fun remove(key: String) {
        entries.remove(key)
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}

internal class ContextAiController(
    private val appContext: Context,
    private val scope: CoroutineScope,
) {
    private var client: NearAiChatClient? = null
    private val apiMessages = mutableListOf<NearAiMessage>()

    val visibleMessages = mutableStateListOf<ContextChatMessage>()
    var busy by mutableStateOf(false)
        private set
    var activeTool by mutableStateOf<String?>(null)
        private set
    var errorText by mutableStateOf<String?>(null)
        private set
    var verifiedReports by mutableIntStateOf(0)
        private set
    var hasExplained by mutableStateOf(false)
        private set

    fun explainScreen(context: ZerekScreenContext, force: Boolean = false) {
        if (busy || (hasExplained && !force)) return
        val cacheKey = ZerekContextAiCache.keyFor(context)
        if (!force && restoreFromCache(cacheKey)) return
        hasExplained = true
        if (force) {
            ZerekContextAiCache.remove(cacheKey)
            apiMessages.clear()
            visibleMessages.clear()
        }
        errorText = null
        runTurn(context, userPrompt = buildAutoExplainPrompt(context), showUserBubble = false)
    }

    private fun restoreFromCache(cacheKey: String): Boolean {
        val cached = ZerekContextAiCache.get(cacheKey) ?: return false
        apiMessages.clear()
        apiMessages.addAll(cached.apiMessages)
        visibleMessages.clear()
        visibleMessages.addAll(cached.visibleMessages)
        verifiedReports = cached.verifiedReports
        errorText = null
        hasExplained = true
        return true
    }

    fun askFollowUp(context: ZerekScreenContext, rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || busy) return
        errorText = null
        runTurn(context, userPrompt = text, showUserBubble = true)
    }

    private fun runTurn(
        context: ZerekScreenContext,
        userPrompt: String,
        showUserBubble: Boolean,
    ) {
        if (showUserBubble) {
            visibleMessages.add(ContextChatMessage(isUser = true, text = userPrompt))
        }
        if (apiMessages.isEmpty()) {
            apiMessages.add(NearAiMessage("system", buildContextSystemPrompt(context)))
        }
        val outgoing = apiMessages + NearAiMessage("user", userPrompt)
        busy = true
        activeTool = null

        scope.launch {
            try {
                val aiClient = client ?: NearAiChatClient(appContext).also { client = it }
                val reply = aiClient.ask(outgoing) { toolName -> activeTool = toolName }
                apiMessages.add(NearAiMessage("user", userPrompt))
                apiMessages.add(NearAiMessage("assistant", reply.answer))
                verifiedReports = reply.modelReports
                visibleMessages.add(
                    ContextChatMessage(
                        isUser = false,
                        text = reply.answer,
                        verified = true,
                        actionCards = reply.actionCards,
                    )
                )
                ZerekContextAiCache.put(
                    ZerekContextAiCache.keyFor(context),
                    ContextAiCacheEntry(apiMessages.toList(), visibleMessages.toList(), verifiedReports),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: NearAiFailure) {
                errorText = formatContextError(appContext.resources, e)
            } catch (_: IOException) {
                errorText = appContext.getString(R.string.Ai_Near_Error)
            } finally {
                busy = false
                activeTool = null
            }
        }
    }

    suspend fun reverifyTee(): Int {
        val aiClient = client ?: NearAiChatClient(appContext).also { client = it }
        val reports = aiClient.verify()
        verifiedReports = reports
        return reports
    }

    fun close() {
        client?.close()
        client = null
    }
}

private fun buildContextSystemPrompt(context: ZerekScreenContext): String {
    val lang = Locale.getDefault().displayLanguage.ifBlank { "English" }
    return """
        You are Zerek AI, an inline beginner-friendly wallet guide floating over the user's current screen.
        Respond in $lang (unless the user writes in another language, then match their language).
        Be concise (3-5 short plain sentences or compact bullets), warm, and zero-jargon.
        Do not use markdown headings or raw asterisks; write clean readable text.
        Ground your answer in the live screen snapshot below — cite the actual amounts, coins, and recent transactions visible on screen.
        Never invent numbers or transactions not present in the snapshot or tool results.
        For the initial explanation of the current screen, answer directly from SCREEN SNAPSHOT without calling any tools.
        You have tools (`get_my_wallet`, `inspect_solana_address`, `show_wallet_action`) if the user asks a follow-up question or wants to open Receive/Send directly.
        When calling `show_wallet_action` for a specific coin (e.g. BTC, ZEC, ETH, SOL), ALWAYS pass `tokenSymbol` (like "BTC") so tapping the button opens that coin's Receive QR or Send screen directly.

        CURRENT SCREEN: ${context.screenTitle}
        SCREEN SNAPSHOT:
        ${context.contextSummary}
    """.trimIndent()
}

private fun buildAutoExplainPrompt(context: ZerekScreenContext): String =
    "Explain clearly what I am looking at on the '${context.screenTitle}' screen right now, " +
        "mentioning my actual visible balance/items and what I can do here next."

internal fun formatContextError(resources: Resources, error: NearAiFailure): String = when {
    error.httpStatus == 429 -> resources.getString(R.string.Ai_Near_RateLimit)
    error.httpStatus != null -> resources.getString(R.string.Ai_Near_HttpError, error.httpStatus)
    error.stage == "signature" || error.stage == "attestation" -> resources.getString(R.string.Ai_Near_VerifyError)
    else -> resources.getString(R.string.Ai_Near_Error)
}

internal fun renderInlineBold(text: String): AnnotatedString = buildAnnotatedString {
    var index = 0
    while (index < text.length) {
        val start = text.indexOf("**", index)
        val end = if (start != -1) text.indexOf("**", start + 2) else -1
        if (start == -1 || end == -1) {
            append(text.substring(index))
            break
        }
        append(text.substring(index, start))
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
            append(text.substring(start + 2, end))
        }
        index = end + 2
    }
}
