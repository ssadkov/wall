package io.horizontalsystems.walletkit.modules.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nearintents.NearIntentReceivePage
import io.horizontalsystems.walletkit.modules.nearintents.NearIntentSendPage
import io.horizontalsystems.walletkit.modules.receive.ReceiveChooseCoinPage
import io.horizontalsystems.walletkit.ui.compose.components.FormsInput
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.ui.compose.components.headline2_leah
import io.horizontalsystems.walletkit.ui.compose.components.subhead2_grey
import io.horizontalsystems.walletkit.ui.compose.components.subhead2_leah
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold

private enum class RiskLevel {
    SAFE,
    WARNING,
    DANGER,
}

private data class AddressAnalysisResult(
    val address: String,
    val chainLabel: String,
    val privacyNote: String,
    val riskLevel: RiskLevel,
    val matchedContactName: String?,
)

@Composable
fun AiAssistantScreen(navigation: HSNavigation) {
    val kztRateState by App.kztRateManager.rateFlow.collectAsState()
    var addressInput by remember { mutableStateOf("") }
    var inputResetKey by remember { mutableIntStateOf(0) }
    var analysisResult by remember { mutableStateOf<AddressAnalysisResult?>(null) }

    HSScaffold(
        title = stringResource(R.string.Ai_Screen_Title),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ComposeAppTheme.colors.tyler)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                subhead2_grey(text = stringResource(R.string.Ai_Subtitle))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(ComposeAppTheme.colors.lawrence)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        modifier = Modifier.size(16.dp),
                        painter = painterResource(R.drawable.polistar_24),
                        contentDescription = null,
                        tint = ComposeAppTheme.colors.jacob,
                    )
                    Text(
                        text = App.kztRateManager.formatRateCaption() +
                            (kztRateState.updatedAt?.let { " ($it)" } ?: ""),
                        style = ComposeAppTheme.typography.caption,
                        color = ComposeAppTheme.colors.leah,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ComposeAppTheme.colors.lawrence)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                headline2_leah(text = stringResource(R.string.Ai_AddressCheck_Title))

                key(inputResetKey) {
                    FormsInput(
                        hint = stringResource(R.string.Ai_AddressCheck_Hint),
                        pasteEnabled = true,
                        qrScannerEnabled = true,
                        singleLine = false,
                    ) { value ->
                        addressInput = value
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    HSButton(
                        modifier = Modifier.weight(1f),
                        variant = ButtonVariant.Primary,
                        size = ButtonSize.Medium,
                        title = stringResource(R.string.Ai_AddressCheck_Button),
                        enabled = addressInput.isNotBlank(),
                        onClick = {
                            analysisResult = analyzeAddress(addressInput)
                        },
                    )
                    HSButton(
                        variant = ButtonVariant.Secondary,
                        size = ButtonSize.Medium,
                        title = stringResource(R.string.Ai_AddressCheck_Clear),
                        enabled = addressInput.isNotBlank() || analysisResult != null,
                        onClick = {
                            addressInput = ""
                            analysisResult = null
                            inputResetKey++
                        },
                    )
                }

                analysisResult?.let { result ->
                    val accentColor = when (result.riskLevel) {
                        RiskLevel.SAFE -> ComposeAppTheme.colors.remus
                        RiskLevel.WARNING -> ComposeAppTheme.colors.jacob
                        RiskLevel.DANGER -> ComposeAppTheme.colors.lucian
                    }
                    val cardBg = when (result.riskLevel) {
                        RiskLevel.SAFE -> ComposeAppTheme.colors.green20
                        RiskLevel.WARNING -> ComposeAppTheme.colors.yellow20
                        RiskLevel.DANGER -> ComposeAppTheme.colors.red20
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, accentColor, RoundedCornerShape(12.dp))
                            .background(cardBg)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = result.chainLabel,
                            style = ComposeAppTheme.typography.subheadSB,
                            color = accentColor,
                        )
                        subhead2_leah(text = result.privacyNote)
                        val contactLine = if (result.matchedContactName != null) {
                            "Saved contact: ${result.matchedContactName}"
                        } else {
                            "Unfamiliar address — not found in your local contacts"
                        }
                        Text(
                            text = contactLine,
                            style = ComposeAppTheme.typography.caption,
                            color = if (result.matchedContactName != null) {
                                ComposeAppTheme.colors.remus
                            } else {
                                ComposeAppTheme.colors.grey
                            },
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ComposeAppTheme.colors.lawrence)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        modifier = Modifier.size(20.dp),
                        painter = painterResource(R.drawable.shield_24),
                        contentDescription = null,
                        tint = ComposeAppTheme.colors.remus,
                    )
                    headline2_leah(text = stringResource(R.string.Ai_Credits_Title))
                }
                subhead2_grey(text = stringResource(R.string.Ai_Credits_Description))
                HSButton(
                    modifier = Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Primary,
                    size = ButtonSize.Medium,
                    title = stringResource(R.string.NearIntents_EntryTitle),
                    icon = painterResource(R.drawable.arrow_m_up_24),
                    onClick = {
                        navigation.slideFromRight(NearIntentSendPage)
                    },
                )
                HSButton(
                    modifier = Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Secondary,
                    size = ButtonSize.Medium,
                    title = stringResource(R.string.NearIntents_ReceiveEntryTitle),
                    icon = painterResource(R.drawable.arrow_m_down_24),
                    onClick = {
                        navigation.slideFromRight(NearIntentReceivePage)
                    },
                )
                HSButton(
                    modifier = Modifier.fillMaxWidth(),
                    variant = ButtonVariant.Secondary,
                    size = ButtonSize.Medium,
                    title = stringResource(R.string.Balance_Receive),
                    icon = painterResource(R.drawable.arrow_m_down_24),
                    onClick = {
                        navigation.slideFromRight(ReceiveChooseCoinPage)
                    },
                )
            }

            VSpacer(height = 16.dp)
        }
    }
}

private fun analyzeAddress(raw: String): AddressAnalysisResult {
    val trimmed = raw.trim()
    val lower = trimmed.lowercase()

    val contactName = try {
        App.contactsRepository
            .getContactsFiltered(addressQuery = trimmed)
            .firstOrNull()
            ?.name
    } catch (_: Throwable) {
        null
    }

    val base58Pattern = Regex("^[1-9A-HJ-NP-Za-km-z]+$")
    val evmPattern = Regex("^0x[0-9a-fA-F]{40}$")
    val nearNamedPattern = Regex("^[a-z0-9._-]{2,64}\\.(near|tg)$")
    val nearImplicitPattern = Regex("^[0-9a-fA-F]{64}$")
    val btcBech32Pattern = Regex("^(bc1|tb1)[qpzry9x8gf2tvdw0s3jn54khce6mua7l]{25,87}$")

    return when {
        (lower.startsWith("u1") || lower.startsWith("utest1")) && trimmed.length >= 50 -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "Zcash Shielded (Unified)",
            privacyNote = "Shielded address: sender, receiver and amount stay private. By design it has no public on-chain history to inspect.",
            riskLevel = RiskLevel.SAFE,
            matchedContactName = contactName,
        )

        lower.startsWith("zs1") && trimmed.length >= 50 -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "Zcash Shielded (Sapling)",
            privacyNote = "Legacy Sapling shielded address. Many wallets no longer send to Sapling — ask the recipient for a Unified (u1...) address.",
            riskLevel = RiskLevel.WARNING,
            matchedContactName = contactName,
        )

        (trimmed.startsWith("t1") || trimmed.startsWith("t3")) && trimmed.length in 33..36 && base58Pattern.matches(trimmed) -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "Zcash Transparent (Public)",
            privacyNote = "Privacy warning: transparent ZEC addresses expose balances and transfers on public explorers. Prefer a Unified (u1...) address.",
            riskLevel = RiskLevel.WARNING,
            matchedContactName = contactName,
        )

        evmPattern.matches(trimmed) -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "EVM Address (Ethereum / Arbitrum / Base / Polygon / BSC)",
            privacyNote = "Format works across multiple EVM networks. Confirm the exact destination chain with the recipient before sending; public explorer history can be checked.",
            riskLevel = RiskLevel.WARNING,
            matchedContactName = contactName,
        )

        btcBech32Pattern.matches(lower) -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "Bitcoin Address (SegWit / Taproot)",
            privacyNote = "Public UTXO ledger: amounts and address links are visible on Bitcoin explorers.",
            riskLevel = RiskLevel.WARNING,
            matchedContactName = contactName,
        )

        (trimmed.startsWith("1") || trimmed.startsWith("3")) && trimmed.length in 26..35 && base58Pattern.matches(trimmed) -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "Bitcoin Legacy Address",
            privacyNote = "Public UTXO ledger: transfers and balances are visible on public explorers.",
            riskLevel = RiskLevel.WARNING,
            matchedContactName = contactName,
        )

        trimmed.length in 32..44 && base58Pattern.matches(trimmed) -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "Solana Address",
            privacyNote = "Public Solana ledger. You can pay this address privately from Shielded ZEC via NEAR Intents so your own Solana wallet stays unlinked.",
            riskLevel = RiskLevel.WARNING,
            matchedContactName = contactName,
        )

        nearNamedPattern.matches(lower) || nearImplicitPattern.matches(trimmed) -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "NEAR Account",
            privacyNote = "Public NEAR ledger account. Compatible with NEAR Intents and Private AI credit top-ups.",
            riskLevel = RiskLevel.WARNING,
            matchedContactName = contactName,
        )

        else -> AddressAnalysisResult(
            address = trimmed,
            chainLabel = "Unknown Address Format",
            privacyNote = "Could not match this string to Zcash, EVM, Solana, NEAR or Bitcoin. Double-check before sending any funds.",
            riskLevel = RiskLevel.DANGER,
            matchedContactName = contactName,
        )
    }
}
