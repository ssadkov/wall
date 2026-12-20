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
import io.horizontalsystems.walletkit.entities.Wallet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode

data class NearIntentReceiveUiState(
    val hasZcashWallet: Boolean,
    val zcashWallet: Wallet?,
    val zcashSyncLabel: String,
    val isZcashSynced: Boolean,
    val availableShieldedZec: BigDecimal,
    val pendingShieldedZec: BigDecimal,
    val unshieldedZec: BigDecimal,
    val shieldedReceiveAddress: String?,
    val transparentZecAddress: String?,
    val routes: List<NearIntentRoute>,
    val selectedRoute: NearIntentRoute,
    val amountInput: String,
    val refundAddressInput: String,
    val isRefundAddressValid: Boolean,
    val isQuoting: Boolean,
    val isCreatingDeposit: Boolean,
    val quote: NearIntentReceiveQuote?,
    val activeOrder: NearIntentOrderRecord?,
    val recentOrders: List<NearIntentOrderRecord>,
    val errorMessage: String?,
    val statusMessage: String?,
)

class NearIntentReceiveViewModel : ViewModelUiState<NearIntentReceiveUiState>() {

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
    private var transparentZecAddress: String? = null

    private val routes = NearIntentsCatalog.routes
    private var selectedRoute = routes.first()
    private var amountInput = "5"
    private var refundAddressInput = ""
    private var userEditedRefund = false

    private var isQuoting = false
    private var isCreatingDeposit = false
    private var quote: NearIntentReceiveQuote? = null
    private var activeOrder: NearIntentOrderRecord? = null
    private var recentOrders = NearIntentOrderStore.load(App.preferences).filter { it.direction == "RECEIVE" }
    private var errorMessage: String? = null
    private var statusMessage: String? = null

    private val adapterObserverJobs = mutableListOf<Job>()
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
                statusMessage = receiveStatusDescription(latest.lastStatus, latest.chainName, latest.expectedOut, latest.deliveredToShielded)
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

        if (wallet == null) {
            balanceAdapter = null
            receiveAdapter = null
            zcashSyncLabel = "No Zcash wallet enabled"
            isZcashSynced = false
            availableShieldedZec = BigDecimal.ZERO
            pendingShieldedZec = BigDecimal.ZERO
            unshieldedZec = BigDecimal.ZERO
            shieldedReceiveAddress = null
            transparentZecAddress = null
            emitState()
            return
        }

        balanceAdapter = App.adapterManager.getBalanceAdapterForWallet(wallet)
        receiveAdapter = App.adapterManager.getReceiveAdapterForWallet(wallet)

        syncFromAdapters()
        resolveZcashAddresses(wallet)
        resolveDefaultRefundAddress()

        balanceAdapter?.let { adapter ->
            adapterObserverJobs += viewModelScope.launch {
                adapter.balanceUpdatedFlow.collect { syncFromAdapters() }
            }
            adapterObserverJobs += viewModelScope.launch {
                adapter.balanceStateUpdatedFlow.collect { syncFromAdapters() }
            }
        }
    }

    private fun resolveZcashAddresses(wallet: Wallet) {
        receiveAdapter?.let {
            shieldedReceiveAddress = it.receiveAddress
            transparentZecAddress = it.receiveAddressTransparent
        }
        if (shieldedReceiveAddress == null || transparentZecAddress == null) {
            viewModelScope.launch {
                try {
                    val plugin = ChainRegistry[BlockchainType.Zcash] ?: return@launch
                    if (shieldedReceiveAddress == null) {
                        shieldedReceiveAddress = plugin.swapUnifiedReceiveAddress(wallet.token)
                    }
                    if (transparentZecAddress == null) {
                        transparentZecAddress = plugin.swapDestinationAddress(wallet.account)
                    }
                    emitState()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun resolveDefaultRefundAddress() {
        if (userEditedRefund) return
        val account = zcashWallet?.account ?: App.accountManager.activeAccount ?: return
        val originChain = when (selectedRoute.family) {
            DestinationFamily.SOLANA -> BlockchainType.Solana
            DestinationFamily.EVM -> BlockchainType.Ethereum
            DestinationFamily.NEAR -> BlockchainType.Near
        }
        viewModelScope.launch {
            try {
                val derived = ChainRegistry[originChain]?.swapDestinationAddress(account)
                if (!userEditedRefund && !derived.isNullOrBlank()) {
                    refundAddressInput = derived
                    emitState()
                }
            } catch (_: Throwable) {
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
                    zcashSyncLabel = state.progress?.let { "Syncing $it%" } ?: "Syncing…"
                    isZcashSynced = false
                }
                is AdapterState.Downloading -> {
                    zcashSyncLabel = state.progress?.let { "Downloading $it%" } ?: "Downloading…"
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
                transparentZecAddress = it.receiveAddressTransparent
            }
        }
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

    fun onSelectRoute(route: NearIntentRoute) {
        if (selectedRoute.id == route.id) return
        val familyChanged = selectedRoute.family != route.family
        selectedRoute = route
        quote = null
        errorMessage = null
        statusMessage = null
        if (familyChanged) {
            userEditedRefund = false
            refundAddressInput = ""
            resolveDefaultRefundAddress()
        }
        emitState()
    }

    fun onAmountChange(value: String) {
        amountInput = value.replace(',', '.').trim()
        quote = null
        errorMessage = null
        emitState()
    }

    fun setQuickAmount(preset: String) {
        onAmountChange(preset)
    }

    fun onRefundAddressChange(value: String) {
        userEditedRefund = value.isNotBlank()
        refundAddressInput = value.trim()
        quote = null
        errorMessage = null
        emitState()
    }

    fun applyPrefillAndAutoCreate(route: NearIntentRoute, amount: String?) {
        pollingJob?.cancel()
        activeOrder = null
        quote = null
        errorMessage = null
        statusMessage = null
        selectedRoute = route
        userEditedRefund = false
        refundAddressInput = ""
        val cleanAmount = amount?.replace(',', '.')?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanAmount != null) {
            amountInput = cleanAmount
        }
        emitState()

        viewModelScope.launch {
            val account = zcashWallet?.account ?: App.accountManager.activeAccount
            if (account != null) {
                val originChain = when (route.family) {
                    DestinationFamily.SOLANA -> BlockchainType.Solana
                    DestinationFamily.EVM -> BlockchainType.Ethereum
                    DestinationFamily.NEAR -> BlockchainType.Near
                }
                val derived = try {
                    ChainRegistry[originChain]?.swapDestinationAddress(account)
                } catch (_: Throwable) {
                    null
                }
                if (!userEditedRefund && !derived.isNullOrBlank()) {
                    refundAddressInput = derived
                    emitState()
                }
            }
            if (
                cleanAmount != null &&
                zcashWallet != null &&
                parseAmount() != null &&
                NearIntentsCatalog.isValidRecipient(refundAddressInput, selectedRoute.family)
            ) {
                createDepositAddress()
            }
        }
    }

    fun clearActiveOrder() {
        pollingJob?.cancel()
        activeOrder = null
        statusMessage = null
        errorMessage = null
        quote = null
        emitState()
    }

    fun requestDryQuote() {
        val amount = parseAmount()
        if (amount == null || amount <= BigDecimal.ZERO) {
            errorMessage = "Enter a valid ${selectedRoute.tokenSymbol} amount"
            emitState()
            return
        }
        if (!NearIntentsCatalog.isValidRecipient(refundAddressInput, selectedRoute.family)) {
            errorMessage = "Valid ${selectedRoute.chainName} refund address required"
            emitState()
            return
        }

        viewModelScope.launch {
            isQuoting = true
            errorMessage = null
            statusMessage = null
            emitState()

            try {
                quote = requestQuoteWithZecFallback(amount, dry = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                quote = null
                errorMessage = e.message ?: "Failed to fetch receive quote"
            } finally {
                isQuoting = false
                emitState()
            }
        }
    }

    fun createDepositAddress() {
        val amount = parseAmount() ?: run {
            errorMessage = "Enter a valid ${selectedRoute.tokenSymbol} amount"
            emitState()
            return
        }
        if (!NearIntentsCatalog.isValidRecipient(refundAddressInput, selectedRoute.family)) {
            errorMessage = "Valid ${selectedRoute.chainName} refund address required"
            emitState()
            return
        }

        viewModelScope.launch {
            isCreatingDeposit = true
            errorMessage = null
            statusMessage = "Creating one-time ${selectedRoute.chainName} payment address…"
            emitState()

            try {
                val liveQuote = requestQuoteWithZecFallback(amount, dry = false)
                val depositAddr = liveQuote.depositAddress
                    ?: throw IllegalStateException("1Click did not return a depositAddress")

                val order = NearIntentOrderRecord(
                    createdAtMs = System.currentTimeMillis(),
                    routeLabel = selectedRoute.label,
                    tokenSymbol = selectedRoute.tokenSymbol,
                    chainName = selectedRoute.chainName,
                    amountZec = liveQuote.amountOutZecFormatted,
                    expectedOut = liveQuote.amountInToken.stripTrailingZeros().toPlainString(),
                    recipient = liveQuote.zecRecipientUsed,
                    depositAddress = depositAddr,
                    depositMemo = liveQuote.depositMemo,
                    zecTxHash = null,
                    lastStatus = "PENDING_DEPOSIT",
                    direction = "RECEIVE",
                    deliveredToShielded = liveQuote.deliveredToShielded,
                )

                activeOrder = order
                recentOrders = NearIntentOrderStore.upsert(App.preferences, order)
                    .filter { it.direction == "RECEIVE" }
                quote = null
                statusMessage = receiveStatusDescription(
                    order.lastStatus,
                    order.chainName,
                    order.amountZec,
                    order.deliveredToShielded,
                )
                emitState()

                startPolling(order)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                errorMessage = e.message ?: "Failed to create deposit address"
                statusMessage = null
            } finally {
                isCreatingDeposit = false
                emitState()
            }
        }
    }

    private suspend fun requestQuoteWithZecFallback(
        amount: BigDecimal,
        dry: Boolean,
    ): NearIntentReceiveQuote {
        val wallet = zcashWallet ?: throw IllegalStateException("No Zcash wallet enabled")
        val plugin = ChainRegistry[BlockchainType.Zcash]
        val unified = shieldedReceiveAddress ?: plugin?.swapUnifiedReceiveAddress(wallet.token)
        val transparent = transparentZecAddress ?: plugin?.swapDestinationAddress(wallet.account)

        if (!unified.isNullOrBlank()) {
            try {
                return client.requestReceiveQuote(
                    route = selectedRoute,
                    amountInToken = amount,
                    zecRecipientAddress = unified,
                    deliveredToShielded = true,
                    refundAddress = refundAddressInput,
                    dry = dry,
                )
            } catch (e: Throwable) {
                val msg = e.message.orEmpty()
                if (!msg.contains("recipient", ignoreCase = true) || transparent.isNullOrBlank()) {
                    throw e
                }
            }
        }

        val fallbackAddr = transparent
            ?: throw IllegalStateException("Zcash address is not ready yet")
        return client.requestReceiveQuote(
            route = selectedRoute,
            amountInToken = amount,
            zecRecipientAddress = fallbackAddr,
            deliveredToShielded = false,
            refundAddress = refundAddressInput,
            dry = dry,
        )
    }

    fun refreshOrderStatus(order: NearIntentOrderRecord) {
        viewModelScope.launch {
            try {
                val status = client.fetchStatus(order.depositAddress, order.depositMemo)
                val originUrl = NearIntentsCatalog.buildExplorerUrl(order.chainName, status.originTxHash)
                    ?: order.originExplorerUrl
                val destUrl = status.destinationExplorerUrl
                    ?: NearIntentsCatalog.buildExplorerUrl("zcash", status.destinationTxHash)
                    ?: order.destinationExplorerUrl

                val updated = order.copy(
                    lastStatus = status.status,
                    zecTxHash = status.destinationTxHash ?: order.zecTxHash,
                    originExplorerUrl = originUrl,
                    destinationExplorerUrl = destUrl,
                )
                if (activeOrder?.depositAddress == updated.depositAddress) {
                    activeOrder = updated
                    statusMessage = receiveStatusDescription(
                        updated.lastStatus,
                        updated.chainName,
                        updated.amountZec,
                        updated.deliveredToShielded,
                    )
                }
                recentOrders = NearIntentOrderStore.upsert(App.preferences, updated)
                    .filter { it.direction == "RECEIVE" }
                emitState()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                errorMessage = e.message ?: "Failed to refresh status"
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
                    val originUrl = NearIntentsCatalog.buildExplorerUrl(current.chainName, status.originTxHash)
                        ?: current.originExplorerUrl
                    val destUrl = status.destinationExplorerUrl
                        ?: NearIntentsCatalog.buildExplorerUrl("zcash", status.destinationTxHash)
                        ?: current.destinationExplorerUrl

                    current = current.copy(
                        lastStatus = status.status,
                        zecTxHash = status.destinationTxHash ?: current.zecTxHash,
                        originExplorerUrl = originUrl,
                        destinationExplorerUrl = destUrl,
                    )
                    activeOrder = current
                    recentOrders = NearIntentOrderStore.upsert(App.preferences, current)
                        .filter { it.direction == "RECEIVE" }
                    statusMessage = when (status.status) {
                        "REFUNDED" -> "Refunded to sender${status.refundReason?.let { ": $it" } ?: ""}"
                        else -> receiveStatusDescription(
                            status.status,
                            current.chainName,
                            current.amountZec,
                            current.deliveredToShielded,
                        )
                    }
                    emitState()
                    if (status.status == "SUCCESS") {
                        zcashWallet?.let { App.adapterManager.refreshByWallet(it) }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                }
                if (current.lastStatus in terminal) break
                delay(5_000)
            }
        }
    }

    private fun receiveStatusDescription(
        status: String,
        chainName: String,
        expectedZec: String,
        deliveredToShielded: Boolean,
    ): String = when (status) {
        "PENDING_DEPOSIT" -> "Waiting for sender to transfer funds on $chainName (sender pays gas)."
        "KNOWN_DEPOSIT_TX" -> "Incoming $chainName payment detected! Waiting for finalization…"
        "INCOMPLETE_DEPOSIT" -> "Incomplete amount received at the deposit address."
        "PROCESSING" -> "NEAR Intents is swapping and delivering ~$expectedZec ZEC to your wallet…"
        "SUCCESS" -> if (deliveredToShielded) {
            "ZEC delivered straight to your Shielded wallet!"
        } else {
            "ZEC arrived on your t1 address. Tap \"Shield ZEC\" to move it into the private pool."
        }
        "REFUNDED" -> "Payment refunded to the $chainName refund address"
        "FAILED" -> "Payment processing failed"
        else -> "Status: $status"
    }

    private fun parseAmount(): BigDecimal? =
        amountInput.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO }

    override fun createState(): NearIntentReceiveUiState {
        return NearIntentReceiveUiState(
            hasZcashWallet = zcashWallet != null,
            zcashWallet = zcashWallet,
            zcashSyncLabel = zcashSyncLabel,
            isZcashSynced = isZcashSynced,
            availableShieldedZec = availableShieldedZec,
            pendingShieldedZec = pendingShieldedZec,
            unshieldedZec = unshieldedZec,
            shieldedReceiveAddress = shieldedReceiveAddress,
            transparentZecAddress = transparentZecAddress,
            routes = routes,
            selectedRoute = selectedRoute,
            amountInput = amountInput,
            refundAddressInput = refundAddressInput,
            isRefundAddressValid = NearIntentsCatalog.isValidRecipient(refundAddressInput, selectedRoute.family),
            isQuoting = isQuoting,
            isCreatingDeposit = isCreatingDeposit,
            quote = quote,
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
            return NearIntentReceiveViewModel() as T
        }
    }
}
