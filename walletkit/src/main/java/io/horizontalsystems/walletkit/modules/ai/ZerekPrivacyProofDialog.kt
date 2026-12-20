package io.horizontalsystems.walletkit.modules.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import io.horizontalsystems.designkit.R as DesignR
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.exposeTestTags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.IOException

@Composable
internal fun ZerekPrivacyProofDialog(
    initialReports: Int,
    onReverify: (suspend () -> Int)?,
    onDismiss: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    val scope = rememberCoroutineScope()
    var reports by remember(initialReports) { mutableIntStateOf(initialReports.coerceAtLeast(1)) }
    var checking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val errorFallback = stringResource(R.string.Ai_PrivacyProof_Error)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .exposeTestTags()
                .testTag(TestTags.AI_PRIVACY_DIALOG),
            shape = RoundedCornerShape(22.dp),
            color = colors.lawrence,
            border = BorderStroke(1.dp, colors.remus.copy(alpha = 0.55f)),
            shadowElevation = 12.dp,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PrivacyProofHeader()
                PrivacyProofChecklist(reports = reports, checking = checking)
                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = ComposeAppTheme.typography.caption,
                        color = colors.lucian,
                    )
                }
                PrivacyProofActions(
                    checking = checking,
                    canReverify = onReverify != null,
                    onReverifyClick = {
                        if (checking || onReverify == null) return@PrivacyProofActions
                        checking = true
                        errorMessage = null
                        scope.launch {
                            try {
                                reports = onReverify().coerceAtLeast(1)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: NearAiFailure) {
                                errorMessage = errorFallback
                            } catch (_: IOException) {
                                errorMessage = errorFallback
                            } finally {
                                checking = false
                            }
                        }
                    },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

@Composable
private fun PrivacyProofHeader() {
    val colors = ComposeAppTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            painter = painterResource(DesignR.drawable.shield_check_filled_24),
            contentDescription = null,
            tint = colors.remus,
            modifier = Modifier.size(26.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.Ai_PrivacyProof_Title),
                style = ComposeAppTheme.typography.headline2,
                color = colors.leah,
            )
            Text(
                text = stringResource(R.string.Ai_PrivacyProof_Subtitle),
                style = ComposeAppTheme.typography.caption,
                color = colors.grey,
            )
        }
    }
}

@Composable
private fun PrivacyProofChecklist(reports: Int, checking: Boolean) {
    val colors = ComposeAppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.tyler)
            .border(1.dp, colors.abraham, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PrivacyProofStep(
            title = stringResource(R.string.Ai_PrivacyProof_Step1_Title),
            detail = if (checking) {
                stringResource(R.string.Ai_PrivacyProof_Checking)
            } else {
                stringResource(R.string.Ai_PrivacyProof_Step1_Detail, reports)
            },
            active = checking,
        )
        PrivacyProofStep(
            title = stringResource(R.string.Ai_PrivacyProof_Step2_Title),
            detail = stringResource(R.string.Ai_PrivacyProof_Step2_Detail),
            active = false,
        )
        PrivacyProofStep(
            title = stringResource(R.string.Ai_PrivacyProof_Step3_Title),
            detail = stringResource(R.string.Ai_PrivacyProof_Step3_Detail),
            active = false,
        )
        PrivacyProofStep(
            title = stringResource(R.string.Ai_PrivacyProof_Step4_Title),
            detail = stringResource(R.string.Ai_PrivacyProof_Step4_Detail),
            active = false,
        )
    }
}

@Composable
private fun PrivacyProofStep(title: String, detail: String, active: Boolean) {
    val colors = ComposeAppTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (active) {
            CircularProgressIndicator(
                modifier = Modifier.padding(top = 2.dp).size(14.dp),
                strokeWidth = 2.dp,
                color = colors.jacob,
            )
        } else {
            Text(
                text = "✓",
                style = ComposeAppTheme.typography.subheadSB,
                color = colors.remus,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = ComposeAppTheme.typography.captionSB,
                color = if (active) colors.jacob else colors.remus,
            )
            Text(
                text = detail,
                style = ComposeAppTheme.typography.caption,
                color = colors.grey,
            )
        }
    }
}

@Composable
private fun PrivacyProofActions(
    checking: Boolean,
    canReverify: Boolean,
    onReverifyClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (canReverify) {
            HSButton(
                modifier = Modifier.weight(1f).testTag(TestTags.AI_PRIVACY_REVERIFY),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                title = stringResource(R.string.Ai_PrivacyProof_Reverify),
                enabled = !checking,
                onClick = onReverifyClick,
            )
        }
        HSButton(
            modifier = Modifier.weight(1f).testTag(TestTags.AI_PRIVACY_CLOSE),
            variant = ButtonVariant.Primary,
            size = ButtonSize.Small,
            title = stringResource(R.string.Button_Close),
            onClick = onDismiss,
        )
    }
}
