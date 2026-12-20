package io.horizontalsystems.walletkit.modules.nearintents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class NearIntentSendPrefillTest {

    private val solAddress = "9xQeWvG816bUx9EPjHmaT23yvVM2ZWbrrpZb9PusVFin"
    private val evmAddress = "0x1234567890abcdef1234567890abcdef12345678"

    @Test
    fun consumeReturnsStoredPrefillOnce() {
        NearIntentSendPrefill.consume()
        NearIntentSendPrefill.set(address = " $solAddress ", tokenSymbol = " usdt ", amount = " 5 ")

        val first = NearIntentSendPrefill.consume()
        assertEquals(solAddress, first?.address)
        assertEquals("usdt", first?.tokenSymbol)
        assertEquals("5", first?.amount)
        assertNull(NearIntentSendPrefill.consume())
    }

    @Test
    fun resolveRouteMatchesSolanaTokenSymbol() {
        val routes = NearIntentsCatalog.routes
        assertEquals("sol_usdc", resolveNearIntentRoute(routes, solAddress, "USDC")?.id)
        assertEquals("sol_usdt", resolveNearIntentRoute(routes, solAddress, "usdt")?.id)
        assertEquals("sol_sol", resolveNearIntentRoute(routes, solAddress, "SOL")?.id)
        assertEquals("sol_usdc", resolveNearIntentRoute(routes, solAddress, null)?.id)
    }

    @Test
    fun resolveRouteMatchesEvmAndNearAddresses() {
        val routes = NearIntentsCatalog.routes
        assertEquals(DestinationFamily.EVM, resolveNearIntentRoute(routes, evmAddress, "USDC")?.family)
        assertEquals("near_usdc", resolveNearIntentRoute(routes, "alice.near", "USDC")?.id)
    }

    @Test
    fun convertAmountToZecHandlesStablecoinsSolAndZec() {
        val zecPrice = BigDecimal("500")
        val solPrice = BigDecimal("100")

        assertEquals("0.01", convertNearIntentPrefillAmountToZec("5", "USDC", zecPrice))
        assertEquals("0.02", convertNearIntentPrefillAmountToZec("10", "USDT", zecPrice))
        assertEquals("0.02", convertNearIntentPrefillAmountToZec("0.1", "SOL", zecPrice, solPrice))
        assertEquals("0.05", convertNearIntentPrefillAmountToZec("0.05", "ZEC", zecPrice))
        assertNull(convertNearIntentPrefillAmountToZec("5", "SOL", zecPrice, solUsdPrice = null))
        assertNull(convertNearIntentPrefillAmountToZec("-1", "USDC", zecPrice))
    }

    @Test
    fun resolveReceiveRouteMatchesBaseSolanaPolygonAndOptimism() {
        val routes = NearIntentsCatalog.routes
        assertEquals(
            "base_usdc",
            resolveNearIntentReceiveRoute(routes, networkHint = null, tokenSymbol = "USDC", textHint = "Receive 100 USDC on Base")?.id,
        )
        assertEquals(
            "sol_usdt",
            resolveNearIntentReceiveRoute(routes, networkHint = "Solana", tokenSymbol = "USDT")?.id,
        )
        assertEquals(
            "pol_usdc",
            resolveNearIntentReceiveRoute(routes, networkHint = null, tokenSymbol = "USDC", textHint = "Polygon USDC")?.id,
        )
        assertEquals(
            "op_usdc",
            resolveNearIntentReceiveRoute(routes, networkHint = "Optimism", tokenSymbol = "USDC")?.id,
        )
        assertEquals(
            "bsc_usdc",
            resolveNearIntentReceiveRoute(routes, networkHint = null, tokenSymbol = "USDC", textHint = "BNB chain")?.id,
        )
        assertEquals(
            "near_usdc",
            resolveNearIntentReceiveRoute(routes, networkHint = "NEAR", tokenSymbol = "USDC")?.id,
        )
    }

    @Test
    fun receivePrefillConsumesOnce() {
        NearIntentReceivePrefill.consume()
        NearIntentReceivePrefill.set(networkHint = "Base", tokenSymbol = "USDC", amount = "100", textHint = "Receive 100 USDC on Base")
        val first = NearIntentReceivePrefill.consume()
        assertEquals("Base", first?.networkHint)
        assertEquals("USDC", first?.tokenSymbol)
        assertEquals("100", first?.amount)
        assertNull(NearIntentReceivePrefill.consume())
    }
}
