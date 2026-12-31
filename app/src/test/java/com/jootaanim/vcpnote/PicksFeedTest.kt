package com.jootaanim.vcpnote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** picks.json 스키마 검증·파싱·history/track·캐시 우회 조회 테스트. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PicksFeedTest {

    private fun pick(
        ticker: String = "005930",
        price: Double = 80000.0,
        pivot: Double = 81000.0,
        stop: Double = 75000.0,
        target: Double = 99000.0,
        match: String = "PERFECT",
        conditions: Int = 8,
        waves: String = "[10.2,6.1,4.2]",
        vol: Double = 0.55,
    ): String =
        """{"ticker":"$ticker","name":"삼성전자","price":$price,"changePct":1.25,"pivot":$pivot,
            "stopPrice":$stop,"targetPrice":$target,"volRatio":$vol,"match":"$match","conditions":$conditions,
            "contractions":$waves,"rsScore":22.5,"reason":"8/8 추세 조건 / 수축 10.2%→6.1%→4.2%"}"""

    private fun feed(
        picks: String = pick(),
        asOf: String = "2026-12-31",
        basis: String = "today_close",
        history: String = "[]",
    ): String = """
        {"schemaVersion":1,"generatedAt":"2026-12-31T16:05:00+09:00","source":"Yahoo Finance chart API v8",
         "markets":{"KR":{"asOfDate":"$asOf","asOfBasis":"$basis","session":"closed","status":"ok","stale":false,
           "lastError":null,"note":"후보 89개 중 89개 분석 · 충족 3종목","candidatesCount":89,"analyzedCount":89,
           "qualifiedCount":1,"updatedAt":"2026-12-31T16:05:00+09:00","picks":[$picks]}},
         "history":$history}
    """.trimIndent()

    @Test
    fun parse_validVcpFeed_readsNewFields() {
        val f = PicksFeedParser.parse(feed())
        assertNotNull(f)
        f!!
        assertEquals(1, f.schemaVersion)
        val m = f.markets.getValue(Market.KR)
        assertEquals("2026-12-31", m.asOfDate)
        assertEquals("today_close", m.asOfBasis)
        assertEquals(89, m.candidatesCount)
        assertFalse(m.stale)
        val p = m.picks[0]
        assertEquals("005930", p.code)
        assertEquals(80000.0, p.entry, 0.001)
        assertEquals(81000.0, p.pivot, 0.001)
        assertEquals(75000.0, p.stop, 0.001)
        assertEquals(99000.0, p.target, 0.001)
        assertEquals(MatchLevel.PERFECT, p.match)
        assertEquals(8, p.conditions)
        assertEquals(listOf(10.2, 6.1, 4.2), p.contractions)
        assertEquals(0.55, p.volRatio, 0.001)
        assertEquals(22.5, p.rsScore!!, 0.001)
        assertTrue(p.reason!!.startsWith("8/8"))
    }

    @Test
    fun parse_acceptsMissingPivotAsPrice_andNearMatch() {
        val raw = """{"schemaVersion":1,"generatedAt":"2026-12-31T16:05:00+09:00","markets":{"KR":{"asOfDate":"2026-12-31","picks":[
            {"ticker":"000660","name":"SK하이닉스","price":100.0,"changePct":0.5,"stopPrice":92.0,"targetPrice":124.0,
             "volRatio":0.7,"match":"NEAR","conditions":7,"contractions":[]}]}}}"""
        val f = PicksFeedParser.parse(raw)!!
        val p = f.markets.getValue(Market.KR).picks[0]
        assertEquals(100.0, p.pivot, 0.001)
        assertEquals(MatchLevel.NEAR, p.match)
        assertEquals(7, p.conditions)
        assertTrue(p.contractions.isEmpty())
    }

    @Test
    fun parse_rejectsInvalidStopOrTargetOrSchema() {
        assertNull("stop >= pivot", PicksFeedParser.parse(feed(picks = pick(stop = 81000.0))))
        assertNull("target <= pivot", PicksFeedParser.parse(feed(picks = pick(target = 81000.0))))
        assertNull("negative volume", PicksFeedParser.parse(feed(picks = pick(vol = -0.1))))
        assertNull("bad schema", PicksFeedParser.parse(feed().replace("\"schemaVersion\":1", "\"schemaVersion\":2")))
        assertNull("missing generatedAt", PicksFeedParser.parse(feed().replace("\"generatedAt\":\"2026-12-31T16:05:00+09:00\",", "")))
        assertNull("bad asOfDate", PicksFeedParser.parse(feed(asOf = "2026-13-40")))
        assertNull("empty", PicksFeedParser.parse(""))
        assertNull("garbage", PicksFeedParser.parse("{not json"))
    }

    @Test
    fun parseHistory_readsRoundsAndTrack_skipsBrokenRounds() {
        val history = """[
            {"id":"scan-KR-2026-12-30","market":"KR","asOfDate":"2026-12-30","source":"scan","round":1,
             "picks":[{"ticker":"005930","name":"삼성전자","price":79000.0,"pivot":80000.0,"stopPrice":74000.0,
                       "targetPrice":98000.0,"match":"NEAR","conditions":8,"contractions":[9.0,5.0,3.5]}],
             "track":[{"date":"2026-12-31","close":[80500.0],"high":[81000.0],"low":[79500.0]}]},
            {"id":"broken","market":"XX","asOfDate":"bad"},
            {"id":"scan-KR-2026-12-29","market":"KR","asOfDate":"2026-12-29","source":"scan","round":2,
             "picks":[{"ticker":"000660","name":"SK하이닉스","price":200.0,"pivot":205.0,"stopPrice":190.0,"targetPrice":250.0}]}
        ]"""
        val f = PicksFeedParser.parse(feed(history = history))
        assertNotNull(f)
        val rounds = f!!.historyFor(Market.KR)
        assertEquals(2, rounds.size)
        assertEquals(1, rounds[0].round)
        assertEquals(1, rounds[0].track.size)
        assertEquals(80500.0, rounds[0].track[0].close[0], 0.001)
        assertEquals(2, rounds[1].round)
        assertEquals(79000.0, rounds[0].picks[0].entry, 0.001)
    }

    @Test
    fun picksForQuotes_dedupesLatestAndHistory() {
        val history = """[{"id":"scan-KR-2026-12-30","market":"KR","asOfDate":"2026-12-30","round":1,
            "picks":[{"ticker":"005930","name":"삼성전자","price":79000.0,"pivot":80000.0,"stopPrice":74000.0,"targetPrice":98000.0},
                     {"ticker":"000660","name":"SK하이닉스","price":200.0,"pivot":205.0,"stopPrice":190.0,"targetPrice":250.0}]}]"""
        val f = PicksFeedParser.parse(feed(history = history))!!
        val codes = f.picksForQuotes(Market.KR).map { it.code }
        assertEquals(listOf("005930", "000660"), codes)
        // 최신 추천의 StockPick 값이 유지된다
        assertEquals(81000.0, f.picksForQuotes(Market.KR)[0].pivot, 0.001)
    }

    @Test
    fun fetcher_cacheBustingUrl_andOverride() {
        val url = PicksFetcher.cacheBustedUrl("https://jootaanim.github.io/vcp-note/picks.json", 1234L)
        assertEquals("https://jootaanim.github.io/vcp-note/picks.json?t=1234", url)
        assertEquals("https://x/picks.json?a=1&t=99", PicksFetcher.cacheBustedUrl("https://x/picks.json?a=1", 99L))
        assertTrue(PicksFetcher.URL.endsWith("/vcp-note/picks.json"))
        PicksFetcher.testOverride = { "BODY" }
        PicksFetcher.lastRequestUrl = null
        val body = PicksFetcher.fetch(nowMillis = 555L)
        assertEquals("BODY", body)
        assertTrue(PicksFetcher.lastRequestUrl!!.endsWith("?t=555"))
        PicksFetcher.resetTestOverride()
        assertNull(PicksFetcher.testOverride)
    }

    @Test
    fun parseIsoMillis_variants() {
        assertEquals(1798700700000L, PicksFeedParser.parseIsoMillis("2026-12-31T16:05:00+09:00")!!)
        assertNotNull(PicksFeedParser.parseIsoMillis("2026-12-31T07:05:00Z"))
        assertNotNull(PicksFeedParser.parseIsoMillis("2026-12-31T07:05:00"))
        assertNull(PicksFeedParser.parseIsoMillis("not-a-date"))
    }
}
