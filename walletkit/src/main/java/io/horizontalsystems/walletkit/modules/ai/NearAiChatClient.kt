package io.horizontalsystems.walletkit.modules.ai

import android.content.Context
import android.net.Uri
import android.util.Log
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebMessage
import android.webkit.WebMessagePort
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.google.gson.Gson
import com.google.gson.JsonParseException
import io.horizontalsystems.walletkit.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.Closeable
import java.io.IOException
import java.util.concurrent.TimeUnit

private const val ORIGIN = "https://appassets.androidplatform.net"
private const val PAGE = "$ORIGIN/wall-near-ai/"
private const val TAG = "WallNearAi"
private const val PROXY_CHAT_URL = "https://yieldai.app/agent/api/near/v1/chat/completions"
private const val PROXY_SIGNATURE_PREFIX = "https://yieldai.app/agent/api/near/v1/signature/"

private val ALLOWED_PROXY_REQUEST_HEADERS = setOf(
    "content-type",
    "accept",
    "x-signing-algo",
    "x-client-pub-key",
    "x-model-pub-key",
    "x-encryption-version",
    "x-encrypt-all-fields",
    "x-no-aliasing",
)

private val ALLOWED_PROXY_RESPONSE_HEADERS = setOf(
    "content-type",
    "inference-id",
)

internal class NearAiChatClient(context: Context) : Closeable {
    private val gson = Gson()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(120, TimeUnit.SECONDS)
        .build()
    private val toolRunner = ZerekToolRunner(httpClient, gson)

    private val ready = CompletableDeferred<WebMessagePort>()
    private var port: WebMessagePort? = null
    private var pending: PendingRequest? = null
    private var lastId = 0
    private var closed = false
    private val webView = WebView(context)

    init {
        webView.settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
        }
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) = true

            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                if (request.isForMainFrame && request.url.toString() == PAGE) {
                    WebResourceResponse("text/html", "UTF-8", context.assets.open("near-ai/verifier.html"))
                } else {
                    null
                }

            override fun onPageFinished(view: WebView, url: String) {
                if (url != PAGE || port != null || closed) return
                val (native, browser) = view.createWebMessageChannel()
                port = native
                native.setWebMessageCallback(object : WebMessagePort.WebMessageCallback() {
                    override fun onMessage(port: WebMessagePort, message: WebMessage) {
                        receive(port, message.data)
                    }
                })
                view.postWebMessage(WebMessage("wall-near-ai", arrayOf(browser)), Uri.parse(ORIGIN))
            }

            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                close()
                return true
            }
        }
        webView.loadUrl(PAGE)
    }

    suspend fun verify(): Int = request("verify").modelReports

    suspend fun ask(
        messages: List<NearAiMessage>,
        onToolStatus: ((String) -> Unit)? = null,
    ): NearAiReply {
        val collectedCards = mutableListOf<ZerekActionCard>()
        val response = request("chat", messages, onToolStatus) { card ->
            synchronized(collectedCards) {
                if (collectedCards.size < 2 && collectedCards.none { it.type == card.type && it.address == card.address }) {
                    collectedCards.add(card)
                }
            }
        }
        if (response.signatureKind != "provider_tee" || response.answer.isNullOrBlank()) {
            throw NearAiFailure("signature", null)
        }
        return NearAiReply(response.answer, response.modelReports, collectedCards.toList())
    }

    private suspend fun request(
        operation: String,
        messages: List<NearAiMessage>? = null,
        onToolStatus: ((String) -> Unit)? = null,
        onActionCard: ((ZerekActionCard) -> Unit)? = null,
    ): Reply = withTimeoutOrNull(180_000L) {
        if (closed) throw IOException("NEAR AI verifier closed")
        val sender = ready.await()
        check(pending == null) { "NEAR AI request already pending" }
        val current = PendingRequest(++lastId, CompletableDeferred(), onToolStatus, onActionCard)
        pending = current
        Log.i(TAG, "$operation started messages=${messages?.size ?: 0}")
        try {
            sender.postMessage(WebMessage(gson.toJson(Request(current.id, operation, messages))))
            val reply = current.result.await()
            if (reply.code != null) throw NearAiFailure(reply.stage, reply.status)
            if (reply.modelReports <= 0) throw NearAiFailure("attestation", null)
            reply
        } finally {
            pending = null
        }
    } ?: throw IOException("NEAR AI verifier timed out")

    private fun receive(sender: WebMessagePort, message: String?) {
        val incoming = try {
            gson.fromJson(message, IncomingMessage::class.java)
        } catch (_: JsonParseException) {
            null
        } ?: return

        when {
            incoming.ready || incoming.type == "ready" -> ready.complete(sender)
            incoming.type == "proxy_fetch" -> handleProxyFetch(sender, incoming)
            incoming.type == "tool_call" -> handleToolCall(sender, incoming)
            incoming.type == "tool_status" -> {
                val active = pending?.takeIf { it.id == incoming.id }
                val name = incoming.toolName
                if (active != null && !name.isNullOrBlank()) active.onToolStatus?.invoke(name)
            }
            else -> completeReply(incoming)
        }
    }

    private fun completeReply(incoming: IncomingMessage) {
        val current = pending?.takeIf { it.id == incoming.id } ?: return
        Log.i(
            TAG,
            "result stage=${incoming.stage} code=${incoming.code} http=${incoming.status} " +
                "modelReports=${incoming.modelReports} signature=${incoming.signatureKind} elapsedMs=${incoming.elapsedMs}",
        )
        current.result.complete(
            Reply(
                id = incoming.id,
                answer = incoming.answer,
                modelReports = incoming.modelReports,
                signatureKind = incoming.signatureKind,
                stage = incoming.stage,
                code = incoming.code,
                status = incoming.status,
                elapsedMs = incoming.elapsedMs,
            ),
        )
    }

    private fun handleToolCall(sender: WebMessagePort, incoming: IncomingMessage) {
        val callId = incoming.callId ?: return
        val toolName = incoming.toolName.orEmpty()
        val actionCallback = pending?.onActionCard
        Log.i(TAG, "tool_call name=$toolName")
        scope.launch {
            val result = toolRunner.execute(toolName, incoming.toolArguments, actionCallback)
            if (!closed) {
                postPortMessage(sender, ToolResultResponse(callId = callId, result = result))
            }
        }
    }

    private fun handleProxyFetch(sender: WebMessagePort, incoming: IncomingMessage) {
        val fetchId = incoming.fetchId ?: return
        val url = incoming.url
        val method = incoming.method?.uppercase()
        val allowed = when (method) {
            "POST" -> url == PROXY_CHAT_URL
            "GET" -> url?.startsWith(PROXY_SIGNATURE_PREFIX) == true
            else -> false
        }
        if (url == null || method == null || !allowed) {
            postPortMessage(sender, ProxyFetchResponse(fetchId = fetchId, error = "Proxy route not allowed"))
            return
        }

        scope.launch {
            val response = try {
                executeProxyRequest(fetchId, url, method, incoming.headers.orEmpty(), incoming.body)
            } catch (e: IOException) {
                Log.w(TAG, "proxy_fetch failed method=$method", e)
                ProxyFetchResponse(fetchId = fetchId, error = "Proxy network error")
            }
            if (!closed) {
                postPortMessage(sender, response)
            }
        }
    }

    private fun executeProxyRequest(
        fetchId: Int,
        url: String,
        method: String,
        headers: Map<String, String>,
        body: String?,
    ): ProxyFetchResponse {
        val builder = okhttp3.Request.Builder().url(url)
        var contentType: String? = null
        headers.forEach { (key, value) ->
            val lower = key.lowercase()
            if (lower in ALLOWED_PROXY_REQUEST_HEADERS) {
                if (lower == "content-type") contentType = value
                builder.header(key, value)
            }
        }
        if (BuildConfig.ZEREK_PROXY_CLIENT_TOKEN.isNotBlank()) {
            builder.header("X-Zerek-App-Key", BuildConfig.ZEREK_PROXY_CLIENT_TOKEN)
        }
        if (method == "POST") {
            val mediaType = (contentType ?: "application/json").toMediaTypeOrNull()
            builder.post((body ?: "").toRequestBody(mediaType))
        } else {
            builder.get()
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            val responseHeaders = buildMap {
                ALLOWED_PROXY_RESPONSE_HEADERS.forEach { name ->
                    response.header(name)?.let { put(name, it) }
                }
            }
            val responseBody = response.body?.string().orEmpty()
            Log.i(TAG, "proxy_fetch method=$method http=${response.code}")
            return ProxyFetchResponse(
                fetchId = fetchId,
                status = response.code,
                headers = responseHeaders,
                body = responseBody,
            )
        }
    }

    private fun postPortMessage(sender: WebMessagePort, payload: Any) {
        try {
            sender.postMessage(WebMessage(gson.toJson(payload)))
        } catch (e: IllegalStateException) {
            Log.w(TAG, "bridge reply dropped: port closed", e)
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        scope.cancel()
        val error = IOException("NEAR AI verifier closed")
        ready.completeExceptionally(error)
        pending?.result?.completeExceptionally(error)
        port?.close()
        webView.destroy()
    }

    private data class PendingRequest(
        val id: Int,
        val result: CompletableDeferred<Reply>,
        val onToolStatus: ((String) -> Unit)?,
        val onActionCard: ((ZerekActionCard) -> Unit)?,
    )

    private data class Request(
        val id: Int,
        val operation: String,
        val messages: List<NearAiMessage>?,
    )

    private data class IncomingMessage(
        val type: String? = null,
        val id: Int = 0,
        val ready: Boolean = false,
        val answer: String? = null,
        val modelReports: Int = 0,
        val signatureKind: String? = null,
        val stage: String? = null,
        val code: String? = null,
        val status: Int? = null,
        val elapsedMs: Long = 0L,
        val fetchId: Int? = null,
        val url: String? = null,
        val method: String? = null,
        val headers: Map<String, String>? = null,
        val body: String? = null,
        val callId: Int? = null,
        val toolName: String? = null,
        val toolArguments: String? = null,
    )

    private data class Reply(
        val id: Int,
        val answer: String?,
        val modelReports: Int,
        val signatureKind: String?,
        val stage: String?,
        val code: String?,
        val status: Int?,
        val elapsedMs: Long,
    )

    private data class ProxyFetchResponse(
        val type: String = "proxy_fetch_response",
        val fetchId: Int,
        val status: Int? = null,
        val headers: Map<String, String>? = null,
        val body: String? = null,
        val error: String? = null,
    )

    private data class ToolResultResponse(
        val type: String = "tool_result",
        val callId: Int,
        val result: String,
    )
}

internal data class NearAiReply(
    val answer: String,
    val modelReports: Int,
    val actionCards: List<ZerekActionCard> = emptyList(),
)

internal class NearAiFailure(val stage: String?, val httpStatus: Int?) : IOException("NEAR AI operation failed")
