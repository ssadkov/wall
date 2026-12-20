package io.horizontalsystems.walletkit.modules.balance.ui

import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonStyle
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSAmountText
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.components.HSLoader
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.managers.FaqManager
import io.horizontalsystems.walletkit.core.shorten
import io.horizontalsystems.walletkit.core.stats.StatEvent
import io.horizontalsystems.walletkit.core.stats.StatPage
import io.horizontalsystems.walletkit.core.stats.stat
import io.horizontalsystems.walletkit.modules.ai.ZerekContextAiOverlay
import io.horizontalsystems.walletkit.modules.ai.ZerekMark
import io.horizontalsystems.walletkit.modules.ai.ZerekScreenContext
import io.horizontalsystems.walletkit.entities.Wallet
import io.horizontalsystems.walletkit.helpers.HudHelper
import io.horizontalsystems.walletkit.modules.balance.AccountViewItem
import io.horizontalsystems.walletkit.modules.balance.BalanceContextMenuItem
import io.horizontalsystems.walletkit.modules.balance.BalanceUiState
import io.horizontalsystems.walletkit.modules.balance.BalanceViewItem2
import io.horizontalsystems.walletkit.modules.balance.BalanceViewModel
import io.horizontalsystems.walletkit.modules.balance.TotalUIState
import io.horizontalsystems.walletkit.modules.balance.token.TokenBalancePage
import io.horizontalsystems.walletkit.modules.coin.CoinPage
import io.horizontalsystems.walletkit.modules.main.MainModule
import io.horizontalsystems.walletkit.modules.managewallets.ManageWalletsPage
import io.horizontalsystems.walletkit.modules.multiswap.SwapPage
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.rateapp.RateAppModule
import io.horizontalsystems.walletkit.modules.rateapp.RateAppViewModel
import io.horizontalsystems.walletkit.modules.receive.ReceiveChooseCoinPage
import io.horizontalsystems.walletkit.modules.send.v2.SendRecipientPage
import io.horizontalsystems.walletkit.modules.sendtokenselect.SendTokenSelectPage
import io.horizontalsystems.walletkit.ui.compose.HSSwipeRefresh
import io.horizontalsystems.walletkit.ui.compose.components.HsIconButton
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.ui.compose.components.subhead2_grey
import io.horizontalsystems.walletkit.ui.compose.components.subhead2_leah
import io.horizontalsystems.walletkit.ui.helpers.TextHelper
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.AlertCard
import io.horizontalsystems.walletkit.uiv3.components.ConcealOnScroll
import io.horizontalsystems.walletkit.uiv3.components.AlertFormat
import io.horizontalsystems.walletkit.uiv3.components.AlertType
import io.horizontalsystems.walletkit.uiv3.components.BalanceAmountGroup
import io.horizontalsystems.walletkit.uiv3.components.BalanceButtonsGroup
import io.horizontalsystems.walletkit.uiv3.components.BoxBordered
import io.horizontalsystems.walletkit.uiv3.components.cell.CellLeftImage
import io.horizontalsystems.walletkit.uiv3.components.cell.CellMiddleInfoTextIcon
import io.horizontalsystems.walletkit.uiv3.components.cell.CellPrimary
import io.horizontalsystems.walletkit.uiv3.components.cell.CellRightControlsButtonText
import io.horizontalsystems.walletkit.uiv3.components.cell.ImageType
import io.horizontalsystems.walletkit.uiv3.components.cell.hs

@Composable
fun Note(
    modifier: Modifier = Modifier,
    text: String,
    title: String,
    @DrawableRes icon: Int,
    iconColor: Color,
    borderColor: Color,
    backgroundColor: Color,
    textColor: Color,
    onClose: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(0.5.dp, borderColor, RoundedCornerShape(16.dp))
            .background(backgroundColor)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                painter = painterResource(id = icon),
                contentDescription = null,
                tint = iconColor
            )
            Text(
                modifier = Modifier.weight(1f),
                text = title,
                color = textColor,
                style = ComposeAppTheme.typography.subhead
            )
            onClose?.let {
                HsIconButton(
                    modifier = Modifier.size(20.dp),
                    onClick = onClose
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.close_24),
                        tint = iconColor,
                        contentDescription = null,
                    )
                }
            }
        }
        if (text.isNotEmpty()) {
            subhead2_leah(text = text)
        }
    }
}

@Composable
fun BalanceItems(
    balanceViewItems: List<BalanceViewItem2>,
    viewModel: BalanceViewModel,
    accountViewItem: AccountViewItem,
    navigation: HSNavigation,
    uiState: BalanceUiState,
    onScanClick: () -> Unit,
) {
    val rateAppViewModel = viewModel<RateAppViewModel>(factory = RateAppModule.Factory())
    DisposableEffect(true) {
        rateAppViewModel.onBalancePageActive()
        onDispose {
            rateAppViewModel.onBalancePageInactive()
        }
    }

    val context = LocalContext.current
    val view = LocalView.current
    val mainViewModel = MainModule.viewModel(LocalActivity.current as ComponentActivity)
    val kztRateState by App.kztRateManager.rateFlow.collectAsState()
    var revealedCardId by remember { mutableStateOf<Int?>(null) }
    val listState = rememberSaveable(
        accountViewItem.id,
        saver = LazyListState.Saver
    ) {
        LazyListState()
    }
    ConcealOnScroll(listState) { revealedCardId = null }

    val navigateToTokenBalance: (BalanceViewItem2) -> Unit = remember {
        {
            navigation.slideFromRight(
                TokenBalancePage(it.wallet)
            )

            stat(page = StatPage.Balance, event = StatEvent.OpenTokenPage(it.wallet.token))
        }
    }

    val onClickSyncError: (BalanceViewItem2) -> Unit = remember {
        {
            onSyncErrorClicked(
                it,
                viewModel,
                navigation,
                view
            )
        }
    }

    val openCoinManager: () -> Unit = remember {
        {
            navigation.slideFromRight(ManageWalletsPage)

            stat(page = StatPage.Balance, event = StatEvent.Open(StatPage.CoinManager))
        }
    }

    val onDisable: (BalanceViewItem2) -> Unit = remember {
        {
            viewModel.disable(it)
        }
    }

    val addButtonVisible by remember(listState) {
        derivedStateOf { listState.showsAddButton() }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HSSwipeRefresh(
            refreshing = uiState.isRefreshing,
            onRefresh = viewModel::onRefresh
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ComposeAppTheme.colors.lawrence),
                state = listState,
                contentPadding = PaddingValues(bottom = ListBottomPadding)
            ) {
                item {
                    BalanceAmountGroup {
                        TotalBalanceRow(
                            totalState = uiState.totalUiState,
                            onClickTitle = remember {
                                {
                                    viewModel.toggleBalanceVisibility()
                                    HudHelper.vibrate(context)

                                    stat(page = StatPage.Balance, event = StatEvent.ToggleBalanceHidden)
                                }
                            },
                            onClickSubtitle = remember {
                                {
                                    viewModel.toggleTotalType()
                                    HudHelper.vibrate(context)

                                    stat(page = StatPage.Balance, event = StatEvent.ToggleConversionCoin)
                                }
                            },
                            balanceHidden = uiState.balanceHidden,
                            loading = uiState.loading,
                        networkAvailable = uiState.networkAvailable,
                        )
                        if (!uiState.balanceHidden) {
                            Text(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                                text = App.kztRateManager.formatRateCaption() +
                                    (kztRateState.updatedAt?.let { " • $it" } ?: ""),
                                style = ComposeAppTheme.typography.caption,
                                color = ComposeAppTheme.colors.grey,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (uiState.balanceTabButtonsEnabled && !accountViewItem.isWatchAccount) {
                            BalanceButtonsGroup {
                                BalanceActionButton(
                                    style = BalanceActionStyle.Gold,
                                    icon = R.drawable.arrow_m_down_24,
                                    title = stringResource(R.string.Balance_Receive),
                                    modifier = Modifier.testTag(TestTags.BALANCE_RECEIVE),
                                    enabled = true,
                                    onClick = {
                                        navigation.slideFromRight(ReceiveChooseCoinPage)

                                        stat(
                                            page = StatPage.Balance,
                                            event = StatEvent.Open(StatPage.ReceiveTokenList)
                                        )
                                    }
                                )
                                BalanceActionButton(
                                    style = BalanceActionStyle.Dark,
                                    icon = R.drawable.arrow_m_up_24,
                                    title = stringResource(R.string.Balance_Send),
                                    modifier = Modifier.testTag(TestTags.BALANCE_SEND),
                                    onClick = {
                                        navigation.slideFromRight(SendTokenSelectPage())

                                        stat(
                                            page = StatPage.Balance,
                                            event = StatEvent.Open(StatPage.SendTokenList)
                                        )
                                    }
                                )
                                BalanceActionButton(
                                    style = BalanceActionStyle.AiBrand,
                                    icon = null,
                                    title = stringResource(R.string.Balance_AiChat),
                                    modifier = Modifier.testTag(TestTags.BALANCE_ASK_AI),
                                    onClick = {
                                        mainViewModel.onSelect(MainModule.MainNavigation.Ai)
                                    }
                                )
                                BalanceActionButton(
                                    style = BalanceActionStyle.Neutral,
                                    icon = R.drawable.scan_24,
                                    title = stringResource(R.string.Balance_Scan),
                                    modifier = Modifier.testTag(TestTags.BALANCE_SCAN),
                                    onClick = onScanClick
                                )
                            }
                        }
                    }
                }

                item {
                    if (uiState.nonStandardAccount) {
                        AlertCard(
                            modifier = Modifier
                                .background(ComposeAppTheme.colors.tyler)
                                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
                                .fillMaxWidth(),
                            format = AlertFormat.Structured,
                            type = AlertType.Critical,
                            text = stringResource(R.string.AccountRecovery_MigrationRequired),
                            onClick = {
                                FaqManager.showFaqPage(
                                    navigation,
                                    FaqManager.faqPathMigrationRequired
                                )
                            }
                        )
                    }
                }

                if (accountViewItem.isWatchAccount) {
                    item {
                        CellPrimary(
                            left = {
                                CellLeftImage(
                                    painter = painterResource(R.drawable.binocular_24),
                                    contentDescription = "binoculars icon",
                                    type = ImageType.Ellipse,
                                    size = 24
                                )
                            },
                            middle = {
                                CellMiddleInfoTextIcon(text = stringResource(R.string.WatchWallet).hs)
                            },
                            right = {
                                accountViewItem.watchAddress?.let { watchAddress ->
                                    CellRightControlsButtonText(
                                        subtitle = watchAddress.shorten().hs(color = ComposeAppTheme.colors.leah),
                                        icon = painterResource(id = R.drawable.copy_filled_24),
                                        iconTint = ComposeAppTheme.colors.leah,
                                        onClick = {
                                            TextHelper.copyText(accountViewItem.watchAddress)
                                            HudHelper.showSuccessMessage(
                                                view,
                                                R.string.Hud_Text_Copied
                                            )
                                        }
                                    )
                                }
                            },
                            backgroundColor = ComposeAppTheme.colors.tyler,
                        )
                    }
                }

                if (balanceViewItems.isEmpty()) {
                    item {
                        NoCoinsBlock(onAddClick = openCoinManager)
                    }
                } else {
                    itemsIndexed(
                        items = balanceViewItems,
                        key = { _, item ->
                            item.wallet.hashCode()
                        }
                    ) { index, item ->
                        BoxBordered(top = index != 0, bottom = index == balanceViewItems.size - 1) {
                            BalanceCardSwipable(
                                viewItem = item,
                                balanceHidden = uiState.balanceHidden,
                                revealed = revealedCardId == item.wallet.hashCode(),
                                onReveal = { walletHashCode ->
                                    if (revealedCardId != walletHashCode) {
                                        revealedCardId = walletHashCode
                                    }
                                },
                                onConceal = {
                                    revealedCardId = null
                                },
                                onClick = {
                                    navigateToTokenBalance.invoke(item)
                                },
                                onClickSyncError = {
                                    onClickSyncError.invoke(item)
                                },
                                onContextMenuItemClick = {
                                    handleContextMenuClick(
                                        menuItem = it,
                                        balanceViewItem = item,
                                        navigation = navigation,
                                        onAddressCopyClick = { wallet ->
                                            handleReceiveAddress(viewModel, wallet, view, navigation)
                                        },
                                        onDisable = onDisable
                                    )
                                },
                                onDisable = {
                                    onDisable.invoke(item)
                                }
                            )
                        }

                    }

                }
            }
        }
        AnimatedVisibility(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp),
            visible = balanceViewItems.isNotEmpty() && addButtonVisible,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            HSButton(
                modifier = Modifier.testTag(TestTags.BALANCE_MANAGE_COINS),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                title = stringResource(R.string.Button_Add),
                icon = painterResource(R.drawable.plus_24),
                onClick = openCoinManager
            )
        }

        ZerekContextAiOverlay(
            screenContext = remember(
                accountViewItem.id,
                uiState.totalUiState,
                uiState.balanceHidden,
                balanceViewItems,
            ) {
                ZerekBalanceAiContext.build(accountViewItem, uiState, balanceViewItems)
            },
            navigation = navigation,
            useBottomEdgeSpace = false,
        )
    }
    uiState.openSend?.let { openSend ->
        navigation.slideFromRight(
            SendTokenSelectPage(SendTokenSelectPage.Input(
                openSend.blockchainTypes,
                openSend.tokenTypes,
                openSend.address,
                openSend.amount,
                openSend.memo,
            ))
        )
        viewModel.onSendOpened()
    }
}

private object ZerekBalanceAiContext {
    fun build(
        accountViewItem: AccountViewItem,
        uiState: BalanceUiState,
        balanceViewItems: List<BalanceViewItem2>,
    ): ZerekScreenContext {
        val totalPrimary = if (uiState.balanceHidden) "hidden" else uiState.totalUiState.primaryAmountStr
        val totalSecondary = if (uiState.balanceHidden) "" else uiState.totalUiState.secondaryAmountStr
        val summary = buildString {
            appendLine("Wallet: ${accountViewItem.name}")
            val secondaryPart = if (totalSecondary.isNotBlank()) " ($totalSecondary)" else ""
            appendLine("Total balance: $totalPrimary$secondaryPart")
            balanceViewItems.take(6).forEach { item ->
                val amount = if (uiState.balanceHidden) "hidden" else item.primaryValue?.value.orEmpty()
                val fiat = if (uiState.balanceHidden) "" else item.secondaryValue?.value.orEmpty()
                val fiatPart = if (fiat.isNotBlank()) " ($fiat)" else ""
                appendLine("- ${item.wallet.coin.code}: $amount$fiatPart")
            }
            append("Main buttons: Receive (yellow), Send (black), AI Chat, Scan, and top-right History & Wallets.")
        }
        val badge = if (totalPrimary.isNotBlank() && totalPrimary != "hidden") {
            "Wallet · $totalPrimary"
        } else {
            "Wallet"
        }
        return ZerekScreenContext(
            screenKey = "balance_${accountViewItem.id}",
            screenTitle = "Zerek Wallet Home",
            badgeText = badge,
            contextSummary = summary,
        )
    }
}

private fun handleContextMenuClick(
    menuItem: BalanceContextMenuItem,
    balanceViewItem: BalanceViewItem2,
    navigation: HSNavigation,
    onAddressCopyClick: (Wallet) -> Unit,
    onDisable: (BalanceViewItem2) -> Unit
) {
    when (menuItem) {
        BalanceContextMenuItem.Send -> {
            navigation.slideFromRight(SendRecipientPage(balanceViewItem.wallet))

            stat(
                page = StatPage.Balance,
                event = StatEvent.OpenSend(balanceViewItem.wallet.token)
            )
        }

        BalanceContextMenuItem.CopyAddress -> { onAddressCopyClick.invoke(balanceViewItem.wallet) }

        BalanceContextMenuItem.Swap -> {
            navigation.slideFromRight(
                SwapPage(SwapPage.Input(tokenIn = balanceViewItem.wallet.token))
            )

            stat(
                page = StatPage.Balance,
                event = StatEvent.Open(StatPage.Swap)
            )
        }

        BalanceContextMenuItem.CoinInfo -> {
            val coinUid = balanceViewItem.wallet.coin.uid
            val arguments = CoinPage.Input(coinUid)

            navigation.slideFromRight(CoinPage(arguments))

            stat(
                page = StatPage.Balance,
                event = StatEvent.OpenCoin(coinUid)
            )
        }

        BalanceContextMenuItem.HideToken -> {
            onDisable(balanceViewItem)
        }
    }
}

private fun handleReceiveAddress(viewModel: BalanceViewModel, wallet: Wallet, view: View, navigation: HSNavigation) {
    val address = viewModel.getReceiveAddress(wallet)

    when {
        address == null -> showErrorAddressUnavailable(view)
        else -> copyAddressAndShowSuccess(view, address, wallet)
    }
}

private fun showErrorAddressUnavailable(view: View) {
    HudHelper.showErrorMessage(view, R.string.Error)
}

private fun copyAddressAndShowSuccess(
    view: View,
    address: String,
    wallet: Wallet
) {
    TextHelper.copyText(address)
    HudHelper.showSuccessMessage(view, R.string.Hud_Text_AddressCopied)
    stat(
        page = StatPage.Balance,
        event = StatEvent.CopyAddress(wallet.token.coin.name)
    )
}

enum class BalanceActionStyle {
    Gold,
    Dark,
    AiBrand,
    Neutral,
}

private val ActionObsidianBg = Color(0xFF14181F)
private val ActionObsidianBorder = Color(0xFF2B313D)
private val ActionIvoryContent = Color(0xFFF6F4EE)
private val ActionDarkOnGold = Color(0xFF101216)

private data class ActionTilePalette(
    val bgColor: Color,
    val borderColor: Color?,
    val borderWidth: androidx.compose.ui.unit.Dp,
    val contentColor: Color,
)

@Composable
private fun actionTilePalette(style: BalanceActionStyle): ActionTilePalette {
    val colors = ComposeAppTheme.colors
    return when (style) {
        BalanceActionStyle.Gold -> ActionTilePalette(colors.jacob, null, 0.dp, ActionDarkOnGold)
        BalanceActionStyle.Dark -> ActionTilePalette(ActionObsidianBg, ActionObsidianBorder, 1.dp, ActionIvoryContent)
        BalanceActionStyle.AiBrand -> ActionTilePalette(colors.lawrence, colors.jacob.copy(alpha = 0.72f), 1.25.dp, colors.leah)
        BalanceActionStyle.Neutral -> ActionTilePalette(colors.lawrence, colors.abraham, 1.dp, colors.leah)
    }
}

@Composable
fun RowScope.BalanceActionButton(
    title: String,
    modifier: Modifier = Modifier,
    style: BalanceActionStyle = BalanceActionStyle.Neutral,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val palette = actionTilePalette(style)
    val shape = RoundedCornerShape(16.dp)
    val borderMod = palette.borderColor?.let { Modifier.border(palette.borderWidth, it, shape) } ?: Modifier

    Column(
        modifier = modifier
            .weight(1f)
            .height(68.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .background(palette.bgColor)
            .then(borderMod)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
    ) {
        if (style == BalanceActionStyle.AiBrand) {
            ZerekMark(modifier = Modifier.size(22.dp), cornerRadius = 6.dp)
        } else if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = palette.contentColor,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            text = title,
            style = ComposeAppTheme.typography.captionSB,
            color = palette.contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NoCoinsBlock(onAddClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        VSpacer(height = 88.dp)
        Icon(
            modifier = Modifier
                .padding(16.dp)
                .size(72.dp),
            painter = painterResource(R.drawable.wallet_in_24),
            contentDescription = null,
            tint = ComposeAppTheme.colors.grey
        )
        VSpacer(16.dp)
        subhead2_grey(
            modifier = Modifier.padding(horizontal = 64.dp),
            text = stringResource(R.string.Balance_NoCoinsAlert),
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
        VSpacer(height = 24.dp)
        HSButton(
            modifier = Modifier.testTag(TestTags.BALANCE_MANAGE_COINS),
            variant = ButtonVariant.Secondary,
            style = ButtonStyle.Transparent,
            size = ButtonSize.Small,
            title = stringResource(R.string.Button_Add),
            icon = painterResource(R.drawable.plus_24),
            onClick = onAddClick
        )
    }
}

// Lets the last row scroll clear of the floating Add button: the button's 32 dp and 24 dp
// on each side of it.
private val ListBottomPadding = 80.dp

// Shown once the list has left its top, and always when the list cannot
// scroll at all. The bottom content padding counts as scrollable content on
// purpose: a last row inside it would sit under the button. Before the first
// layout pass the list reports no scroll in either direction, so that pass is
// excluded to keep the button from flashing above a long list.
private fun LazyListState.showsAddButton(): Boolean =
    layoutInfo.totalItemsCount > 0 && (canScrollBackward || !canScrollForward)

@Composable
fun TotalBalanceRow(
    totalState: TotalUIState,
    onClickTitle: () -> Unit,
    onClickSubtitle: () -> Unit,
    balanceHidden: Boolean,
    loading: Boolean,
    networkAvailable: Boolean,
) {
    HSAmountText(
        modifier = Modifier.testTag(TestTags.BALANCE_TOTAL),
        title = if (balanceHidden) "* * *" else totalState.primaryAmountStr,
        subtitle = if (balanceHidden) "" else totalState.secondaryAmountStr,
        onClickTitle = onClickTitle,
        onClickSubtitle = onClickSubtitle,
        trailingContent = if (!networkAvailable) {
            {
                Icon(
                    modifier = Modifier.size(20.dp),
                    painter = painterResource(R.drawable.globe_error_24),
                    contentDescription = stringResource(R.string.Hud_Text_NoInternet),
                    tint = ComposeAppTheme.colors.lucian,
                )
            }
        } else if (loading) {
            {
                HSLoader(
                    modifier = Modifier.testTag(TestTags.BALANCE_SYNC_INDICATOR),
                    size = 20.dp,
                )
            }
        } else {
            null
        },
    )
}
