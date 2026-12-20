package io.horizontalsystems.walletkit.modules.ai

import android.content.Context
import androidx.annotation.StringRes
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App

internal enum class RiskLevel {
    SAFE,
    WARNING,
    DANGER,
}

internal data class AddressAnalysisResult(
    val address: String,
    @param:StringRes val chainLabelRes: Int,
    @param:StringRes val privacyNoteRes: Int,
    val riskLevel: RiskLevel,
    val matchedContactName: String?,
)

private data class AddressFormatRule(
    @param:StringRes val chainLabelRes: Int,
    @param:StringRes val privacyNoteRes: Int,
    val riskLevel: RiskLevel,
    val matches: (trimmed: String, lower: String) -> Boolean,
)

private val Base58Pattern = Regex("^[1-9A-HJ-NP-Za-km-z]+$")
private val EvmPattern = Regex("^0x[0-9a-fA-F]{40}$")
private val NearNamedPattern = Regex("^[a-z0-9._-]{2,64}\\.(near|tg)$")
private val SolDomainPattern = Regex("^[a-z0-9][a-z0-9-]{0,62}\\.sol$")
private val NearImplicitPattern = Regex("^[0-9a-fA-F]{64}$")
private val BtcBech32Pattern = Regex("^(bc1|tb1)[qpzry9x8gf2tvdw0s3jn54khce6mua7l]{25,87}$")
private val TokenSeparators = Regex("[\\s,;:()<>\"']+")

private val AddressFormatRules = listOf(
    AddressFormatRule(
        chainLabelRes = R.string.Ai_AddressCheck_ZcashUnified_Label,
        privacyNoteRes = R.string.Ai_AddressCheck_ZcashUnified_Note,
        riskLevel = RiskLevel.SAFE,
        matches = { trimmed, lower -> (lower.startsWith("u1") || lower.startsWith("utest1")) && trimmed.length >= 50 },
    ),
    AddressFormatRule(
        chainLabelRes = R.string.Ai_AddressCheck_ZcashSapling_Label,
        privacyNoteRes = R.string.Ai_AddressCheck_ZcashSapling_Note,
        riskLevel = RiskLevel.WARNING,
        matches = { trimmed, lower -> lower.startsWith("zs1") && trimmed.length >= 50 },
    ),
    AddressFormatRule(
        chainLabelRes = R.string.Ai_AddressCheck_ZcashTransparent_Label,
        privacyNoteRes = R.string.Ai_AddressCheck_ZcashTransparent_Note,
        riskLevel = RiskLevel.WARNING,
        matches = { trimmed, _ ->
            (trimmed.startsWith("t1") || trimmed.startsWith("t3")) && trimmed.length in 33..36 && Base58Pattern.matches(trimmed)
        },
    ),
    AddressFormatRule(
        chainLabelRes = R.string.Ai_AddressCheck_Evm_Label,
        privacyNoteRes = R.string.Ai_AddressCheck_Evm_Note,
        riskLevel = RiskLevel.WARNING,
        matches = { trimmed, _ -> EvmPattern.matches(trimmed) },
    ),
    AddressFormatRule(
        chainLabelRes = R.string.Ai_AddressCheck_BtcBech32_Label,
        privacyNoteRes = R.string.Ai_AddressCheck_BtcBech32_Note,
        riskLevel = RiskLevel.WARNING,
        matches = { _, lower -> BtcBech32Pattern.matches(lower) },
    ),
    AddressFormatRule(
        chainLabelRes = R.string.Ai_AddressCheck_BtcLegacy_Label,
        privacyNoteRes = R.string.Ai_AddressCheck_BtcLegacy_Note,
        riskLevel = RiskLevel.WARNING,
        matches = { trimmed, _ ->
            (trimmed.startsWith("1") || trimmed.startsWith("3")) && trimmed.length in 26..35 && Base58Pattern.matches(trimmed)
        },
    ),
    AddressFormatRule(
        chainLabelRes = R.string.Ai_AddressCheck_Solana_Label,
        privacyNoteRes = R.string.Ai_AddressCheck_Solana_Note,
        riskLevel = RiskLevel.WARNING,
        matches = { trimmed, lower ->
            (trimmed.length in 32..44 && Base58Pattern.matches(trimmed)) || SolDomainPattern.matches(lower)
        },
    ),
    AddressFormatRule(
        chainLabelRes = R.string.Ai_AddressCheck_Near_Label,
        privacyNoteRes = R.string.Ai_AddressCheck_Near_Note,
        riskLevel = RiskLevel.WARNING,
        matches = { trimmed, lower -> NearNamedPattern.matches(lower) || NearImplicitPattern.matches(trimmed) },
    ),
)

internal fun detectAddressInText(raw: String): AddressAnalysisResult? {
    val candidates = raw.trim().split(TokenSeparators).map { stripUriPrefix(it) }.filter { it.length >= 5 }
    for (candidate in candidates) {
        val lower = candidate.lowercase()
        val matched = AddressFormatRules.firstOrNull { it.matches(candidate, lower) }
        if (matched != null) {
            return AddressAnalysisResult(
                address = candidate,
                chainLabelRes = matched.chainLabelRes,
                privacyNoteRes = matched.privacyNoteRes,
                riskLevel = matched.riskLevel,
                matchedContactName = findContactName(candidate),
            )
        }
    }
    return null
}

internal fun formatLocalContext(context: Context, result: AddressAnalysisResult): String {
    val label = context.getString(result.chainLabelRes)
    val contact = if (result.matchedContactName != null) {
        context.getString(R.string.Ai_AddressCheck_ContactSaved, result.matchedContactName)
    } else {
        context.getString(R.string.Ai_AddressCheck_ContactUnknown)
    }
    return "Local offline check: $label; $contact"
}

private fun stripUriPrefix(token: String): String {
    val withoutScheme = token.substringAfter(':', token)
    return withoutScheme.substringBefore('?')
}

private fun findContactName(address: String): String? = try {
    App.contactsRepository
        .getContactsFiltered(addressQuery = address)
        .firstOrNull()
        ?.name
} catch (_: Throwable) {
    null
}
