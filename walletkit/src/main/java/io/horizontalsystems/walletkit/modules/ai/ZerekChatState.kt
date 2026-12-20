package io.horizontalsystems.walletkit.modules.ai

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.HSLoader
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.uiv3.TestTags
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.Locale

internal object ZerekChatStore {
    val state = ZerekChatState()
}

internal class ZerekChatState {
    var prompt by mutableStateOf(TextFieldValue())
    var attachedImage by mutableStateOf<AttachedImage?>(null)
    var conversation by mutableStateOf(NearAiConversation())
        private set
    var pendingQuestion by mutableStateOf<String?>(null)
        private set
    var pendingPreview by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
        private set
    var pendingLocalCheck by mutableStateOf<AddressAnalysisResult?>(null)
        private set
    var activeToolName by mutableStateOf<String?>(null)
        private set
    var error by mutableStateOf<String?>(null)
    var modelReports by mutableIntStateOf(0)
    var busy by mutableStateOf(false)

    val canSend: Boolean
        get() = !busy && (prompt.text.isNotBlank() || attachedImage != null)

    fun setPromptText(text: String) {
        prompt = TextFieldValue(text, TextRange(text.length))
    }

    fun clearConversation() {
        conversation = NearAiConversation()
        prompt = TextFieldValue()
        attachedImage = null
        error = null
    }

    suspend fun send(client: NearAiChatClient, context: Context, overridePrompt: String? = null) {
        val image = attachedImage
        val rawText = (overridePrompt ?: prompt.text).trim()
        val displayQuestion = rawText.ifBlank {
            context.getString(R.string.Ai_Chat_ScreenshotDefaultPrompt)
        }
        val localCheck = detectAddressInText(displayQuestion)
        val localNote = localCheck?.let { formatLocalContext(context, it) }
        val systemPrompt = buildZerekSystemPrompt(
            rateCaption = App.kztRateManager.formatRateCaption(),
            languageTag = Locale.getDefault().language.ifBlank { "en" },
        )

        pendingQuestion = displayQuestion
        pendingPreview = image?.preview
        pendingLocalCheck = localCheck
        prompt = TextFieldValue()
        attachedImage = null

        try {
            val messages = conversation.messagesFor(
                question = displayQuestion,
                systemPrompt = systemPrompt,
                imageDataUrl = image?.dataUrl,
                localNote = localNote,
            )
            val reply = client.ask(messages) { toolName ->
                activeToolName = toolName
            }
            modelReports = reply.modelReports
            conversation = conversation.completed(
                question = displayQuestion,
                answer = reply.answer,
                attachedPreview = image?.preview,
                localCheck = localCheck,
                actionCards = reply.actionCards,
            )
        } catch (e: IOException) {
            if (overridePrompt == null) {
                prompt = TextFieldValue(rawText, TextRange(rawText.length))
                attachedImage = image
            }
            throw e
        } finally {
            pendingQuestion = null
            pendingPreview = null
            pendingLocalCheck = null
            activeToolName = null
        }
    }
}

internal fun CoroutineScope.runZerekRequest(
    state: ZerekChatState,
    context: Context,
    request: suspend () -> Unit,
) {
    if (state.busy) return
    state.busy = true
    state.error = null
    launch {
        try {
            request()
        } catch (e: NearAiFailure) {
            state.error = when {
                e.httpStatus == 429 -> context.getString(R.string.Ai_Near_RateLimit)
                e.httpStatus != null -> context.getString(R.string.Ai_Near_HttpError, e.httpStatus)
                e.stage == "attestation" || e.stage == "signature" -> context.getString(R.string.Ai_Near_VerifyError)
                else -> context.getString(R.string.Ai_Near_Error)
            }
        } catch (_: IOException) {
            state.error = context.getString(R.string.Ai_Near_Error)
        } finally {
            state.busy = false
        }
    }
}

internal fun CoroutineScope.attachImageFromUri(
    state: ZerekChatState,
    context: Context,
    uri: Uri,
) {
    launch {
        val encoded = encodeImageUri(context, uri)
        if (encoded == null) {
            state.error = context.getString(R.string.Ai_Chat_ImageError)
        } else {
            state.error = null
            state.attachedImage = encoded
            if (state.prompt.text.isBlank()) {
                state.setPromptText(context.getString(R.string.Ai_Chat_ScreenshotDefaultPrompt))
            }
        }
    }
}

@Composable
internal fun ZerekPrivacyStrip(
    modelReports: Int,
    busy: Boolean,
    rateCaption: String,
    onVerify: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    val verified = modelReports > 0
    val badgeBg = if (verified) colors.remus.copy(alpha = 0.12f) else colors.blade
    val badgeText = if (verified) colors.remus else colors.andy
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(badgeBg)
                .clickable(enabled = !busy, onClick = onVerify)
                .testTag(if (verified) TestTags.AI_ASSISTANT_ATTESTATION else TestTags.AI_ASSISTANT_VERIFY)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(14.dp),
                painter = painterResource(if (verified) R.drawable.shield_check_filled_24 else R.drawable.shield_24),
                contentDescription = null,
                tint = badgeText,
            )
            Text(
                text = if (verified) {
                    stringResource(R.string.Ai_Chat_TeeVerifiedShort, modelReports)
                } else {
                    stringResource(R.string.Ai_Chat_TeeReadyShort)
                },
                style = ComposeAppTheme.typography.captionSB,
                color = badgeText,
            )
        }
        Text(
            text = rateCaption,
            style = ComposeAppTheme.typography.caption,
            color = colors.andy,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ZerekChatComposer(
    state: ZerekChatState,
    available: Boolean,
    onPickImage: () -> Unit,
    onScanQr: () -> Unit,
    onSend: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        state.error?.let { err ->
            Text(
                text = err,
                modifier = Modifier.padding(horizontal = 6.dp).testTag(TestTags.AI_ASSISTANT_ERROR),
                style = ComposeAppTheme.typography.caption,
                color = colors.lucian,
            )
        }
        state.attachedImage?.let { image ->
            AttachedImagePreview(
                image = image,
                enabled = !state.busy,
                onRemove = { state.attachedImage = null },
            )
        }
        ComposerInputRow(
            state = state,
            available = available,
            onPickImage = onPickImage,
            onScanQr = onScanQr,
            onSend = onSend,
        )
    }
}

@Composable
private fun AttachedImagePreview(
    image: AttachedImage,
    enabled: Boolean,
    onRemove: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.lawrence)
            .border(1.dp, colors.abraham, RoundedCornerShape(14.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(
            bitmap = image.preview,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.Ai_Chat_ImageAttached),
                style = ComposeAppTheme.typography.subheadSB,
                color = colors.leah,
            )
            Text(
                text = stringResource(R.string.Ai_Chat_ImageSizeE2ee, image.sizeKb),
                style = ComposeAppTheme.typography.caption,
                color = colors.andy,
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(enabled = enabled, onClick = onRemove)
                .testTag(TestTags.AI_ASSISTANT_IMAGE_REMOVE),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                painter = painterResource(R.drawable.close_24),
                contentDescription = null,
                tint = colors.andy,
            )
        }
    }
}

@Composable
private fun ComposerInputRow(
    state: ZerekChatState,
    available: Boolean,
    onPickImage: () -> Unit,
    onScanQr: () -> Unit,
    onSend: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    val sendEnabled = available && state.canSend
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(colors.lawrence)
            .border(1.dp, colors.abraham, RoundedCornerShape(26.dp))
            .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        ComposerIconAction(
            iconRes = R.drawable.gallery_24,
            enabled = !state.busy,
            tag = TestTags.AI_ASSISTANT_ATTACH_IMAGE,
            onClick = onPickImage,
        )
        ComposerIconAction(
            iconRes = R.drawable.scan_24,
            enabled = !state.busy,
            tag = TestTags.AI_ASSISTANT_ADDRESS_SCAN,
            onClick = onScanQr,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp, vertical = 9.dp),
        ) {
            if (state.prompt.text.isEmpty()) {
                Text(
                    text = stringResource(R.string.Ai_Chat_InputHint),
                    style = ComposeAppTheme.typography.subheadR,
                    color = colors.andy,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = state.prompt,
                onValueChange = { state.prompt = it },
                enabled = !state.busy,
                maxLines = 4,
                textStyle = ComposeAppTheme.typography.subheadR.copy(color = colors.leah),
                cursorBrush = SolidColor(colors.jacob),
                modifier = Modifier.fillMaxWidth().testTag(TestTags.AI_ASSISTANT_PROMPT),
            )
        }
        ComposerSendButton(
            enabled = sendEnabled,
            busy = state.busy,
            onSend = onSend,
        )
    }
}

@Composable
private fun ComposerSendButton(
    enabled: Boolean,
    busy: Boolean,
    onSend: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (enabled) colors.primaryButtonBackground else colors.blade)
            .clickable(enabled = enabled, onClick = onSend)
            .testTag(TestTags.AI_ASSISTANT_SEND),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            HSLoader(size = 18.dp)
        } else {
            Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(R.drawable.arrow_m_up_24),
                contentDescription = null,
                tint = if (enabled) colors.primaryButtonText else colors.andy,
            )
        }
    }
}

@Composable
private fun ComposerIconAction(
    iconRes: Int,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val colors = ComposeAppTheme.colors
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            modifier = Modifier.size(21.dp),
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = if (enabled) colors.leah else colors.andy,
        )
    }
}
