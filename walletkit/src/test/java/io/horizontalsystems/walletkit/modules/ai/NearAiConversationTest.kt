package io.horizontalsystems.walletkit.modules.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NearAiConversationTest {
    @Test
    fun followUpIncludesPriorQuestionAndVerifiedAnswerInOrder() {
        val conversation = NearAiConversation().completed("Remember WALLET-42", "Remembered")

        assertEquals(
            listOf(
                NearAiMessage("user", "Remember WALLET-42"),
                NearAiMessage("assistant", "Remembered"),
                NearAiMessage("user", "What did I ask you to remember?"),
            ),
            conversation.messagesFor("What did I ask you to remember?"),
        )
    }

    @Test
    fun historyDropsCompleteOldTurns() {
        val conversation = (1..10).fold(NearAiConversation()) { history, index ->
            history.completed("Question $index", "Answer $index")
        }

        val messages = conversation.messagesFor("Follow-up")
        assertEquals(17, messages.size)
        assertEquals(NearAiMessage("user", "Question 3"), messages.first())
        assertEquals(NearAiMessage("assistant", "Answer 10"), messages[messages.lastIndex - 1])
        assertEquals(NearAiMessage("user", "Follow-up"), messages.last())
    }

    @Test
    fun newConversationSendsOnlyItsFirstQuestion() {
        assertEquals(
            listOf(NearAiMessage("user", "First question")),
            NearAiConversation().messagesFor("First question"),
        )
    }

    @Test
    fun systemPromptAndImageApplyOnlyToCurrentTurn() {
        val conversation = NearAiConversation().completed("First screenshot", "Looks like Solana USDC")
        val messages = conversation.messagesFor(
            question = "Is this safe?",
            systemPrompt = "You are Zerek AI.",
            imageDataUrl = "data:image/jpeg;base64,AAAA",
            localNote = "Local offline check: Solana Address",
        )

        assertEquals(4, messages.size)
        assertEquals(NearAiMessage("system", "You are Zerek AI."), messages[0])
        assertNull(messages[1].imageDataUrl)
        assertEquals("Is this safe?\n\n[Local offline check: Solana Address]", messages[3].content)
        assertEquals("data:image/jpeg;base64,AAAA", messages[3].imageDataUrl)
    }
}
