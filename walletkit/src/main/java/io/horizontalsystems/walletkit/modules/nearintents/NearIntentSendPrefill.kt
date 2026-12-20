package io.horizontalsystems.walletkit.modules.nearintents

import io.horizontalsystems.walletkit.modules.ai.isValidSolanaAddress
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

data class NearIntentSendPrefillData(
    val address: String? = null,
    val tokenSymbol: String? = null,
    val amount: String? = null,
)

object NearIntentSendPrefill {
    @Volatile
    private var pending: NearIntentSendPrefillData? = null

    fun set(address: String?, tokenSymbol: String?, amount: String?) {
        val cleanAddress = address?.trim()?.takeIf { it.isNotEmpty() }
        val cleanSymbol = tokenSymbol?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAmount = amount?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanAddress == null && cleanSymbol == null && cleanAmount == null) return
        pending = NearIntentSendPrefillData(
            address = cleanAddress,
            tokenSymbol = cleanSymbol,
            amount = cleanAmount,
        )
    }

    fun consume(): NearIntentSendPrefillData? {
        val value = pending
        pending = null
        return value
    }
}

data class NearIntentReceivePrefillData(
    val networkHint: String? = null,
    val tokenSymbol: String? = null,
    val amount: String? = null,
    val textHint: String? = null,
)

object NearIntentReceivePrefill {
    @Volatile
    private var pending: NearIntentReceivePrefillData? = null

    fun set(
        networkHint: String? = null,
        tokenSymbol: String? = null,
        amount: String? = null,
        textHint: String? = null,
    ) {
        val cleanNetwork = networkHint?.trim()?.takeIf { it.isNotEmpty() }
        val cleanSymbol = tokenSymbol?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAmount = amount?.trim()?.takeIf { it.isNotEmpty() }
        val cleanText = textHint?.trim()?.takeIf { it.isNotEmpty() }
        if (listOfNotNull(cleanNetwork, cleanSymbol, cleanAmount, cleanText).isEmpty()) return
        pending = NearIntentReceivePrefillData(
            networkHint = cleanNetwork,
            tokenSymbol = cleanSymbol,
            amount = cleanAmount,
            textHint = cleanText,
        )
    }

    fun consume(): NearIntentReceivePrefillData? {
        val value = pending
        pending = null
        return value
    }
}

internal fun resolveNearIntentReceiveRoute(
    routes: List<NearIntentRoute>,
    networkHint: String?,
    tokenSymbol: String?,
    textHint: String? = null,
): NearIntentRoute? {
    val combined = listOfNotNull(networkHint, tokenSymbol, textHint)
        .joinToString(" ")
        .lowercase(Locale.US)
    val matchedChain = inferChainNameFromHint(combined)
    val candidates = if (matchedChain != null) {
        routes.filter { it.chainName.equals(matchedChain, ignoreCase = true) }.ifEmpty { routes }
    } else {
        routes
    }
    val symbol = extractTokenSymbolHint(tokenSymbol, combined)
    return if (symbol != null) {
        candidates.firstOrNull { it.tokenSymbol.equals(symbol, ignoreCase = true) } ?: candidates.firstOrNull()
    } else {
        candidates.firstOrNull()
    }
}

private fun inferChainNameFromHint(text: String): String? = when {
    "base" in text -> "Base"
    "optimism" in text || Regex("\\bop\\b").containsMatchIn(text) -> "Optimism"
    "polygon" in text || "matic" in text || Regex("\\bpol\\b").containsMatchIn(text) -> "Polygon"
    "bsc" in text || "bnb" in text || "binance" in text -> "BSC"
    "near" in text -> "NEAR"
    "solana" in text || Regex("\\bsol\\b").containsMatchIn(text) -> "Solana"
    else -> null
}

private fun extractTokenSymbolHint(tokenSymbol: String?, combined: String): String? {
    val direct = tokenSymbol?.trim()?.uppercase(Locale.US)
    return when {
        direct in setOf("USDC", "USDT", "SOL") -> direct
        "usdt" in combined -> "USDT"
        "usdc" in combined -> "USDC"
        Regex("\\bsol\\b").containsMatchIn(combined) -> "SOL"
        else -> null
    }
}

internal fun resolveNearIntentRoute(
    routes: List<NearIntentRoute>,
    address: String?,
    tokenSymbol: String?,
): NearIntentRoute? {
    val family = inferDestinationFamily(address)
    val candidates = if (family != null) {
        routes.filter { it.family == family }.ifEmpty { routes }
    } else {
        routes
    }
    val symbol = tokenSymbol?.trim()?.uppercase(Locale.US)?.takeIf { it.isNotEmpty() }
    if (symbol != null) {
        candidates.firstOrNull { it.tokenSymbol.equals(symbol, ignoreCase = true) }?.let { return it }
    }
    return candidates.firstOrNull()
}

internal fun inferDestinationFamily(address: String?): DestinationFamily? {
    val trimmed = address?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        trimmed.startsWith("0x", ignoreCase = true) && trimmed.length == 42 -> DestinationFamily.EVM
        trimmed.endsWith(".near", ignoreCase = true) ||
            trimmed.endsWith(".tg", ignoreCase = true) ||
            (trimmed.length == 64 && trimmed.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) ->
            DestinationFamily.NEAR
        isValidSolanaAddress(trimmed) -> DestinationFamily.SOLANA
        else -> null
    }
}

internal fun convertNearIntentPrefillAmountToZec(
    amount: String?,
    tokenSymbol: String?,
    zecUsdPrice: BigDecimal?,
    solUsdPrice: BigDecimal? = null,
): String? {
    val parsed = amount?.trim()?.replace(',', '.')?.toBigDecimalOrNull()
        ?.takeIf { it > BigDecimal.ZERO }
        ?: return null
    val zecPrice = zecUsdPrice?.takeIf { it > BigDecimal.ZERO }
    val solPrice = solUsdPrice?.takeIf { it > BigDecimal.ZERO }
    val zecAmount = when (tokenSymbol?.trim()?.uppercase(Locale.US).orEmpty()) {
        "ZEC" -> parsed
        "USDC", "USDT", "USD" -> zecPrice?.let { parsed.divide(it, 4, RoundingMode.HALF_UP) }
        "SOL" -> if (zecPrice != null && solPrice != null) {
            parsed.multiply(solPrice).divide(zecPrice, 4, RoundingMode.HALF_UP)
        } else {
            null
        }
        else -> null
    }
    return zecAmount?.takeIf { it > BigDecimal.ZERO }?.stripTrailingZeros()?.toPlainString()
}
