package io.horizontalsystems.walletkit.modules.nearintents

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.marketkit.models.BlockchainType
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.chain.ChainRegistry
import io.horizontalsystems.walletkit.core.shorten
import io.horizontalsystems.walletkit.helpers.HudHelper
import io.horizontalsystems.walletkit.modules.ai.ZerekContextAiOverlay
import io.horizontalsystems.walletkit.modules.ai.ZerekScreenContext
import io.horizontalsystems.walletkit.modules.managewallets.ManageWalletsPage
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nav3.HSPage
import io.horizontalsystems.walletkit.ui.compose.components.FormsInput
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.ui.compose.components.headline2_leah
import io.horizontalsystems.walletkit.ui.compose.components.subhead2_grey
import io.horizontalsystems.walletkit.ui.compose.components.subhead2_leah
import io.horizontalsystems.walletkit.ui.helpers.LinkHelper
import io.horizontalsystems.walletkit.ui.helpers.TextHelper
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold
import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.math.RoundingMode

@Serializable
data object NearIntentSendPage : HSPage() {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val vm = viewModel<NearIntentSendViewModel>(factory = NearIntentSendViewModel.Factory())
        NearIntentSendScreen(navigation = navigation, viewModel = vm)
    }
}

@Composable
private fun NearIntentSendScreen(
    navigation: HSNavigation,
    viewModel: NearIntentSendViewModel,
) {
    val uiState = viewModel.uiState
    val kztRateState by App.kztRateManager.rateFlow.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    var recipientPresetSeed by remember { mutableStateOf<String?>(null) }
    var recipientPresetCounter by remember { mutableIntStateOf(0) }
    var amountPresetSeed by remember { mutableStateOf<String?>(null) }
    var amountPresetCounter by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val prefill = NearIntentSendPrefill.consume() ?: return@LaunchedEffect
        resolveNearIntentRoute(uiState.routes, prefill.address, prefill.tokenSymbol)?.let { route ->
            viewModel.onSelectRoute(route)
        }
        prefill.address?.let { addr ->
            recipientPresetSeed = addr
            recipientPresetCounter++
            viewModel.onRecipientChange(addr)
        }
        val solUsdPrice = try {
            App.marketKit.coinPrice("solana", "USD")?.value
        } catch (_: IllegalStateException) {
            null
        }
        convertNearIntentPrefillAmountToZec(
            amount = prefill.amount,
            tokenSymbol = prefill.tokenSymbol,
            zecUsdPrice = uiState.zecUsdPrice,
            solUsdPrice = solUsdPrice,
        )?.let { zecStr ->
            amountPresetSeed = zecStr
            amountPresetCounter++
            viewModel.onAmountChange(zecStr)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.syncNow()
    }

    HSScaffold(
        title = stringResource(R.string.NearIntents_Title),
        onBack = { navigation.removeLastOrNull() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ComposeAppTheme.colors.tyler)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            subhead2_grey(text = stringResource(R.string.NearIntents_Subtitle))

            // 1. Shielded ZEC Balance & Receive Address Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ComposeAppTheme.colors.lawrence)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            modifier = Modifier.size(18.dp),
                            painter = painterResource(R.drawable.shield_24),
                            contentDescription = null,
                            tint = ComposeAppTheme.colors.remus,
                        )
                        Text(
                            text = "Shielded ZEC",
                            style = ComposeAppTheme.typography.subheadSB,
                            color = ComposeAppTheme.colors.leah,
                        )
                    }
                    Text(
                        text = uiState.zcashSyncLabel,
                        style = ComposeAppTheme.typography.caption,
                        color = if (uiState.isZcashSynced) ComposeAppTheme.colors.remus else ComposeAppTheme.colors.jacob,
                    )
                }

                if (!uiState.hasZcashWallet) {
                    subhead2_grey(text = "Zcash wallet is not enabled in this account yet.")
                    HSButton(
                        modifier = Modifier.fillMaxWidth(),
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Small,
                        title = stringResource(R.string.Button_Add),
                        onClick = { navigation.slideFromRight(ManageWalletsPage) },
                    )
                } else {
                    val availStr = uiState.availableShieldedZec.setScale(6, RoundingMode.DOWN).stripTrailingZeros().toPlainString()
                    val availUsd = uiState.zecUsdPrice?.let { uiState.availableShieldedZec.multiply(it) }
                    val fiatHint = availUsd?.let { usd ->
                        val usdStr = usd.setScale(2, RoundingMode.HALF_UP).toPlainString()
                        val kztStr = App.kztRateManager.formatKzt(usd)
                        " ($$usdStr / $kztStr)"
                    }.orEmpty()

                    Text(
                        text = "$availStr ZEC$fiatHint",
                        style = ComposeAppTheme.typography.headline2,
                        color = ComposeAppTheme.colors.leah,
                    )

                    if (uiState.pendingShieldedZec > BigDecimal.ZERO) {
                        val pendingStr = uiState.pendingShieldedZec.setScale(6, RoundingMode.DOWN).stripTrailingZeros().toPlainString()
                        Text(
                            text = "Confirming (pending): $pendingStr ZEC",
                            style = ComposeAppTheme.typography.caption,
                            color = ComposeAppTheme.colors.jacob,
                        )
                    }

                    if (uiState.unshieldedZec > BigDecimal.ZERO) {
                        val unshieldedStr = uiState.unshieldedZec.stripTrailingZeros().toPlainString()
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ComposeAppTheme.colors.yellow20)
                                .border(1.dp, ComposeAppTheme.colors.jacob, RoundedCornerShape(10.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Unshielded (transparent): $unshieldedStr ZEC. Shield first for private payout.",
                                style = ComposeAppTheme.typography.caption,
                                color = ComposeAppTheme.colors.leah,
                            )
                            uiState.zcashWallet?.let { wallet ->
                                HSButton(
                                    variant = ButtonVariant.Secondary,
                                    size = ButtonSize.Small,
                                    title = "Shield ZEC",
                                    onClick = {
                                        ChainRegistry[BlockchainType.Zcash]
                                            ?.shieldPage(wallet, NearIntentSendPage::class)
                                            ?.let { navigation.slideFromRight(it) }
                                    },
                                )
                            }
                        }
                    }

                    uiState.shieldedReceiveAddress?.let { addr ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ComposeAppTheme.colors.tyler)
                                .clickable {
                                    TextHelper.copyText(addr)
                                    HudHelper.showSuccessMessage(view, R.string.Hud_Text_AddressCopied)
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Top-up Shielded ZEC address (tap to copy)",
                                    style = ComposeAppTheme.typography.micro,
                                    color = ComposeAppTheme.colors.grey,
                                )
                                Text(
                                    text = addr.shorten(),
                                    style = ComposeAppTheme.typography.caption,
                                    color = ComposeAppTheme.colors.leah,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                modifier = Modifier.size(18.dp),
                                painter = painterResource(R.drawable.copy_filled_24),
                                contentDescription = null,
                                tint = ComposeAppTheme.colors.grey,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Text(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { viewModel.refreshZcash() }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            text = stringResource(R.string.Button_Refresh),
                            style = ComposeAppTheme.typography.captionSB,
                            color = ComposeAppTheme.colors.jacob,
                        )
                    }
                }
            }

            // 2. Active Transfer Progress Card (replaces form while transfer is in focus to prevent double-send)
            val active = uiState.activeOrder
            if (uiState.isSending || active != null) {
                ActiveTransferCard(
                    isSending = uiState.isSending,
                    order = active,
                    statusMessage = uiState.statusMessage,
                    errorMessage = uiState.errorMessage,
                    onRefreshStatus = { active?.let { viewModel.refreshOrderStatus(it) } },
                    onStartNew = { viewModel.clearActiveOrder() },
                    onOpenUrl = { url -> LinkHelper.openLinkInAppBrowser(context, url) },
                )
            } else {
                // Destination Route Selector & Form
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ComposeAppTheme.colors.lawrence)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    headline2_leah(text = stringResource(R.string.NearIntents_DestinationTitle))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.routes.forEach { route ->
                            val selected = route.id == uiState.selectedRoute.id
                            Text(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(
                                        if (selected) ComposeAppTheme.colors.jacob else ComposeAppTheme.colors.tyler
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) ComposeAppTheme.colors.jacob else ComposeAppTheme.colors.blade,
                                        shape = RoundedCornerShape(20.dp),
                                    )
                                    .clickable { viewModel.onSelectRoute(route) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                text = route.label,
                                style = ComposeAppTheme.typography.captionSB,
                                color = if (selected) ComposeAppTheme.colors.dark else ComposeAppTheme.colors.leah,
                            )
                        }
                    }

                    // Recipient address
                    key(recipientPresetCounter) {
                        FormsInput(
                            initial = recipientPresetSeed,
                            hint = uiState.selectedRoute.addressHint,
                            pasteEnabled = true,
                            qrScannerEnabled = true,
                            singleLine = true,
                        ) { value ->
                            viewModel.onRecipientChange(value)
                        }
                    }

                    if (uiState.recipientAddress.isNotEmpty()) {
                        val addrColor = if (uiState.isRecipientValid) ComposeAppTheme.colors.remus else ComposeAppTheme.colors.lucian
                        val addrMsg = buildString {
                            append(
                                if (uiState.isRecipientValid) {
                                    "Valid ${uiState.selectedRoute.chainName} address"
                                } else {
                                    "Address does not match ${uiState.selectedRoute.chainName} format"
                                }
                            )
                            if (uiState.matchedContactName != null) {
                                append(" • Contact: ${uiState.matchedContactName}")
                            }
                        }
                        Text(
                            text = addrMsg,
                            style = ComposeAppTheme.typography.caption,
                            color = addrColor,
                        )
                    }

                    // Amount in ZEC
                    key(amountPresetCounter) {
                        FormsInput(
                            initial = amountPresetSeed,
                            hint = "Amount in ZEC (e.g. 0.01)",
                            pasteEnabled = false,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        ) { value ->
                            viewModel.onAmountChange(value)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("0.005", "0.01", "0.02").forEach { preset ->
                            QuickChip(text = "$preset ZEC") {
                                amountPresetSeed = preset
                                amountPresetCounter++
                                viewModel.setQuickAmount(BigDecimal(preset))
                            }
                        }
                        QuickChip(text = "MAX") {
                            val maxStr = viewModel.computeMaxAmountText()
                            amountPresetSeed = maxStr
                            amountPresetCounter++
                            viewModel.onAmountChange(maxStr)
                        }
                    }

                    uiState.amountUsd?.let { usd ->
                        val usdStr = usd.setScale(2, RoundingMode.HALF_UP).toPlainString()
                        val kztStr = App.kztRateManager.formatKzt(usd)
                        Text(
                            text = "≈ $$usdStr  /  $kztStr (${kztRateState.source})",
                            style = ComposeAppTheme.typography.caption,
                            color = ComposeAppTheme.colors.grey,
                        )
                    }

                    HSButton(
                        modifier = Modifier.fillMaxWidth(),
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Medium,
                        title = if (uiState.isQuoting) "Getting quote…" else stringResource(R.string.NearIntents_GetQuote),
                        enabled = !uiState.isQuoting && !uiState.isSending,
                        onClick = { viewModel.requestDryQuote() },
                    )
                }

                // Error Banner
                uiState.errorMessage?.let { err ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ComposeAppTheme.colors.red20)
                            .border(1.dp, ComposeAppTheme.colors.lucian, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = err,
                            style = ComposeAppTheme.typography.caption,
                            color = ComposeAppTheme.colors.lucian,
                        )
                    }
                }

                // Quote Preview & Send Privately Action
                uiState.quote?.let { q ->
                    val outUsd = q.amountOutUsd.toBigDecimalOrNull()
                    val outKzt = outUsd?.let { App.kztRateManager.formatKzt(it) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(ComposeAppTheme.colors.lawrence)
                            .border(1.dp, ComposeAppTheme.colors.remus, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        headline2_leah(text = "NEAR Intents Quote")
                        QuoteRow("You send (Shielded ZEC)", "${q.amountInZec.stripTrailingZeros().toPlainString()} ZEC (~\$${q.amountInUsd.take(6)})")
                        QuoteRow(
                            "Recipient gets",
                            "~${q.amountOutFormatted} ${q.route.tokenSymbol}" +
                                (outKzt?.let { " (≈ $it)" } ?: ""),
                        )
                        QuoteRow("Minimum guaranteed", "${q.minAmountOutFormatted} ${q.route.tokenSymbol}")
                        QuoteRow("Destination", "${q.route.chainName} • ${uiState.recipientAddress.shorten()}")
                        QuoteRow("Estimated time", "~${(q.timeEstimateSeconds / 60).coerceAtLeast(1)} min")
                        uiState.transparentRefundAddress?.let {
                            QuoteRow("ZEC refund address", it.shorten())
                        }
                        Text(
                            text = "Privacy note: payment leaves your Shielded ZEC pool. NEAR Intents solver delivers ${q.route.tokenSymbol} on ${q.route.chainName} without linking your own ${q.route.chainName} address.",
                            style = ComposeAppTheme.typography.caption,
                            color = ComposeAppTheme.colors.grey,
                        )

                        HSButton(
                            modifier = Modifier.fillMaxWidth(),
                            variant = ButtonVariant.Primary,
                            size = ButtonSize.Medium,
                            title = stringResource(R.string.NearIntents_SendPrivately),
                            enabled = !uiState.isSending && !uiState.isQuoting && uiState.hasZcashWallet,
                            onClick = { viewModel.sendPrivately() },
                        )
                    }
                }
            }

            // 5. Active & Recent Orders
            val ordersToShow = uiState.recentOrders
            if (ordersToShow.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ComposeAppTheme.colors.lawrence)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    headline2_leah(text = stringResource(R.string.NearIntents_RecentOrders))
                    ordersToShow.take(5).forEach { order ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(ComposeAppTheme.colors.tyler)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${order.amountZec} ZEC → ${order.expectedOut} ${order.tokenSymbol} (${order.chainName})",
                                    style = ComposeAppTheme.typography.captionSB,
                                    color = ComposeAppTheme.colors.leah,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = order.lastStatus,
                                    style = ComposeAppTheme.typography.captionSB,
                                    color = when (order.lastStatus) {
                                        "SUCCESS" -> ComposeAppTheme.colors.remus
                                        "FAILED", "REFUNDED" -> ComposeAppTheme.colors.lucian
                                        else -> ComposeAppTheme.colors.jacob
                                    },
                                )
                            }
                            Text(
                                text = "To: ${order.recipient.shorten()} • Deposit: ${order.depositAddress.shorten()}",
                                style = ComposeAppTheme.typography.micro,
                                color = ComposeAppTheme.colors.grey,
                            )
                            order.zecTxHash?.let { hash ->
                                Text(
                                    modifier = Modifier.clickable {
                                        NearIntentsCatalog.buildExplorerUrl("zcash", hash)?.let { url ->
                                            LinkHelper.openLinkInAppBrowser(context, url)
                                        }
                                    },
                                    text = "ZEC tx: ${hash.shorten()} ↗",
                                    style = ComposeAppTheme.typography.micro,
                                    color = ComposeAppTheme.colors.grey,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    modifier = Modifier.clickable { viewModel.refreshOrderStatus(order) },
                                    text = stringResource(R.string.Button_Refresh),
                                    style = ComposeAppTheme.typography.captionSB,
                                    color = ComposeAppTheme.colors.jacob,
                                )
                                order.destinationExplorerUrl?.let { url ->
                                    Text(
                                        modifier = Modifier.clickable {
                                            LinkHelper.openLinkInAppBrowser(context, url)
                                        },
                                        text = "Explorer ↗",
                                        style = ComposeAppTheme.typography.captionSB,
                                        color = ComposeAppTheme.colors.remus,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            VSpacer(height = 72.dp)
        }

        ZerekContextAiOverlay(
            screenContext = ZerekScreenContext(
                screenKey = "near_intent_send",
                screenTitle = "Private Cross-Chain Pay (Shielded ZEC)",
                badgeText = "ZEC → ${uiState.selectedRoute.chainName}",
                contextSummary = buildString {
                    appendLine("Screen: Pay ${uiState.selectedRoute.tokenSymbol} on ${uiState.selectedRoute.chainName} privately from Shielded ZEC via NEAR Intents.")
                    appendLine("Available Shielded ZEC balance: ${uiState.availableShieldedZec.toPlainString()} ZEC.")
                    if (uiState.recipientAddress.isNotBlank()) appendLine("Recipient entered: ${uiState.recipientAddress}")
                    if (uiState.amountInput.isNotBlank()) appendLine("Amount entered: ${uiState.amountInput} ZEC")
                    uiState.quote?.let { q ->
                        appendLine("Live quote: sends ${q.amountInZec.toPlainString()} ZEC -> delivers ~${q.amountOutFormatted} ${uiState.selectedRoute.tokenSymbol}.")
                    }
                    append("This keeps the user's own wallet identity unlinked on the destination chain.")
                },
            ),
            navigation = navigation,
        )
    }
}

@Composable
private fun ActiveTransferCard(
    isSending: Boolean,
    order: NearIntentOrderRecord?,
    statusMessage: String?,
    errorMessage: String?,
    onRefreshStatus: () -> Unit,
    onStartNew: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val status = order?.lastStatus ?: "PREPARING_ZEC_TX"
    val isSuccess = status == "SUCCESS"
    val isFailed = status == "FAILED" || status == "REFUNDED"
    val accent = when {
        isSuccess -> ComposeAppTheme.colors.remus
        isFailed || errorMessage != null -> ComposeAppTheme.colors.lucian
        else -> ComposeAppTheme.colors.jacob
    }
    val cardBg = when {
        isSuccess -> ComposeAppTheme.colors.green20
        isFailed || errorMessage != null -> ComposeAppTheme.colors.red20
        else -> ComposeAppTheme.colors.yellow20
    }

    val headline = when {
        errorMessage != null -> "Send Failed"
        isSending && status == "PREPARING_ZEC_TX" -> "Sending Shielded ZEC…"
        status == "PENDING_DEPOSIT" -> "In Progress • Waiting for ZEC Confirmation"
        status == "KNOWN_DEPOSIT_TX" -> "ZEC Received • Processing Swap"
        status == "PROCESSING" -> "NEAR Intents Delivering ${order?.tokenSymbol ?: ""}…"
        status == "SUCCESS" -> "Delivered! ${order?.expectedOut ?: ""} ${order?.tokenSymbol ?: ""}"
        status == "REFUNDED" -> "Refunded to ZEC"
        status == "FAILED" -> "Transfer Failed"
        else -> "Status: $status"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.5.dp, accent, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = headline,
            style = ComposeAppTheme.typography.headline2,
            color = accent,
        )

        if (order != null) {
            Text(
                text = "${order.amountZec} ZEC → ${order.expectedOut} ${order.tokenSymbol} (${order.chainName})",
                style = ComposeAppTheme.typography.subheadSB,
                color = ComposeAppTheme.colors.leah,
            )
            Text(
                text = "Recipient: ${order.recipient.shorten()}",
                style = ComposeAppTheme.typography.caption,
                color = ComposeAppTheme.colors.grey,
            )
        }

        statusMessage?.let {
            subhead2_leah(text = it)
        }
        errorMessage?.let {
            Text(
                text = it,
                style = ComposeAppTheme.typography.caption,
                color = ComposeAppTheme.colors.lucian,
            )
        }

        val step1Done = order != null
        val step2Done = order?.zecTxHash != null
        val step3Done = status in setOf("KNOWN_DEPOSIT_TX", "PROCESSING", "SUCCESS")
        val step4Done = isSuccess

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StepLine(done = step1Done, active = isSending && !step1Done, text = "1. NEAR Intents deposit address created")
            StepLine(done = step2Done, active = isSending && step1Done && !step2Done, text = "2. Shielded ZEC sent")
            StepLine(done = step3Done, active = step2Done && !step3Done && !isFailed, text = "3. ZEC confirmed & NEAR Intents swap")
            StepLine(done = step4Done, active = status == "PROCESSING", text = "4. Delivered on ${order?.chainName ?: ""}")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            order?.zecTxHash?.let { hash ->
                Text(
                    modifier = Modifier.clickable {
                        NearIntentsCatalog.buildExplorerUrl("zcash", hash)?.let(onOpenUrl)
                    },
                    text = "ZEC tx ↗",
                    style = ComposeAppTheme.typography.captionSB,
                    color = ComposeAppTheme.colors.jacob,
                )
            }
            order?.destinationExplorerUrl?.let { url ->
                Text(
                    modifier = Modifier.clickable { onOpenUrl(url) },
                    text = "${order.chainName} Explorer ↗",
                    style = ComposeAppTheme.typography.captionSB,
                    color = ComposeAppTheme.colors.remus,
                )
            }
        }

        if (!isSending) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (order != null && !isSuccess && !isFailed) {
                    HSButton(
                        modifier = Modifier.weight(1f),
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Medium,
                        title = stringResource(R.string.Button_Refresh),
                        onClick = onRefreshStatus,
                    )
                }
                HSButton(
                    modifier = Modifier.weight(1f),
                    variant = if (isSuccess || isFailed) ButtonVariant.Primary else ButtonVariant.Secondary,
                    size = ButtonSize.Medium,
                    title = "New Payment",
                    onClick = onStartNew,
                )
            }
        }
    }
}

@Composable
private fun StepLine(done: Boolean, active: Boolean, text: String) {
    val prefix = when {
        done -> "✓"
        active -> "⏳"
        else -> "•"
    }
    val color = when {
        done -> ComposeAppTheme.colors.remus
        active -> ComposeAppTheme.colors.jacob
        else -> ComposeAppTheme.colors.grey
    }
    Text(
        text = "$prefix $text",
        style = ComposeAppTheme.typography.caption,
        color = color,
    )
}

@Composable
private fun QuickChip(text: String, onClick: () -> Unit) {
    Text(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ComposeAppTheme.colors.tyler)
            .border(1.dp, ComposeAppTheme.colors.blade, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        text = text,
        style = ComposeAppTheme.typography.captionSB,
        color = ComposeAppTheme.colors.leah,
    )
}

@Composable
private fun QuoteRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        subhead2_grey(text = label)
        subhead2_leah(text = value)
    }
}
