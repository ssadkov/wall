package io.horizontalsystems.walletkit.modules.ai

import io.horizontalsystems.marketkit.models.BlockchainType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ZerekActionRoutingTest {

    @Test
    fun inferBlockchainTypesDetectsSolana() {
        val chains = inferBlockchainTypesFromAddress("9xQeWvG816bUx9EPjHmaT23yvVM2ZWbrrpZb9PusVFin")
        assertEquals(listOf(BlockchainType.Solana), chains)
    }

    @Test
    fun inferBlockchainTypesDetectsZcashBitcoinAndEvm() {
        assertEquals(
            listOf(BlockchainType.Zcash),
            inferBlockchainTypesFromAddress("u1testzcashunifiedaddress1234567890"),
        )
        assertEquals(
            listOf(BlockchainType.Bitcoin),
            inferBlockchainTypesFromAddress("bc1qw508d6qejxtdg4y5r3zarvary0c5xw7kv8f3t4"),
        )
        val evm = inferBlockchainTypesFromAddress("0x1234567890abcdef1234567890abcdef12345678")
        assertTrue(evm != null && BlockchainType.Ethereum in evm && BlockchainType.Base in evm)
        assertNull(inferBlockchainTypesFromAddress("not-an-address"))
    }
}
