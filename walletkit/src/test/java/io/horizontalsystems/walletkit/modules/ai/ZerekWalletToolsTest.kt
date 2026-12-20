package io.horizontalsystems.walletkit.modules.ai

import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZerekWalletToolsTest {

    @Test
    fun parseWalletActionCardValidatesSupportedActionsAndFields() {
        val send = parseWalletActionCard(
            """{"action":"send","title":"Send USDC","note":"Confirm recipient first","address":"vines1vzrYbzLMRdu58ou5XTby4qAqVRLmqo36NKPTg","amount":"25.50","tokenSymbol":"USDC"}""",
        )
        assertEquals(ZerekActionType.SEND, send?.type)
        assertEquals("Send USDC", send?.title)
        assertEquals("25.5", send?.amount)
        assertEquals("USDC", send?.tokenSymbol)
        assertEquals("25.5 USDC → vines1vz…6NKPTg", send?.let(::formatActionPreview))

        val receive = parseWalletActionCard("""{"action":"receive"}""")
        assertEquals(ZerekActionType.RECEIVE, receive?.type)
        assertNull(receive?.address)

        val crossPay = parseWalletActionCard("""{"action":"pay_other_chain","note":"Pay Solana from ZEC"}""")
        assertEquals(ZerekActionType.PAY_OTHER_CHAIN, crossPay?.type)

        val crossReceive = parseWalletActionCard("""{"action":"receive_as_zec"}""")
        assertEquals(ZerekActionType.RECEIVE_AS_ZEC, crossReceive?.type)
    }

    @Test
    fun parseWalletActionCardRejectsUnknownActionsAndInvalidAmounts() {
        assertNull(parseWalletActionCard("""{"action":"execute_transfer"}"""))
        assertNull(parseWalletActionCard("not-json"))
        val badAmount = parseWalletActionCard("""{"action":"send","amount":"-10","address":"bad address with spaces"}""")
        assertEquals(ZerekActionType.SEND, badAmount?.type)
        assertNull(badAmount?.amount)
        assertNull(badAmount?.address)
    }

    @Test
    fun formatWalletSnapshotJsonAggregatesUsdAndKztAndSortsByValue() {
        val json = formatWalletSnapshotJson(
            gson = Gson(),
            accountName = "Main Wallet",
            isWatchOnly = false,
            isBackedUp = true,
            kztPerUsd = 500.0,
            assets = listOf(
                LocalAssetSnapshot(
                    symbol = "SOL",
                    name = "Solana",
                    blockchain = "Solana",
                    available = "0.1",
                    total = "0.1",
                    pending = null,
                    unshielded = null,
                    valueUsd = 15.0,
                    syncStatus = "synced",
                    receiveAddress = "vines1vzrYbzLMRdu58ou5XTby4qAqVRLmqo36NKPTg",
                ),
                LocalAssetSnapshot(
                    symbol = "ZEC",
                    name = "Zcash",
                    blockchain = "Zcash",
                    available = "2.5",
                    total = "3",
                    pending = null,
                    unshielded = "0.5",
                    valueUsd = 120.0,
                    syncStatus = "synced",
                    receiveAddress = "u1exampleunifiedaddress",
                ),
            ),
        )
        assertTrue(json.contains("\"totalValueUsd\":135.0"))
        assertTrue(json.contains("\"approxTotalKzt\":67500"))
        assertTrue(json.indexOf("\"symbol\":\"ZEC\"") < json.indexOf("\"symbol\":\"SOL\""))
    }
}
