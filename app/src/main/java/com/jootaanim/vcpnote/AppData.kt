package com.jootaanim.vcpnote

/** 앱 전역 상수와 검증된 시장 데이터. 가격·수치는 모두 실제 조회값만 사용한다. */
object AppInfo {
    const val OPERATOR = "psdus"
    const val EMAIL = "psdus0331@gmail.com"
    const val CONTACT_URL = "https://jootaanim.github.io/vcp-note/contact.html"
    const val PRIVACY_URL = "https://jootaanim.github.io/vcp-note/privacy-policy.html"
    const val MARKET_URL_PREFIX = "https://jootaanim.github.io/vcp-note/"

    /** 앱 공유하기 메시지에 붙는 Play 스토어 링크. */
    const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.jootaanim.vcpnote"

    /** 개발자의 다른 앱 보기 버튼이 여는 개발자 페이지. */
    const val DEVELOPER_APPS_URL = "https://jootaanim.github.io/"
}

object AppData {

    /**
     * picks.json 으로 교체된 시장별 최신 추천(없으면 null → 내장 시드 데이터 사용).
     * VcpStore 가 앱 시작 시 캐시를 읽어 [applyFeed] 로 채우고, 갱신 버튼이 성공하면 통째로 교체한다.
     */
    @Volatile
    private var dynamicSpecs: Map<Market, MarketSpec>? = null

    /** picks.json 피드로 시장별 추천 종목·기준일을 통째로 교체한다. null 이면 내장 데이터로 되돌린다. */
    fun applyFeed(feed: PicksFeed?, fetchedAtMillis: Long) {
        if (feed == null) {
            dynamicSpecs = null
            return
        }
        val out = LinkedHashMap<Market, MarketSpec>()
        for ((market, fm) in feed.markets) {
            val base = MARKETS.getValue(market)
            val snapshots = buildSnapshots(market, fm, feed.historyFor(market))
            val latest = snapshots.last()
            out[market] = base.copy(
                asOfDate = fm.asOfDate,
                retrievedDate = dateKst(feed.generatedAtMillis),
                candidatesCount = fm.candidatesCount ?: base.candidatesCount,
                perfectCount = fm.picks.count { it.match == MatchLevel.PERFECT },
                nearCount = fm.picks.count { it.match == MatchLevel.NEAR },
                picks = fm.picks,
                snapshot = latest,
                snapshots = snapshots,
                // 내장 시드 전용 배지는 동적 데이터에 붙이지 않는다
                verifiedNoteRes = null,
                stale = fm.stale,
                staleReason = fm.lastError,
                scanNote = fm.note,
                feedGeneratedAtMillis = feed.generatedAtMillis,
                feedFetchedAtMillis = fetchedAtMillis,
                asOfBasis = fm.asOfBasis,
            )
        }
        dynamicSpecs = out
    }

    /**
     * 시장 1개의 모든 회차 스냅샷(오래된 회차 → 최신 회차).
     *
     * - history 회차를 스캐너와 같은 순서(기준일 → 내장 → updatedAt → id)로 정렬해 회차 번호를 매기고,
     *   각 회차의 track(일별 종가·고가·저가)을 BASE 다음의 CLOSE 일들로 붙인다.
     * - markets 의 최신 추천도 마지막 회차로 포함한다. history 에 같은 회차가 있으면 track 을 합치고,
     *   최신 추천의 종목 정보(선정 사유 등)를 쓴다.
     */
    private fun buildSnapshots(
        market: Market,
        fm: FeedMarket,
        rounds: List<FeedHistoryRound>,
    ): List<BacktestSnapshot> {
        val sorted = rounds.sortedWith(
            compareBy<FeedHistoryRound>(
                { it.asOfDate },
                { if (it.source == "builtin") 0 else 1 },
                { it.updatedAt ?: "" },
                { it.id },
            )
        )
        // 스캐너가 매긴 회차 번호가 정렬 순서와 1..n 으로 맞으면 그대로 쓰고, 아니면 순서대로 다시 매긴다.
        val sequential = sorted.indices.all { sorted[it].round == it + 1 }
        val latestId = "scan-${market.id}-${fm.asOfDate}"
        val matchedIdx = sorted.indexOfFirst { it.id == latestId }.let { idx ->
            if (idx >= 0) idx else sorted.indexOfFirst { it.asOfDate == fm.asOfDate && it.source != "builtin" }
        }
        val out = ArrayList<BacktestSnapshot>()
        for ((i, h) in sorted.withIndex()) {
            val round = if (sequential) (h.round ?: (i + 1)) else (i + 1)
            if (i == matchedIdx) {
                out += BacktestSnapshot(
                    id = latestId,
                    market = market,
                    round = round,
                    recDate = fm.asOfDate,
                    recNoteRes = R.string.rec_note_close,
                    holidayNoteRes = null,
                    stocks = fm.picks,
                    days = snapshotDays(fm.asOfDate, fm.picks, h.picks, h.track),
                )
            } else {
                out += BacktestSnapshot(
                    id = h.id,
                    market = market,
                    round = round,
                    recDate = h.asOfDate,
                    recNoteRes = R.string.rec_note_close,
                    holidayNoteRes = null,
                    stocks = h.picks,
                    days = snapshotDays(h.asOfDate, h.picks, h.picks, h.track),
                )
            }
        }
        if (matchedIdx < 0) {
            val nextRound = (out.maxOfOrNull { it.round } ?: 0) + 1
            out += BacktestSnapshot(
                id = latestId,
                market = market,
                round = nextRound,
                recDate = fm.asOfDate,
                recNoteRes = R.string.rec_note_close,
                holidayNoteRes = null,
                stocks = fm.picks,
                days = snapshotDays(fm.asOfDate, fm.picks, fm.picks, emptyList()),
            )
        }
        return out.sortedBy { it.round }.distinctBy { it.id }
    }

    /** 추천일 BASE 행 + track 일별 CLOSE 행(날짜 오름차순, 중복 날짜 제거). track 배열은 trackStocks 순서와 같다. */
    private fun snapshotDays(
        recDate: String,
        stocks: List<StockPick>,
        trackStocks: List<StockPick>,
        track: List<FeedTrackDay>,
    ): List<BacktestDay> {
        val days = ArrayList<BacktestDay>()
        days += BacktestDay(
            date = recDate,
            tag = DayTag.BASE,
            noteRes = R.string.note_basis_close,
            prices = stocks.associate { it.code to it.entry },
        )
        val seen = HashSet<String>().apply { add(recDate) }
        for (t in track.sortedBy { it.date }) {
            if (t.date <= recDate || !seen.add(t.date)) continue
            val rawClose = LinkedHashMap<String, Double>()
            val rawHigh = LinkedHashMap<String, Double>()
            val rawLow = LinkedHashMap<String, Double>()
            for (j in trackStocks.indices) {
                val code = trackStocks[j].code
                val c = t.close.getOrNull(j) ?: continue
                if (c <= 0.0) continue
                rawClose[code] = c
                rawHigh[code] = t.high.getOrNull(j)?.takeIf { it > 0.0 } ?: c
                rawLow[code] = t.low.getOrNull(j)?.takeIf { it > 0.0 } ?: c
            }
            if (stocks.any { !rawClose.containsKey(it.code) }) continue
            days += BacktestDay(
                date = t.date,
                tag = DayTag.CLOSE,
                noteRes = null,
                prices = stocks.associate { it.code to rawClose.getValue(it.code) },
                high = stocks.associate { it.code to rawHigh.getValue(it.code) },
                low = stocks.associate { it.code to rawLow.getValue(it.code) },
            )
        }
        return days
    }

    /**
     * `↻ 갱신` 이 이 시장에서 시세를 조회해야 할 종목 — 최신 추천뿐 아니라 모든 과거 회차 종목까지
     * 코드 기준 중복 없이 모은다. 피드가 있으면 새 피드(적용 예정) 기준, 없으면 현재 스펙 기준.
     */
    fun quotePicksFor(market: Market, feed: PicksFeed?): List<StockPick> {
        if (feed != null && feed.markets.containsKey(market)) return feed.picksForQuotes(market)
        val out = LinkedHashMap<String, StockPick>()
        for (s in spec(market).snapshots) {
            for (p in s.stocks) out.putIfAbsent(p.code, p)
        }
        return out.values.toList()
    }

    /** 시장의 화면용 스펙 — picks.json 교체본이 있으면 그것을, 없으면 내장 데이터를 돌려준다. */
    fun spec(market: Market): MarketSpec = dynamicSpecs?.get(market) ?: MARKETS.getValue(market)

    /** 내장(검증) 원본 스펙. */
    fun builtInSpec(market: Market): MarketSpec = MARKETS.getValue(market)

    /** 추천 목록이 바뀌었는지 비교하기 위한 서명. */
    fun picksSignature(spec: MarketSpec): String =
        spec.asOfDate + "|" + spec.picks.joinToString(";") {
            "${it.code}:${it.entry}:${it.pivot}:${it.stop}:${it.target}:${it.match}:${it.volRatio}:${it.conditions}"
        }

    private fun dateKst(epochMillis: Long): String {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        fmt.timeZone = java.util.TimeZone.getTimeZone("Asia/Seoul")
        return fmt.format(java.util.Date(epochMillis))
    }

    /** 시장별 단위·소수 자릿수·기본 원금 설정. */
    private data class MarketCfg(
        val nameRes: Int,
        val siteNameRes: Int,
        val unitRes: Int,
        val prefixUnit: Boolean,
        val decimals: Int,
        val trimZeros: Boolean,
        val defaultPrincipal: Double,
        val searchExample: String,
    )

    private val CFG: Map<Market, MarketCfg> = mapOf(
        Market.KR to MarketCfg(R.string.market_kr, R.string.site_naver, R.string.unit_kr, false, 0, false, 10_000_000.0, "005930"),
        Market.JP to MarketCfg(R.string.market_jp, R.string.site_yahoo_jp, R.string.unit_jp, false, 1, true, 1_000_000.0, "7203"),
        Market.US to MarketCfg(R.string.market_us, R.string.site_yahoo_us, R.string.unit_us, true, 2, false, 10_000.0, "AAPL"),
        Market.TW to MarketCfg(R.string.market_tw, R.string.site_yahoo_tw, R.string.unit_tw, true, 2, false, 1_000_000.0, "2330"),
        Market.BR to MarketCfg(R.string.market_br, R.string.site_yahoo_br, R.string.unit_br, true, 2, false, 50_000.0, "PETR4"),
        Market.DE to MarketCfg(R.string.market_de, R.string.site_yahoo_de, R.string.unit_de, false, 2, false, 10_000.0, "SAP"),
        Market.FR to MarketCfg(R.string.market_fr, R.string.site_yahoo_fr, R.string.unit_fr, false, 2, false, 10_000.0, "MC"),
        Market.ES to MarketCfg(R.string.market_es, R.string.site_yahoo_es, R.string.unit_es, false, 2, false, 10_000.0, "SAN"),
        Market.ID to MarketCfg(R.string.market_id, R.string.site_yahoo_id, R.string.unit_id, true, 0, false, 100_000_000.0, "BBCA"),
        Market.VN to MarketCfg(R.string.market_vn, R.string.site_tradingview, R.string.unit_vn, false, 0, false, 100_000_000.0, "VNM"),
    )

    private fun seedSnapshot(market: Market, seed: BuiltinData.Seed): BacktestSnapshot =
        BacktestSnapshot(
            id = "seed-${market.id}-${seed.asOfDate}",
            market = market,
            round = 1,
            recDate = seed.asOfDate,
            recNoteRes = R.string.rec_note_close,
            holidayNoteRes = null,
            stocks = seed.picks,
            days = listOf(
                BacktestDay(
                    date = seed.asOfDate,
                    tag = DayTag.BASE,
                    noteRes = R.string.note_basis_close,
                    prices = seed.picks.associate { it.code to it.entry },
                )
            ),
        )

    /** 10개 시장 내장 스펙 — 스캔 시드(BuiltinData)의 실제 값으로 구성한다. */
    val MARKETS: Map<Market, MarketSpec> = Market.displayOrder.mapNotNull { market ->
        val seed = BuiltinData.SEEDS[market] ?: return@mapNotNull null
        val cfg = CFG.getValue(market)
        val snap = seedSnapshot(market, seed)
        market to MarketSpec(
            market = market,
            nameRes = cfg.nameRes,
            siteNameRes = cfg.siteNameRes,
            asOfDate = seed.asOfDate,
            retrievedDate = "2026-12-31",
            unitRes = cfg.unitRes,
            prefixUnit = cfg.prefixUnit,
            decimals = cfg.decimals,
            trimZeros = cfg.trimZeros,
            defaultPrincipal = cfg.defaultPrincipal,
            candidatesCount = seed.candidatesCount,
            perfectCount = seed.picks.count { it.match == MatchLevel.PERFECT },
            nearCount = seed.picks.count { it.match == MatchLevel.NEAR },
            picks = seed.picks,
            snapshot = snap,
            snapshots = listOf(snap),
            searchExample = cfg.searchExample,
            verifiedNoteRes = R.string.market_verified_seed,
            asOfBasis = seed.asOfBasis,
            scanNote = seed.note,
        )
    }.toMap()

    val CHECKLIST_RES = listOf(
        R.string.check_1, R.string.check_2, R.string.check_3, R.string.check_4,
        R.string.check_5, R.string.check_6, R.string.check_7, R.string.check_8,
    )

    data class RuleItem(val titleRes: Int, val bodies: List<Int>)

    /** A. 8대 추세 조건 (Stage 2). */
    val RULES_A = listOf(
        RuleItem(R.string.rule_a1_title, listOf(R.string.rule_a1_body)),
        RuleItem(R.string.rule_a2_title, listOf(R.string.rule_a2_body)),
        RuleItem(R.string.rule_a3_title, listOf(R.string.rule_a3_body)),
        RuleItem(R.string.rule_a4_title, listOf(R.string.rule_a4_body)),
        RuleItem(R.string.rule_a5_title, listOf(R.string.rule_a5_body)),
        RuleItem(R.string.rule_a6_title, listOf(R.string.rule_a6_body)),
        RuleItem(R.string.rule_a7_title, listOf(R.string.rule_a7_body)),
        RuleItem(R.string.rule_a8_title, listOf(R.string.rule_a8_body)),
    )

    /** B. VCP(변동성 축소 패턴) 3단계 수축 원칙. */
    val RULES_B = listOf(
        RuleItem(R.string.rule_b1_title, listOf(R.string.rule_b1_body)),
        RuleItem(R.string.rule_b2_title, listOf(R.string.rule_b2_body)),
        RuleItem(R.string.rule_b3_title, listOf(R.string.rule_b3_body)),
        RuleItem(R.string.rule_b4_title, listOf(R.string.rule_b4_body)),
        RuleItem(R.string.rule_b5_title, listOf(R.string.rule_b5_body)),
    )

    /** C. 손절과 리스크 관리 원칙. */
    val RULES_C = listOf(
        RuleItem(R.string.rule_c1_title, listOf(R.string.rule_c1_body)),
        RuleItem(R.string.rule_c2_title, listOf(R.string.rule_c2_body)),
        RuleItem(R.string.rule_c3_title, listOf(R.string.rule_c3_body)),
        RuleItem(R.string.rule_c4_title, listOf(R.string.rule_c4_body)),
        RuleItem(R.string.rule_c5_title, listOf(R.string.rule_c5_body)),
    )

    /** 8대 추세 조건의 짧은 이름 — 종목 카드의 조건 배지에 쓴다. */
    val CONDITION_SHORT_RES = listOf(
        R.string.cond_1_short, R.string.cond_2_short, R.string.cond_3_short, R.string.cond_4_short,
        R.string.cond_5_short, R.string.cond_6_short, R.string.cond_7_short, R.string.cond_8_short,
    )
}
