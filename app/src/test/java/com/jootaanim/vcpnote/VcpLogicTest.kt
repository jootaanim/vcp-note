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
import java.util.Locale

/** 순수 로직(계산기·백테스트·링크·포맷·VCP 규칙·내장 데이터) 단위 테스트. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VcpLogicTest {

    @Test
    fun defaultMarket_followsDeviceLocale() {
        assertEquals(Market.KR, defaultMarketForLocale(Locale.KOREAN))
        assertEquals(Market.JP, defaultMarketForLocale(Locale.JAPANESE))
        assertEquals(Market.US, defaultMarketForLocale(Locale.US))
        assertEquals(Market.US, defaultMarketForLocale(Locale.ENGLISH))
        assertEquals(Market.TW, defaultMarketForLocale(Locale.forLanguageTag("zh-TW")))
        assertEquals(Market.ES, defaultMarketForLocale(Locale.forLanguageTag("es-ES")))
        assertEquals(Market.BR, defaultMarketForLocale(Locale.forLanguageTag("pt-BR")))
        assertEquals(Market.DE, defaultMarketForLocale(Locale.GERMAN))
        assertEquals(Market.FR, defaultMarketForLocale(Locale.FRENCH))
        assertEquals(Market.ID, defaultMarketForLocale(Locale.forLanguageTag("id-ID")))
        assertEquals(Market.ID, defaultMarketForLocale(Locale.forLanguageTag("in-ID")))
        assertEquals(Market.VN, defaultMarketForLocale(Locale.forLanguageTag("vi-VN")))
    }

    @Test
    fun quoteUrl_matchesCountryBestSite() {
        assertEquals("https://m.stock.naver.com/domestic/stock/005930/total", StockLinks.quoteUrl(Market.KR, "005930"))
        assertEquals("https://finance.yahoo.co.jp/quote/7203.T", StockLinks.quoteUrl(Market.JP, "7203"))
        assertEquals("https://finance.yahoo.com/quote/AAPL", StockLinks.quoteUrl(Market.US, "aapl"))
        assertEquals("https://tw.stock.yahoo.com/quote/2330.TW", StockLinks.quoteUrl(Market.TW, "2330"))
        assertEquals("https://es.finance.yahoo.com/quote/SAN", StockLinks.quoteUrl(Market.ES, "SAN"))
        assertEquals("https://br.financas.yahoo.com/quote/PETR4.SA", StockLinks.quoteUrl(Market.BR, "PETR4"))
        assertEquals("https://de.finance.yahoo.com/quote/SAP.DE", StockLinks.quoteUrl(Market.DE, "SAP"))
        assertEquals("https://fr.finance.yahoo.com/quote/MC.PA", StockLinks.quoteUrl(Market.FR, "MC"))
        assertEquals("https://finance.yahoo.com/quote/BBCA.JK", StockLinks.quoteUrl(Market.ID, "BBCA"))
        assertEquals("https://vn.tradingview.com/symbols/HOSE-VNM/", StockLinks.quoteUrl(Market.VN, "VNM"))
    }

    @Test
    fun plausibleTicker() {
        assertTrue(StockLinks.isPlausibleTicker("005930"))
        assertTrue(StockLinks.isPlausibleTicker("AAPL"))
        assertTrue(StockLinks.isPlausibleTicker("BRK-B"))
        assertTrue(StockLinks.isPlausibleTicker("PETR4"))
        assertFalse(StockLinks.isPlausibleTicker(""))
        assertFalse(StockLinks.isPlausibleTicker("  "))
        assertFalse(StockLinks.isPlausibleTicker("삼성"))
        assertFalse(StockLinks.isPlausibleTicker("A".repeat(20)))
    }

    @Test
    fun numberAndPercentFormatting() {
        assertEquals("305,500", Fmt.formatNumber(305500.0, 0))
        assertEquals("4,424", Fmt.formatNumber(4424.0, 1, trimZeros = true))
        assertEquals("46.03", Fmt.formatNumber(46.03, 2))
        assertEquals("+5.53%", Fmt.formatSignedPct(5.53))
        assertEquals("-5.12%", Fmt.formatSignedPct(-5.117))
        assertEquals("0.00%", Fmt.formatSignedPct(0.0))
        assertEquals("12.6%", Fmt.formatPct(12.602))
        assertEquals("12/28", Fmt.shortDate("2026-12-28"))
        assertEquals(1234.5, Fmt.parseNumber("1,234.5")!!, 0.0001)
        assertNull(Fmt.parseNumber("abc"))
        assertEquals("305500", Fmt.sanitizeNumberInput("00305,500", 0))
        assertEquals("12.34", Fmt.sanitizeNumberInput("12.345", 2))
    }

    @Test
    fun wavesText_formatsContractions() {
        assertEquals("—", wavesText(emptyList()))
        assertEquals("18.4% → 9.2% → 4.6%", wavesText(listOf(18.4, 9.2, 4.6)))
        assertEquals("5.0%", wavesText(listOf(5.0)))
    }

    @Test
    fun calculator_matchesVcpWorkedExample() {
        // 계좌 1,000만 · 허용 손실 1% · 피봇 진입 100,000 · 손절 92,500 (−7.5%, R=7,500)
        val r = Calculator.compute(10_000_000.0, 1.0, 100_000.0, 92_500.0, null)
        assertEquals(CalcError.NONE, r.error)
        assertEquals(100_000.0, r.maxLoss, 0.001)
        assertEquals(7.5, r.stopPct, 0.001)
        assertEquals(13L, r.qty)          // 100,000 / 7,500 = 13.33 → 13주
        assertEquals(1_300_000.0, r.invested, 0.001)
        assertEquals(13.0, r.weightPct, 0.001)
        assertEquals(107_500.0, r.r1, 0.001)
        assertEquals(115_000.0, r.r2, 0.001)
        assertEquals(122_500.0, r.target, 0.001)
        assertEquals(292_500.0, r.profit, 0.001)
        assertEquals(LimitMode.NONE, r.limitMode)
        assertEquals(ResistMode.NONE, r.resistMode)
    }

    @Test
    fun calculator_limitModesAndErrors() {
        val zeroRisk = Calculator.compute(1_000_000.0, 0.5, 100_000.0, 90_000.0, null)
        assertEquals(0L, zeroRisk.qty)
        assertEquals(LimitMode.RISK_ZERO, zeroRisk.limitMode)

        val zeroAfford = Calculator.compute(50_000.0, 50.0, 100_000.0, 90_000.0, null)
        assertEquals(0L, zeroAfford.qty)
        assertEquals(LimitMode.AFFORD_ZERO, zeroAfford.limitMode)

        val adjusted = Calculator.compute(1_000_000.0, 50.0, 100_000.0, 99_000.0, null)
        assertEquals(10L, adjusted.qty)
        assertEquals(500L, adjusted.riskQty)
        assertEquals(10L, adjusted.affordQty)
        assertEquals(LimitMode.ADJUSTED, adjusted.limitMode)

        assertEquals(CalcError.ACCOUNT, Calculator.compute(null, 1.0, 100.0, 90.0, null).error)
        assertEquals(CalcError.LOSS_PCT, Calculator.compute(1000.0, 0.0, 100.0, 90.0, null).error)
        assertEquals(CalcError.LOSS_PCT, Calculator.compute(1000.0, 101.0, 100.0, 90.0, null).error)
        assertEquals(CalcError.ENTRY_STOP, Calculator.compute(1000.0, 1.0, null, 90.0, null).error)
        assertEquals(CalcError.STOP_GE, Calculator.compute(1000.0, 1.0, 100.0, 100.0, null).error)
        assertEquals(CalcError.STOP_GE, Calculator.compute(1000.0, 1.0, 100.0, 120.0, null).error)
    }

    @Test
    fun calculator_resistanceModes() {
        val belowEntry = Calculator.compute(10_000_000.0, 1.0, 100_000.0, 92_500.0, 95_000.0)
        assertEquals(ResistMode.CHECK_VALUE, belowEntry.resistMode)
        val belowTarget = Calculator.compute(10_000_000.0, 1.0, 100_000.0, 92_500.0, 110_000.0)
        assertEquals(ResistMode.HALF_EXIT, belowTarget.resistMode)
        val atTarget = Calculator.compute(10_000_000.0, 1.0, 100_000.0, 92_500.0, 122_500.0)
        assertEquals(ResistMode.OK, atTarget.resistMode)
    }

    /** 260거래일 합성 일봉 — 완만한 상승 → 3단 수축(18.5% → 9.3% → 4.9%) → 거래량 마름 → 피봇 직전. */
    private fun vcpBars(): Triple<List<Double>, List<Double>, List<Double>> {
        val closes = ArrayList<Double>()
        val highs = ArrayList<Double>()
        val lows = ArrayList<Double>()
        fun add(c: Double) {
            closes += c
            highs += c * 1.002
            lows += c * 0.998
        }
        fun ramp(from: Double, to: Double, bars: Int) {
            for (k in 1..bars) add(from + (to - from) * k / bars)
        }
        // 0..100: 55 → 70, 101..195: 70 → 130 (장기 상승)
        add(55.0)
        ramp(55.0, 70.0, 100)
        ramp(70.0, 130.0, 95)
        // 196..217: 1차 수축 130 → 106 (−18.5%)
        ramp(130.0, 106.0, 22)
        // 218..223: 반등 106 → 118
        ramp(106.0, 118.0, 6)
        // 224..235: 2차 수축 118 → 107 (−9.3%)
        ramp(118.0, 107.0, 12)
        // 236..240: 반등 107 → 112
        ramp(107.0, 112.0, 5)
        // 241..248: 3차 수축 112 → 106.5 (−4.9%)
        ramp(112.0, 106.5, 8)
        // 249..259: 피봇 112 아래(111.4)로 반등
        ramp(106.5, 111.4, 11)
        return Triple(highs, lows, closes)
    }

    @Test
    fun vcpRules_allEightConditionsAndVcp_onSyntheticSetup() {
        val (h, l, c) = vcpBars()
        // 거래량: 기본 1,000 → 최근 5일 400 (수축비 0.4)
        val vols = List(c.size) { i -> if (i >= c.size - 5) 400.0 else 1000.0 }
        val price = c.last()
        val ev = VcpRules.evaluate(h, l, c, vols, price)
        assertNotNull(ev)
        ev!!
        assertEquals(8, ev.passed)
        assertTrue("conditions: ${ev.conditions}", ev.conditions.all { it })
        assertEquals(3, ev.contractions.size)
        assertTrue("contracting: ${ev.contractions}", ev.contractions[2] < ev.contractions[1])
        assertTrue(ev.contractions[1] < ev.contractions[0])
        assertTrue("final depth ${ev.contractions.last()}", ev.contractions.last() <= VcpRules.MAX_FINAL_DEPTH)
        assertNotNull(ev.pivot)
        assertTrue(ev.nearPivot)
        assertTrue("dryUp ${ev.dryUp}", ev.dryUp != null && ev.dryUp!! <= VcpRules.MAX_DRY_UP)
        assertTrue(ev.vcpOk)
        assertTrue(ev.qualified)
        val pivot = ev.pivot!!
        val stop = ev.stop!!
        val target = ev.target!!
        assertTrue(stop < pivot)
        assertTrue(target > pivot)
        assertEquals(pivot + 3.0 * (pivot - stop), target, 0.0001)
        // 손절폭은 최대 −7.5% 를 넘지 않는다
        assertTrue((pivot - stop) / pivot <= 0.075 + 1e-9)
    }

    @Test
    fun vcpRules_downtrendFailsConditions() {
        val n = 260
        val closes = List(n) { i -> 200.0 - 0.4 * i }
        val highs = closes.map { it * 1.01 }
        val lows = closes.map { it * 0.99 }
        val vols = List(n) { 1000.0 }
        val ev = VcpRules.evaluate(highs, lows, closes, vols, closes.last())!!
        assertTrue(ev.passed <= 2)
        assertFalse(ev.qualified)
        assertFalse(ev.conditions[0])
        assertFalse(ev.conditions[5])
        assertFalse(ev.conditions[7])
    }

    @Test
    fun vcpRules_tooFewBarsReturnsNull() {
        val closes = List(100) { 100.0 + it }
        val highs = closes.map { it * 1.01 }
        val lows = closes.map { it * 0.99 }
        assertNull(VcpRules.evaluate(highs, lows, closes, List(100) { 1000.0 }, closes.last()))
    }

    @Test
    fun swingLegs_findsHighLowPairs() {
        val highs = listOf(100.0, 110.0, 120.0, 112.0, 104.0, 108.0, 118.0, 113.0, 111.0)
        val lows = listOf(98.0, 105.0, 116.0, 110.0, 103.0, 105.0, 114.0, 112.0, 110.0)
        val legs = VcpRules.swingLegs(highs, lows)
        assertTrue(legs.isNotEmpty())
        assertTrue(legs.all { (pk, tr) -> pk > tr })
    }

    @Test
    fun builtInSeeds_allTenMarketsHaveValidRealPicks() {
        assertEquals(10, AppData.MARKETS.size)
        for (m in Market.displayOrder) {
            val spec = AppData.spec(m)
            assertTrue("${m.id} asOfDate", spec.asOfDate.matches(Regex("\\d{4}-\\d{2}-\\d{2}")))
            assertTrue("${m.id} candidates", spec.candidatesCount > 0)
            assertTrue("${m.id} picks", spec.picks.isNotEmpty())
            for (p in spec.picks) {
                assertTrue("${p.code} price", p.entry > 0)
                assertTrue("${p.code} stop<pivot", p.stop < p.pivot)
                assertTrue("${p.code} pivot<target", p.pivot < p.target)
                assertTrue("${p.code} conditions", p.conditions in 0..8)
                assertTrue("${p.code} volRatio", p.volRatio >= 0)
                assertTrue("${p.code} contractions", p.contractions.all { it > 0 })
                assertTrue("${p.code} stop width<=7.5%", (p.pivot - p.stop) / p.pivot <= 0.0751)
                assertEquals(p.pivot + 3.0 * (p.pivot - p.stop), p.target, maxOf(1.0, p.target * 0.002))
            }
        }
    }

    @Test
    fun backtestCalc_equalWeightReturnAndBadges() {
        val picks = listOf(
            StockPick("AAA", "A사", entry = 100.0, stop = 92.5, target = 122.5, changePct = 1.0, volRatio = 0.5,
                match = MatchLevel.PERFECT, conditions = 8, pivot = 100.0, contractions = listOf(12.0, 6.0, 4.0)),
            StockPick("BBB", "B사", entry = 200.0, stop = 185.0, target = 245.0, changePct = 2.0, volRatio = 0.6,
                match = MatchLevel.NEAR, conditions = 8, pivot = 200.0, contractions = listOf(9.0, 5.0)),
        )
        val snap = BacktestSnapshot(
            id = "t", market = Market.KR, round = 1, recDate = "2026-12-24", recNoteRes = R.string.rec_note_close,
            stocks = picks,
            days = listOf(
                BacktestDay("2026-12-24", DayTag.BASE, R.string.note_basis_close, prices = mapOf("AAA" to 100.0, "BBB" to 200.0)),
                BacktestDay("2026-12-28", DayTag.CLOSE, null, prices = mapOf("AAA" to 105.0, "BBB" to 180.0),
                    high = mapOf("AAA" to 106.0, "BBB" to 201.0), low = mapOf("AAA" to 99.0, "BBB" to 178.0)),
            ),
        )
        val data = BacktestCalc.compute(snap, 1_000_000.0, emptyMap())
        assertEquals(2, data.days.size)
        assertEquals("2026-12-28", data.latest!!.date)
        // AAA +5%, BBB −10% → 동일비중 −2.5%
        assertEquals(-2.5, data.portRet, 0.001)
        assertEquals(975_000.0, data.value, 0.01)
        assertEquals(-25_000.0, data.pnl, 0.01)
        val a = data.stats[0]
        assertFalse(a.hit1R)             // 고가 106 < +1R 107.5
        assertFalse(a.hitStop)
        assertEquals(6.0, a.mfe!!, 0.001)
        val b = data.stats[1]
        assertTrue(b.hitStop)            // 저가 178 ≤ 185
    }

    @Test
    fun appData_applyFeedReplacesAndRestoresBuiltIn() {
        val body = """
            {"schemaVersion":1,"generatedAt":"2026-12-31T16:05:00+09:00",
             "markets":{"KR":{"asOfDate":"2026-12-31","asOfBasis":"today_close","status":"ok","stale":false,
               "note":"테스트","candidatesCount":90,
               "picks":[{"ticker":"005930","name":"삼성전자","price":80000.0,"changePct":1.2,"pivot":81000.0,
                         "stopPrice":75000.0,"targetPrice":99000.0,"volRatio":0.55,"match":"PERFECT","conditions":8,
                         "contractions":[10.2,6.1,4.2],"rsScore":22.5,"reason":"8/8 추세 조건"}]}},
             "history":[{"id":"scan-KR-2026-12-30","market":"KR","asOfDate":"2026-12-30","source":"scan","round":1,"picks":[
                         {"ticker":"005930","name":"삼성전자","price":79000.0,"pivot":80000.0,"stopPrice":74000.0,"targetPrice":98000.0}],
                         "track":[{"date":"2026-12-31","close":[80500.0],"high":[81000.0],"low":[79500.0]}]}]}
        """.trimIndent()
        val feed = PicksFeedParser.parse(body)
        assertNotNull(feed)
        AppData.applyFeed(feed, 1_000L)
        val spec = AppData.spec(Market.KR)
        assertEquals("2026-12-31", spec.asOfDate)
        assertEquals("today_close", spec.asOfBasis)
        assertEquals(1, spec.perfectCount)
        assertEquals(1, spec.picks.size)
        assertEquals(81000.0, spec.picks[0].pivot, 0.001)
        assertEquals(listOf(10.2, 6.1, 4.2), spec.picks[0].contractions)
        // history 회차(2026-12-30) + 최신 회차(2026-12-31) = 2개 스냅샷, track 반영
        assertEquals(2, spec.snapshots.size)
        assertEquals("2026-12-30", spec.snapshots[0].recDate)
        assertTrue(spec.snapshots[0].days.any { it.date == "2026-12-31" })
        AppData.applyFeed(null, 0L)
        assertEquals(AppData.builtInSpec(Market.KR).asOfDate, AppData.spec(Market.KR).asOfDate)
    }
}
