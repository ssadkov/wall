package io.horizontalsystems.walletkit.modules.receive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.stats.StatEvent
import io.horizontalsystems.walletkit.core.stats.StatPage
import io.horizontalsystems.walletkit.core.stats.stat
import io.horizontalsystems.walletkit.entities.Wallet
import io.horizontalsystems.walletkit.helpers.HudHelper
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nav3.HSPage
import io.horizontalsystems.walletkit.modules.nearintents.NearIntentReceivePage
import io.horizontalsystems.walletkit.modules.receive.ui.AddressFormatSelectScreen
import io.horizontalsystems.walletkit.modules.receive.ui.NetworkSelectScreen
import io.horizontalsystems.walletkit.modules.receive.ui.ReceiveTokenSelectScreen
import io.horizontalsystems.walletkit.modules.receive.viewmodels.BchAddressTypeSelectViewModel
import io.horizontalsystems.walletkit.modules.receive.viewmodels.DerivationSelectViewModel
import io.horizontalsystems.walletkit.modules.receive.viewmodels.ReceiveSharedViewModel
import kotlinx.serialization.Serializable

@Serializable
data object ReceiveChooseCoinPage : HSPage() {
    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = viewModel<ReceiveSharedViewModel>()
        val activeAccount = App.accountManager.activeAccount
        if (activeAccount == null) {
            CloseWithMessage(navigation)
            return
        }
        ReceiveTokenSelectScreen(
            activeAccount = activeAccount,
            onMultipleAddressesClick = { coinUid ->
                viewModel.coinUid = coinUid
                navigation.add(BchAddressFormatPage)
            },
            onMultipleDerivationsClick = { coinUid ->
                viewModel.coinUid = coinUid
                navigation.add(DerivationSelectPage)
            },
            onMultipleBlockchainsClick = { coinUid ->
                viewModel.coinUid = coinUid
                navigation.add(NetworkSelectPage)
            },
            onChainPageClick = { page ->
                navigation.slideFromRight(page)
            },
            onCoinClick = { wallet ->
                onSelectWallet(wallet, navigation)
            },
            onBackPress = { navigation.removeLastOrNull() },
            navigation = navigation,
            header = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ComposeAppTheme.colors.tyler)
                        .border(1.dp, ComposeAppTheme.colors.remus, RoundedCornerShape(16.dp))
                        .clickable {
                            navigation.slideFromRight(NearIntentReceivePage)
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        modifier = Modifier.size(24.dp),
                        painter = painterResource(R.drawable.shield_24),
                        contentDescription = null,
                        tint = ComposeAppTheme.colors.remus,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.NearIntents_ReceiveEntryTitle),
                            style = ComposeAppTheme.typography.subheadSB,
                            color = ComposeAppTheme.colors.leah,
                        )
                        Text(
                            text = stringResource(R.string.NearIntents_ReceiveEntrySubtitle),
                            style = ComposeAppTheme.typography.caption,
                            color = ComposeAppTheme.colors.grey,
                        )
                    }
                    Icon(
                        modifier = Modifier.size(20.dp),
                        painter = painterResource(R.drawable.arrow_m_right_24),
                        contentDescription = null,
                        tint = ComposeAppTheme.colors.grey,
                    )
                }
            },
        )
    }
}

@Serializable
data object BchAddressFormatPage : HSPage() {
    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = navigation.viewModelForScreen<ReceiveSharedViewModel>(ReceiveChooseCoinPage::class)
        val coinUid = viewModel.coinUid
        if (coinUid == null) {
            CloseWithMessage(navigation)
            return
        }
        val bchAddressViewModel = viewModel<BchAddressTypeSelectViewModel>(
            factory = BchAddressTypeSelectViewModel.Factory(coinUid)
        )
        AddressFormatSelectScreen(
            addressFormatItems = bchAddressViewModel.items,
            description = stringResource(R.string.Balance_Receive_AddressFormat_RecommendedAddressType),
            onSelect = { wallet ->
                onSelectWallet(wallet, navigation)
            },
            closeModule = { navigation.removeLastOrNull() },
            onBackPress = { navigation.removeLastOrNull() }
        )
    }
}

@Serializable
data object DerivationSelectPage : HSPage() {
    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = navigation.viewModelForScreen<ReceiveSharedViewModel>(ReceiveChooseCoinPage::class)
        val coinUid = viewModel.coinUid
        if (coinUid == null) {
            CloseWithMessage(navigation)
            return
        }
        val derivationViewModel = viewModel<DerivationSelectViewModel>(
            factory = DerivationSelectViewModel.Factory(coinUid)
        )
        AddressFormatSelectScreen(
            addressFormatItems = derivationViewModel.items,
            description = stringResource(R.string.Balance_Receive_AddressFormat_RecommendedDerivation),
            onSelect = { wallet ->
                onSelectWallet(wallet, navigation)
            },
            closeModule = { navigation.removeLastOrNull() },
            onBackPress = { navigation.removeLastOrNull() }
        )
    }
}

@Serializable
data object NetworkSelectPage : HSPage() {
    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = navigation.viewModelForScreen<ReceiveSharedViewModel>(ReceiveChooseCoinPage::class)
        val activeAccount = viewModel.activeAccount
        val fullCoin = viewModel.fullCoin()
        if (activeAccount == null || fullCoin == null) {
            CloseWithMessage(navigation)
            return
        }
        NetworkSelectScreen(
            navigation = navigation,
            activeAccount = activeAccount,
            fullCoin = fullCoin,
            closeModule = { navigation.removeLastOrNull() },
            onSelect = { wallet ->
                onSelectWallet(wallet, navigation)
            }
        )
    }
}

private fun onSelectWallet(
    wallet: Wallet,
    navigation: HSNavigation,
    isTransparentAddress: Boolean = false,
) {
    navigation.slideFromRight(
        ReceivePage(ReceivePage.Input(
            wallet,
            ReceiveChooseCoinPage::class,
            isTransparentAddress
        ))
    )

    stat(page = StatPage.ReceiveTokenList, event = StatEvent.OpenReceive(wallet.token))
}

@Composable
fun CloseWithMessage(navigation: HSNavigation) {
    val view = LocalView.current
    HudHelper.showErrorMessage(view, stringResource(id = R.string.Error_ParameterNotSet))
    navigation.removeLastOrNull()
}