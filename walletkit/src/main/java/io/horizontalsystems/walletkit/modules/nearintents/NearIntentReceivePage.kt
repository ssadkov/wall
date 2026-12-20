package io.horizontalsystems.walletkit.modules.nearintents

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import io.github.alexzhirkevich.qrose.options.QrBallShape
import io.github.alexzhirkevich.qrose.options.QrErrorCorrectionLevel
import io.github.alexzhirkevich.qrose.options.QrFrameShape
import io.github.alexzhirkevich.qrose.options.QrPixelShape
import io.github.alexzhirkevich.qrose.options.roundCorners
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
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
data object NearIntentReceivePage : HSPage() {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val vm = viewModel<NearIntentReceiveViewModel>(factory = NearIntentReceiveViewModel.Factory())
        NearIntentReceiveScreen(navigation = navigation, viewModel = vm)
    }
}

@Composable
private fun NearIntentReceiveScreen(
    navigation: HSNavigation,
    viewModel: NearIntentReceiveViewModel,
) {
    val uiState = viewModel.uiState
    val kztRateState by App.kztRateManager.rateFlow.collectAsState()
    val context = LocalContext.current
    val view = LocalView.current
    var amountSeed by remember { mutableStateOf<String?>("5") }
    var amountCounter by remember { mutableIntStateOf(0) }
    var refundSeed by remember { mutableStateOf<String?>(null) }
    var refundCounter by remember { mutableIntStateOf(0) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.syncNow()
    }

    LaunchedEffect(Unit) {
        val prefill = NearIntentReceivePrefill.consume() ?: return@LaunchedEffect
        val route = resolveNearIntentReceiveRoute(
            routes = uiState.routes,
            networkHint = prefill.networkHint,
            tokenSymbol = prefill.tokenSymbol,
            textHint = prefill.textHint,
        ) ?: uiState.selectedRoute
        prefill.amount?.let { amt ->
            amountSeed = amt
            amountCounter++
        }
        viewModel.applyPrefillAndAutoCreate(route = route, amount = prefill.amount)
    }

    LaunchedEffect(uiState.refundAddressInput) {
        if (uiState.refundAddressInput.isNotBlank() && refundSeed != uiState.refundAddressInput) {
            refundSeed = uiState.refundAddressInput
            refundCounter++
        }
    }

    HSScaffold(
        title = stringResource(R.string.NearIntents_ReceiveTitle),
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
            subhead2_grey(text = stringResource(R.string.NearIntents_ReceiveSubtitle))

            // 1. Your ZEC Wallet Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ComposeAppTheme.colors.lawrence)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Your ZEC Wallet (Recipient)",
                        style = ComposeAppTheme.typography.subheadSB,
                        color = ComposeAppTheme.colors.leah,
                    )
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
                    Text(
                        text = "Shielded: $availStr ZEC",
                        style = ComposeAppTheme.typography.headline2,
                        color = ComposeAppTheme.colors.leah,
                    )
                    if (uiState.pendingShieldedZec > BigDecimal.ZERO) {
                        Text(
                            text = "Confirming (pending): ${uiState.pendingShieldedZec.stripTrailingZeros().toPlainString()} ZEC",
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
                                text = "Received $unshieldedStr ZEC on your t1 address. Shield it for full privacy.",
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
                                            ?.shieldPage(wallet, NearIntentReceivePage::class)
                                            ?.let { navigation.slideFromRight(it) }
                                    },
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Text(
                            modifier = Modifier.clickable { viewModel.refreshZcash() },
                            text = stringResource(R.string.Button_Refresh),
                            style = ComposeAppTheme.typography.captionSB,
                            color = ComposeAppTheme.colors.jacob,
                        )
                    }
                }
            }

            // 2. Active Receive Card OR Form
            val active = uiState.activeOrder
            if (uiState.isCreatingDeposit || active != null) {
                ActiveReceiveCard(
                    isCreating = uiState.isCreatingDeposit,
                    order = active,
                    statusMessage = uiState.statusMessage,
                    errorMessage = uiState.errorMessage,
                    zcashWallet = uiState.zcashWallet,
                    unshieldedZec = uiState.unshieldedZec,
                    onCopyDeposit = { addr ->
                        TextHelper.copyText(addr)
                        HudHelper.showSuccessMessage(view, R.string.Hud_Text_AddressCopied)
                    },
                    onShareDeposit = { o ->
                        val text = "Send ${o.expectedOut} ${o.tokenSymbol} (${o.chainName}) to:\n${o.depositAddress}" +
                            (o.depositMemo?.let { "\nMemo: $it" } ?: "")
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share payment address"))
                    },
                    onShieldNow = {
                        uiState.zcashWallet?.let { wallet ->
                            ChainRegistry[BlockchainType.Zcash]
                                ?.shieldPage(wallet, NearIntentReceivePage::class)
                                ?.let { navigation.slideFromRight(it) }
                        }
                    },
                    onRefreshStatus = { active?.let { viewModel.refreshOrderStatus(it) } },
                    onStartNew = { viewModel.clearActiveOrder() },
                    onOpenUrl = { url -> LinkHelper.openLinkInAppBrowser(context, url) },
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ComposeAppTheme.colors.lawrence)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    headline2_leah(text = stringResource(R.string.NearIntents_ReceiveFromTitle))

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
                                        if (selected) ComposeAppTheme.colors.remus else ComposeAppTheme.colors.tyler
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) ComposeAppTheme.colors.remus else ComposeAppTheme.colors.blade,
                                        shape = RoundedCornerShape(20.dp),
                                    )
                                    .clickable {
                                        viewModel.onSelectRoute(route)
                                        refundSeed = null
                                        refundCounter++
                                    }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                text = route.label,
                                style = ComposeAppTheme.typography.captionSB,
                                color = if (selected) ComposeAppTheme.colors.dark else ComposeAppTheme.colors.leah,
                            )
                        }
                    }

                    key(amountCounter) {
                        FormsInput(
                            initial = amountSeed,
                            hint = "Amount in ${uiState.selectedRoute.tokenSymbol} (e.g. 5)",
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
                        listOf("5", "10", "25", "50").forEach { preset ->
                            ReceiveQuickChip(text = "$preset ${uiState.selectedRoute.tokenSymbol}") {
                                amountSeed = preset
                                amountCounter++
                                viewModel.setQuickAmount(preset)
                            }
                        }
                    }

                    if (uiState.selectedRoute.tokenSymbol in setOf("USDC", "USDT")) {
                        uiState.amountInput.toBigDecimalOrNull()?.let { usd ->
                            val kztStr = App.kztRateManager.formatKzt(usd)
                            Text(
                                text = "≈ $kztStr (${kztRateState.source})",
                                style = ComposeAppTheme.typography.caption,
                                color = ComposeAppTheme.colors.grey,
                            )
                        }
                    }

                    Text(
                        text = "${uiState.selectedRoute.chainName} refund address (auto-filled from your wallet or sender address):",
                        style = ComposeAppTheme.typography.micro,
                        color = ComposeAppTheme.colors.grey,
                    )

                    key(refundCounter) {
                        FormsInput(
                            initial = refundSeed,
                            hint = uiState.selectedRoute.addressHint,
                            pasteEnabled = true,
                            qrScannerEnabled = true,
                            singleLine = true,
                        ) { value ->
                            refundSeed = value
                            viewModel.onRefundAddressChange(value)
                        }
                    }

                    HSButton(
                        modifier = Modifier.fillMaxWidth(),
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Medium,
                        title = if (uiState.isQuoting) "Calculating quote…" else stringResource(R.string.NearIntents_ReceiveQuoteBtn),
                        enabled = !uiState.isQuoting && !uiState.isCreatingDeposit && uiState.hasZcashWallet,
                        onClick = { viewModel.requestDryQuote() },
                    )
                }

                uiState.errorMessage?.let { err ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ComposeAppTheme.colors.red20)
                            .border(1.dp, ComposeAppTheme.colors.lucian, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = err,
                            style = ComposeAppTheme.typography.caption,
                            color = ComposeAppTheme.colors.lucian,
                        )
                    }
                }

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
                        headline2_leah(text = "Estimated ZEC Payout")
                        ReceiveQuoteRow("Sender pays", "${q.amountInToken.stripTrailingZeros().toPlainString()} ${q.route.tokenSymbol} (${q.route.chainName})")
                        ReceiveQuoteRow(
                            "You receive",
                            "~${q.amountOutZecFormatted} ZEC" + (outKzt?.let { " (≈ $it)" } ?: ""),
                        )
                        ReceiveQuoteRow("Minimum (FLEX)", "${q.minAmountOutZecFormatted} ZEC")
                        ReceiveQuoteRow("Delivery", if (q.deliveredToShielded) "Shielded (u1...)" else "Transparent (t1...)")
                        ReceiveQuoteRow("Est. time", "~${(q.timeEstimateSeconds / 60).coerceAtLeast(1)} min")
                        Text(
                            text = "Sender covers ${q.route.chainName} gas fees — you need 0 SOL/ETH.",
                            style = ComposeAppTheme.typography.caption,
                            color = ComposeAppTheme.colors.remus,
                        )

                        HSButton(
                            modifier = Modifier.fillMaxWidth(),
                            variant = ButtonVariant.Primary,
                            size = ButtonSize.Medium,
                            title = stringResource(R.string.NearIntents_CreateDepositAddress),
                            enabled = !uiState.isCreatingDeposit && !uiState.isQuoting,
                            onClick = { viewModel.createDepositAddress() },
                        )
                    }
                }
            }

            // 3. Recent Receive Orders
            if (uiState.recentOrders.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(ComposeAppTheme.colors.lawrence)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    headline2_leah(text = stringResource(R.string.NearIntents_RecentReceives))
                    uiState.recentOrders.take(5).forEach { order ->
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
                                    text = "${order.expectedOut} ${order.tokenSymbol} (${order.chainName}) → ${order.amountZec} ZEC",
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
                                text = "Deposit: ${order.depositAddress.shorten()}",
                                style = ComposeAppTheme.typography.micro,
                                color = ComposeAppTheme.colors.grey,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    modifier = Modifier.clickable { viewModel.refreshOrderStatus(order) },
                                    text = stringResource(R.string.Button_Refresh),
                                    style = ComposeAppTheme.typography.captionSB,
                                    color = ComposeAppTheme.colors.jacob,
                                )
                                order.originExplorerUrl?.let { url ->
                                    Text(
                                        modifier = Modifier.clickable { LinkHelper.openLinkInAppBrowser(context, url) },
                                        text = "${order.chainName} tx ↗",
                                        style = ComposeAppTheme.typography.captionSB,
                                        color = ComposeAppTheme.colors.grey,
                                    )
                                }
                                order.destinationExplorerUrl?.let { url ->
                                    Text(
                                        modifier = Modifier.clickable { LinkHelper.openLinkInAppBrowser(context, url) },
                                        text = "ZEC tx ↗",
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
                screenKey = "near_intent_receive",
                screenTitle = "Receive as ZEC from Any Chain",
                badgeText = "${uiState.selectedRoute.chainName} → ZEC",
                contextSummary = buildString {
                    appendLine("Screen: Receive ${uiState.selectedRoute.tokenSymbol} from ${uiState.selectedRoute.chainName} directly into Shielded ZEC via NEAR Intents.")
                    appendLine("Sender pays their own network gas — the user needs 0 SOL/ETH.")
                    if (uiState.amountInput.isNotBlank()) appendLine("Requested amount: ${uiState.amountInput} ${uiState.selectedRoute.tokenSymbol}")
                    uiState.activeOrder?.let { order ->
                        appendLine("Active deposit address created: ${order.depositAddress} (status: ${order.lastStatus}).")
                    }
                },
            ),
            navigation = navigation,
        )
    }
}

@Composable
private fun ActiveReceiveCard(
    isCreating: Boolean,
    order: NearIntentOrderRecord?,
    statusMessage: String?,
    errorMessage: String?,
    zcashWallet: io.horizontalsystems.walletkit.entities.Wallet?,
    unshieldedZec: BigDecimal,
    onCopyDeposit: (String) -> Unit,
    onShareDeposit: (NearIntentOrderRecord) -> Unit,
    onShieldNow: () -> Unit,
    onRefreshStatus: () -> Unit,
    onStartNew: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val status = order?.lastStatus ?: "CREATING"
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
        else -> ComposeAppTheme.colors.lawrence
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(1.5.dp, accent, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = when {
                isCreating -> "Creating one-time payment address…"
                isSuccess -> "ZEC Received!"
                status == "PROCESSING" -> "Swapping via NEAR Intents → ZEC…"
                status == "KNOWN_DEPOSIT_TX" -> "Payment detected, awaiting confirmation…"
                isFailed -> "Payment cancelled / refunded"
                else -> "Send ${order?.expectedOut ?: ""} ${order?.tokenSymbol ?: ""} (${order?.chainName ?: ""})"
            },
            style = ComposeAppTheme.typography.headline2,
            color = accent,
        )

        if (order != null) {
            Text(
                text = "You will receive ≈ ${order.amountZec} ZEC (${if (order.deliveredToShielded) "Shielded" else "Transparent t1"})",
                style = ComposeAppTheme.typography.subheadSB,
                color = ComposeAppTheme.colors.leah,
            )

            if (!isSuccess && !isFailed) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(200.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White)
                        .padding(10.dp),
                ) {
                    val qrPainter = rememberQrCodePainter(order.depositAddress) {
                        errorCorrectionLevel = QrErrorCorrectionLevel.MediumHigh
                        shapes {
                            ball = QrBallShape.roundCorners(.25f)
                            darkPixel = QrPixelShape.roundCorners()
                            frame = QrFrameShape.roundCorners(.25f)
                        }
                    }
                    Image(
                        painter = qrPainter,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                        contentDescription = null,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ComposeAppTheme.colors.tyler)
                        .clickable { onCopyDeposit(order.depositAddress) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "One-time ${order.chainName} deposit address (tap to copy):",
                        style = ComposeAppTheme.typography.micro,
                        color = ComposeAppTheme.colors.grey,
                    )
                    Text(
                        text = order.depositAddress,
                        style = ComposeAppTheme.typography.captionSB,
                        color = ComposeAppTheme.colors.leah,
                    )
                    order.depositMemo?.let { memo ->
                        Text(
                            text = "Memo: $memo",
                            style = ComposeAppTheme.typography.caption,
                            color = ComposeAppTheme.colors.jacob,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HSButton(
                        modifier = Modifier.weight(1f),
                        variant = ButtonVariant.Primary,
                        size = ButtonSize.Small,
                        title = stringResource(R.string.Button_CopyAddress),
                        onClick = { onCopyDeposit(order.depositAddress) },
                    )
                    HSButton(
                        modifier = Modifier.weight(1f),
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Small,
                        title = stringResource(R.string.Button_Share),
                        onClick = { onShareDeposit(order) },
                    )
                }
            }
        }

        statusMessage?.let { subhead2_leah(text = it) }
        errorMessage?.let {
            Text(text = it, style = ComposeAppTheme.typography.caption, color = ComposeAppTheme.colors.lucian)
        }

        if (isSuccess && order?.deliveredToShielded == false && unshieldedZec > BigDecimal.ZERO && zcashWallet != null) {
            HSButton(
                modifier = Modifier.fillMaxWidth(),
                variant = ButtonVariant.Primary,
                size = ButtonSize.Medium,
                title = "Shield ZEC (move to private pool)",
                onClick = onShieldNow,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            order?.originExplorerUrl?.let { url ->
                Text(
                    modifier = Modifier.clickable { onOpenUrl(url) },
                    text = "${order.chainName} tx ↗",
                    style = ComposeAppTheme.typography.captionSB,
                    color = ComposeAppTheme.colors.jacob,
                )
            }
            order?.destinationExplorerUrl?.let { url ->
                Text(
                    modifier = Modifier.clickable { onOpenUrl(url) },
                    text = "ZEC tx ↗",
                    style = ComposeAppTheme.typography.captionSB,
                    color = ComposeAppTheme.colors.remus,
                )
            }
        }

        if (!isCreating) {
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
                    title = "New Request",
                    onClick = onStartNew,
                )
            }
        }
    }
}

@Composable
private fun ReceiveQuickChip(text: String, onClick: () -> Unit) {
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
private fun ReceiveQuoteRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        subhead2_grey(text = label)
        subhead2_leah(text = value)
    }
}
