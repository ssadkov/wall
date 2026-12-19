package io.horizontalsystems.walletkit.modules.nearintents

import android.content.SharedPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.temporal.ChronoUnit

enum class DestinationFamily {
    SOLANA,
    EVM,
    NEAR,
}

data class NearIntentRoute(
    val id: String,
    val chainName: String,
    val tokenSymbol: String,
    val assetId: String,
    val decimals: Int,
    val family: DestinationFamily,
    val addressHint: String,
) {
    val label: String get() = "$chainName · $tokenSymbol"
}

data class NearIntentQuote(
    val route: NearIntentRoute,
    val amountInZec: BigDecimal,
    val amountInZatoshi: String,
    val amountInUsd: String,
    val amountOutFormatted: String,
    val amountOutUsd: String,
    val minAmountOutFormatted: String,
    val timeEstimateSeconds: Int,
    val depositAddress: String?,
    val depositMemo: String?,
    val correlationId: String?,
    val deadline: String?,
    val signature: String?,
    val isDryRun: Boolean,
)

data class NearIntentReceiveQuote(
    val route: NearIntentRoute,
    val amountInToken: BigDecimal,
    val amountInBaseUnits: String,
    val amountInUsd: String,
    val amountOutZecFormatted: String,
    val amountOutUsd: String,
    val minAmountOutZecFormatted: String,
    val timeEstimateSeconds: Int,
    val depositAddress: String?,
    val depositMemo: String?,
    val zecRecipientUsed: String,
    val deliveredToShielded: Boolean,
    val correlationId: String?,
    val deadline: String?,
    val signature: String?,
    val isDryRun: Boolean,
)

data class NearIntentStatus(
    val status: String,
    val updatedAt: String?,
    val amountOutFormatted: String?,
    val destinationTxHash: String?,
    val destinationExplorerUrl: String?,
    val originTxHash: String?,
    val refundReason: String?,
    val refundedAmountFormatted: String?,
)

data class NearIntentOrderRecord(
    val createdAtMs: Long,
    val routeLabel: String,
    val tokenSymbol: String,
    val chainName: String,
    val amountZec: String,
    val expectedOut: String,
    val recipient: String,
    val depositAddress: String,
    val depositMemo: String?,
    val zecTxHash: String?,
    val lastStatus: String,
    val destinationExplorerUrl: String? = null,
    val direction: String = "SEND",
    val originExplorerUrl: String? = null,
    val deliveredToShielded: Boolean = true,
)

object NearIntentsCatalog {
    fun buildExplorerUrl(chainName: String, txHash: String?): String? {
        val hash = txHash?.takeIf { it.isNotBlank() } ?: return null
        return when (chainName.lowercase()) {
            "solana" -> "https://solscan.io/tx/$hash"
            "base" -> "https://basescan.org/tx/$hash"
            "optimism" -> "https://optimistic.etherscan.io/tx/$hash"
            "polygon" -> "https://polygonscan.com/tx/$hash"
            "bsc" -> "https://bscscan.com/tx/$hash"
            "near" -> "https://nearblocks.io/txns/$hash"
            "zcash" -> "https://blockchair.com/zcash/transaction/$hash"
            else -> null
        }
    }

    val routes: List<NearIntentRoute> = listOf(
        NearIntentRoute(
            id = "sol_usdc",
            chainName = "Solana",
            tokenSymbol = "USDC",
            assetId = "nep141:sol-5ce3bf3a31af18be40ba30f721101b4341690186.omft.near",
            decimals = 6,
            family = DestinationFamily.SOLANA,
            addressHint = "Solana address (Base58)",
        ),
        NearIntentRoute(
            id = "sol_sol",
            chainName = "Solana",
            tokenSymbol = "SOL",
            assetId = "nep141:sol.omft.near",
            decimals = 9,
            family = DestinationFamily.SOLANA,
            addressHint = "Solana address (Base58)",
        ),
        NearIntentRoute(
            id = "sol_usdt",
            chainName = "Solana",
            tokenSymbol = "USDT",
            assetId = "nep141:sol-c800a4bd850783ccb82c2b2c7e84175443606352.omft.near",
            decimals = 6,
            family = DestinationFamily.SOLANA,
            addressHint = "Solana address (Base58)",
        ),
        NearIntentRoute(
            id = "base_usdc",
            chainName = "Base",
            tokenSymbol = "USDC",
            assetId = "nep141:base-0x833589fcd6edb6e08f4c7c32d4f71b54bda02913.omft.near",
            decimals = 6,
            family = DestinationFamily.EVM,
            addressHint = "0x... EVM address",
        ),
        NearIntentRoute(
            id = "op_usdc",
            chainName = "Optimism",
            tokenSymbol = "USDC",
            assetId = "nep245:v2_1.omni.hot.tg:10_A2ewyUyDp6qsue1jqZsGypkCxRJ",
            decimals = 6,
            family = DestinationFamily.EVM,
            addressHint = "0x... EVM address",
        ),
        NearIntentRoute(
            id = "pol_usdc",
            chainName = "Polygon",
            tokenSymbol = "USDC",
            assetId = "nep141:pol-0x3c499c542cef5e3811e1192ce70d8cc03d5c3359.omdep.near",
            decimals = 6,
            family = DestinationFamily.EVM,
            addressHint = "0x... EVM address",
        ),
        NearIntentRoute(
            id = "bsc_usdc",
            chainName = "BSC",
            tokenSymbol = "USDC",
            assetId = "nep141:bnb-0x8ac76a51cc950d9822d68b83fe1ad97b32cd580d.omdep.near",
            decimals = 18,
            family = DestinationFamily.EVM,
            addressHint = "0x... EVM address",
        ),
        NearIntentRoute(
            id = "near_usdc",
            chainName = "NEAR",
            tokenSymbol = "USDC",
            assetId = "nep141:17208628f84f5d6ad33f0da3bbbeb27ffcb398eac501a31bd6ad2011e36133a1",
            decimals = 6,
            family = DestinationFamily.NEAR,
            addressHint = "name.near or 64-hex account",
        ),
    )

    private val base58Regex = Regex("^[1-9A-HJ-NP-Za-km-z]{32,44}$")
    private val evmRegex = Regex("^0x[0-9a-fA-F]{40}$")
    private val nearNamedRegex = Regex("^[a-z0-9._-]{2,64}\\.(near|tg)$")
    private val nearImplicitRegex = Regex("^[0-9a-fA-F]{64}$")

    fun isValidRecipient(address: String, family: DestinationFamily): Boolean {
        val trimmed = address.trim()
        return when (family) {
            DestinationFamily.SOLANA -> base58Regex.matches(trimmed)
            DestinationFamily.EVM -> evmRegex.matches(trimmed)
            DestinationFamily.NEAR -> nearNamedRegex.matches(trimmed.lowercase()) || nearImplicitRegex.matches(trimmed)
        }
    }
}

class NearIntentsClient {

    suspend fun requestQuote(
        route: NearIntentRoute,
        amountZec: BigDecimal,
        recipientAddress: String,
        refundZecAddress: String,
        dry: Boolean,
    ): NearIntentQuote = withContext(Dispatchers.IO) {
        val zatoshi = amountZec.movePointRight(ZEC_DECIMALS).toBigInteger()
        require(zatoshi > java.math.BigInteger.ZERO) { "Amount must be greater than 0" }

        val deadline = Instant.now().plus(30, ChronoUnit.MINUTES).toString()
        val payload = JSONObject().apply {
            put("dry", dry)
            put("swapType", "EXACT_INPUT")
            put("slippageTolerance", 100)
            put("originAsset", ZEC_ORIGIN_ASSET)
            put("depositType", "ORIGIN_CHAIN")
            put("destinationAsset", route.assetId)
            put("amount", zatoshi.toString())
            put("refundTo", refundZecAddress.trim())
            put("refundType", "ORIGIN_CHAIN")
            put("recipient", recipientAddress.trim())
            put("recipientType", "DESTINATION_CHAIN")
            put("deadline", deadline)
        }

        val responseText = httpPostJson("$BASE_URL/quote", payload.toString())
        val json = JSONObject(responseText)
        val quoteObj = json.getJSONObject("quote")

        val minOutRaw = quoteObj.optString("minAmountOut", "")
        val minOutFormatted = formatBaseUnits(minOutRaw, route.decimals)
            ?: quoteObj.optString("amountOutFormatted", "")

        NearIntentQuote(
            route = route,
            amountInZec = amountZec,
            amountInZatoshi = quoteObj.optString("amountIn", zatoshi.toString()),
            amountInUsd = quoteObj.optString("amountInUsd", "0"),
            amountOutFormatted = quoteObj.optString("amountOutFormatted", "0"),
            amountOutUsd = quoteObj.optString("amountOutUsd", "0"),
            minAmountOutFormatted = minOutFormatted,
            timeEstimateSeconds = quoteObj.optInt("timeEstimate", 0),
            depositAddress = quoteObj.optString("depositAddress", "").takeIf { it.isNotBlank() },
            depositMemo = quoteObj.optString("depositMemo", "").takeIf { it.isNotBlank() },
            correlationId = json.optString("correlationId", "").takeIf { it.isNotBlank() },
            deadline = quoteObj.optString("deadline", "").takeIf { it.isNotBlank() },
            signature = json.optString("signature", "").takeIf { it.isNotBlank() },
            isDryRun = dry,
        )
    }

    suspend fun requestReceiveQuote(
        route: NearIntentRoute,
        amountInToken: BigDecimal,
        zecRecipientAddress: String,
        deliveredToShielded: Boolean,
        refundAddress: String,
        dry: Boolean,
    ): NearIntentReceiveQuote = withContext(Dispatchers.IO) {
        val baseUnits = amountInToken.movePointRight(route.decimals).toBigInteger()
        require(baseUnits > java.math.BigInteger.ZERO) { "Amount must be greater than 0" }

        val deadline = Instant.now().plus(60, ChronoUnit.MINUTES).toString()
        val payload = JSONObject().apply {
            put("dry", dry)
            put("swapType", "FLEX_INPUT")
            put("slippageTolerance", 100)
            put("originAsset", route.assetId)
            put("depositType", "ORIGIN_CHAIN")
            put("destinationAsset", ZEC_ORIGIN_ASSET)
            put("amount", baseUnits.toString())
            put("refundTo", refundAddress.trim())
            put("refundType", "ORIGIN_CHAIN")
            put("recipient", zecRecipientAddress.trim())
            put("recipientType", "DESTINATION_CHAIN")
            put("deadline", deadline)
        }

        val responseText = httpPostJson("$BASE_URL/quote", payload.toString())
        val json = JSONObject(responseText)
        val quoteObj = json.getJSONObject("quote")

        val minOutRaw = quoteObj.optString("minAmountOut", "")
        val minOutZec = formatBaseUnits(minOutRaw, ZEC_DECIMALS)
            ?: quoteObj.optString("amountOutFormatted", "")

        NearIntentReceiveQuote(
            route = route,
            amountInToken = amountInToken,
            amountInBaseUnits = baseUnits.toString(),
            amountInUsd = quoteObj.optString("amountInUsd", "0"),
            amountOutZecFormatted = quoteObj.optString("amountOutFormatted", "0"),
            amountOutUsd = quoteObj.optString("amountOutUsd", "0"),
            minAmountOutZecFormatted = minOutZec,
            timeEstimateSeconds = quoteObj.optInt("timeEstimate", 0),
            depositAddress = quoteObj.optString("depositAddress", "").takeIf { it.isNotBlank() },
            depositMemo = quoteObj.optString("depositMemo", "").takeIf { it.isNotBlank() },
            zecRecipientUsed = zecRecipientAddress.trim(),
            deliveredToShielded = deliveredToShielded,
            correlationId = json.optString("correlationId", "").takeIf { it.isNotBlank() },
            deadline = quoteObj.optString("deadline", "").takeIf { it.isNotBlank() },
            signature = json.optString("signature", "").takeIf { it.isNotBlank() },
            isDryRun = dry,
        )
    }

    suspend fun fetchStatus(depositAddress: String, depositMemo: String? = null): NearIntentStatus =
        withContext(Dispatchers.IO) {
            val encodedAddr = URLEncoder.encode(depositAddress, "UTF-8")
            val url = buildString {
                append("$BASE_URL/status?depositAddress=$encodedAddr")
                if (!depositMemo.isNullOrBlank()) {
                    append("&depositMemo=${URLEncoder.encode(depositMemo, "UTF-8")}")
                }
            }
            val responseText = httpGet(url)
            val json = JSONObject(responseText)
            val details = json.optJSONObject("swapDetails")

            val destTx = details?.optJSONArray("destinationChainTxHashes")?.let { arr ->
                if (arr.length() > 0) arr.optJSONObject(0) else null
            }
            val originTx = details?.optJSONArray("originChainTxHashes")?.let { arr ->
                if (arr.length() > 0) arr.optJSONObject(0) else null
            }

            NearIntentStatus(
                status = json.optString("status", "UNKNOWN"),
                updatedAt = json.optString("updatedAt", "").takeIf { it.isNotBlank() },
                amountOutFormatted = details?.optString("amountOutFormatted", "")?.takeIf { it.isNotBlank() },
                destinationTxHash = destTx?.optString("hash", "")?.takeIf { it.isNotBlank() },
                destinationExplorerUrl = destTx?.optString("explorerUrl", "")?.takeIf { it.isNotBlank() },
                originTxHash = originTx?.optString("hash", "")?.takeIf { it.isNotBlank() },
                refundReason = details?.optString("refundReason", "")?.takeIf { it.isNotBlank() },
                refundedAmountFormatted = details?.optString("refundedAmountFormatted", "")?.takeIf { it.isNotBlank() },
            )
        }

    private fun formatBaseUnits(raw: String, decimals: Int): String? {
        val intVal = raw.toBigIntegerOrNull() ?: return null
        return BigDecimal(intVal, decimals).stripTrailingZeros().toPlainString()
    }

    private fun httpPostJson(urlString: String, body: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection)
        return try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "WallWallet/1.0")
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = try {
                    JSONObject(text).optString("message").takeIf { it.isNotBlank() }
                } catch (_: Throwable) {
                    null
                }
                throw IllegalStateException(msg ?: "1Click API error ($code)")
            }
            text
        } finally {
            connection.disconnect()
        }
    }

    private fun httpGet(urlString: String): String {
        val connection = (URL(urlString).openConnection() as HttpURLConnection)
        return try {
            connection.connectTimeout = 12_000
            connection.readTimeout = 12_000
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "WallWallet/1.0")

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val msg = try {
                    JSONObject(text).optString("message").takeIf { it.isNotBlank() }
                } catch (_: Throwable) {
                    null
                }
                throw IllegalStateException(msg ?: "1Click status error ($code)")
            }
            text
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val BASE_URL = "https://1click.chaindefuser.com/v0"
        private const val ZEC_ORIGIN_ASSET = "nep141:zec.omft.near"
        private const val ZEC_DECIMALS = 8
    }
}

object NearIntentOrderStore {
    private const val PREF_KEY = "near_intents_orders_v1"
    private const val MAX_ORDERS = 10

    fun load(preferences: SharedPreferences): List<NearIntentOrderRecord> {
        val raw = preferences.getString(PREF_KEY, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        NearIntentOrderRecord(
                            createdAtMs = o.optLong("createdAtMs"),
                            routeLabel = o.optString("routeLabel"),
                            tokenSymbol = o.optString("tokenSymbol"),
                            chainName = o.optString("chainName"),
                            amountZec = o.optString("amountZec"),
                            expectedOut = o.optString("expectedOut"),
                            recipient = o.optString("recipient"),
                            depositAddress = o.optString("depositAddress"),
                            depositMemo = o.optString("depositMemo").takeIf { it.isNotBlank() },
                            zecTxHash = o.optString("zecTxHash").takeIf { it.isNotBlank() },
                            lastStatus = o.optString("lastStatus", "PENDING_DEPOSIT"),
                            destinationExplorerUrl = o.optString("destinationExplorerUrl").takeIf { it.isNotBlank() },
                            direction = o.optString("direction", "SEND").ifBlank { "SEND" },
                            originExplorerUrl = o.optString("originExplorerUrl").takeIf { it.isNotBlank() },
                            deliveredToShielded = o.optBoolean("deliveredToShielded", true),
                        )
                    )
                }
            }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    fun upsert(preferences: SharedPreferences, record: NearIntentOrderRecord): List<NearIntentOrderRecord> {
        val existing = load(preferences).filterNot { it.depositAddress == record.depositAddress }
        val updated = (listOf(record) + existing).take(MAX_ORDERS)
        val arr = JSONArray()
        updated.forEach { r ->
            arr.put(
                JSONObject().apply {
                    put("createdAtMs", r.createdAtMs)
                    put("routeLabel", r.routeLabel)
                    put("tokenSymbol", r.tokenSymbol)
                    put("chainName", r.chainName)
                    put("amountZec", r.amountZec)
                    put("expectedOut", r.expectedOut)
                    put("recipient", r.recipient)
                    put("depositAddress", r.depositAddress)
                    put("depositMemo", r.depositMemo.orEmpty())
                    put("zecTxHash", r.zecTxHash.orEmpty())
                    put("lastStatus", r.lastStatus)
                    put("destinationExplorerUrl", r.destinationExplorerUrl.orEmpty())
                    put("direction", r.direction)
                    put("originExplorerUrl", r.originExplorerUrl.orEmpty())
                    put("deliveredToShielded", r.deliveredToShielded)
                }
            )
        }
        preferences.edit().putString(PREF_KEY, arr.toString()).apply()
        return updated
    }
}
