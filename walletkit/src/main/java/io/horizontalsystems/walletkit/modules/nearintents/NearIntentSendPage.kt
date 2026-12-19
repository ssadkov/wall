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
    var amountPresetSeed by remember { mutableStateOf<String?>(null) }
    var amountPresetCounter by remember { mutableIntStateOf(0) }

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

            // 2. Destination Route Selector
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
                FormsInput(
                    hint = uiState.selectedRoute.addressHint,
                    pasteEnabled = true,
                    qrScannerEnabled = true,
                    singleLine = true,
                ) { value ->
                    viewModel.onRecipientChange(value)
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

            // 3. Error / Status Banner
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

            uiState.statusMessage?.let { msg ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(ComposeAppTheme.colors.green20)
                        .border(1.dp, ComposeAppTheme.colors.remus, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                ) {
                    Text(
                        text = msg,
                        style = ComposeAppTheme.typography.caption,
                        color = ComposeAppTheme.colors.leah,
                    )
                }
            }

            // 4. Quote Preview & Send Privately Action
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
                        title = if (uiState.isSending) "Sending Shielded ZEC…" else stringResource(R.string.NearIntents_SendPrivately),
                        enabled = !uiState.isSending && !uiState.isQuoting && uiState.hasZcashWallet,
                        onClick = { viewModel.sendPrivately() },
                    )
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
                                    text = "ZEC tx: ${hash.shorten()}",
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

            VSpacer(height = 20.dp)
        }
    }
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
