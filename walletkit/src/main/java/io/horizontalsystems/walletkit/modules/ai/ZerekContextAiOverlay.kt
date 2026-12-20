package io.horizontalsystems.walletkit.modules.ai

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.bottombars.bottomEdgeSpace

private val ContextFabObsidian = Color(0xFF14181F)
private val ContextFabIvory = Color(0xFFF6F4EE)

private const val FRACTION_COMPACT = 0.48f
private const val FRACTION_EXPANDED = 0.90f
private const val FRACTION_IME = 0.98f
private const val FRACTION_MIN_DRAG = 0.22f
private const val FRACTION_DISMISS_THRESHOLD = 0.30f
private const val FRACTION_EXPAND_THRESHOLD = 0.66f

@Composable
internal fun BoxScope.ZerekContextAiOverlay(
    screenContext: ZerekScreenContext,
    modifier: Modifier = Modifier,
    navigation: HSNavigation? = null,
    fabBottomPadding: Dp = 16.dp,
    useBottomEdgeSpace: Boolean = true,
) {
    val appContext = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val controller = remember(screenContext.screenKey) { ContextAiController(appContext, scope) }
    var isOpen by remember(screenContext.screenKey) { mutableStateOf(false) }

    DisposableEffect(controller) { onDispose { controller.close() } }
    LaunchedEffect(isOpen, screenContext.screenKey) {
        if (isOpen && !controller.hasExplained) controller.explainScreen(screenContext)
    }

    if (!isOpen) {
        val bottomEdgeMod = if (useBottomEdgeSpace) Modifier.bottomEdgeSpace() else Modifier
        ZerekFloatingAskAiPill(
            modifier = modifier
                .align(Alignment.BottomEnd)
                .then(bottomEdgeMod)
                .padding(end = 16.dp, bottom = fabBottomPadding),
            onClick = { isOpen = true },
        )
    }

    ZerekContextDrawerHost(
        isOpen = isOpen,
        screenContext = screenContext,
        controller = controller,
        navigation = navigation,
        useBottomEdgeSpace = useBottomEdgeSpace,
        onClose = { isOpen = false },
    )
}

@Composable
private fun ZerekContextDrawerHost(
    isOpen: Boolean,
    screenContext: ZerekScreenContext,
    controller: ContextAiController,
    navigation: HSNavigation?,
    useBottomEdgeSpace: Boolean,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current
    val imeOpen = WindowInsets.ime.getBottom(density) > 0
    var targetFraction by remember(screenContext.screenKey) { mutableFloatStateOf(FRACTION_COMPACT) }
    var dragging by remember { mutableStateOf(false) }
    val animatedFraction by animateFloatAsState(
        targetValue = if (imeOpen) FRACTION_IME else targetFraction,
        label = "drawerHeight",
    )
    val appliedFraction = if (dragging && !imeOpen) targetFraction else animatedFraction

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val maxHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        DrawerScrim(visible = isOpen, onClose = onClose)
        AnimatedVisibility(
            visible = isOpen,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it }),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(appliedFraction.coerceIn(FRACTION_MIN_DRAG, FRACTION_IME)),
        ) {
            ZerekContextMiniDrawer(
                screenContext = screenContext,
                controller = controller,
                navigation = navigation,
                useBottomEdgeSpace = useBottomEdgeSpace && !imeOpen,
                onDragStart = { dragging = true },
                onDragDelta = { delta ->
                    if (!imeOpen) {
                        targetFraction = (targetFraction - delta / maxHeightPx)
                            .coerceIn(FRACTION_MIN_DRAG, FRACTION_EXPANDED)
                    }
                },
                onDragEnd = {
                    dragging = false
                    targetFraction = resolveDrawerSnap(targetFraction, onClose)
                },
                onToggleExpand = {
                    targetFraction = if (targetFraction < FRACTION_EXPAND_THRESHOLD) FRACTION_EXPANDED else FRACTION_COMPACT
                },
                onClose = onClose,
            )
        }
    }
}

private fun resolveDrawerSnap(current: Float, onClose: () -> Unit): Float = when {
    current < FRACTION_DISMISS_THRESHOLD -> {
        onClose()
        FRACTION_COMPACT
    }
    current >= FRACTION_EXPAND_THRESHOLD -> FRACTION_EXPANDED
    else -> FRACTION_COMPACT
}

@Composable
private fun DrawerScrim(visible: Boolean, onClose: () -> Unit) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.28f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClose,
                ),
        )
    }
}

@Composable
private fun ZerekFloatingAskAiPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ComposeAppTheme.colors
    Surface(
        modifier = modifier.testTag(TestTags.AI_CONTEXT_FAB),
        shape = RoundedCornerShape(24.dp),
        color = ContextFabObsidian,
        border = BorderStroke(1.25.dp, colors.jacob),
        shadowElevation = 8.dp,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ZerekMark(modifier = Modifier.size(22.dp), cornerRadius = 6.dp)
            Text(
                text = stringResource(R.string.Balance_AskAi),
                style = ComposeAppTheme.typography.subheadSB,
                color = ContextFabIvory,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ZerekContextMiniDrawer(
    screenContext: ZerekScreenContext,
    controller: ContextAiController,
    navigation: HSNavigation?,
    useBottomEdgeSpace: Boolean,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onToggleExpand: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    var draft by remember { mutableStateOf("") }
    var showPrivacyProof by remember { mutableStateOf(false) }

    if (showPrivacyProof) {
        ZerekPrivacyProofDialog(
            initialReports = controller.verifiedReports,
            onReverify = { controller.reverifyTee() },
            onDismiss = { showPrivacyProof = false },
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize().testTag(TestTags.AI_CONTEXT_SHEET),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = colors.tyler,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, colors.jacob.copy(alpha = 0.55f)),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            ContextDrawerHeader(
                badgeText = screenContext.badgeText,
                verified = controller.verifiedReports > 0,
                onBadgeClick = { showPrivacyProof = true },
                onDragStart = onDragStart,
                onDragDelta = onDragDelta,
                onDragEnd = onDragEnd,
                onToggleExpand = onToggleExpand,
                onClose = onClose,
            )
            ContextMessagesList(
                controller = controller,
                navigation = navigation,
                onActionOpen = onClose,
                onRetry = { controller.explainScreen(screenContext, force = true) },
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
            ContextComposerBar(
                value = draft,
                busy = controller.busy,
                useBottomEdgeSpace = useBottomEdgeSpace,
                onValueChange = { draft = it },
                onSend = {
                    val toSend = draft
                    draft = ""
                    controller.askFollowUp(screenContext, toSend)
                },
            )
        }
    }
}

@Composable
private fun ContextMessagesList(
    controller: ContextAiController,
    navigation: HSNavigation?,
    onActionOpen: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(controller.visibleMessages.size, controller.busy) {
        val total = controller.visibleMessages.size + if (controller.busy) 1 else 0
        if (total > 0) listState.animateScrollToItem(total - 1)
    }
    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(controller.visibleMessages) { _, msg ->
            ContextMessageBubble(msg = msg, navigation = navigation, onActionOpen = onActionOpen)
        }
        if (controller.busy) {
            item(key = "thinking") { ContextThinkingRow(activeTool = controller.activeTool) }
        }
        controller.errorText?.let { err ->
            item(key = "error") { ContextErrorRow(message = err, onRetry = onRetry) }
        }
    }
}

@Composable
private fun ContextMessageBubble(
    msg: ContextChatMessage,
    navigation: HSNavigation?,
    onActionOpen: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    if (msg.isUser) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                text = msg.text,
                style = ComposeAppTheme.typography.subheadR,
                color = ContextDarkOnGold,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.jacob)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.lawrence)
                .border(1.dp, colors.abraham, RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = renderInlineBold(msg.text),
                style = ComposeAppTheme.typography.subheadR,
                color = colors.leah,
            )
            if (navigation != null) {
                msg.actionCards.forEach { card ->
                    ZerekActionCardView(
                        card = card,
                        onOpen = {
                            onActionOpen()
                            openWalletAction(navigation, card)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContextThinkingRow(activeTool: String?) {
    val colors = ComposeAppTheme.colors
    val label = when (activeTool) {
        TOOL_INSPECT_SOLANA_ADDRESS -> stringResource(R.string.Ai_Chat_CheckingSolana)
        TOOL_GET_MY_WALLET -> stringResource(R.string.Ai_Chat_CheckingWallet)
        else -> stringResource(R.string.Ai_Context_Explaining)
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.lawrence)
            .border(1.dp, colors.abraham, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), color = colors.jacob, strokeWidth = 2.dp)
        Text(text = label, style = ComposeAppTheme.typography.caption, color = colors.grey)
    }
}

@Composable
private fun ContextErrorRow(message: String, onRetry: () -> Unit) {
    val colors = ComposeAppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.lucian.copy(alpha = 0.12f))
            .border(1.dp, colors.lucian.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = message, style = ComposeAppTheme.typography.caption, color = colors.lucian, modifier = Modifier.weight(1f))
        Text(
            text = stringResource(R.string.Ai_Context_Retry),
            style = ComposeAppTheme.typography.captionSB,
            color = colors.jacob,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(colors.jacob.copy(alpha = 0.14f))
                .testTag(TestTags.AI_CONTEXT_RETRY)
                .clickable(onClick = onRetry)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
