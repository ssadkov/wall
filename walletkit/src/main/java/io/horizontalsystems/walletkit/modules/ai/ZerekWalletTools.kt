package io.horizontalsystems.walletkit.modules.ai

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import io.horizontalsystems.walletkit.core.AdapterState
import io.horizontalsystems.walletkit.core.App
import java.math.BigDecimal
import java.util.Locale
import kotlin.math.round

internal const val TOOL_GET_MY_WALLET = "get_my_wallet"
internal const val TOOL_SHOW_WALLET_ACTION = "show_wallet_action"

private val SAFE_TEXT_REGEX = Regex("[\\r\\n\\t]+")
private val ADDRESS_WHITESPACE_REGEX = Regex("\\s")
private val MAX_ACTION_AMOUNT = BigDecimal("1000000000")

internal enum class ZerekActionType(val wireName: String) {
    SEND("send"),
    RECEIVE("receive"),
    PAY_OTHER_CHAIN("pay_other_chain"),
    RECEIVE_AS_ZEC("receive_as_zec"),
    ;

    companion object {
        fun fromWire(raw: String?): ZerekActionType? =
            entries.firstOrNull { it.wireName.equals(raw?.trim(), ignoreCase = true) }
    }
}

internal data class ZerekActionCard(
    val type: ZerekActionType,
    val title: String? = null,
    val note: String? = null,
    val address: String? = null,
    val amount: String? = null,
    val tokenSymbol: String? = null,
    val network: String? = null,
)

internal data class LocalAssetSnapshot(
    val symbol: String,
    val name: String,
    val blockchain: String,
    val available: String,
    val total: String,
    val pending: String?,
    val unshielded: String?,
    val valueUsd: Double?,
    val syncStatus: String,
    val receiveAddress: String?,
)

internal fun parseWalletActionCard(rawArguments: String?): ZerekActionCard? {
    val obj = rawArguments
        ?.takeIf { it.isNotBlank() }
        ?.let {
            try {
                JsonParser.parseString(it).asJsonObject
            } catch (_: JsonParseException) {
                null
            } catch (_: IllegalStateException) {
                null
            }
        }
    val type = obj?.let { ZerekActionType.fromWire(it.optionalString("action")) } ?: return null
    val address = obj.optionalString("address")
        ?.trim()
        ?.takeIf { it.length in 6..140 && !ADDRESS_WHITESPACE_REGEX.containsMatchIn(it) }
    val amount = sanitizeActionAmount(obj.optionalString("amount"))
    val symbol = obj.optionalString("tokenSymbol")
        ?.replace(Regex("[^A-Za-z0-9._ -]"), "")
        ?.trim()
        ?.take(20)
        ?.ifBlank { null }
    val network = (obj.optionalString("network") ?: obj.optionalString("chain"))
        ?.cleanShortText(24)
    return ZerekActionCard(
        type = type,
        title = obj.optionalString("title")?.cleanShortText(60),
        note = obj.optionalString("note")?.cleanShortText(140),
        address = address,
        amount = amount,
        tokenSymbol = symbol,
        network = network,
    )
}

internal fun buildLocalWalletSnapshotJson(gson: Gson): String {
    val account = try {
        App.accountManager.activeAccount
    } catch (_: IllegalStateException) {
        null
    } ?: return gson.toJson(
        mapOf(
            "hasActiveWallet" to false,
            "note" to "No active wallet yet. The user can create or import a wallet from the Balance tab.",
        ),
    )

    val kztRate = App.kztRateManager.rateFlow.value.usdToKzt.toDouble()
    val wallets = App.walletManager.activeWallets
    val assets = wallets.map { wallet ->
        val balanceAdapter = App.adapterManager.getBalanceAdapterForWallet(wallet)
        val receiveAdapter = App.adapterManager.getReceiveAdapterForWallet(wallet)
        val data = balanceAdapter?.balanceData
        val total = data?.total ?: BigDecimal.ZERO
        val available = data?.available ?: BigDecimal.ZERO
        val priceUsd = App.marketKit.coinPrice(wallet.coin.uid, "USD")?.value
        val valueUsd = priceUsd?.multiply(total)?.toDouble()?.let { round(it * 100.0) / 100.0 }
        val receiveAddr = try {
            receiveAdapter?.receiveAddress?.takeIf { it.isNotBlank() }
        } catch (_: IllegalStateException) {
            null
        }
        LocalAssetSnapshot(
            symbol = wallet.coin.code,
            name = wallet.coin.name,
            blockchain = wallet.token.blockchain.name,
            available = available.stripTrailingZeros().toPlainString(),
            total = total.stripTrailingZeros().toPlainString(),
            pending = data?.pending?.takeIf { it > BigDecimal.ZERO }?.stripTrailingZeros()?.toPlainString(),
            unshielded = data?.unshielded?.takeIf { it > BigDecimal.ZERO }?.stripTrailingZeros()?.toPlainString(),
            valueUsd = valueUsd,
            syncStatus = formatAdapterState(balanceAdapter?.balanceState),
            receiveAddress = receiveAddr,
        )
    }

    return formatWalletSnapshotJson(
        gson = gson,
        accountName = account.name,
        isWatchOnly = account.isWatchAccount,
        isBackedUp = account.isBackedUp,
        kztPerUsd = kztRate,
        assets = assets,
    )
}

internal fun formatWalletSnapshotJson(
    gson: Gson,
    accountName: String,
    isWatchOnly: Boolean,
    isBackedUp: Boolean,
    kztPerUsd: Double?,
    assets: List<LocalAssetSnapshot>,
): String {
    val sorted = assets.sortedWith(
        compareByDescending<LocalAssetSnapshot> { it.valueUsd ?: -1.0 }
            .thenByDescending { it.total.toDoubleOrNull() ?: 0.0 },
    )
    val totalUsd = round(sorted.sumOf { it.valueUsd ?: 0.0 } * 100.0) / 100.0
    val totalKzt = kztPerUsd?.takeIf { it > 0.0 }?.let { round(totalUsd * it).toLong() }
    val payload = linkedMapOf<String, Any?>(
        "hasActiveWallet" to true,
        "walletName" to accountName.cleanShortText(40),
        "watchOnly" to isWatchOnly,
        "backedUp" to isBackedUp,
        "totalValueUsd" to totalUsd,
        "approxTotalKzt" to totalKzt,
        "usdToKztRate" to kztPerUsd,
        "enabledCoinsCount" to sorted.size,
        "assets" to sorted.take(15),
    )
    return gson.toJson(payload)
}

private fun formatAdapterState(state: AdapterState?): String = when (state) {
    is AdapterState.Synced -> "synced"
    is AdapterState.Syncing -> "syncing(${state.progress ?: 0}%)"
    is AdapterState.Downloading -> "downloading(${state.progress ?: 0}%)"
    is AdapterState.SearchingTxs -> "searching_txs"
    is AdapterState.Connecting -> "connecting"
    is AdapterState.NotSynced -> "not_synced"
    null -> "not_started"
}

private fun sanitizeActionAmount(raw: String?): String? = raw
    ?.trim()
    ?.replace(',', '.')
    ?.toBigDecimalOrNull()
    ?.takeIf { it > BigDecimal.ZERO && it <= MAX_ACTION_AMOUNT }
    ?.stripTrailingZeros()
    ?.toPlainString()

private fun String.cleanShortText(maxLen: Int): String? =
    replace(SAFE_TEXT_REGEX, " ").trim().take(maxLen).ifBlank { null }

private fun JsonObject.optionalString(key: String): String? {
    val el = get(key) ?: return null
    return when {
        el.isJsonNull -> null
        el.isJsonPrimitive -> el.asString
        else -> null
    }
}

internal fun shortPreviewAddress(address: String): String =
    if (address.length > 16) "${address.take(8)}…${address.takeLast(6)}" else address

internal fun formatActionPreview(card: ZerekActionCard): String? {
    val parts = buildList {
        card.amount?.let { amt ->
            add(if (card.tokenSymbol != null) "$amt ${card.tokenSymbol.uppercase(Locale.US)}" else amt)
        }
        card.address?.let { addr ->
            add(shortPreviewAddress(addr))
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" → ")
}
