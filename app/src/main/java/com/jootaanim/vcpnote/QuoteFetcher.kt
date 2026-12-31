package com.jootaanim.vcpnote

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 시장 하나의 공개 시세 조회 결과 (실패 시 null — 지어낸 수치는 절대 만들지 않는다). */
data class QuoteFetchResult(
    val quotes: Map<String, LiveQuote>,
    val fetchedAtMillis: Long,
)

/** Yahoo chart 일봉 1개(거래소 현지 날짜 기준). */
data class DailyBar(
    val date: String,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double?,
)

/**
 * 공개 시세 엔드포인트 조회 — 10개국 모두 Yahoo Finance chart JSON API 사용.
 *
 * - URL: https://query1.finance.yahoo.com/v8/finance/chart/{symbol}?interval=1d&range=1y
 *   (1년 일봉 — 50·150·200일선, 200일선 1개월 상승, 52주 고저, 6·12개월 상대강도, VCP 수축 파동에 필요)
 * - 가격: meta.regularMarketPrice(없으면 마지막 일봉 종가), 등락률: meta.regularMarketChangePercent
 * - 일별 고가·저가·종가·거래량으로 8대 추세 조건과 VCP 를 그 자리에서 다시 계산한다:
 *   - 8대 조건: ①주가>150·200일선 ②150>200일선 ③200일선 1개월 상승 ④50>150·200일선
 *     ⑤주가>50일선 ⑥52주 저가 대비 +30% ⑦52주 고가 대비 −25% 이내 ⑧6·12개월 수익률 모두 양수
 *   - VCP: 최근 65거래일 지그재그 스윙에서 최근 2~3개 수축 파동이 갈수록 좁아지고(최종 ≤12%),
 *     거래량 수축비(5일 평균 ÷ 50일 평균) ≤ 0.85, 종가가 피봇 −10%~+3% 안
 *   - 손절가 = 마지막 수축 저점(최대 −7.5% 로 제한), 목표가 = 피봇 + 3R
 * - 조회 날짜: meta.regularMarketTime + gmtoffset (거래소 현지 날짜) — 장마감 후면 당일 종가 날짜
 * - 장중 여부: currentTradingPeriod.regular.start ≤ 지금 < end (true 면 "장중", false 면 "당일 종가")
 *
 * 시장의 종목 중 하나라도 실패하면 전체 실패(null)로 처리해, 일부만 새 값으로 섞이지 않게 한다.
 */
object QuoteFetcher {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    private const val CONNECT_TIMEOUT_MS = 6000
    private const val READ_TIMEOUT_MS = 6000

    /** 8대 조건 + VCP 계산에 필요한 최소 일봉 수(스캐너 tools/scan.py 의 MIN_BARS 와 동일). */
    const val MIN_BARS = VcpRules.MIN_BARS

    /** 테스트 전용 훅 — 실제 네트워크 대신 고정 응답을 돌려준다. 실제 앱에서는 항상 null. */
    internal var testOverride: ((Market, List<StockPick>) -> Map<String, LiveQuote>?)? = null

    internal fun resetTestOverride() {
        testOverride = null
    }

    /** 시장의 모든 종목 시세를 조회한다. 하나라도 실패하면 null. */
    fun fetch(
        market: Market,
        picks: List<StockPick>,
        nowMillis: Long = System.currentTimeMillis(),
    ): QuoteFetchResult? {
        if (picks.isEmpty()) return null
        val override = testOverride
        if (override != null) {
            val q = override(market, picks) ?: return null
            if (picks.any { q[it.code] == null }) return null
            return QuoteFetchResult(q, nowMillis)
        }
        val out = LinkedHashMap<String, LiveQuote>()
        for (pick in picks) {
            val quote = fetchPick(market, pick.code, nowMillis) ?: return null
            out[pick.code] = quote
        }
        return QuoteFetchResult(out, nowMillis)
    }

    /** 시장·코드 → Yahoo Finance 심볼 후보. 한국은 KOSPI(.KS) → KOSDAQ(.KQ) 순으로 시도한다. */
    fun symbolCandidates(market: Market, code: String): List<String> {
        val c = code.trim().uppercase(Locale.US)
        return when (market) {
            Market.KR -> listOf("$c.KS", "$c.KQ")
            Market.JP -> listOf("$c.T")
            Market.US -> listOf(c)
            Market.TW -> listOf("$c.TW")
            Market.BR -> listOf("$c.SA")
            Market.DE -> listOf("$c.DE")
            Market.FR -> listOf("$c.PA")
            Market.ES -> listOf("$c.MC")
            Market.ID -> listOf("$c.JK")
            Market.VN -> listOf("$c.VN")
        }
    }

    fun chartUrl(symbol: String, nowMillis: Long = System.currentTimeMillis()): String =
        "https://query1.finance.yahoo.com/v8/finance/chart/$symbol?interval=1d&range=1y&_=$nowMillis"

    private fun fetchPick(market: Market, code: String, nowMillis: Long): LiveQuote? {
        for (symbol in symbolCandidates(market, code)) {
            val body = httpGet(chartUrl(symbol, nowMillis)) ?: continue
            val quote = parseYahooChart(body, nowMillis) ?: continue
            return quote
        }
        return null
    }

    private fun httpGet(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Cache-Control", "no-cache")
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

    /** Yahoo Finance chart JSON 응답 1건을 LiveQuote 로 변환한다. 형식이 다르거나 값이 없으면 null. */
    fun parseYahooChart(body: String, nowMillis: Long): LiveQuote? {
        return try {
            val chart = JSONObject(body).optJSONObject("chart") ?: return null
            val result = chart.optJSONArray("result")?.optJSONObject(0) ?: return null
            val meta = result.optJSONObject("meta") ?: return null
            // 같은 코드의 다른 상품(펀드·ETF 등)이 잡히는 것을 막는다 — 주식(EQUITY)만 받는다.
            val instrumentType = meta.optString("instrumentType", "")
            if (instrumentType.isNotEmpty() && instrumentType != "EQUITY") return null

            val gmtoffsetSec = meta.optLong("gmtoffset", 0L)
            val bars = parseBars(result, gmtoffsetSec)

            val metaPrice = meta.optDouble("regularMarketPrice", Double.NaN)
                .takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
            val price = metaPrice ?: bars.lastOrNull()?.close ?: return null

            val regTimeSec = meta.optLong("regularMarketTime", 0L)
            val quoteEpochSec = if (regTimeSec > 0L) regTimeSec else nowMillis / 1000L
            val quoteDate = formatDate((quoteEpochSec + gmtoffsetSec) * 1000L)

            val changePct = meta.optDouble("regularMarketChangePercent", Double.NaN).let {
                if (!it.isNaN() && !it.isInfinite()) it else computeChangePct(bars, quoteDate, price)
            } ?: return null

            val lastBar = bars.lastOrNull()
            val dayHigh = meta.optDouble("regularMarketDayHigh", Double.NaN)
                .takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
                ?: lastBar?.takeIf { it.date == quoteDate }?.high
            val dayLow = meta.optDouble("regularMarketDayLow", Double.NaN)
                .takeIf { !it.isNaN() && !it.isInfinite() && it > 0.0 }
                ?: lastBar?.takeIf { it.date == quoteDate }?.low

            val regular = meta.optJSONObject("currentTradingPeriod")?.optJSONObject("regular")
            val start = regular?.optLong("start", 0L) ?: 0L
            val end = regular?.optLong("end", 0L) ?: 0L
            val nowSec = nowMillis / 1000L
            val marketOpen = start > 0L && end > start && nowSec in start until end

            val eval = evaluateBars(bars, price)

            LiveQuote(
                price = price,
                changePct = changePct,
                volumeRatio = eval?.dryUp,
                quoteDate = quoteDate,
                dayHigh = dayHigh,
                dayLow = dayLow,
                marketOpen = marketOpen,
                ma50 = eval?.ma50,
                ma150 = eval?.ma150,
                ma200 = eval?.ma200,
                conditions = eval?.passed,
                contractions = eval?.contractions ?: emptyList(),
                pivot = eval?.pivot,
                stop = eval?.stop,
                target = eval?.target,
                qualified = eval?.qualified,
            )
        } catch (_: Exception) {
            null
        }
    }

    /** indicators.quote[0] 의 일별 시가·고가·저가·종가·거래량을 DailyBar 목록으로 만든다. */
    private fun parseBars(result: JSONObject, gmtoffsetSec: Long): List<DailyBar> {
        val timestamps = result.optJSONArray("timestamp") ?: return emptyList()
        val quote = result.optJSONObject("indicators")?.optJSONArray("quote")?.optJSONObject(0)
            ?: return emptyList()
        val opens = quote.optJSONArray("open")
        val highs = quote.optJSONArray("high")
        val lows = quote.optJSONArray("low")
        val closes = quote.optJSONArray("close")
        val volumes = quote.optJSONArray("volume")
        val n = minOf(
            timestamps.length(),
            opens?.length() ?: 0,
            highs?.length() ?: 0,
            lows?.length() ?: 0,
            closes?.length() ?: 0,
        )
        val out = ArrayList<DailyBar>(n)
        for (i in 0 until n) {
            val c = optDoubleAt(closes, i) ?: continue
            val o = optDoubleAt(opens, i) ?: continue
            val h = optDoubleAt(highs, i) ?: continue
            val l = optDoubleAt(lows, i) ?: continue
            if (c <= 0.0 || o <= 0.0 || h <= 0.0 || l <= 0.0) continue
            val ts = timestamps.optLong(i, 0L)
            if (ts <= 0L) continue
            out.add(
                DailyBar(
                    date = formatDate((ts + gmtoffsetSec) * 1000L),
                    open = o,
                    high = h,
                    low = l,
                    close = c,
                    volume = optDoubleAt(volumes, i)?.takeIf { it > 0.0 },
                )
            )
        }
        return out
    }

    private fun optDoubleAt(arr: JSONArray?, index: Int): Double? {
        if (arr == null || index < 0 || index >= arr.length() || arr.isNull(index)) return null
        val v = arr.optDouble(index, Double.NaN)
        return if (v.isNaN() || v.isInfinite()) null else v
    }

    /** 일별 종가 배열에서 등락률을 계산한다(meta 에 값이 없을 때만). */
    private fun computeChangePct(bars: List<DailyBar>, quoteDate: String, price: Double): Double? {
        if (bars.isEmpty()) return null
        val prev = if (bars.last().date == quoteDate) bars.getOrNull(bars.size - 2) else bars.last()
        if (prev == null || prev.close <= 0.0) return null
        return (price - prev.close) / prev.close * 100.0
    }

    /**
     * 일봉으로 8대 추세 조건과 VCP 를 다시 계산한다.
     * 봉이 220개 미만이면 null(추정값을 만들지 않는다).
     * 스캐너 tools/scan.py 의 analyze() 와 같은 공식이다.
     */
    fun evaluateBars(bars: List<DailyBar>, price: Double): VcpRules.Eval? {
        if (bars.size < MIN_BARS) return null
        return VcpRules.evaluate(
            highs = bars.map { it.high },
            lows = bars.map { it.low },
            closes = bars.map { it.close },
            volumes = bars.map { it.volume },
            price = price,
        )
    }

    private fun formatDate(epochMillis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(epochMillis))
    }
}
