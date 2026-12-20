package io.horizontalsystems.walletkit.modules.ai

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.math.BigInteger
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.pow
import kotlin.math.round

private const val BASE58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
private const val SYSTEM_PROGRAM = "11111111111111111111111111111111"
private const val SPL_TOKEN_PROGRAM = "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA"
private const val SPL_TOKEN_2022_PROGRAM = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb"

private val SPL_TOKEN_PROGRAMS = setOf(SPL_TOKEN_PROGRAM, SPL_TOKEN_2022_PROGRAM)
private val BPF_LOADERS = setOf(
    "BPFLoader2111111111111111111111111111111111",
    "BPFLoaderUpgradeab1e11111111111111111111111",
    "BPFLoader1111111111111111111111111111111111",
)

private val KNOWN_PROGRAMS = mapOf(
    SYSTEM_PROGRAM to "System Program",
    SPL_TOKEN_PROGRAM to "SPL Token",
    SPL_TOKEN_2022_PROGRAM to "Token-2022",
    "Stake11111111111111111111111111111111111111" to "Solana Stake Program",
    "Vote111111111111111111111111111111111111111" to "Solana Vote Program",
    "JUP6LkbZbjS1jKKwapdHNy74zcZ3tLUZoi5QNyVTaV4" to "Jupiter",
    "KLend2g3cP87fffoy8q1mQqGKjrxjC8boSyAYavgmjD" to "Kamino Lend",
    "KvauGMspG5k6rtzrqqn7WNn3oZdyKqLKwK2XWQ8FLjd" to "Kamino Vault",
    "SQDS4ep65T869zMMBKyuUq6aD6EgTu8psMjkvj52pCf" to "Squads Multisig",
    "yie1Jjq6y3rjsiGkgMYnwTveSgpSrSh4n41JHRNyBih" to "Yield AI Safe",
)

private val SOL_DOMAIN_REGEX = Regex("^[a-z0-9][a-z0-9-]{0,62}\\.sol$")
private val EXPLORER_ADDR_REGEX = Regex(
    "^https?://(?:solscan\\.io/account|explorer\\.solana\\.com/address|solana\\.fm/address|orbmarkets\\.io/address)/([^/?#]+)",
    RegexOption.IGNORE_CASE,
)
private val SAFE_LABEL_REGEX = Regex("[^A-Za-z0-9 ._+\\-/]")
private val UTC_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC)

internal sealed class SolanaInputTarget {
    data class Address(val address: String) : SolanaInputTarget()
    data class Domain(val domain: String) : SolanaInputTarget()
    data class Invalid(val reason: String) : SolanaInputTarget()
}

internal data class SolanaAccountSummary(
    val accountType: String,
    val safeForNormalTransfer: Boolean,
    val solBalance: Double,
    val ownerProgram: String? = null,
    val mintDecimals: Int? = null,
    val tokenAccountMint: String? = null,
    val tokenAccountOwner: String? = null,
    val warning: String? = null,
)

internal data class SolanaActivitySummary(
    val recentTxCount: Int,
    val hasMoreHistory: Boolean,
    val failedTxCount: Int,
    val lastActivityUtc: String?,
)

internal data class SolanaHolding(
    val symbol: String,
    val name: String,
    val amount: String,
    val valueUsd: Double,
)

internal data class SolanaPortfolioSummary(
    val totalValueUsd: Double,
    val totalTokenAccounts: Int,
    val unpricedTokenCount: Int,
    val topHoldings: List<SolanaHolding>,
)

internal fun extractSolanaTarget(raw: String): SolanaInputTarget {
    val trimmed = raw.trim().trim('<', '>', '"', '\'', '(', ')', ',', ';')
    val candidate = EXPLORER_ADDR_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
        ?: trimmed.removePrefix("solana:").removePrefix("SOLANA:").substringBefore('?').trim()
    val lower = candidate.lowercase(Locale.US)
    return when {
        candidate.isEmpty() -> SolanaInputTarget.Invalid("No Solana address provided.")
        SOL_DOMAIN_REGEX.matches(lower) -> SolanaInputTarget.Domain(lower)
        isValidSolanaAddress(candidate) -> SolanaInputTarget.Address(candidate)
        else -> SolanaInputTarget.Invalid("Not a valid 32-byte base58 Solana address or .sol domain.")
    }
}

internal fun isValidSolanaAddress(value: String): Boolean {
    if (value.length !in 32..44 || value.any { it !in BASE58_ALPHABET }) return false
    var acc = BigInteger.ZERO
    val base = BigInteger.valueOf(58L)
    for (ch in value) {
        acc = acc.multiply(base).add(BigInteger.valueOf(BASE58_ALPHABET.indexOf(ch).toLong()))
    }
    val rawBytes = if (acc == BigInteger.ZERO) ByteArray(0) else acc.toByteArray()
    val nonZeroBytes = rawBytes.dropWhile { it == 0.toByte() }.size
    val leadingZeros = value.takeWhile { it == '1' }.length
    return leadingZeros + nonZeroBytes == 32
}

internal fun classifySolanaAccount(rpcJson: String): SolanaAccountSummary {
    val root = JsonParser.parseString(rpcJson).asJsonObject
    val value = root.getAsJsonObject("result")?.get("value")
    if (value == null || value.isJsonNull || !value.isJsonObject) {
        return SolanaAccountSummary(
            accountType = "uninitialized",
            safeForNormalTransfer = true,
            solBalance = 0.0,
            warning = "Brand-new or unused Solana address with 0 SOL on-chain. Verify with the recipient before sending large amounts.",
        )
    }
    val obj = value.asJsonObject
    val owner = obj.stringOrNull("owner").orEmpty()
    val executable = obj.get("executable")?.asBoolean == true
    val solBalance = (obj.get("lamports")?.asLong ?: 0L) / 1_000_000_000.0
    val parsedObj = obj.get("data")?.takeIf { it.isJsonObject }?.asJsonObject?.getAsJsonObject("parsed")
    val parsedType = parsedObj?.stringOrNull("type")
    val parsedInfo = parsedObj?.getAsJsonObject("info")
    return buildAccountClassification(owner, executable, solBalance, parsedType, parsedInfo)
}

private fun buildAccountClassification(
    owner: String,
    executable: Boolean,
    solBalance: Double,
    parsedType: String?,
    parsedInfo: JsonObject?,
): SolanaAccountSummary {
    val ownerName = KNOWN_PROGRAMS[owner] ?: owner
    val isProgram = executable || parsedType == "program" || owner in BPF_LOADERS
    val isSpl = owner in SPL_TOKEN_PROGRAMS
    return when {
        isProgram -> SolanaAccountSummary(
            accountType = "program",
            safeForNormalTransfer = false,
            solBalance = solBalance,
            ownerProgram = ownerName,
            warning = "DANGER: This is a Solana smart contract program, NOT a personal wallet. Sending funds here will likely lose them permanently.",
        )
        isSpl && parsedType == "mint" -> SolanaAccountSummary(
            accountType = "token_mint",
            safeForNormalTransfer = false,
            solBalance = solBalance,
            ownerProgram = ownerName,
            mintDecimals = parsedInfo?.get("decimals")?.asInt,
            warning = "DANGER: This is an SPL token mint (contract address), NOT a user wallet. Do not send funds to a token mint.",
        )
        isSpl && parsedType == "account" -> SolanaAccountSummary(
            accountType = "token_account",
            safeForNormalTransfer = false,
            solBalance = solBalance,
            ownerProgram = ownerName,
            tokenAccountMint = parsedInfo?.stringOrNull("mint"),
            tokenAccountOwner = parsedInfo?.stringOrNull("owner"),
            warning = "This is a single-token SPL account (ATA), not a main wallet address. Usually you should send to the owner's main wallet address instead.",
        )
        owner == SYSTEM_PROGRAM -> SolanaAccountSummary(
            accountType = "wallet",
            safeForNormalTransfer = true,
            solBalance = solBalance,
            ownerProgram = ownerName,
        )
        else -> SolanaAccountSummary(
            accountType = "program_account",
            safeForNormalTransfer = false,
            solBalance = solBalance,
            ownerProgram = ownerName,
            warning = "Owned by a smart contract ($ownerName), not a standard personal wallet. Only send if an app explicitly instructed you to.",
        )
    }
}

internal fun parseSolanaActivity(rpcJson: String): SolanaActivitySummary {
    val result = JsonParser.parseString(rpcJson).asJsonObject.getAsJsonArray("result")
        ?: return SolanaActivitySummary(0, false, 0, null)
    val txs = result.mapNotNull { it.takeIf { el -> el.isJsonObject }?.asJsonObject }
    val failed = txs.count { it.get("err")?.isJsonNull == false }
    val latestBlockTime = txs.mapNotNull { it.get("blockTime")?.takeIf { bt -> !bt.isJsonNull }?.asLong }.maxOrNull()
    val formattedTime = latestBlockTime?.let { UTC_FORMATTER.format(Instant.ofEpochSecond(it)) }
    return SolanaActivitySummary(
        recentTxCount = result.size(),
        hasMoreHistory = result.size() >= 10,
        failedTxCount = failed,
        lastActivityUtc = formattedTime,
    )
}

internal fun parseYieldAiPortfolio(portfolioJson: String): SolanaPortfolioSummary {
    val root = JsonParser.parseString(portfolioJson).asJsonObject
    val tokens = root.getAsJsonArray("tokens")
        ?: return SolanaPortfolioSummary(0.0, 0, 0, emptyList())
    val holdings = tokens.mapNotNull { el ->
        el.takeIf { it.isJsonObject }?.asJsonObject?.let(::parsePortfolioToken)
    }
    val totalUsd = holdings.sumOf { it.valueUsd }
    val unpriced = holdings.count { it.valueUsd <= 0.0 }
    return SolanaPortfolioSummary(
        totalValueUsd = round(totalUsd * 100.0) / 100.0,
        totalTokenAccounts = tokens.size(),
        unpricedTokenCount = unpriced,
        topHoldings = holdings.sortedByDescending { it.valueUsd }.take(8),
    )
}

private fun parsePortfolioToken(token: JsonObject): SolanaHolding? {
    val rawAmount = token.stringOrNull("amount")?.toDoubleOrNull()
    val decimals = token.get("decimals")?.takeIf { !it.isJsonNull }?.asInt ?: 0
    val uiAmount = rawAmount?.div(10.0.pow(decimals.coerceIn(0, 18)))
    if (uiAmount == null || !uiAmount.isFinite() || uiAmount <= 0.0) return null
    val valueUsd = token.stringOrNull("value")?.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
    val symbol = sanitizeLabel(token.stringOrNull("symbol"), 16, "UNKNOWN")
    val name = sanitizeLabel(token.stringOrNull("name"), 32, symbol)
    return SolanaHolding(
        symbol = symbol,
        name = name,
        amount = formatTokenAmount(uiAmount),
        valueUsd = round(valueUsd * 100.0) / 100.0,
    )
}

internal fun buildSolanaInspectionJson(
    gson: Gson,
    address: String,
    resolvedDomain: String?,
    account: SolanaAccountSummary?,
    activity: SolanaActivitySummary?,
    portfolio: SolanaPortfolioSummary?,
    matchedContactName: String?,
    partialErrors: List<String>,
): String {
    val payload = linkedMapOf<String, Any?>(
        "chain" to "solana",
        "address" to address,
        "resolvedFromDomain" to resolvedDomain,
        "savedContactName" to matchedContactName?.let { sanitizeLabel(it, 32, "") },
        "account" to account,
        "activity" to activity,
        "portfolio" to portfolio,
        "partialErrors" to partialErrors.ifEmpty { null },
    )
    return gson.toJson(payload)
}

private fun sanitizeLabel(raw: String?, maxLen: Int, fallback: String): String {
    val cleaned = raw.orEmpty()
        .replace(SAFE_LABEL_REGEX, "")
        .trim()
        .take(maxLen)
    return cleaned.ifEmpty { fallback }
}

private fun formatTokenAmount(value: Double): String = when {
    value >= 1000.0 -> String.format(Locale.US, "%.2f", value)
    value >= 1.0 -> String.format(Locale.US, "%.4f", value)
    else -> String.format(Locale.US, "%.6f", value)
}

private fun JsonObject.stringOrNull(key: String): String? {
    val el: JsonElement = get(key) ?: return null
    return if (el.isJsonNull) null else el.asString
}
