package io.horizontalsystems.walletkit.modules.nearintents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import io.horizontalsystems.marketkit.models.BlockchainType
import io.horizontalsystems.walletkit.core.AdapterState
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.IBalanceAdapter
import io.horizontalsystems.walletkit.core.IReceiveAdapter
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.core.chain.ChainRegistry
import io.horizontalsystems.walletkit.core.ethereum.CautionViewItem
import io.horizontalsystems.walletkit.entities.Wallet
import io.horizontalsystems.walletkit.modules.multiswap.sendtransaction.AbstractSendTransactionService
import io.horizontalsystems.walletkit.modules.multiswap.sendtransaction.SendTransactionResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

data class NearIntentSendUiState(
    val hasZcashWallet: Boolean,
    val zcashWallet: Wallet?,
    val zcashSyncLabel: String,
    val isZcashSynced: Boolean,
    val availableShieldedZec: BigDecimal,
    val pendingShieldedZec: BigDecimal,
    val unshieldedZec: BigDecimal,
    val shieldedReceiveAddress: String?,
    val transparentRefundAddress: String?,
    val zecUsdPrice: BigDecimal?,
    val routes: List<NearIntentRoute>,
    val selectedRoute: NearIntentRoute,
    val recipientAddress: String,
    val matchedContactName: String?,
    val isRecipientValid: Boolean,
    val amountInput: String,
    val parsedAmountZec: BigDecimal?,
    val amountUsd: BigDecimal?,
    val isQuoting: Boolean,
    val quote: NearIntentQuote?,
    val isSending: Boolean,
    val activeOrder: NearIntentOrderRecord?,
    val recentOrders: List<NearIntentOrderRecord>,
    val errorMessage: String?,
    val statusMessage: String?,
)

class NearIntentSendViewModel : ViewModelUiState<NearIntentSendUiState>() {

    private val client = NearIntentsClient()

    private var zcashWallet: Wallet? = null
    private var balanceAdapter: IBalanceAdapter? = null
    private var receiveAdapter: IReceiveAdapter? = null

    private var zcashSyncLabel = "Not initialized"
    private var isZcashSynced = false
    private var availableShieldedZec = BigDecimal.ZERO
    private var pendingShieldedZec = BigDecimal.ZERO
    private var unshieldedZec = BigDecimal.ZERO
    private var shieldedReceiveAddress: String? = null
    private var transparentRefundAddress: String? = null
    private var zecUsdPrice: BigDecimal? = App.marketKit.coinPrice("zcash", "USD")?.value

    private val routes = NearIntentsCatalog.routes
    private var selectedRoute = routes.first()
    private var recipientAddress = ""
    private var matchedContactName: String? = null
    private var amountInput = ""

    private var isQuoting = false
    private var quote: NearIntentQuote? = null
    private var isSending = false
    private var activeOrder: NearIntentOrderRecord? = null
    private var recentOrders = NearIntentOrderStore.load(App.preferences).filter { it.direction == "SEND" }
    private var errorMessage: String? = null
    private var statusMessage: String? = null

    private var adapterObserverJobs = mutableListOf<Job>()
    private var pollingJob: Job? = null

    init {
        App.kztRateManager.refresh()
        loadZcashWalletAndAdapters()
        viewModelScope.launch {
            App.adapterManager.adaptersReadyFlow.collect {
                loadZcashWalletAndAdapters()
            }
        }
        recentOrders.firstOrNull()?.let { latest ->
            val terminal = setOf("SUCCESS", "REFUNDED", "FAILED")
            if (latest.lastStatus !in terminal) {
                activeOrder = latest
                statusMessage = statusDescription(latest.lastStatus, latest.chainName, latest.expectedOut, latest.tokenSymbol)
                startPolling(latest)
            }
        }
    }

    private fun loadZcashWalletAndAdapters() {
        adapterObserverJobs.forEach { it.cancel() }
        adapterObserverJobs.clear()

        val wallet = App.walletManager.activeWallets.firstOrNull {
            it.token.blockchainType == BlockchainType.Zcash
        }
        zcashWallet = wallet
        zecUsdPrice = App.marketKit.coinPrice("zcash", "USD")?.value

        if (wallet == null) {
            balanceAdapter = null
            receiveAdapter = null
            zcashSyncLabel = "No Zcash wallet enabled"
            isZcashSynced = false
            availableShieldedZec = BigDecimal.ZERO
            pendingShieldedZec = BigDecimal.ZERO
            unshieldedZec = BigDecimal.ZERO
            shieldedReceiveAddress = null
            transparentRefundAddress = null
            emitState()
            return
        }

        val bAdapter = App.adapterManager.getBalanceAdapterForWallet(wallet)
        val rAdapter = App.adapterManager.getReceiveAdapterForWallet(wallet)
        balanceAdapter = bAdapter
        receiveAdapter = rAdapter

        syncFromAdapters()
        resolveAddressesIfNeeded(wallet)

        bAdapter?.let { adapter ->
            adapterObserverJobs += viewModelScope.launch {
                adapter.balanceUpdatedFlow.collect {
                    syncFromAdapters()
                }
            }
            adapterObserverJobs += viewModelScope.launch {
                adapter.balanceStateUpdatedFlow.collect {
                    syncFromAdapters()
                }
            }
        }
    }

    private fun resolveAddressesIfNeeded(wallet: Wallet) {
        val rAdapter = receiveAdapter
        if (rAdapter != null) {
            shieldedReceiveAddress = rAdapter.receiveAddress
            transparentRefundAddress = rAdapter.receiveAddressTransparent
        }
        if (transparentRefundAddress == null || shieldedReceiveAddress == null) {
            viewModelScope.launch {
                try {
                    val plugin = ChainRegistry[BlockchainType.Zcash] ?: return@launch
                    if (transparentRefundAddress == null) {
                        transparentRefundAddress = plugin.swapDestinationAddress(wallet.account)
                    }
                    if (shieldedReceiveAddress == null) {
                        shieldedReceiveAddress = plugin.swapUnifiedReceiveAddress(wallet.token)
                    }
                    emitState()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun syncFromAdapters() {
        val bAdapter = balanceAdapter
        if (bAdapter == null) {
            zcashSyncLabel = "Starting Zcash adapter…"
            isZcashSynced = false
        } else {
            val data = bAdapter.balanceData
            availableShieldedZec = data?.available ?: BigDecimal.ZERO
            pendingShieldedZec = data?.pending ?: BigDecimal.ZERO
            unshieldedZec = data?.unshielded ?: BigDecimal.ZERO

            when (val state = bAdapter.balanceState) {
                is AdapterState.Synced -> {
                    zcashSyncLabel = "Synced"
                    isZcashSynced = true
                }

                is AdapterState.Syncing -> {
                    val pct = state.progress
                    zcashSyncLabel = if (pct != null) "Syncing $pct%" else "Syncing…"
                    isZcashSynced = false
                }

                is AdapterState.Downloading -> {
                    val pct = state.progress
                    zcashSyncLabel = if (pct != null) "Downloading $pct%" else "Downloading…"
                    isZcashSynced = false
                }

                is AdapterState.SearchingTxs -> {
                    zcashSyncLabel = "Searching transactions…"
                    isZcashSynced = false
                }

                is AdapterState.Connecting -> {
                    zcashSyncLabel = "Connecting to Zcash node…"
                    isZcashSynced = false
                }

                is AdapterState.NotSynced -> {
                    zcashSyncLabel = "Not synced: ${state.error.message ?: "error"}"
                    isZcashSynced = false
                }
            }
        }

        receiveAdapter?.let {
            shieldedReceiveAddress = it.receiveAddress
            if (it.receiveAddressTransparent != null) {
                transparentRefundAddress = it.receiveAddressTransparent
            }
        }
        zecUsdPrice = App.marketKit.coinPrice("zcash", "USD")?.value
        emitState()
    }

    fun syncNow() {
        syncFromAdapters()
    }

    fun refreshZcash() {
        val wallet = zcashWallet ?: return
        App.adapterManager.refreshByWallet(wallet)
        App.kztRateManager.refresh(force = true)
        syncFromAdapters()
    }

    fun clearActiveOrder() {
        pollingJob?.cancel()
        activeOrder = null
        statusMessage = null
        errorMessage = null
        quote = null
        emitState()
    }

    fun onSelectRoute(route: NearIntentRoute) {
        if (selectedRoute.id == route.id) return
        selectedRoute = route
        quote = null
        errorMessage = null
        statusMessage = null
        emitState()
    }

    fun onRecipientChange(value: String) {
        recipientAddress = value.trim()
        matchedContactName = try {
            if (recipientAddress.isNotEmpty()) {
                App.contactsRepository
                    .getContactsFiltered(addressQuery = recipientAddress)
                    .firstOrNull()
                    ?.name
            } else null
        } catch (_: Throwable) {
            null
        }
        quote = null
        errorMessage = null
        emitState()
    }

    fun onAmountChange(value: String) {
        amountInput = value.replace(',', '.').trim()
        quote = null
        errorMessage = null
        emitState()
    }

    fun setQuickAmount(amount: BigDecimal) {
        val formatted = amount.setScale(6, RoundingMode.DOWN).stripTrailingZeros().toPlainString()
        onAmountChange(formatted)
    }

    fun computeMaxAmountText(): String {
        // Reserve ~0.0002 ZEC for standard ZIP-317 fee headroom
        val reserve = BigDecimal("0.0002")
        val max = (availableShieldedZec - reserve).max(BigDecimal.ZERO)
        return max.setScale(6, RoundingMode.DOWN).stripTrailingZeros().toPlainString()
    }

    fun setMaxAmount() {
        onAmountChange(computeMaxAmountText())
    }

    fun clearError() {
        errorMessage = null
        emitState()
    }

    fun requestDryQuote() {
        val amount = parseAmount()
        if (amount == null || amount <= BigDecimal.ZERO) {
            errorMessage = "Enter a valid ZEC amount"
            emitState()
            return
        }
        if (!NearIntentsCatalog.isValidRecipient(recipientAddress, selectedRoute.family)) {
            errorMessage = "Invalid ${selectedRoute.chainName} recipient address"
            emitState()
            return
        }

        viewModelScope.launch {
            isQuoting = true
            errorMessage = null
            statusMessage = null
            emitState()

            try {
                val refundAddr = resolveRefundAddress()
                    ?: throw IllegalStateException("Zcash transparent refund address is not ready yet")
                val result = client.requestQuote(
                    route = selectedRoute,
                    amountZec = amount,
                    recipientAddress = recipientAddress,
                    refundZecAddress = refundAddr,
                    dry = true,
                )
                quote = result
                statusMessage = "Quote received from NEAR Intents 1Click"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                quote = null
                errorMessage = e.message ?: "Failed to fetch quote"
            } finally {
                isQuoting = false
                emitState()
            }
        }
    }

    fun sendPrivately() {
        val wallet = zcashWallet ?: run {
            errorMessage = "No Zcash wallet enabled"
            emitState()
            return
        }
        val amount = parseAmount() ?: run {
            errorMessage = "Enter a valid ZEC amount"
            emitState()
            return
        }
        if (!NearIntentsCatalog.isValidRecipient(recipientAddress, selectedRoute.family)) {
            errorMessage = "Invalid ${selectedRoute.chainName} recipient address"
            emitState()
            return
        }
        if (amount > availableShieldedZec) {
            errorMessage = if (unshieldedZec > BigDecimal.ZERO) {
                "Not enough Shielded ZEC. You have ${unshieldedZec.stripTrailingZeros().toPlainString()} unshielded ZEC — shield it first."
            } else {
                "Insufficient Shielded ZEC balance (available: ${availableShieldedZec.stripTrailingZeros().toPlainString()} ZEC)"
            }
            emitState()
            return
        }

        val plugin = ChainRegistry[BlockchainType.Zcash] ?: run {
            errorMessage = "Zcash plugin is not registered"
            emitState()
            return
        }

        viewModelScope.launch {
            isSending = true
            errorMessage = null
            statusMessage = "Locking deposit address via NEAR Intents…"
            emitState()

            var sendService: AbstractSendTransactionService? = null
            try {
                val refundAddr = resolveRefundAddress()
                    ?: throw IllegalStateException("Zcash refund address unavailable")

                val liveQuote = client.requestQuote(
                    route = selectedRoute,
                    amountZec = amount,
                    recipientAddress = recipientAddress,
                    refundZecAddress = refundAddr,
                    dry = false,
                )
                quote = liveQuote

                val depositAddress = liveQuote.depositAddress
                    ?: throw IllegalStateException("1Click did not return a depositAddress")

                val initialOrder = NearIntentOrderRecord(
                    createdAtMs = System.currentTimeMillis(),
                    routeLabel = selectedRoute.label,
                    tokenSymbol = selectedRoute.tokenSymbol,
                    chainName = selectedRoute.chainName,
                    amountZec = liveQuote.amountInZec.stripTrailingZeros().toPlainString(),
                    expectedOut = liveQuote.amountOutFormatted,
                    recipient = recipientAddress,
                    depositAddress = depositAddress,
                    depositMemo = liveQuote.depositMemo,
                    zecTxHash = null,
                    lastStatus = "PREPARING_ZEC_TX",
                )
                activeOrder = initialOrder
                recentOrders = NearIntentOrderStore.upsert(App.preferences, initialOrder).filter { it.direction == "SEND" }
                statusMessage = "Building Shielded ZEC transaction…"
                emitState()

                val service = plugin.sendTransactionService(wallet.token)
                    ?: throw IllegalStateException("Zcash send service unavailable")
                sendService = service
                service.start(viewModelScope)

                val txData = plugin.sendTransactionData(
                    token = wallet.token,
                    amount = amount,
                    address = depositAddress,
                    memo = liveQuote.depositMemo,
                    extraInput = null,
                    settings = null,
                ) ?: throw IllegalStateException("Unable to prepare Zcash transaction data")
                service.setSendTransactionData(txData)
                val settled = service.awaitSettled(60_000)

                if (!settled.sendable) {
                    val cautionMsg = settled.cautions
                        .firstOrNull { it.type == CautionViewItem.Type.Error }
                        ?.text
                        ?: settled.cautions.firstOrNull()?.text
                        ?: "Unable to build ZEC transaction"
                    throw IllegalStateException(cautionMsg)
                }

                statusMessage = "Broadcasting Shielded ZEC transfer…"
                emitState()

                val sendResult = service.sendTransaction(mevProtectionEnabled = false)
                val txHash = (sendResult as? SendTransactionResult.Zcash)?.transactionHash

                val updatedOrder = initialOrder.copy(
                    zecTxHash = txHash,
                    lastStatus = "PENDING_DEPOSIT",
                )
                activeOrder = updatedOrder
                recentOrders = NearIntentOrderStore.upsert(App.preferences, updatedOrder).filter { it.direction == "SEND" }
                // Clear quote immediately so the Send button disappears and cannot be double-tapped.
                quote = null
                statusMessage = statusDescription("PENDING_DEPOSIT", selectedRoute.chainName, updatedOrder.expectedOut, selectedRoute.tokenSymbol)
                emitState()

                startPolling(updatedOrder)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                errorMessage = e.message ?: "Failed to execute private payment"
                statusMessage = null
            } finally {
                sendService?.clear()
                isSending = false
                emitState()
            }
        }
    }

    fun refreshOrderStatus(order: NearIntentOrderRecord) {
        viewModelScope.launch {
            try {
                val status = client.fetchStatus(order.depositAddress, order.depositMemo)
                val resolvedExplorer = status.destinationExplorerUrl
                    ?: NearIntentsCatalog.buildExplorerUrl(order.chainName, status.destinationTxHash)
                    ?: order.destinationExplorerUrl
                val updated = order.copy(
                    lastStatus = status.status,
                    expectedOut = status.amountOutFormatted ?: order.expectedOut,
                    destinationExplorerUrl = resolvedExplorer,
                )
                if (activeOrder?.depositAddress == updated.depositAddress) {
                    activeOrder = updated
                    statusMessage = statusDescription(updated.lastStatus, updated.chainName, updated.expectedOut, updated.tokenSymbol)
                }
                recentOrders = NearIntentOrderStore.upsert(App.preferences, updated).filter { it.direction == "SEND" }
                emitState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                errorMessage = e.message ?: "Failed to fetch order status"
                emitState()
            }
        }
    }

    private fun startPolling(order: NearIntentOrderRecord) {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            var current = order
            val terminal = setOf("SUCCESS", "REFUNDED", "FAILED")
            while (isActive && current.lastStatus !in terminal) {
                try {
                    val status = client.fetchStatus(current.depositAddress, current.depositMemo)
                    val resolvedExplorer = status.destinationExplorerUrl
                        ?: NearIntentsCatalog.buildExplorerUrl(current.chainName, status.destinationTxHash)
                        ?: current.destinationExplorerUrl
                    current = current.copy(
                        lastStatus = status.status,
                        expectedOut = status.amountOutFormatted ?: current.expectedOut,
                        destinationExplorerUrl = resolvedExplorer,
                    )
                    activeOrder = current
                    recentOrders = NearIntentOrderStore.upsert(App.preferences, current).filter { it.direction == "SEND" }
                    statusMessage = when (status.status) {
                        "REFUNDED" -> "Refunded${status.refundReason?.let { ": $it" } ?: ""}"
                        else -> statusDescription(status.status, current.chainName, current.expectedOut, current.tokenSymbol)
                    }
                    emitState()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // Keep polling on transient network blips
                }
                if (current.lastStatus in terminal) break
                delay(5_000)
            }
        }
    }

    private fun statusDescription(
        status: String,
        chainName: String,
        expectedOut: String,
        tokenSymbol: String,
    ): String = when (status) {
        "PREPARING_ZEC_TX" -> "Preparing private Shielded ZEC transaction…"
        "PENDING_DEPOSIT" -> "ZEC sent! Waiting for Zcash confirmation and NEAR Intents pickup (~2–7 min)…"
        "KNOWN_DEPOSIT_TX" -> "ZEC deposit detected, waiting for confirmations…"
        "INCOMPLETE_DEPOSIT" -> "Incomplete deposit received — please check details"
        "PROCESSING" -> "NEAR Intents is delivering $expectedOut $tokenSymbol on $chainName…"
        "SUCCESS" -> "Delivered! $expectedOut $tokenSymbol arrived on $chainName"
        "REFUNDED" -> "Funds refunded to your ZEC refund address"
        "FAILED" -> "Swap failed"
        else -> "Status: $status"
    }

    private suspend fun resolveRefundAddress(): String? {
        transparentRefundAddress?.let { return it }
        val wallet = zcashWallet ?: return null
        val plugin = ChainRegistry[BlockchainType.Zcash] ?: return null
        return plugin.swapDestinationAddress(wallet.account).also {
            transparentRefundAddress = it
        }
    }

    private fun parseAmount(): BigDecimal? =
        amountInput.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }

    override fun createState(): NearIntentSendUiState {
        val parsedAmount = parseAmount()
        val amountUsd = if (parsedAmount != null && zecUsdPrice != null) {
            parsedAmount.multiply(zecUsdPrice)
        } else null

        return NearIntentSendUiState(
            hasZcashWallet = zcashWallet != null,
            zcashWallet = zcashWallet,
            zcashSyncLabel = zcashSyncLabel,
            isZcashSynced = isZcashSynced,
            availableShieldedZec = availableShieldedZec,
            pendingShieldedZec = pendingShieldedZec,
            unshieldedZec = unshieldedZec,
            shieldedReceiveAddress = shieldedReceiveAddress,
            transparentRefundAddress = transparentRefundAddress,
            zecUsdPrice = zecUsdPrice,
            routes = routes,
            selectedRoute = selectedRoute,
            recipientAddress = recipientAddress,
            matchedContactName = matchedContactName,
            isRecipientValid = NearIntentsCatalog.isValidRecipient(recipientAddress, selectedRoute.family),
            amountInput = amountInput,
            parsedAmountZec = parsedAmount,
            amountUsd = amountUsd,
            isQuoting = isQuoting,
            quote = quote,
            isSending = isSending,
            activeOrder = activeOrder,
            recentOrders = recentOrders,
            errorMessage = errorMessage,
            statusMessage = statusMessage,
        )
    }

    override fun onCleared() {
        pollingJob?.cancel()
        adapterObserverJobs.forEach { it.cancel() }
        super.onCleared()
    }

    class Factory : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NearIntentSendViewModel() as T
        }
    }
}
