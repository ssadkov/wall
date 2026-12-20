package io.horizontalsystems.walletkit.modules.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.marketkit.models.BlockchainType
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.chain.ChainRegistry
import io.horizontalsystems.walletkit.entities.AddressUri
import io.horizontalsystems.walletkit.entities.Wallet
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nearintents.NearIntentReceivePage
import io.horizontalsystems.walletkit.modules.nearintents.NearIntentReceivePrefill
import io.horizontalsystems.walletkit.modules.nearintents.NearIntentSendPage
import io.horizontalsystems.walletkit.modules.nearintents.NearIntentSendPrefill
import io.horizontalsystems.walletkit.modules.receive.ReceiveChooseCoinPage
import io.horizontalsystems.walletkit.modules.receive.ReceivePage
import io.horizontalsystems.walletkit.modules.send.v2.SendRecipientPage
import io.horizontalsystems.walletkit.modules.sendtokenselect.SendTokenSelectPage
import io.horizontalsystems.walletkit.uiv3.TestTags
import java.util.Locale

@Composable
internal fun ZerekActionCardView(
    card: ZerekActionCard,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ComposeAppTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val meta = actionVisualMeta(card.type)
    val preview = formatActionPreview(card)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.tyler)
            .border(1.dp, colors.abraham, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActionCardHeader(
            iconRes = meta.iconRes,
            title = card.title ?: stringResource(meta.defaultTitleRes),
            subtitle = card.note ?: preview,
        )
        if (preview != null && card.note != null) {
            Text(
                text = preview,
                style = ComposeAppTheme.typography.microSB,
                color = colors.jacob,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val buttonLabel = if (!card.tokenSymbol.isNullOrBlank()) {
            "${stringResource(meta.buttonRes)} (${card.tokenSymbol.uppercase(Locale.US)})"
        } else {
            stringResource(meta.buttonRes)
        }
        HSButton(
            modifier = Modifier.fillMaxWidth().testTag(meta.testTag),
            variant = ButtonVariant.Primary,
            size = ButtonSize.Small,
            title = buttonLabel,
            onClick = onOpen,
        )
    }
}

@Composable
private fun ActionCardHeader(
    iconRes: Int,
    title: String,
    subtitle: String?,
) {
    val colors = ComposeAppTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.jacob.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = colors.jacob,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = ComposeAppTheme.typography.subheadSB,
                color = colors.leah,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = ComposeAppTheme.typography.caption,
                    color = colors.andy,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

internal fun openWalletAction(navigation: HSNavigation, card: ZerekActionCard) {
    when (card.type) {
        ZerekActionType.SEND -> openSendAction(navigation, card)
        ZerekActionType.RECEIVE -> openReceiveAction(navigation, card)
        ZerekActionType.PAY_OTHER_CHAIN -> {
            NearIntentSendPrefill.set(
                address = card.address,
                tokenSymbol = card.tokenSymbol,
                amount = card.amount,
            )
            navigation.slideFromRight(NearIntentSendPage)
        }
        ZerekActionType.RECEIVE_AS_ZEC -> {
            NearIntentReceivePrefill.set(
                networkHint = card.network,
                tokenSymbol = card.tokenSymbol,
                amount = card.amount,
                textHint = listOfNotNull(card.title, card.note).joinToString(" "),
            )
            navigation.slideFromRight(NearIntentReceivePage)
        }
    }
}

private fun openSendAction(navigation: HSNavigation, card: ZerekActionCard) {
    val inferredChains = inferBlockchainTypesFromAddress(card.address)
    val wallet = findActiveWalletForSend(card.tokenSymbol, inferredChains)
    if (wallet != null) {
        navigation.slideFromRight(
            SendRecipientPage(
                wallet = wallet,
                address = card.address,
                amount = card.amount?.toBigDecimalOrNull(),
            )
        )
        return
    }
    val input = card.address?.let { addr ->
        val amount = card.amount?.toBigDecimalOrNull()?.let { AddressUri.Amount.Decimals(it) }
        SendTokenSelectPage.Input(
            blockchainTypes = inferredChains,
            tokenTypes = null,
            address = addr,
            amount = amount,
            memo = null,
        )
    }
    navigation.slideFromRight(SendTokenSelectPage(input))
}

private fun openReceiveAction(navigation: HSNavigation, card: ZerekActionCard) {
    val wallet = findActiveWalletForSymbol(card.tokenSymbol)
    if (wallet != null) {
        val chainPage = ChainRegistry[wallet.token.blockchainType]?.receivePage(wallet)
        navigation.slideFromRight(chainPage ?: ReceivePage(ReceivePage.Input(wallet)))
    } else {
        navigation.slideFromRight(ReceiveChooseCoinPage)
    }
}

private fun findActiveWalletForSend(symbol: String?, chains: List<BlockchainType>?): Wallet? {
    val wallets = activeWalletsOrEmpty()
    val normalized = symbol?.trim()?.takeIf { it.isNotEmpty() }
    return when {
        normalized != null && chains != null ->
            wallets.firstOrNull {
                it.coin.code.equals(normalized, ignoreCase = true) && it.token.blockchainType in chains
            } ?: wallets.firstOrNull { it.coin.code.equals(normalized, ignoreCase = true) }
        normalized != null ->
            wallets.firstOrNull { it.coin.code.equals(normalized, ignoreCase = true) }
        chains?.size == 1 ->
            wallets.firstOrNull { it.token.blockchainType == chains.first() }
        else -> null
    }
}

internal fun inferBlockchainTypesFromAddress(address: String?): List<BlockchainType>? {
    val trimmed = address?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return when {
        trimmed.startsWith("0x", ignoreCase = true) && trimmed.length == 42 -> listOf(
            BlockchainType.Ethereum,
            BlockchainType.Base,
            BlockchainType.ArbitrumOne,
            BlockchainType.Optimism,
            BlockchainType.Polygon,
            BlockchainType.BinanceSmartChain,
        )
        trimmed.startsWith("u1") || trimmed.startsWith("zs1") || trimmed.startsWith("t1") ->
            listOf(BlockchainType.Zcash)
        trimmed.startsWith("bc1") || trimmed.startsWith("1") || trimmed.startsWith("3") ->
            if (trimmed.length in 26..62) listOf(BlockchainType.Bitcoin) else null
        isValidSolanaAddress(trimmed) -> listOf(BlockchainType.Solana)
        else -> null
    }
}

private fun findActiveWalletForSymbol(symbol: String?): Wallet? {
    val normalized = symbol?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return activeWalletsOrEmpty().firstOrNull {
        it.coin.code.equals(normalized, ignoreCase = true)
    }
}

private fun activeWalletsOrEmpty(): List<Wallet> = try {
    App.walletManager.activeWallets
} catch (_: IllegalStateException) {
    emptyList()
}

private data class ActionVisualMeta(
    val iconRes: Int,
    val defaultTitleRes: Int,
    val buttonRes: Int,
    val testTag: String,
)

private fun actionVisualMeta(type: ZerekActionType): ActionVisualMeta = when (type) {
    ZerekActionType.SEND -> ActionVisualMeta(
        iconRes = R.drawable.arrow_m_up_24,
        defaultTitleRes = R.string.Ai_Chat_ActionSendTitle,
        buttonRes = R.string.Ai_Chat_ActionSendButton,
        testTag = TestTags.AI_ASSISTANT_ACTION_SEND,
    )
    ZerekActionType.RECEIVE -> ActionVisualMeta(
        iconRes = R.drawable.arrow_m_down_24,
        defaultTitleRes = R.string.Ai_Chat_ActionReceiveTitle,
        buttonRes = R.string.Ai_Chat_ActionReceiveButton,
        testTag = TestTags.AI_ASSISTANT_ACTION_RECEIVE,
    )
    ZerekActionType.PAY_OTHER_CHAIN -> ActionVisualMeta(
        iconRes = R.drawable.shield_24,
        defaultTitleRes = R.string.Ai_Chat_PayOtherChain,
        buttonRes = R.string.Ai_Chat_PayOtherChain,
        testTag = TestTags.AI_ASSISTANT_ACTION_PAY_OTHER_CHAIN,
    )
    ZerekActionType.RECEIVE_AS_ZEC -> ActionVisualMeta(
        iconRes = R.drawable.shield_24,
        defaultTitleRes = R.string.Ai_Chat_ReceiveAsZec,
        buttonRes = R.string.Ai_Chat_ReceiveAsZec,
        testTag = TestTags.AI_ASSISTANT_ACTION_RECEIVE_AS_ZEC,
    )
}
