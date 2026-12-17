package io.horizontalsystems.walletkit.core.managers

import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.math.BigDecimal
import java.math.RoundingMode
import java.net.HttpURLConnection
import java.net.URL
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

data class KztRateState(
    val usdToKzt: BigDecimal,
    val source: String,
    val updatedAt: String? = null,
)

class KztRateManager(private val preferences: SharedPreferences) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _rateFlow = MutableStateFlow(loadCached())
    val rateFlow: StateFlow<KztRateState> = _rateFlow.asStateFlow()

    private fun loadCached(): KztRateState {
        val raw = preferences.getString(KEY_RATE, null)
        val rate = raw?.toBigDecimalOrNull()?.takeIf { it > BigDecimal.ZERO } ?: DEFAULT_RATE
        val source = preferences.getString(KEY_SOURCE, null) ?: "NBK"
        val updatedAt = preferences.getString(KEY_UPDATED_AT, null)
        return KztRateState(usdToKzt = rate, source = source, updatedAt = updatedAt)
    }

    fun refresh(force: Boolean = false) {
        val lastFetched = preferences.getLong(KEY_FETCHED_MS, 0L)
        if (!force && System.currentTimeMillis() - lastFetched < CACHE_TTL_MS) {
            return
        }

        scope.launch {
            val fetched = fetchFromNbk() ?: fetchFromOpenErApi() ?: return@launch
            preferences.edit()
                .putString(KEY_RATE, fetched.usdToKzt.toPlainString())
                .putString(KEY_SOURCE, fetched.source)
                .putString(KEY_UPDATED_AT, fetched.updatedAt)
                .putLong(KEY_FETCHED_MS, System.currentTimeMillis())
                .apply()
            _rateFlow.value = fetched
        }
    }

    fun usdToKzt(usdAmount: BigDecimal): BigDecimal {
        return usdAmount.multiply(_rateFlow.value.usdToKzt)
    }

    fun formatKzt(usdAmount: BigDecimal): String {
        val kzt = usdToKzt(usdAmount)
        val absKzt = kzt.abs()
        val pattern = if (absKzt == BigDecimal.ZERO || absKzt >= HUNDRED) "#,##0" else "#,##0.##"
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ' '
            decimalSeparator = '.'
        }
        val formatter = DecimalFormat(pattern, symbols)
        return "${formatter.format(kzt)} ₸"
    }

    fun formatRateCaption(): String {
        val state = _rateFlow.value
        val rateStr = state.usdToKzt.setScale(2, RoundingMode.HALF_UP).toPlainString()
        return "1 USD = $rateStr ₸ • ${state.source}"
    }

    private fun fetchFromNbk(): KztRateState? {
        return try {
            val xml = httpGet(NBK_URL) ?: return null
            val factory = XmlPullParserFactory.newInstance()
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xml))

            var inItem = false
            var currentTag = ""
            var title = ""
            var description = ""
            var pubDate = ""

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name ?: ""
                        if (currentTag == "item") {
                            inItem = true
                            title = ""
                            description = ""
                            pubDate = ""
                        }
                    }

                    XmlPullParser.TEXT -> if (inItem) {
                        val text = parser.text ?: ""
                        when (currentTag) {
                            "title" -> title += text
                            "description" -> description += text
                            "pubDate" -> pubDate += text
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val tag = parser.name ?: ""
                        if (tag == "item") {
                            if (title.trim().equals("USD", ignoreCase = true)) {
                                val rate = description.trim().replace(',', '.').toBigDecimalOrNull()
                                if (rate != null && rate > BigDecimal.ZERO) {
                                    return KztRateState(
                                        usdToKzt = rate,
                                        source = "NBK",
                                        updatedAt = pubDate.trim().takeIf { it.isNotEmpty() },
                                    )
                                }
                            }
                            inItem = false
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
            null
        } catch (_: Throwable) {
            null
        }
    }

    private fun fetchFromOpenErApi(): KztRateState? {
        return try {
            val body = httpGet(FALLBACK_URL) ?: return null
            val json = JSONObject(body)
            val kzt = json.optJSONObject("rates")?.optDouble("KZT", -1.0) ?: -1.0
            if (kzt <= 0.0 || kzt.isNaN()) return null
            val updatedAt = json.optString("time_last_update_utc", "").take(16).takeIf { it.isNotBlank() }
            KztRateState(
                usdToKzt = BigDecimal.valueOf(kzt),
                source = "ER-API",
                updatedAt = updatedAt,
            )
        } catch (_: Throwable) {
            null
        }
    }

    private fun httpGet(urlString: String): String? {
        val connection = (URL(urlString).openConnection() as? HttpURLConnection) ?: return null
        return try {
            connection.connectTimeout = 6000
            connection.readTimeout = 6000
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", "WallWallet/1.0")
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private val DEFAULT_RATE = BigDecimal("464.16")
        private val HUNDRED = BigDecimal("100")
        private const val NBK_URL = "https://nationalbank.kz/rss/rates_all.xml"
        private const val FALLBACK_URL = "https://open.er-api.com/v6/latest/USD"
        private const val CACHE_TTL_MS = 60 * 60 * 1000L

        private const val KEY_RATE = "kzt_rate_value"
        private const val KEY_SOURCE = "kzt_rate_source"
        private const val KEY_UPDATED_AT = "kzt_rate_updated_at"
        private const val KEY_FETCHED_MS = "kzt_rate_fetched_ms"
    }
}
