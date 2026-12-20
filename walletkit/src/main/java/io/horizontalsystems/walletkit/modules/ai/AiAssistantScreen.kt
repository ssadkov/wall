package io.horizontalsystems.walletkit.modules.ai

import android.app.Activity
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.components.HSLoader
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.utils.ModuleField
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.qrscanner.QRScannerActivity
import io.horizontalsystems.walletkit.ui.compose.TranslatableString
import io.horizontalsystems.walletkit.ui.compose.components.MenuItem
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold

@Composable
fun AiAssistantScreen(navigation: HSNavigation, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val state = remember { ZerekChatStore.state }
    val rate by App.kztRateManager.rateFlow.collectAsState()
    val client = rememberNearAiClient(context)

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.attachImageFromUri(state, context, uri)
    }
    val qrScanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanned = result.data?.getStringExtra(ModuleField.SCAN_ADDRESS).orEmpty().trim()
            if (scanned.isNotEmpty()) state.setPromptText(scanned)
        }
    }

    val openPhotoPicker = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val openQrScanner = { qrScanner.launch(QRScannerActivity.getScanQrIntent(context)) }
    val sendPrompt: (String?) -> Unit = { overrideText ->
        focusManager.clearFocus()
        client?.let { near -> scope.runZerekRequest(state, context) { state.send(near, context, overrideText) } }
    }
    val rateCaption = App.kztRateManager.formatRateCaption() + (rate.updatedAt?.let { " ($it)" } ?: "")

    var showPrivacyProof by remember { mutableStateOf(false) }

    if (showPrivacyProof) {
        ZerekPrivacyProofDialog(
            initialReports = state.modelReports,
            onReverify = client?.let { activeClient ->
                { activeClient.verify().also { state.modelReports = it } }
            },
            onDismiss = { showPrivacyProof = false },
        )
    }

    HSScaffold(
        title = stringResource(R.string.Ai_Zerek_Title),
        leadingIcon = { ZerekMark(Modifier.size(34.dp)) },
        menuItems = if (state.conversation.turns.isEmpty()) emptyList() else listOf(
            MenuItem(
                title = TranslatableString.ResString(R.string.Ai_Near_NewChat),
                icon = R.drawable.reset_24,
                enabled = !state.busy,
                showLabel = true,
                testTag = TestTags.AI_ASSISTANT_NEW_CHAT,
                onClick = state::clearConversation,
            ),
        ),
    ) {
        ZerekChatBody(
            modifier = modifier,
            state = state,
            clientAvailable = client != null,
            rateCaption = rateCaption,
            onVerify = { showPrivacyProof = true },
            onPickImage = openPhotoPicker,
            onScanQr = openQrScanner,
            onSend = sendPrompt,
            onOpenAction = { card -> openWalletAction(navigation, card) },
        )
    }
}

@Composable
private fun rememberNearAiClient(context: Context): NearAiChatClient? {
    var client by remember { mutableStateOf<NearAiChatClient?>(null) }
    DisposableEffect(context) {
        val mountedClient = NearAiChatClient(context)
        client = mountedClient
        onDispose { mountedClient.close() }
    }
    return client
}

@Composable
private fun ZerekChatBody(
    state: ZerekChatState,
    clientAvailable: Boolean,
    rateCaption: String,
    onVerify: () -> Unit,
    onPickImage: () -> Unit,
    onScanQr: () -> Unit,
    onSend: (String?) -> Unit,
    onOpenAction: (ZerekActionCard) -> Unit,
    modifier: Modifier = Modifier,
) {
    val quickTransferPrompt = stringResource(R.string.Ai_Chat_QuickTransferPrompt)
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ComposeAppTheme.colors.tyler),
    ) {
        ZerekPrivacyStrip(
            modelReports = state.modelReports,
            busy = state.busy,
            rateCaption = rateCaption,
            onVerify = onVerify,
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (state.conversation.turns.isEmpty() && !state.busy) {
                ZerekEmptyState(
                    onPickImage = onPickImage,
                    onScanQr = onScanQr,
                    onExplainTransfer = { onSend(quickTransferPrompt) },
                    onCrossChainSend = { onOpenAction(ZerekActionCard(ZerekActionType.PAY_OTHER_CHAIN)) },
                    onCrossChainReceive = { onOpenAction(ZerekActionCard(ZerekActionType.RECEIVE_AS_ZEC)) },
                )
            } else {
                ZerekChatTranscript(
                    state = state,
                    onOpenAction = onOpenAction,
                    onBadgeClick = onVerify,
                )
            }
        }
        ZerekChatComposer(
            state = state,
            available = clientAvailable,
            onPickImage = onPickImage,
            onScanQr = onScanQr,
            onSend = { onSend(null) },
        )
    }
}

@Composable
private fun ZerekEmptyState(
    onPickImage: () -> Unit,
    onScanQr: () -> Unit,
    onExplainTransfer: () -> Unit,
    onCrossChainSend: () -> Unit,
    onCrossChainReceive: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.Ai_Chat_WelcomeTitle),
                style = ComposeAppTheme.typography.headline1,
                color = colors.leah,
            )
            Text(
                text = stringResource(R.string.Ai_Chat_WelcomeSubtitle),
                style = ComposeAppTheme.typography.subheadR.copy(lineHeight = 20.sp),
                color = colors.andy,
            )
            ZerekQuickActionCard(
                iconRes = R.drawable.gallery_24,
                title = stringResource(R.string.Ai_Chat_QuickScreenshotTitle),
                subtitle = stringResource(R.string.Ai_Chat_QuickScreenshotSubtitle),
                tag = TestTags.AI_ASSISTANT_QUICK_SCREENSHOT,
                onClick = onPickImage,
            )
            ZerekQuickActionCard(
                iconRes = R.drawable.scan_24,
                title = stringResource(R.string.Ai_Chat_QuickAddressTitle),
                subtitle = stringResource(R.string.Ai_Chat_QuickAddressSubtitle),
                tag = TestTags.AI_ASSISTANT_QUICK_SCAN,
                onClick = onScanQr,
            )
            ZerekQuickActionCard(
                iconRes = R.drawable.polistar_24,
                title = stringResource(R.string.Ai_Chat_QuickTransferTitle),
                subtitle = stringResource(R.string.Ai_Chat_QuickTransferSubtitle),
                tag = TestTags.AI_ASSISTANT_QUICK_EXPLAIN,
                onClick = onExplainTransfer,
            )
            ZerekCrossChainActionsRow(
                onCrossChainSend = onCrossChainSend,
                onCrossChainReceive = onCrossChainReceive,
            )
        }
    }
}

@Composable
private fun ZerekCrossChainActionsRow(
    onCrossChainSend: () -> Unit,
    onCrossChainReceive: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        HSButton(
            modifier = Modifier.weight(1f).testTag(TestTags.AI_ASSISTANT_CROSS_CHAIN_SEND),
            variant = ButtonVariant.Secondary,
            size = ButtonSize.Small,
            title = stringResource(R.string.Ai_Chat_PayOtherChain),
            icon = painterResource(R.drawable.arrow_m_up_24),
            onClick = onCrossChainSend,
        )
        HSButton(
            modifier = Modifier.weight(1f).testTag(TestTags.AI_ASSISTANT_CROSS_CHAIN_RECEIVE),
            variant = ButtonVariant.Secondary,
            size = ButtonSize.Small,
            title = stringResource(R.string.Ai_Chat_ReceiveAsZec),
            icon = painterResource(R.drawable.arrow_m_down_24),
            onClick = onCrossChainReceive,
        )
    }
}

@Composable
private fun ZerekQuickActionCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.lawrence)
            .border(1.dp, colors.abraham, shape)
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.raina),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = colors.laguna,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = ComposeAppTheme.typography.subheadSB,
                color = colors.leah,
            )
            Text(
                text = subtitle,
                style = ComposeAppTheme.typography.caption,
                color = colors.andy,
            )
        }
    }
}

@Composable
private fun ZerekChatTranscript(
    state: ZerekChatState,
    onOpenAction: (ZerekActionCard) -> Unit,
    onBadgeClick: () -> Unit,
) {
    val listState = rememberLazyListState()
    val lastIndex = state.conversation.turns.size + (if (state.busy) 1 else 0) - 1

    LaunchedEffect(lastIndex) {
        if (lastIndex >= 0) {
            listState.animateScrollToItem(lastIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        itemsIndexed(state.conversation.turns) { index, turn ->
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                UserMessageBubble(
                    text = turn.question,
                    preview = turn.attachedPreview,
                    localCheck = turn.localCheck,
                )
                AssistantMessageBubble(
                    text = turn.answer,
                    actionCards = turn.actionCards,
                    onOpenAction = onOpenAction,
                    onBadgeClick = onBadgeClick,
                    modifier = if (index == state.conversation.turns.lastIndex) {
                        Modifier.testTag(TestTags.AI_ASSISTANT_ANSWER)
                    } else {
                        Modifier
                    },
                )
            }
        }
        if (state.busy) {
            item(key = "pending") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.pendingQuestion?.let { question ->
                        UserMessageBubble(
                            text = question,
                            preview = state.pendingPreview,
                            localCheck = state.pendingLocalCheck,
                        )
                    }
                    ThinkingBubble(state.activeToolName)
                }
            }
        }
    }
}

@Composable
private fun UserMessageBubble(
    text: String,
    preview: ImageBitmap?,
    localCheck: AddressAnalysisResult?,
) {
    val colors = ComposeAppTheme.colors
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp)
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(shape)
                .background(colors.raina)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            preview?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            }
            Text(
                text = text,
                style = ComposeAppTheme.typography.subheadR.copy(lineHeight = 20.sp),
                color = colors.leah,
            )
            localCheck?.let { check ->
                LocalAddressPill(check)
            }
        }
    }
}

@Composable
private fun LocalAddressPill(result: AddressAnalysisResult) {
    val colors = ComposeAppTheme.colors
    val accent = when (result.riskLevel) {
        RiskLevel.SAFE -> colors.remus
        RiskLevel.WARNING -> colors.laguna
        RiskLevel.DANGER -> colors.lucian
    }
    val contact = if (result.matchedContactName != null) {
        stringResource(R.string.Ai_AddressCheck_ContactSaved, result.matchedContactName)
    } else {
        stringResource(R.string.Ai_AddressCheck_ContactUnknown)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.lawrence.copy(alpha = 0.85f))
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .testTag(TestTags.AI_ASSISTANT_ADDRESS_RESULT)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = stringResource(result.chainLabelRes),
            style = ComposeAppTheme.typography.captionSB,
            color = accent,
        )
        Text(
            text = contact,
            style = ComposeAppTheme.typography.caption,
            color = colors.andy,
        )
    }
}

@Composable
private fun AssistantMessageBubble(
    text: String,
    actionCards: List<ZerekActionCard>,
    onOpenAction: (ZerekActionCard) -> Unit,
    onBadgeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ComposeAppTheme.colors
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp)
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Column(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .clip(shape)
                .background(colors.lawrence)
                .border(1.dp, colors.abraham, shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = text,
                style = ComposeAppTheme.typography.subheadR.copy(lineHeight = 21.sp),
                color = colors.leah,
            )
            actionCards.forEach { card ->
                ZerekActionCardView(
                    card = card,
                    onOpen = { onOpenAction(card) },
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.remus.copy(alpha = 0.12f))
                    .testTag(TestTags.AI_PRIVACY_BADGE)
                    .clickable(onClick = onBadgeClick)
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    modifier = Modifier.size(13.dp),
                    painter = painterResource(R.drawable.shield_check_filled_24),
                    contentDescription = null,
                    tint = colors.remus,
                )
                Text(
                    text = stringResource(R.string.Ai_Chat_VerifiedBadge),
                    style = ComposeAppTheme.typography.microSB,
                    color = colors.remus,
                )
            }
        }
    }
}

@Composable
private fun ThinkingBubble(activeToolName: String?) {
    val colors = ComposeAppTheme.colors
    val shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 6.dp, bottomEnd = 18.dp)
    val labelRes = when (activeToolName) {
        TOOL_INSPECT_SOLANA_ADDRESS -> R.string.Ai_Chat_CheckingSolana
        TOOL_GET_MY_WALLET -> R.string.Ai_Chat_CheckingWallet
        else -> R.string.Ai_Near_Waiting
    }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(colors.lawrence)
                .border(1.dp, colors.abraham, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HSLoader(size = 16.dp)
            Text(
                text = stringResource(labelRes),
                style = ComposeAppTheme.typography.subheadR,
                color = colors.andy,
            )
        }
    }
}
