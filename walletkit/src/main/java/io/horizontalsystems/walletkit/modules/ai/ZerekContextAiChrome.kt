package io.horizontalsystems.walletkit.modules.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.R as DesignR
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.bottombars.bottomEdgeSpace

internal val ContextDarkOnGold = Color(0xFF101216)

@Composable
internal fun ContextDrawerHeader(
    badgeText: String,
    verified: Boolean,
    onBadgeClick: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggleExpand: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.lawrence)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { onDragStart() },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd,
                    onVerticalDrag = { _, dragAmount -> onDragDelta(dragAmount) },
                )
            }
            .padding(top = 8.dp, bottom = 10.dp, start = 14.dp, end = 12.dp),
    ) {
        DragHandlePill(onToggleExpand = onToggleExpand)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ZerekMark(modifier = Modifier.size(26.dp), cornerRadius = 6.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.Ai_Zerek_Title),
                        style = ComposeAppTheme.typography.headline2,
                        color = colors.leah,
                        maxLines = 1,
                    )
                    if (verified) PrivateModePill(onClick = onBadgeClick)
                }
                if (badgeText.isNotBlank()) {
                    Text(
                        text = badgeText,
                        style = ComposeAppTheme.typography.microSB,
                        color = colors.jacob,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            DrawerCloseButton(onClose = onClose)
        }
    }
}

@Composable
private fun DragHandlePill(onToggleExpand: () -> Unit) {
    val colors = ComposeAppTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onToggleExpand,
            )
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(colors.abraham),
        )
    }
}

@Composable
private fun PrivateModePill(onClick: () -> Unit) {
    val colors = ComposeAppTheme.colors
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(colors.remus.copy(alpha = 0.14f))
            .testTag(TestTags.AI_PRIVACY_BADGE)
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            painter = painterResource(DesignR.drawable.shield_check_filled_24),
            contentDescription = null,
            tint = colors.remus,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = stringResource(R.string.Ai_Chat_VerifiedBadge),
            style = ComposeAppTheme.typography.microSB,
            color = colors.remus,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun DrawerCloseButton(onClose: () -> Unit) {
    val colors = ComposeAppTheme.colors
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(colors.tyler)
            .border(1.dp, colors.abraham, CircleShape)
            .testTag(TestTags.AI_CONTEXT_CLOSE)
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.close_24),
            contentDescription = stringResource(R.string.Button_Close),
            tint = colors.grey,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
internal fun ContextComposerBar(
    value: String,
    busy: Boolean,
    useBottomEdgeSpace: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    val canSend = value.isNotBlank() && !busy
    val bottomMod = if (useBottomEdgeSpace) Modifier.bottomEdgeSpace() else Modifier
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.lawrence)
            .border(1.dp, colors.abraham, RoundedCornerShape(0.dp))
            .then(bottomMod)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ContextInputField(value, canSend, onValueChange, onSend, Modifier.weight(1f))
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(if (canSend) colors.jacob else colors.blade)
                .testTag(TestTags.AI_CONTEXT_SEND)
                .clickable(enabled = canSend, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.arrow_m_up_24),
                contentDescription = stringResource(R.string.Ai_Near_Send),
                tint = if (canSend) ContextDarkOnGold else colors.grey,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ContextInputField(
    value: String,
    canSend: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ComposeAppTheme.colors
    Box(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(19.dp))
            .background(colors.tyler)
            .border(1.dp, colors.abraham, RoundedCornerShape(19.dp))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (value.isEmpty()) {
            Text(
                text = stringResource(R.string.Ai_Context_FollowUpHint),
                style = ComposeAppTheme.typography.subheadR,
                color = colors.grey,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().testTag(TestTags.AI_CONTEXT_INPUT),
            textStyle = ComposeAppTheme.typography.subheadR.copy(color = colors.leah),
            cursorBrush = SolidColor(colors.jacob),
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (canSend) onSend() }),
        )
    }
}
