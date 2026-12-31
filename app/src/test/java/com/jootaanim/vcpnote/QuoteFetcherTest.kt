package com.jootaanim.vcpnote

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Yahoo Finance chart 일봉 파싱 + 8대 조건·VCP 재평가 테스트. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class QuoteFetcherTest {

    private fun series(): Triple<List<Double>, List<Double>, List<Double>> {
        val closes = ArrayList<Double>()
        val highs = ArrayList<Double>()
        val lows = ArrayList<Double>()
        fun add(c: Double) {
            closes += c; highs += c * 1.002; lows += c * 0.998
        }
        fun ramp(from: Double, to: Double, bars: Int) {
            for (k in 1..bars) add(from + (to - from) * k / bars)
        }
        add(55.0)
        ramp(55.0, 70.0, 100)
        ramp(70.0, 130.0, 95)
        ramp(130.0, 106.0, 22)
        ramp(106.0, 118.0, 6)
        ramp(118.0, 107.0, 12)
        ramp(107.0, 112.0, 5)
        ramp(112.0, 106.5, 8)
        ramp(106.5, 111.4, 11)
        return Triple(highs, lows, closes)
    }

    private fun yahooChart(
        bars: Int = 260,
        instrumentType: String = "EQUITY",
        lastPrice: Double = 111.4,
        gmtoffset: Long = 32400L,
        regularStart: Long = 0L,
        regularEnd: Long = 0L,
    ): String {
        val (h, l, c) = series()
        val ts = JSONArray()
        val opens = JSONArray()
        val highs = JSONArray()
        val lows = JSONArray()
        val closes = JSONArray()
        val volumes = JSONArray()
        val baseEpoch = 1764547200L // 2025-12-01T00:00:00Z 부근
        val startIdx = c.size - bars
        for (i in startIdx until c.size) {
            ts.put(baseEpoch + i * 86400L)
            opens.put(c[i] * 0.999)
            highs.put(h[i])
            lows.put(l[i])
            closes.put(c[i])
            volumes.put(if (i >= c.size - 5) 400.0 else 1000.0)
        }
        val quote = JSONObject()
            .put("open", opens).put("high", highs).put("low", lows).put("close", closes).put("volume", volumes)
        val indicators = JSONObject().put("quote", JSONArray().put(quote))
        val lastEpoch = baseEpoch + (c.size - 1) * 86400L + gmtoffset
        val meta = JSONObject()
            .put("symbol", "TEST.KS")
            .put("instrumentType", instrumentType)
            .put("currency", "KRW")
            .put("gmtoffset", gmtoffset)
            .put("regularMarketPrice", lastPrice)
            .put("regularMarketChangePercent", 1.5)
            .put("regularMarketTime", lastEpoch - gmtoffset)
            .put("regularMarketDayHigh", lastPrice * 1.01)
            .put("regularMarketDayLow", lastPrice * 0.99)
            .put("regularMarketVolume", 500)
            .put("currentTradingPeriod", JSONObject().put("regular", JSONObject().put("start", regularStart).put("end", regularEnd)))
            .put("longName", "테스트종목")
        val result = JSONObject()
            .put("meta", meta)
            .put("timestamp", ts)
            .put("indicators", indicators)
        val chart = JSONObject().put("result", JSONArray().put(result)).put("error", JSONObject.NULL)
        return JSONObject().put("chart", chart).toString()
    }

    @Test
    fun symbolCandidates_andChartUrl() {
        assertEquals(listOf("005930.KS", "005930.KQ"), QuoteFetcher.symbolCandidates(Market.KR, "005930"))
        assertEquals(listOf("7203.T"), QuoteFetcher.symbolCandidates(Market.JP, "7203"))
        assertEquals(listOf("AAPL"), QuoteFetcher.symbolCandidates(Market.US, "aapl"))
        assertEquals(listOf("2330.TW"), QuoteFetcher.symbolCandidates(Market.TW, "2330"))
        assertEquals(listOf("PETR4.SA"), QuoteFetcher.symbolCandidates(Market.BR, "PETR4"))
        assertEquals(listOf("SAP.DE"), QuoteFetcher.symbolCandidates(Market.DE, "SAP"))
        assertEquals(listOf("MC.PA"), QuoteFetcher.symbolCandidates(Market.FR, "MC"))
        assertEquals(listOf("SAN.MC"), QuoteFetcher.symbolCandidates(Market.ES, "SAN"))
        assertEquals(listOf("BBCA.JK"), QuoteFetcher.symbolCandidates(Market.ID, "BBCA"))
        assertEquals(listOf("VNM.VN"), QuoteFetcher.symbolCandidates(Market.VN, "VNM"))
        val url = QuoteFetcher.chartUrl("AAPL", 777L)
        assertTrue(url.contains("interval=1d"))
        assertTrue(url.contains("range=1y"))
        assertTrue(url.endsWith("_=777"))
    }

    @Test
    fun parseYahooChart_evaluatesEightConditionsAndVcp() {
        val q = QuoteFetcher.parseYahooChart(yahooChart(), 0L)
        assertNotNull(q)
        q!!
        assertEquals(111.4, q.price, 0.001)
        assertEquals(1.5, q.changePct, 0.001)
        assertEquals(8, q.conditions)
        assertEquals(3, q.contractions.size)
        assertTrue(q.contractions[2] < q.contractions[1] && q.contractions[1] < q.contractions[0])
        assertNotNull(q.pivot)
        assertNotNull(q.stop)
        assertNotNull(q.target)
        assertTrue(q.stop!! < q.pivot!!)
        assertTrue(q.target!! > q.pivot!!)
        assertEquals(0.4, q.volumeRatio!!, 0.02)
        assertEquals(true, q.qualified)
        assertFalse(q.marketOpen)
        assertNotNull(q.ma50)
        assertNotNull(q.ma150)
        assertNotNull(q.ma200)
        assertTrue(q.price > q.ma50!!)
    }

    @Test
    fun parseYahooChart_rejectsEtfAndHandlesShortHistory() {
        assertNull(QuoteFetcher.parseYahooChart(yahooChart(instrumentType = "ETF"), 0L))
        // 100봉뿐이면 200일선 계산 불가 → 수치는 받아오되 조건 평가는 null
        val short = QuoteFetcher.parseYahooChart(yahooChart(bars = 100), 0L)
        assertNotNull(short)
        assertNull(short!!.conditions)
        assertNull(short.qualified)
        assertNull(short.stop)
        assertEquals(111.4, short.price, 0.001)
    }

    @Test
    fun parseYahooChart_marketOpenFlagFollowsTradingPeriod() {
        // 현재 시각이 정규장 시작~종료 사이면 marketOpen = true
        val nowSec = 1798700000L
        val open = QuoteFetcher.parseYahooChart(
            yahooChart(regularStart = nowSec - 3600, regularEnd = nowSec + 3600), nowSec * 1000L,
        )
        assertEquals(true, open!!.marketOpen)
        val closed = QuoteFetcher.parseYahooChart(
            yahooChart(regularStart = nowSec - 7200, regularEnd = nowSec - 3600), nowSec * 1000L,
        )
        assertEquals(false, closed!!.marketOpen)
    }

    @Test
    fun parseYahooChart_garbageReturnsNull() {
        assertNull(QuoteFetcher.parseYahooChart("{}", 0L))
        assertNull(QuoteFetcher.parseYahooChart("not json", 0L))
        assertNull(QuoteFetcher.parseYahooChart("""{"chart":{"result":[],"error":null}}""", 0L))
    }

    @Test
    fun evaluateBars_needsAtLeast220Bars() {
        val bars = List(219) { i ->
            DailyBar("d$i", 100.0, 101.0, 99.0, 100.0 + i * 0.01, 1000.0)
        }
        assertNull(QuoteFetcher.evaluateBars(bars, 102.0))
        val ok = bars + DailyBar("d219", 102.0, 103.0, 101.0, 102.0, 1000.0)
        assertNotNull(QuoteFetcher.evaluateBars(ok, 102.0))
    }

    @Test
    fun fetch_usesOverrideAndFailsWhenAnyMissing() {
        val picks = listOf(
            StockPick("005930", "삼성전자", 100.0, 92.5, 122.5, 1.0, 0.5, MatchLevel.PERFECT, 8, 100.0, listOf(9.0, 5.0)),
            StockPick("000660", "SK하이닉스", 200.0, 185.0, 245.0, 2.0, 0.6, MatchLevel.NEAR, 8, 200.0, listOf(8.0, 4.0)),
        )
        QuoteFetcher.testOverride = { _, _ ->
            mapOf(
                "005930" to LiveQuote(101.0, 1.0, 0.5, "2026-12-31"),
                "000660" to LiveQuote(202.0, 1.0, 0.5, "2026-12-31"),
            )
        }
        val r = QuoteFetcher.fetch(Market.KR, picks, 555L)
        assertNotNull(r)
        assertEquals(2, r!!.quotes.size)
        assertEquals(555L, r.fetchedAtMillis)
        QuoteFetcher.testOverride = { _, _ -> mapOf("005930" to LiveQuote(101.0, 1.0, 0.5, "2026-12-31")) }
        assertNull("missing code → null", QuoteFetcher.fetch(Market.KR, picks, 555L))
        QuoteFetcher.resetTestOverride()
    }
}
