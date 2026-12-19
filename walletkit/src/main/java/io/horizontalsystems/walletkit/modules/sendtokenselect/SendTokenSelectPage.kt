package io.horizontalsystems.walletkit.modules.sendtokenselect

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.entities.AddressUri
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nav3.HSPage
import io.horizontalsystems.walletkit.modules.nearintents.NearIntentSendPage
import io.horizontalsystems.walletkit.modules.send.v2.SendRecipientPage
import io.horizontalsystems.walletkit.modules.tokenselect.TokenSelectScreen
import io.horizontalsystems.walletkit.modules.tokenselect.TokenSelectViewModel
import io.horizontalsystems.marketkit.models.BlockchainType
import io.horizontalsystems.marketkit.models.TokenType
import kotlinx.serialization.Serializable

@Serializable
data class SendTokenSelectPage(val input: Input? = null) : HSPage() {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val blockchainTypes = input?.blockchainTypes
        val tokenTypes = input?.tokenTypes
        TokenSelectScreen(
            navigation = navigation,
            title = stringResource(R.string.Balance_Send),
            onClickItem = { item ->
                navigation.slideFromRight(
                    SendRecipientPage(
                        wallet = item.wallet,
                        address = input?.address,
                        // base-unit amounts (eip-681 `value`/`uint256`) can only be converted to
                        // a readable amount here, where the selected token's decimals are known
                        amount = input?.amount?.humanReadable(item.wallet.token.decimals),
                        memo = input?.memo,
                        sendEntryPointDestId = SendTokenSelectPage::class,
                    )
                )
            },
            viewModel = viewModel(factory = TokenSelectViewModel.FactoryForSend(blockchainTypes, tokenTypes)),
            header = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(ComposeAppTheme.colors.lawrence)
                        .border(1.dp, ComposeAppTheme.colors.remus, RoundedCornerShape(16.dp))
                        .clickable {
                            navigation.slideFromRight(NearIntentSendPage)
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
                            text = stringResource(R.string.NearIntents_EntryTitle),
                            style = ComposeAppTheme.typography.subheadSB,
                            color = ComposeAppTheme.colors.leah,
                        )
                        Text(
                            text = stringResource(R.string.NearIntents_EntrySubtitle),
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

    @Serializable
    data class Input(
        val blockchainTypes: List<BlockchainType>?,
        val tokenTypes: List<TokenType>?,
        val address: String,
        val amount: AddressUri.Amount?,
        val memo: String?
    )
}
