package com.example.data

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class KccQueryRecord(
    val id: String,
    val state: String,
    val district: String,
    val block: String,
    val crop: String,
    val sector: String,
    val category: String,
    val queryType: String,
    val queryText: String,
    val answer: String,
    val createdOn: String
)

data class AgmarknetPriceRecord(
    val dateIso: String,
    val state: String,
    val district: String,
    val market: String,
    val commodity: String,
    val variety: String,
    val grade: String,
    val minPrice: Double,
    val maxPrice: Double,
    val modalPrice: Double,
    val arrivalsTonnes: Double? = null,
    val sourceType: DataSourceType = DataSourceType.OFFICIAL_API
)

data class AgmarknetFetchBatch(
    val records: List<AgmarknetPriceRecord>,
    val skippedInvalidRows: Int,
    val duplicateRows: Int,
    val pagesFetched: Int,
    val fetchedAtEpochMs: Long,
    val fromCache: Boolean = false
)

class MissingDataGovKeyException : IllegalStateException(
    "Add DATA_GOV_API_KEY in the AI Studio Secrets panel to enable live data.gov.in feeds."
)

/**
 * Local disk cache for official AGMARKNET records + refresh timestamp (per state).
 * Stored only in app-private internal storage and excluded from cloud backups.
 */
object AgmarknetDiskCache {
    private fun cacheFile(context: Context, state: TargetState): File =
        File(context.filesDir, "agmarknet_cache_${state.shortCode}.json")

    suspend fun save(context: Context, state: TargetState, batch: AgmarknetFetchBatch) =
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray()
                batch.records.forEach { r ->
                    arr.put(
                        JSONObject().apply {
                            put("dateIso", r.dateIso)
                            put("state", r.state)
                            put("district", r.district)
                            put("market", r.market)
                            put("commodity", r.commodity)
                            put("variety", r.variety)
                            put("grade", r.grade)
                            put("minPrice", r.minPrice)
                            put("maxPrice", r.maxPrice)
                            put("modalPrice", r.modalPrice)
                            if (r.arrivalsTonnes != null) put("arrivalsTonnes", r.arrivalsTonnes)
                            put("sourceType", r.sourceType.name)
                        }
                    )
                }
                val root = JSONObject().apply {
                    put("stateCode", state.shortCode)
                    put("fetchedAtEpochMs", batch.fetchedAtEpochMs)
                    put("skippedInvalidRows", batch.skippedInvalidRows)
                    put("duplicateRows", batch.duplicateRows)
                    put("pagesFetched", batch.pagesFetched)
                    put("records", arr)
                }
                cacheFile(context, state).writeText(root.toString(), Charsets.UTF_8)
            }
        }

    suspend fun load(context: Context, state: TargetState): AgmarknetFetchBatch? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = cacheFile(context, state)
                if (!file.exists()) return@withContext null
                val root = JSONObject(file.readText(Charsets.UTF_8))
                val arr = root.optJSONArray("records") ?: return@withContext null
                val out = ArrayList<AgmarknetPriceRecord>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val arrivals = if (o.has("arrivalsTonnes") && !o.isNull("arrivalsTonnes")) {
                        o.optDouble("arrivalsTonnes").takeIf { it.isFinite() && it > 0.0 }
                    } else null
                    val date = o.optString("dateIso", "")
                    val commodity = o.optString("commodity", "")
                    val modal = o.optDouble("modalPrice", 0.0)
                    if (date.isBlank() || commodity.isBlank() || modal <= 0.0) continue
                    out.add(
                        AgmarknetPriceRecord(
                            dateIso = date,
                            state = o.optString("state", state.displayName),
                            district = o.optString("district", ""),
                            market = o.optString("market", ""),
                            commodity = commodity,
                            variety = o.optString("variety", ""),
                            grade = o.optString("grade", ""),
                            minPrice = o.optDouble("minPrice", modal),
                            maxPrice = o.optDouble("maxPrice", modal),
                            modalPrice = modal,
                            arrivalsTonnes = arrivals,
                            sourceType = runCatching {
                                DataSourceType.valueOf(o.optString("sourceType", "OFFICIAL_API"))
                            }.getOrDefault(DataSourceType.OFFICIAL_API)
                        )
                    )
                }
                if (out.isEmpty()) return@withContext null
                AgmarknetFetchBatch(
                    records = out,
                    skippedInvalidRows = root.optInt("skippedInvalidRows", 0),
                    duplicateRows = root.optInt("duplicateRows", 0),
                    pagesFetched = root.optInt("pagesFetched", 1),
                    fetchedAtEpochMs = root.optLong("fetchedAtEpochMs", file.lastModified()),
                    fromCache = true
                )
            }.getOrNull()
        }

    fun clearAll(context: Context) {
        TargetState.entries.forEach { state ->
            runCatching {
                val f = cacheFile(context, state)
                if (f.exists()) f.delete()
            }
        }
    }
}

/**
 * Connects to official India Open Government Data (data.gov.in) endpoints using
 * BuildConfig.DATA_GOV_API_KEY (injected via Secrets Gradle Plugin, never hardcoded).
 *
 * 1. Kisan Call Centre (KCC) Query Logs: cef25fe2-9231-4128-8aec-2c948fedd43f
 * 2. AGMARKNET Current Daily Mandi Prices: 9ef84268-d588-465a-a308-a864a43d0070
 *
 * Features: pagination, exponential-backoff retries on transient 429/5xx/IO errors,
 * strict date parsing (skips malformed rows rather than inventing dates),
 * deduplication, arrival non-fabrication, and API key redaction in errors.
 */
class DataGovRepository(
    private val baseUrl: String = BASE_URL,
    private val client: OkHttpClient = defaultClient,
    private val keyProvider: () -> String = { runCatching { BuildConfig.DATA_GOV_API_KEY }.getOrDefault("").trim() },
    private val maxRetries: Int = 3,
    private val retryBaseDelayMs: Long = 350L
) {
    companion object {
        const val BASE_URL = "https://api.data.gov.in/resource/"
        const val KCC_RESOURCE_ID = "cef25fe2-9231-4128-8aec-2c948fedd43f"
        const val AGMARKNET_RESOURCE_ID = "9ef84268-d588-465a-a308-a864a43d0070"

        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .followRedirects(false)
                .build()
        }

        /**
         * Strict date normalization for AGMARKNET/data.gov.in values.
         * Supports yyyy-MM-dd, dd/MM/yyyy, dd-MM-yyyy, and dd-MMM-yyyy (e.g., 14-Dec-2025).
         * Returns null on malformed input — never fabricates today's date.
         */
        fun parseOfficialDateToIso(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed.matches(Regex("^\\d{4}-\\d{2}-\\d{2}.*"))) {
                val iso = trimmed.take(10)
                val y = iso.substring(0, 4).toIntOrNull() ?: return null
                val m = iso.substring(5, 7).toIntOrNull() ?: return null
                val d = iso.substring(8, 10).toIntOrNull() ?: return null
                return if (y in 2000..2100 && m in 1..12 && d in 1..31) iso else null
            }
            val parts = trimmed.split("/", "-")
            if (parts.size == 3 && parts[2].length == 4) {
                val d = parts[0].toIntOrNull() ?: return null
                val m = parts[1].toIntOrNull() ?: monthFromText(parts[1]) ?: return null
                val y = parts[2].toIntOrNull() ?: return null
                if (y in 2000..2100 && m in 1..12 && d in 1..31) {
                    return "%04d-%02d-%02d".format(Locale.US, y, m, d)
                }
            }
            return null
        }

        private fun monthFromText(token: String): Int? = when (token.lowercase(Locale.US).take(3)) {
            "jan" -> 1; "feb" -> 2; "mar" -> 3; "apr" -> 4; "may" -> 5; "jun" -> 6
            "jul" -> 7; "aug" -> 8; "sep" -> 9; "oct" -> 10; "nov" -> 11; "dec" -> 12
            else -> null
        }

        /**
         * Filters AGMARKNET records by state, commodity/crop, market/mandi, and ISO date range.
         */
        fun filterRecords(
            records: List<AgmarknetPriceRecord>,
            state: TargetState? = null,
            commodityFilter: String? = null,
            marketFilter: String? = null,
            fromDateIso: String? = null,
            toDateIso: String? = null
        ): List<AgmarknetPriceRecord> = records.filter { r ->
            (state == null || r.state.equals(state.displayName, ignoreCase = true) ||
                r.state.equals(state.shortCode, ignoreCase = true)) &&
                (commodityFilter.isNullOrBlank() || r.commodity.contains(commodityFilter.trim(), ignoreCase = true)) &&
                (marketFilter.isNullOrBlank() || r.market.contains(marketFilter.trim(), ignoreCase = true)) &&
                (fromDateIso.isNullOrBlank() || r.dateIso >= fromDateIso.trim()) &&
                (toDateIso.isNullOrBlank() || r.dateIso <= toDateIso.trim())
        }
    }

    private class NonRetryableHttpException(val code: Int, message: String) : IllegalStateException(message)
    private class RetryableHttpException(val code: Int, message: String) : IOException(message)

    private data class PagePayload(val records: JSONArray, val total: Int?)

    private fun apiKey(): String = keyProvider().trim()

    fun isKeyConfigured(): Boolean {
        val key = apiKey()
        return key.length >= 16 && !key.startsWith("YOUR_", ignoreCase = true)
    }

    suspend fun fetchKccQueries(
        state: TargetState,
        year: Int = currentYear(),
        monthName: String = currentMonthNameLower(),
        limit: Int = 100
    ): Result<List<KccQueryRecord>> = withContext(Dispatchers.IO) {
        val key = apiKey()
        if (!isKeyConfigured()) return@withContext Result.failure(MissingDataGovKeyException())

        try {
            val safeLimit = limit.coerceIn(10, 500)
            val stateVariants = listOf(
                state.displayName.uppercase(Locale.US),
                state.displayName,
                state.displayName.lowercase(Locale.US)
            ).distinct()
            val monthParam = enc(monthName.lowercase(Locale.US))

            var records = JSONArray()
            for (stName in stateVariants) {
                val urlWithDate =
                    "${baseUrl}${KCC_RESOURCE_ID}?api-key=${enc(key)}&format=json&offset=0&limit=${safeLimit}" +
                        "&filters%5BStateName%5D=${enc(stName)}&filters%5Byear%5D=${year}&filters%5Bmonth%5D=${monthParam}"
                records = executePageWithRetry(urlWithDate).records
                if (records.length() > 0) break
            }
            if (records.length() == 0) {
                for (stName in stateVariants) {
                    val urlStateOnly =
                        "${baseUrl}${KCC_RESOURCE_ID}?api-key=${enc(key)}&format=json&offset=0&limit=${safeLimit}" +
                            "&filters%5BStateName%5D=${enc(stName)}"
                    records = executePageWithRetry(urlStateOnly).records
                    if (records.length() > 0) break
                }
            }
            if (records.length() == 0) {
                val urlUnfiltered =
                    "${baseUrl}${KCC_RESOURCE_ID}?api-key=${enc(key)}&format=json&offset=0&limit=${safeLimit}"
                records = executePageWithRetry(urlUnfiltered).records
            }

            val parsed = buildList {
                for (i in 0 until records.length()) {
                    val obj = records.optJSONObject(i) ?: continue
                    val qText = obj.optAny("QueryText", "query_text", "querytext")
                    val ans = obj.optAny("KccAns", "kcc_ans", "kccans", "Answer")
                    if (qText.isBlank() && ans.isBlank()) continue
                    add(
                        KccQueryRecord(
                            id = "kcc_${i}_${obj.optAny("CreatedOn", "created_on", "createdon")}",
                            state = obj.optAny("StateName", "state_name", "statename", "State").ifBlank { state.displayName },
                            district = obj.optAny("DistrictName", "district_name", "districtname", "District").ifBlank { "General" },
                            block = obj.optAny("BlockName", "block_name", "blockname"),
                            crop = obj.optAny("Crop", "crop").ifBlank { "General" },
                            sector = obj.optAny("Sector", "sector"),
                            category = obj.optAny("Category", "category"),
                            queryType = obj.optAny("QueryType", "query_type", "querytype"),
                            queryText = qText,
                            answer = ans,
                            createdOn = obj.optAny("CreatedOn", "created_on", "createdon")
                        )
                    )
                }
            }
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeError(e, key)))
        }
    }

    suspend fun fetchAgmarknetPrices(
        state: TargetState,
        limit: Int = 500
    ): Result<List<AgmarknetPriceRecord>> = fetchAgmarknetBatch(state, limit).map { it.records }

    /**
     * Fetches paginated official AGMARKNET daily prices with retry/backoff, strict date validation,
     * deduplication, and provenance metadata (never fabricates arrivals or dates).
     */
    suspend fun fetchAgmarknetBatch(
        state: TargetState,
        pageSize: Int = 500,
        maxPages: Int = 4,
        commodityFilter: String? = null,
        marketFilter: String? = null,
        dateFilterIso: String? = null
    ): Result<AgmarknetFetchBatch> = withContext(Dispatchers.IO) {
        val key = apiKey()
        if (!isKeyConfigured()) return@withContext Result.failure(MissingDataGovKeyException())

        try {
            val stateParam = enc(state.displayName)
            val commodityQuery = commodityFilter?.trim()?.takeIf { it.isNotEmpty() }
                ?.let { "&filters%5Bcommodity%5D=${enc(it)}" }.orEmpty()
            val safePageSize = pageSize.coerceIn(20, 1000)
            val safeMaxPages = maxPages.coerceIn(1, 10)
            var activeFilterKey = "filters%5Bstate.keyword%5D"

            val seenKeys = HashSet<String>()
            val parsed = ArrayList<AgmarknetPriceRecord>()
            var skippedInvalid = 0
            var duplicates = 0
            var pagesFetched = 0

            for (pageIdx in 0 until safeMaxPages) {
                val offset = pageIdx * safePageSize
                var url = "${baseUrl}${AGMARKNET_RESOURCE_ID}?api-key=${enc(key)}&format=json" +
                    "&offset=$offset&limit=$safePageSize&$activeFilterKey=$stateParam$commodityQuery"
                var payload = executePageWithRetry(url)

                if (pageIdx == 0 && payload.records.length() == 0) {
                    activeFilterKey = "filters%5Bstate%5D"
                    url = "${baseUrl}${AGMARKNET_RESOURCE_ID}?api-key=${enc(key)}&format=json" +
                        "&offset=0&limit=$safePageSize&$activeFilterKey=$stateParam$commodityQuery"
                    payload = executePageWithRetry(url)
                }

                pagesFetched++
                val arr = payload.records
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val modal = obj.optAny("modal_price", "Modal_Price", "ModalPrice").replace(",", "").toDoubleOrNull()
                    if (modal == null || modal <= 0.0 || modal > 500_000.0) {
                        skippedInvalid++
                        continue
                    }
                    val rawDate = obj.optAny("arrival_date", "Arrival_Date", "ArrivalDate")
                    val isoDate = parseOfficialDateToIso(rawDate)
                    if (isoDate == null) {
                        skippedInvalid++
                        continue
                    }
                    val commodity = obj.optAny("commodity", "Commodity").trim()
                    if (commodity.isBlank()) {
                        skippedInvalid++
                        continue
                    }
                    val minP = (obj.optAny("min_price", "Min_Price", "MinPrice").replace(",", "").toDoubleOrNull() ?: modal)
                        .coerceAtLeast(0.0).coerceAtMost(modal)
                    val maxP = (obj.optAny("max_price", "Max_Price", "MaxPrice").replace(",", "").toDoubleOrNull() ?: modal)
                        .coerceAtLeast(modal).coerceAtMost(500_000.0)
                    val district = obj.optAny("district", "District").trim()
                    val market = obj.optAny("market", "Market").trim()
                    val dedupKey = "$isoDate|${district.lowercase(Locale.US)}|${market.lowercase(Locale.US)}|${commodity.lowercase(Locale.US)}"
                    if (!seenKeys.add(dedupKey)) {
                        duplicates++
                        continue
                    }
                    val rawArrivals = obj.optAny(
                        "arrivals", "Arrivals", "arrival_qty", "Arrival_Qty",
                        "arrivals_tonnes", "Arrivals_Tonnes", "arrival_quantity"
                    ).replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 }

                    parsed.add(
                        AgmarknetPriceRecord(
                            dateIso = isoDate,
                            state = obj.optAny("state", "State").ifBlank { state.displayName },
                            district = district,
                            market = market,
                            commodity = commodity,
                            variety = obj.optAny("variety", "Variety"),
                            grade = obj.optAny("grade", "Grade"),
                            minPrice = minP,
                            maxPrice = maxP,
                            modalPrice = modal,
                            arrivalsTonnes = rawArrivals,
                            sourceType = DataSourceType.OFFICIAL_API
                        )
                    )
                }

                val total = payload.total
                val reachedEnd = arr.length() < safePageSize ||
                    (total != null && (offset + arr.length()) >= total)
                if (reachedEnd) break
            }

            val finalRecords = if (!commodityFilter.isNullOrBlank() || !marketFilter.isNullOrBlank() || !dateFilterIso.isNullOrBlank()) {
                filterRecords(
                    records = parsed,
                    state = null,
                    commodityFilter = commodityFilter,
                    marketFilter = marketFilter,
                    fromDateIso = dateFilterIso,
                    toDateIso = dateFilterIso
                )
            } else parsed

            Result.success(
                AgmarknetFetchBatch(
                    records = finalRecords,
                    skippedInvalidRows = skippedInvalid,
                    duplicateRows = duplicates,
                    pagesFetched = pagesFetched,
                    fetchedAtEpochMs = System.currentTimeMillis(),
                    fromCache = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeError(e, key)))
        }
    }

    private suspend fun executePageWithRetry(url: String): PagePayload {
        var lastError: Exception? = null
        val attempts = maxRetries.coerceIn(1, 5)
        for (attempt in 0 until attempts) {
            try {
                return executeJsonPage(url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: NonRetryableHttpException) {
                throw e
            } catch (e: IOException) {
                lastError = e
                if (attempt < attempts - 1) {
                    delay(retryBaseDelayMs * (1L shl attempt))
                }
            }
        }
        throw lastError ?: IOException("Unable to reach data.gov.in after $attempts attempts.")
    }

    private fun executeJsonPage(url: String): PagePayload {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                when (response.code) {
                    401, 403 -> throw NonRetryableHttpException(
                        response.code,
                        "data.gov.in rejected the API key (HTTP ${response.code}). Verify DATA_GOV_API_KEY."
                    )
                    429 -> throw RetryableHttpException(
                        429,
                        "data.gov.in rate limit reached (HTTP 429). Wait a minute and retry."
                    )
                    500, 502, 503, 504 -> throw RetryableHttpException(
                        response.code,
                        "data.gov.in temporarily unavailable (HTTP ${response.code})."
                    )
                    else -> throw NonRetryableHttpException(
                        response.code,
                        "data.gov.in returned HTTP ${response.code}"
                    )
                }
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return PagePayload(JSONArray(), 0)
            val root = JSONObject(body)
            val total = if (root.has("total") && !root.isNull("total")) {
                root.optString("total").toIntOrNull() ?: root.optInt("total", -1).takeIf { it >= 0 }
            } else null
            return PagePayload(root.optJSONArray("records") ?: JSONArray(), total)
        }
    }

    private fun JSONObject.optAny(vararg candidates: String): String {
        for (c in candidates) {
            if (has(c) && !isNull(c)) {
                val v = optString(c, "").trim()
                if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
            }
        }
        val keys = keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (candidates.any { it.equals(k, ignoreCase = true) } && !isNull(k)) {
                val v = optString(k, "").trim()
                if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
            }
        }
        return ""
    }

    fun sanitizeError(e: Exception, key: String): String {
        val raw = e.localizedMessage ?: "Unable to reach data.gov.in right now."
        return if (key.isNotEmpty()) raw.replace(key, "[REDACTED]") else raw
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun currentYear(): Int =
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).get(Calendar.YEAR)

    private fun currentMonthNameLower(): String {
        val month = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).get(Calendar.MONTH)
        val names = listOf(
            "january", "february", "march", "april", "may", "june",
            "july", "august", "september", "october", "november", "december"
        )
        return names.getOrElse(month) { "december" }
    }
}
