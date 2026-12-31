package com.jootaanim.vcpnote

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.OffsetDateTime

/** picks.json 한 시장의 최신 추천. */
data class FeedMarket(
    val market: Market,
    val asOfDate: String,
    val stale: Boolean,
    val lastError: String?,
    val note: String?,
    val candidatesCount: Int?,
    val picks: List<StockPick>,
    /** today_close = 당일 종가 반영, prev_close = 직전 확정 종가 기준, null = 구버전 피드. */
    val asOfBasis: String? = null,
)

/** history 회차의 일별 추적 1일 — close/high/low 배열은 그 회차 picks 순서와 같다. */
data class FeedTrackDay(
    val date: String,
    val close: List<Double>,
    val high: List<Double>,
    val low: List<Double>,
)

/** picks.json history 의 추천 회차 1개(과거 추천 + 일별 종가 추적). */
data class FeedHistoryRound(
    val id: String,
    val market: Market,
    val asOfDate: String,
    /** 스캐너가 매긴 회차 번호(오래된 것 = 1). 없거나 이상하면 AppData 가 순서대로 다시 매긴다. */
    val round: Int?,
    /** builtin(내장 검증값) | scan(자동 스캔). */
    val source: String?,
    val note: String?,
    val updatedAt: String?,
    val picks: List<StockPick>,
    val track: List<FeedTrackDay>,
)

/** 매일 자동 스캐너가 GitHub Pages 에 게시하는 picks.json 전체. */
data class PicksFeed(
    val schemaVersion: Int,
    val generatedAtMillis: Long,
    val generatedAtText: String,
    val markets: Map<Market, FeedMarket>,
    /** 누적 히스토리 회차(시장별). 없거나 깨진 항목은 비어 있거나 건너뛴다. */
    val history: List<FeedHistoryRound> = emptyList(),
) {
    fun historyFor(market: Market): List<FeedHistoryRound> = history.filter { it.market == market }

    /**
     * 이 시장에서 시세를 조회해야 할 종목 — 최신 추천 + 모든 과거 회차 종목을 코드 기준 중복 없이 모은다.
     * 첫 등장(최신 추천 우선)의 StockPick 을 유지한다.
     */
    fun picksForQuotes(market: Market): List<StockPick> {
        val out = LinkedHashMap<String, StockPick>()
        markets[market]?.picks?.forEach { out.putIfAbsent(it.code, it) }
        for (h in historyFor(market)) {
            for (p in h.picks) out.putIfAbsent(p.code, p)
        }
        return out.values.toList()
    }
}

/**
 * picks.json 스키마 검증·파싱.
 *
 * - 최상위: `schemaVersion == 1`, `generatedAt`(ISO-8601), `markets` 객체.
 * - 시장별: `asOfDate`(yyyy-MM-dd), `picks` 배열. 각 pick 은 ticker/name/price/changePct/
 *   stopPrice/targetPrice 가 유효해야 한다(0 이하·NaN·손절가 ≥ 진입가 등 거부).
 * - 한 시장 항목이 깨져 있으면 그 시장만 건너뛰고 나머지 시장은 받아들인다.
 * - 받아들일 수 있는 시장이 하나도 없거나 스키마 버전·생성 시각이 잘못되면 null
 *   → 호출 쪽은 기존 캐시/내장 데이터를 그대로 유지한다.
 */
object PicksFeedParser {

    fun parse(body: String?): PicksFeed? {
        if (body.isNullOrBlank()) return null
        return try {
            val root = JSONObject(body)
            val schema = root.optInt("schemaVersion", -1)
            if (schema != 1) return null
            val generatedText = root.optString("generatedAt", "").trim()
            if (generatedText.isEmpty()) return null
            val generatedMillis = parseIsoMillis(generatedText) ?: return null
            val marketsObj = root.optJSONObject("markets") ?: return null

            val out = LinkedHashMap<Market, FeedMarket>()
            for (market in Market.displayOrder) {
                val obj = marketsObj.optJSONObject(market.id) ?: continue
                val fm = parseMarket(market, obj) ?: continue
                out[market] = fm
            }
            if (out.isEmpty()) return null
            val history = parseHistory(root.optJSONArray("history"))
            PicksFeed(
                schemaVersion = schema,
                generatedAtMillis = generatedMillis,
                generatedAtText = generatedText,
                markets = out,
                history = history,
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseMarket(market: Market, obj: JSONObject): FeedMarket? {
        val asOfDate = obj.optString("asOfDate", "").trim()
        if (!VcpStore.isValidDate(asOfDate)) return null
        val picksArr = obj.optJSONArray("picks") ?: return null
        val picks = ArrayList<StockPick>()
        for (i in 0 until picksArr.length()) {
            val p = picksArr.optJSONObject(i) ?: return null
            picks += parsePick(p) ?: return null
        }
        val note = obj.optString("note", "").takeIf { it.isNotBlank() && !obj.isNull("note") }
        val lastError = obj.optString("lastError", "").takeIf { it.isNotBlank() && !obj.isNull("lastError") }
        val stale = obj.optBoolean("stale", false) || obj.optString("status", "ok") == "stale"
        val candidates = if (obj.has("candidatesCount") && !obj.isNull("candidatesCount")) {
            obj.optInt("candidatesCount", 0).takeIf { it > 0 }
        } else null
        return FeedMarket(
            market = market,
            asOfDate = asOfDate,
            stale = stale,
            lastError = lastError,
            note = note,
            candidatesCount = candidates,
            picks = picks,
            asOfBasis = obj.optString("asOfBasis", "").takeIf {
                it == "today_close" || it == "prev_close"
            },
        )
    }

    /** history 배열 — 깨진 회차는 조용히 건너뛰고 정상 회차만 돌려준다(절대 예외로 전체를 버리지 않는다). */
    private fun parseHistory(arr: org.json.JSONArray?): List<FeedHistoryRound> {
        if (arr == null) return emptyList()
        val out = ArrayList<FeedHistoryRound>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val round = try {
                parseHistoryRound(obj)
            } catch (_: Exception) {
                null
            }
            if (round != null) out += round
        }
        return out
    }

    private fun parseHistoryRound(obj: JSONObject): FeedHistoryRound? {
        val market = Market.fromId(obj.optString("market", "").trim()) ?: return null
        val asOfDate = obj.optString("asOfDate", "").trim()
        if (!VcpStore.isValidDate(asOfDate)) return null
        val picksArr = obj.optJSONArray("picks") ?: return null
        val picks = ArrayList<StockPick>()
        for (i in 0 until picksArr.length()) {
            val p = picksArr.optJSONObject(i) ?: return null
            picks += parsePick(p, lenient = true) ?: return null
        }
        if (picks.isEmpty()) return null
        val id = obj.optString("id", "").trim().ifEmpty { "scan-${market.id}-$asOfDate" }
        val round = if (obj.has("round") && !obj.isNull("round")) {
            obj.optInt("round", 0).takeIf { it > 0 }
        } else null
        val source = obj.optString("source", "").takeIf { it == "builtin" || it == "scan" }
        val note = obj.optString("note", "").takeIf { it.isNotBlank() && !obj.isNull("note") }
        val updatedAt = obj.optString("updatedAt", "").takeIf { it.isNotBlank() && !obj.isNull("updatedAt") }
        val track = parseTrack(obj.optJSONArray("track"), asOfDate, picks.size)
        return FeedHistoryRound(
            id = id,
            market = market,
            asOfDate = asOfDate,
            round = round,
            source = source,
            note = note,
            updatedAt = updatedAt,
            picks = picks,
            track = track,
        )
    }

    /** track: [{date, close:[..], high:[..], low:[..]}] — picks 순서와 같은 길이, 날짜 오름차순 중복 제거. */
    private fun parseTrack(arr: org.json.JSONArray?, asOfDate: String, n: Int): List<FeedTrackDay> {
        if (arr == null || n <= 0) return emptyList()
        val byDate = java.util.TreeMap<String, FeedTrackDay>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val date = o.optString("date", "").trim()
            if (!VcpStore.isValidDate(date) || date <= asOfDate) continue
            val close = parsePriceArray(o.optJSONArray("close"), n) ?: continue
            val high = parsePriceArray(o.optJSONArray("high"), n) ?: close
            val low = parsePriceArray(o.optJSONArray("low"), n) ?: close
            byDate[date] = FeedTrackDay(date = date, close = close, high = high, low = low)
        }
        return byDate.values.toList()
    }

    private fun parsePriceArray(arr: org.json.JSONArray?, n: Int): List<Double>? {
        if (arr == null || arr.length() != n) return null
        val out = ArrayList<Double>(n)
        for (i in 0 until n) {
            if (arr.isNull(i)) return null
            val v = arr.optDouble(i, Double.NaN)
            if (v.isNaN() || v.isInfinite() || v <= 0.0) return null
            out += v
        }
        return out
    }

    /**
     * 종목 1개 파싱. lenient=true(history 회차)면 changePct·volRatio 가 없어도 0.0 으로 받아들인다
     * — history 의 compact pick 은 일부 선택 필드를 생략할 수 있다.
     *
     * 필수: ticker/name/price/stopPrice/targetPrice. pivot 이 없으면 price 를 피봇으로 본다.
     * 손절가는 피봇보다 낮아야 하고, 목표가는 피봇보다 높아야 한다.
     */
    private fun parsePick(p: JSONObject, lenient: Boolean = false): StockPick? {
        val ticker = p.optString("ticker", "").trim()
        val name = p.optString("name", "").trim()
        if (ticker.isEmpty() || name.isEmpty()) return null
        val price = finite(p, "price") ?: return null
        if (price <= 0.0) return null
        val changePct = finite(p, "changePct") ?: if (lenient) 0.0 else return null
        val stop = finite(p, "stopPrice") ?: return null
        val target = finite(p, "targetPrice") ?: return null
        val pivot = (finite(p, "pivot") ?: price).takeIf { it > 0.0 } ?: return null
        if (stop <= 0.0 || stop >= pivot) return null
        if (target <= pivot) return null
        val volRatio = finite(p, "volRatio") ?: if (lenient) 0.0 else return null
        if (volRatio < 0.0) return null
        val conditions = p.optInt("conditions", 8).coerceIn(0, 8)
        val contractions = parseContractions(p.optJSONArray("contractions"))
        val rsScore = finite(p, "rsScore")
        val match = if (p.optString("match", "NEAR").equals("PERFECT", ignoreCase = true)) {
            MatchLevel.PERFECT
        } else {
            MatchLevel.NEAR
        }
        val reason = p.optString("reason", "").takeIf { it.isNotBlank() && !p.isNull("reason") }
        return StockPick(
            code = ticker,
            name = name,
            entry = price,
            stop = stop,
            target = target,
            changePct = changePct,
            volRatio = volRatio,
            match = match,
            conditions = conditions,
            pivot = pivot,
            contractions = contractions,
            rsScore = rsScore,
            reason = reason,
        )
    }

    /** contractions 배열(수축 파동 폭 %, 최대 5개) — 깨진 값은 조용히 건너뛴다. */
    private fun parseContractions(arr: org.json.JSONArray?): List<Double> {
        if (arr == null) return emptyList()
        val out = ArrayList<Double>()
        for (i in 0 until arr.length()) {
            if (arr.isNull(i)) continue
            val v = arr.optDouble(i, Double.NaN)
            if (v.isNaN() || v.isInfinite() || v <= 0.0 || v > 100.0) continue
            out += v
            if (out.size >= 5) break
        }
        return out
    }

    private fun finite(obj: JSONObject, key: String): Double? {
        if (!obj.has(key) || obj.isNull(key)) return null
        val v = obj.optDouble(key, Double.NaN)
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    /** ISO-8601(with offset) → epoch millis. 오프셋이 없으면 UTC 로 본다. */
    fun parseIsoMillis(text: String): Long? {
        return try {
            OffsetDateTime.parse(text).toInstant().toEpochMilli()
        } catch (_: Exception) {
            try {
                java.time.LocalDateTime.parse(text).toInstant(java.time.ZoneOffset.UTC).toEpochMilli()
            } catch (_: Exception) {
                null
            }
        }
    }
}

/**
 * picks.json 조회 — GitHub Pages `https://jootaanim.github.io/vcp-note/picks.json`.
 * 실패(네트워크/HTTP != 200) 시 null. 지어낸 데이터로 대체하지 않는다.
 */
object PicksFetcher {

    const val URL = "https://jootaanim.github.io/vcp-note/picks.json"

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    private const val CONNECT_TIMEOUT_MS = 6000
    private const val READ_TIMEOUT_MS = 8000

    /** 테스트 전용 훅 — 실제 네트워크 대신 고정 본문을 돌려준다. 실제 앱에서는 항상 null. */
    internal var testOverride: (() -> String?)? = null

    /** 마지막으로 요청한(캐시 우회 쿼리가 붙은) URL — 테스트에서 확인용. */
    internal var lastRequestUrl: String? = null

    internal fun resetTestOverride() {
        testOverride = null
        lastRequestUrl = null
    }

    /** 어떤 캐시에도 걸리지 않도록 매 요청에 현재 시각을 쿼리(`?t=`)로 붙인다. */
    fun cacheBustedUrl(baseUrl: String = URL, token: Long = System.currentTimeMillis()): String =
        baseUrl + (if (baseUrl.contains("?")) "&" else "?") + "t=" + token

    fun fetch(url: String = URL, nowMillis: Long = System.currentTimeMillis()): String? {
        val requestUrl = cacheBustedUrl(url, nowMillis)
        lastRequestUrl = requestUrl
        val override = testOverride
        if (override != null) return override()
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(requestUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
            }
            if (conn.responseCode != 200) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Exception) {
            null
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Exception) {
                // 무시
            }
        }
    }
}
