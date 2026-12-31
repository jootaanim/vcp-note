package com.jootaanim.vcpnote

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

/** 기기 내부 SharedPreferences 저장소 — 시장 선택, 체크리스트, 백테스트 원금·수동 가격, 최신 공개 시세, picks.json 캐시. */
class VcpStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        // 앱 시작 시 마지막으로 받아 둔 picks.json 캐시가 있으면 내장 데이터 대신 적용한다.
        restorePicksFeed()
    }

    companion object {
        const val PREFS_NAME = "vcp_note_prefs"
        const val KEY_MARKET = "selected_market"
        const val KEY_PICK_COUNT = "pick_count"
        const val KEY_CHECK_PREFIX = "check_"
        const val KEY_PRINCIPAL_PREFIX = "bt_principal_"
        const val KEY_MANUAL_PREFIX = "bt_manual_"
        const val KEY_LIVE_PREFIX = "live_q_"
        const val KEY_LIVE_META_PREFIX = "live_meta_"
        const val KEY_PICKS_FEED = "picks_feed_raw"
        const val KEY_PICKS_FEED_AT = "picks_feed_fetched_at"
        const val CHECK_COUNT = 8

        fun isValidDate(date: String): Boolean {
            return try {
                LocalDate.parse(date)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    // ───── 시장 선택 ─────
    /** 아직 저장된 값이 없으면 기기 언어에 맞는 시장을 기본값으로 저장한다. */
    fun ensureMarket(locale: Locale = Locale.getDefault()): Market {
        val saved = Market.fromId(prefs.getString(KEY_MARKET, null))
        if (saved != null) return saved
        val def = defaultMarketForLocale(locale)
        prefs.edit().putString(KEY_MARKET, def.id).commit()
        return def
    }

    fun selectedMarket(locale: Locale = Locale.getDefault()): Market =
        Market.fromId(prefs.getString(KEY_MARKET, null)) ?: ensureMarket(locale)

    fun setMarket(market: Market) {
        prefs.edit().putString(KEY_MARKET, market.id).commit()
    }

    // ───── 종목 탭 표시 개수 (3 / 5 / 10 / 전체, 기본 5) ─────
    /** 저장된 값이 없거나 알 수 없으면 기본값 5개([PickCount.FIVE]). */
    fun pickCount(): PickCount =
        PickCount.fromKey(prefs.getString(KEY_PICK_COUNT, null)) ?: PickCount.DEFAULT

    fun setPickCount(count: PickCount) {
        prefs.edit().putString(KEY_PICK_COUNT, count.key).commit()
    }

    // ───── 체크리스트 ─────
    fun isChecked(index: Int): Boolean = prefs.getBoolean(KEY_CHECK_PREFIX + index, false)

    fun setChecked(index: Int, checked: Boolean) {
        prefs.edit().putBoolean(KEY_CHECK_PREFIX + index, checked).commit()
    }

    fun checkedCount(): Int = (1..CHECK_COUNT).count { isChecked(it) }

    fun resetChecklist() {
        val e = prefs.edit()
        for (i in 1..CHECK_COUNT) e.remove(KEY_CHECK_PREFIX + i)
        e.commit()
    }

    // ───── 백테스트 원금 (시장별) ─────
    fun principal(market: Market): Double {
        val raw = prefs.getString(KEY_PRINCIPAL_PREFIX + market.id, null)
        val v = raw?.toDoubleOrNull()
        return if (v != null && v > 0.0) v else AppData.spec(market).defaultPrincipal
    }

    fun setPrincipal(market: Market, value: Double) {
        prefs.edit().putString(KEY_PRINCIPAL_PREFIX + market.id, value.toString()).commit()
    }

    // ───── 수동 일별 가격 ─────
    private fun manualPrefix(market: Market) = KEY_MANUAL_PREFIX + market.id + "_"

    fun manualDays(market: Market): Map<String, Map<String, Double>> {
        val out = LinkedHashMap<String, Map<String, Double>>()
        val prefix = manualPrefix(market)
        for ((key, value) in prefs.all) {
            if (!key.startsWith(prefix)) continue
            val date = key.substring(prefix.length)
            if (!isValidDate(date)) continue
            val raw = value as? String ?: continue
            try {
                val obj = JSONObject(raw)
                val prices = LinkedHashMap<String, Double>()
                for (code in obj.keys()) {
                    if (obj.isNull(code)) continue
                    val p = obj.optDouble(code, Double.NaN)
                    if (!p.isNaN() && !p.isInfinite() && p > 0.0) prices[code] = p
                }
                // v1.0.5: 회차(스냅샷)마다 종목이 달라질 수 있어 저장된 종목을 그대로 돌려준다.
                // 선택된 회차에 없는 종목이 섞인 날은 BacktestScreen 이 걸러낸다.
                if (prices.isNotEmpty()) out[date] = prices
            } catch (_: Exception) {
                // 깨진 값은 건너뛴다
            }
        }
        return out
    }

    fun saveManualDay(market: Market, date: String, prices: Map<String, Double>) {
        val obj = JSONObject()
        for ((code, price) in prices) obj.put(code, price)
        prefs.edit().putString(manualPrefix(market) + date, obj.toString()).commit()
    }

    fun deleteManualDay(market: Market, date: String) {
        prefs.edit().remove(manualPrefix(market) + date).commit()
    }

    fun resetManualDays(market: Market) {
        val prefix = manualPrefix(market)
        val e = prefs.edit()
        for (key in prefs.all.keys) {
            if (key.startsWith(prefix)) e.remove(key)
        }
        e.commit()
    }

    // ───── 갱신 버튼으로 받아온 공개 시세 ─────
    private fun livePrefix(market: Market) = KEY_LIVE_PREFIX + market.id + "_"

    /** 시장의 갱신 시세를 통째로 교체해 저장한다. 저장된 값은 기존 검증 데이터 위에 덮어 보여 준다. */
    fun saveLiveQuotes(market: Market, result: QuoteFetchResult) {
        val e = prefs.edit()
        val prefix = livePrefix(market)
        for (key in prefs.all.keys) {
            if (key.startsWith(prefix)) e.remove(key)
        }
        for ((code, q) in result.quotes) {
            val obj = JSONObject()
            obj.put("price", q.price)
            obj.put("changePct", q.changePct)
            q.volumeRatio?.let { obj.put("volumeRatio", it) }
            obj.put("quoteDate", q.quoteDate)
            q.dayHigh?.let { obj.put("dayHigh", it) }
            q.dayLow?.let { obj.put("dayLow", it) }
            obj.put("marketOpen", q.marketOpen)
            q.ma50?.let { obj.put("ma50", it) }
            q.ma150?.let { obj.put("ma150", it) }
            q.ma200?.let { obj.put("ma200", it) }
            q.conditions?.let { obj.put("conditions", it) }
            if (q.contractions.isNotEmpty()) {
                val arr = org.json.JSONArray()
                for (d in q.contractions) arr.put(d)
                obj.put("contractions", arr)
            }
            q.pivot?.let { obj.put("pivot", it) }
            q.stop?.let { obj.put("stop", it) }
            q.target?.let { obj.put("target", it) }
            q.qualified?.let { obj.put("qualified", it) }
            e.putString(prefix + code, obj.toString())
        }
        val meta = JSONObject()
        meta.put("fetchedAtMillis", result.fetchedAtMillis)
        meta.put("quoteDate", result.quotes.values.map { it.quoteDate }.maxOrNull() ?: "")
        meta.put("count", result.quotes.size)
        meta.put("marketOpen", result.quotes.values.any { it.marketOpen })
        e.putString(KEY_LIVE_META_PREFIX + market.id, meta.toString())
        e.commit()
    }

    fun liveQuotes(market: Market): Map<String, LiveQuote> {
        val out = LinkedHashMap<String, LiveQuote>()
        val prefix = livePrefix(market)
        for ((key, value) in prefs.all) {
            if (!key.startsWith(prefix)) continue
            val code = key.substring(prefix.length)
            val raw = value as? String ?: continue
            try {
                val obj = JSONObject(raw)
                val price = obj.optDouble("price", Double.NaN)
                val changePct = obj.optDouble("changePct", Double.NaN)
                val quoteDate = obj.optString("quoteDate", "")
                if (price.isNaN() || price <= 0.0 || changePct.isNaN() || quoteDate.isEmpty()) continue
                out[code] = LiveQuote(
                    price = price,
                    changePct = changePct,
                    volumeRatio = if (obj.has("volumeRatio")) obj.optDouble("volumeRatio", Double.NaN).takeIf { !it.isNaN() } else null,
                    quoteDate = quoteDate,
                    dayHigh = if (obj.has("dayHigh")) obj.optDouble("dayHigh", Double.NaN).takeIf { !it.isNaN() } else null,
                    dayLow = if (obj.has("dayLow")) obj.optDouble("dayLow", Double.NaN).takeIf { !it.isNaN() } else null,
                    marketOpen = obj.optBoolean("marketOpen", false),
                    ma50 = optOptDouble(obj, "ma50"),
                    ma150 = optOptDouble(obj, "ma150"),
                    ma200 = optOptDouble(obj, "ma200"),
                    conditions = if (obj.has("conditions") && !obj.isNull("conditions")) obj.optInt("conditions", 0) else null,
                    contractions = optContractions(obj.optJSONArray("contractions")),
                    pivot = optOptDouble(obj, "pivot"),
                    stop = optOptDouble(obj, "stop"),
                    target = optOptDouble(obj, "target"),
                    qualified = optOptBool(obj, "qualified"),
                )
            } catch (_: Exception) {
                // 깨진 값은 건너뛴다
            }
        }
        return out
    }

    fun liveMeta(market: Market): LiveMeta? {
        val raw = prefs.getString(KEY_LIVE_META_PREFIX + market.id, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            val t = obj.optLong("fetchedAtMillis", 0L)
            val date = obj.optString("quoteDate", "")
            val count = obj.optInt("count", 0)
            if (t <= 0L || date.isEmpty() || count <= 0) null
            else LiveMeta(t, date, count, obj.optBoolean("marketOpen", false))
        } catch (_: Exception) {
            null
        }
    }

    private fun optContractions(arr: org.json.JSONArray?): List<Double> {
        if (arr == null) return emptyList()
        val out = ArrayList<Double>()
        for (i in 0 until arr.length()) {
            val v = arr.optDouble(i, Double.NaN)
            if (!v.isNaN() && !v.isInfinite() && v > 0.0) out += v
        }
        return out
    }

    private fun optOptDouble(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val v = obj.optDouble(key, Double.NaN)
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    private fun optOptBool(obj: JSONObject, key: String): Boolean? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return obj.optBoolean(key)
    }

    fun clearLiveQuotes(market: Market) {
        val prefix = livePrefix(market)
        val e = prefs.edit()
        for (key in prefs.all.keys) {
            if (key.startsWith(prefix) || key == KEY_LIVE_META_PREFIX + market.id) e.remove(key)
        }
        e.commit()
    }

    // ───── picks.json 캐시 (매일 자동 스캔 추천) ─────

    /** picks.json 원문과 수신 시각을 저장하고 즉시 시장별 추천으로 적용한다. */
    fun savePicksFeed(raw: String, fetchedAtMillis: Long) {
        prefs.edit()
            .putString(KEY_PICKS_FEED, raw)
            .putLong(KEY_PICKS_FEED_AT, fetchedAtMillis)
            .commit()
        AppData.applyFeed(PicksFeedParser.parse(raw), fetchedAtMillis)
    }

    /** 저장된 picks.json 캐시를 읽어 적용한다. 깨졌거나 없으면 내장 데이터를 쓴다. */
    fun restorePicksFeed() {
        val raw = prefs.getString(KEY_PICKS_FEED, null)
        val at = prefs.getLong(KEY_PICKS_FEED_AT, 0L)
        AppData.applyFeed(PicksFeedParser.parse(raw), at)
    }

    fun picksFeedFetchedAt(): Long = prefs.getLong(KEY_PICKS_FEED_AT, 0L)

    fun clearPicksFeed() {
        prefs.edit().remove(KEY_PICKS_FEED).remove(KEY_PICKS_FEED_AT).commit()
        AppData.applyFeed(null, 0L)
    }
}
