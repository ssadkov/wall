package io.horizontalsystems.walletkit.modules.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class ZerekContextAiCacheTest {

    @Before
    fun resetCache() {
        ZerekContextAiCache.clear()
    }

    @Test
    fun storesAndRestoresConversationByScreenAndSnapshot() {
        val ctx = ZerekScreenContext(
            screenKey = "balance_1",
            screenTitle = "Zerek Wallet Home",
            badgeText = "Wallet · $9.18",
            contextSummary = "Total balance: $9.18",
        )
        val key = ZerekContextAiCache.keyFor(ctx, localeTag = "ru-RU")
        val entry = ContextAiCacheEntry(
            apiMessages = listOf(
                NearAiMessage("system", "sys"),
                NearAiMessage("user", "explain"),
                NearAiMessage("assistant", "У вас $9.18 в ZEC."),
            ),
            visibleMessages = listOf(
                ContextChatMessage(isUser = false, text = "У вас $9.18 в ZEC.", verified = true),
            ),
            verifiedReports = 2,
        )

        ZerekContextAiCache.put(key, entry)

        val restored = ZerekContextAiCache.get(key)
        assertNotNull(restored)
        assertEquals(entry, restored)
    }

    @Test
    fun invalidatesKeyWhenSnapshotOrLocaleChanges() {
        val ctx1 = ZerekScreenContext("balance_1", "Home", "Wallet", "Balance: $9.18")
        val ctx2 = ZerekScreenContext("balance_1", "Home", "Wallet", "Balance: $15.00")

        val key1Ru = ZerekContextAiCache.keyFor(ctx1, localeTag = "ru-RU")
        val key2Ru = ZerekContextAiCache.keyFor(ctx2, localeTag = "ru-RU")
        val key1En = ZerekContextAiCache.keyFor(ctx1, localeTag = "en-US")

        assertNotEquals(key1Ru, key2Ru)
        assertNotEquals(key1Ru, key1En)
    }

    @Test
    fun evictsLeastRecentlyUsedBeyondCapacity() {
        val sampleEntry = ContextAiCacheEntry(emptyList(), emptyList(), 1)
        val firstKey = "screen_0|0|en"
        ZerekContextAiCache.put(firstKey, sampleEntry)

        for (i in 1..25) {
            ZerekContextAiCache.put("screen_$i|$i|en", sampleEntry)
        }

        assertNull(ZerekContextAiCache.get(firstKey))
        assertNotNull(ZerekContextAiCache.get("screen_25|25|en"))
    }

    @Test
    fun removeDropsSingleEntryWithoutClearingOthers() {
        val sampleEntry = ContextAiCacheEntry(emptyList(), emptyList(), 1)
        ZerekContextAiCache.put("a", sampleEntry)
        ZerekContextAiCache.put("b", sampleEntry)

        ZerekContextAiCache.remove("a")

        assertNull(ZerekContextAiCache.get("a"))
        assertNotNull(ZerekContextAiCache.get("b"))
    }
}
