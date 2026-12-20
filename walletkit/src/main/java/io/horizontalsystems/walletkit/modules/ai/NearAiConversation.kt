package io.horizontalsystems.walletkit.modules.ai

import androidx.compose.ui.graphics.ImageBitmap

internal data class NearAiMessage(
    val role: String,
    val content: String,
    val imageDataUrl: String? = null,
)

internal data class NearAiTurn(
    val question: String,
    val answer: String,
    val attachedPreview: ImageBitmap? = null,
    val localCheck: AddressAnalysisResult? = null,
    val actionCards: List<ZerekActionCard> = emptyList(),
)

internal data class NearAiConversation(val turns: List<NearAiTurn> = emptyList()) {
    fun messagesFor(
        question: String,
        systemPrompt: String? = null,
        imageDataUrl: String? = null,
        localNote: String? = null,
    ): List<NearAiMessage> = buildList {
        if (!systemPrompt.isNullOrBlank()) {
            add(NearAiMessage("system", systemPrompt))
        }
        turns.forEach { turn ->
            add(NearAiMessage("user", turn.question))
            add(NearAiMessage("assistant", turn.answer))
        }
        val userContent = if (localNote.isNullOrBlank()) question else "$question\n\n[$localNote]"
        add(NearAiMessage("user", userContent, imageDataUrl = imageDataUrl))
    }

    fun completed(
        question: String,
        answer: String,
        attachedPreview: ImageBitmap? = null,
        localCheck: AddressAnalysisResult? = null,
        actionCards: List<ZerekActionCard> = emptyList(),
    ) = NearAiConversation(
        turns = (turns + NearAiTurn(question, answer, attachedPreview, localCheck, actionCards)).takeLast(MAX_TURNS),
    )

    private companion object {
        const val MAX_TURNS = 8
    }
}
