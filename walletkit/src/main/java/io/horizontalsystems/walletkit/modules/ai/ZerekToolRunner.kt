package io.horizontalsystems.walletkit.modules.ai

import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import io.horizontalsystems.walletkit.core.App
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

private const val TOOL_TAG = "WallNearAiTool"
private const val YIELDAI_SOLANA_PORTFOLIO_URL = "https://yieldai.app/api/solana/portfolio"
private const val YIELDAI_RESOLVE_INPUT_URL = "https://yieldai.app/api/portfolio/resolve-input"
private const val SOLANA_MAINNET_RPC_URL = "https://api.mainnet-beta.solana.com"
private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

internal const val TOOL_INSPECT_SOLANA_ADDRESS = "inspect_solana_address"

internal class ZerekToolRunner(
    private val httpClient: OkHttpClient,
    private val gson: Gson = Gson(),
    private val contactLookup: (String) -> String? = ::lookupSavedContact,
) {
    suspend fun execute(
        toolName: String,
        rawArguments: String?,
        onActionCard: ((ZerekActionCard) -> Unit)? = null,
    ): String = when (toolName) {
        TOOL_INSPECT_SOLANA_ADDRESS -> runInspectSolanaAddress(rawArguments)
        TOOL_GET_MY_WALLET -> buildLocalWalletSnapshotJson(gson)
        TOOL_SHOW_WALLET_ACTION -> runShowWalletAction(rawArguments, onActionCard)
        else -> gson.toJson(mapOf("error" to "Unknown tool: $toolName"))
    }

    private fun runShowWalletAction(
        rawArguments: String?,
        onActionCard: ((ZerekActionCard) -> Unit)?,
    ): String {
        val card = parseWalletActionCard(rawArguments)
            ?: return gson.toJson(mapOf("ok" to false, "error" to "Invalid wallet action arguments."))
        onActionCard?.invoke(card)
        return gson.toJson(
            mapOf(
                "ok" to true,
                "shownInUi" to true,
                "action" to card.type.wireName,
                "note" to "Interactive card will be rendered under your reply. Do not claim funds moved.",
            ),
        )
    }

    private suspend fun runInspectSolanaAddress(rawArguments: String?): String = withContext(Dispatchers.IO) {
        val rawInput = extractAddressArgument(rawArguments)
        when (val target = extractSolanaTarget(rawInput)) {
            is SolanaInputTarget.Invalid -> gson.toJson(
                mapOf("status" to "invalid_address", "input" to rawInput.take(120), "reason" to target.reason),
            )
            is SolanaInputTarget.Domain -> inspectResolvedDomain(target.domain)
            is SolanaInputTarget.Address -> inspectAddress(target.address, resolvedDomain = null)
        }
    }

    private suspend fun inspectResolvedDomain(domain: String): String {
        val resolved = resolveSolDomain(domain)
            ?: return gson.toJson(
                mapOf(
                    "status" to "domain_not_found",
                    "domain" to domain,
                    "reason" to "Could not resolve .sol domain on Solana mainnet.",
                ),
            )
        return inspectAddress(resolved, resolvedDomain = domain)
    }

    private suspend fun inspectAddress(address: String, resolvedDomain: String?): String = coroutineScope {
        val accountDeferred = async { fetchSolanaAccount(address) }
        val activityDeferred = async { fetchSolanaActivity(address) }
        val portfolioDeferred = async { fetchYieldAiPortfolio(address) }

        val account = accountDeferred.await()
        val activity = activityDeferred.await()
        val portfolio = portfolioDeferred.await()
        val contact = contactLookup(address)
        val errors = buildList {
            if (account == null) add("account_rpc_unavailable")
            if (activity == null) add("activity_rpc_unavailable")
            if (portfolio == null) add("portfolio_api_unavailable")
        }

        Log.i(
            TOOL_TAG,
            "inspect_solana_address type=${account?.accountType} tx=${activity?.recentTxCount} " +
                "usd=${portfolio?.totalValueUsd} errors=${errors.size}",
        )
        buildSolanaInspectionJson(
            gson = gson,
            address = address,
            resolvedDomain = resolvedDomain,
            account = account,
            activity = activity,
            portfolio = portfolio,
            matchedContactName = contact,
            partialErrors = errors,
        )
    }

    private fun resolveSolDomain(domain: String): String? = try {
        val body = gson.toJson(mapOf("input" to domain)).toRequestBody(JSON_MEDIA_TYPE)
        val req = Request.Builder().url(YIELDAI_RESOLVE_INPUT_URL).post(body).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                null
            } else {
                val json = JsonParser.parseString(resp.body?.string().orEmpty()).asJsonObject
                json.get("solanaAddress")?.takeIf { !it.isJsonNull }?.asString?.takeIf { isValidSolanaAddress(it) }
            }
        }
    } catch (e: IOException) {
        Log.w(TOOL_TAG, "resolveSolDomain failed", e)
        null
    } catch (e: JsonParseException) {
        Log.w(TOOL_TAG, "resolveSolDomain invalid json", e)
        null
    }

    private fun fetchSolanaAccount(address: String): SolanaAccountSummary? = try {
        val rpcBody = gson.toJson(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to 1,
                "method" to "getAccountInfo",
                "params" to listOf(address, mapOf("encoding" to "jsonParsed")),
            ),
        )
        classifySolanaAccount(postJson(SOLANA_MAINNET_RPC_URL, rpcBody))
    } catch (e: IOException) {
        Log.w(TOOL_TAG, "getAccountInfo failed", e)
        null
    } catch (e: JsonParseException) {
        Log.w(TOOL_TAG, "getAccountInfo parse failed", e)
        null
    }

    private fun fetchSolanaActivity(address: String): SolanaActivitySummary? = try {
        val rpcBody = gson.toJson(
            mapOf(
                "jsonrpc" to "2.0",
                "id" to 2,
                "method" to "getSignaturesForAddress",
                "params" to listOf(address, mapOf("limit" to 10)),
            ),
        )
        parseSolanaActivity(postJson(SOLANA_MAINNET_RPC_URL, rpcBody))
    } catch (e: IOException) {
        Log.w(TOOL_TAG, "getSignaturesForAddress failed", e)
        null
    } catch (e: JsonParseException) {
        Log.w(TOOL_TAG, "getSignaturesForAddress parse failed", e)
        null
    }

    private fun fetchYieldAiPortfolio(address: String): SolanaPortfolioSummary? = try {
        val url = YIELDAI_SOLANA_PORTFOLIO_URL.toHttpUrl().newBuilder()
            .addQueryParameter("address", address)
            .build()
        val req = Request.Builder().url(url).get().build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("Portfolio HTTP ${resp.code}")
            parseYieldAiPortfolio(resp.body?.string().orEmpty())
        }
    } catch (e: IOException) {
        Log.w(TOOL_TAG, "yieldai portfolio failed", e)
        null
    } catch (e: JsonParseException) {
        Log.w(TOOL_TAG, "yieldai portfolio parse failed", e)
        null
    }

    private fun postJson(url: String, jsonBody: String): String {
        val req = Request.Builder().url(url).post(jsonBody.toRequestBody(JSON_MEDIA_TYPE)).build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            return resp.body?.string().orEmpty()
        }
    }

    private fun extractAddressArgument(rawArguments: String?): String {
        if (rawArguments.isNullOrBlank()) return ""
        return try {
            val obj: JsonObject = JsonParser.parseString(rawArguments).asJsonObject
            val el = obj.get("address") ?: obj.get("input")
            if (el == null || el.isJsonNull) "" else el.asString
        } catch (_: JsonParseException) {
            rawArguments
        } catch (_: IllegalStateException) {
            rawArguments
        }
    }
}

private fun lookupSavedContact(address: String): String? = try {
    App.contactsRepository
        .getContactsFiltered(addressQuery = address)
        .firstOrNull()
        ?.name
} catch (_: IllegalStateException) {
    null
}
