package com.jootaanim.vcpnote

import java.util.Locale
import kotlin.math.max

/** 나라별 시장 — 앱 상단 시장 선택 칩과 종목·백테스트 데이터의 단위. */
enum class Market(val id: String) {
    KR("KR"),
    JP("JP"),
    US("US"),
    TW("TW"),
    BR("BR"),
    DE("DE"),
    FR("FR"),
    ES("ES"),
    ID("ID"),
    VN("VN");

    companion object {
        val displayOrder: List<Market> = listOf(KR, JP, US, TW, BR, DE, FR, ES, ID, VN)
        fun fromId(id: String?): Market? = entries.firstOrNull { it.id == id }
    }
}

/** PERFECT = 8대 추세 조건 + VCP 완벽 충족, NEAR = 관심 관찰. */
enum class MatchLevel { PERFECT, NEAR }

/**
 * 종목 탭 표시 개수 선택 — 3 / 5 / 10 / 전체(저장된 충족 종목 전부).
 * 기본값은 5개(FIVE). SharedPreferences 에 key 문자열로 저장한다.
 */
enum class PickCount(val key: String, val limit: Int?) {
    THREE("3", 3),
    FIVE("5", 5),
    TEN("10", 10),
    ALL("all", null);

    companion object {
        val DEFAULT = FIVE
        fun fromKey(key: String?): PickCount? = entries.firstOrNull { it.key == key }
    }
}

/** 충족 종목 목록을 표시 개수에 맞게 자른다 — N개 이하면 있는 만큼만, N개 초과면 상위 N개만. */
fun picksForDisplay(picks: List<StockPick>, count: PickCount): List<StockPick> {
    val limit = count.limit ?: return picks
    return if (picks.size <= limit) picks else picks.take(limit)
}

/**
 * 추세 조건(8개) + VCP(변동성 축소 패턴)로 실제 시세를 걸러 뽑은 종목 1개.
 *
 * - entry  : 기준일 종가 (백테스트 기준가)
 * - pivot  : 피봇 돌파가 — 이 가격을 종가로 돌파할 때 진입
 * - stop   : 손절가 — 마지막 수축 저점, 최대 −7.5% 이내로 제한
 * - target : 3R 목표가 = pivot + 3 × (pivot − stop)
 * - volRatio : 거래량 수축비 (최근 5일 평균 거래량 ÷ 직전 50일 평균 거래량, 낮을수록 마름)
 * - contractions : 최근 수축 파동의 고점→저점 폭(%), 오래된 파동 → 최근 파동 순
 */
data class StockPick(
    val code: String,
    val name: String,
    val entry: Double,
    val stop: Double,
    val target: Double,
    val changePct: Double,
    val volRatio: Double,
    val match: MatchLevel,
    /** 통과한 8대 추세 조건 수 (0..8). */
    val conditions: Int = 8,
    /** 피봇 돌파가. */
    val pivot: Double = entry,
    /** 최근 수축 파동 폭(%) — 오래된 파동 → 최근 파동. */
    val contractions: List<Double> = emptyList(),
    /** 상대강도 점수 = 0.4×6개월 수익률 + 0.6×12개월 수익률(%). */
    val rsScore: Double? = null,
    /** 매일 자동 스캐너(picks.json)가 남긴 선정 사유. 내장 데이터는 null. */
    val reason: String? = null,
)

enum class DayTag { BASE, CLOSE, LIVE, MANUAL }

data class BacktestDay(
    val date: String,
    val tag: DayTag,
    val noteRes: Int? = null,
    val tradeCount: Int? = null,
    val prices: Map<String, Double>,
    val high: Map<String, Double> = emptyMap(),
    val low: Map<String, Double> = emptyMap(),
    /** 동적으로 만든 메모(예: 갱신 시각 "17:20 기준"). noteRes 보다 우선한다. */
    val noteText: String? = null,
)

/** 공개 시세에서 받아온 종목 1개의 최신 값. */
data class LiveQuote(
    val price: Double,
    val changePct: Double,
    val volumeRatio: Double?,
    /** 거래소 현지 날짜 (yyyy-MM-dd). */
    val quoteDate: String,
    val dayHigh: Double? = null,
    val dayLow: Double? = null,
    /** 조회 시점이 정규장 시간 안이었는지. */
    val marketOpen: Boolean = false,
    // ── 최신 종가(또는 현재가) 기준 8대 추세 조건 + VCP 재평가 — 계산할 수 없으면 null ──
    val ma50: Double? = null,
    val ma150: Double? = null,
    val ma200: Double? = null,
    /** 통과한 8대 추세 조건 수 (0..8). */
    val conditions: Int? = null,
    /** 최근 수축 파동 폭(%) — 오래된 파동 → 최근 파동. */
    val contractions: List<Double> = emptyList(),
    /** 최신 종가 기준 피봇 돌파가. */
    val pivot: Double? = null,
    /** 최신 종가 기준 손절가(최대 −7.5% 원칙). */
    val stop: Double? = null,
    /** 최신 종가 기준 3R 목표가. */
    val target: Double? = null,
    /** 8대 조건 + VCP 완벽 충족 여부. */
    val qualified: Boolean? = null,
)

/** 시장별 마지막 시세 갱신 정보. */
data class LiveMeta(
    val fetchedAtMillis: Long,
    val quoteDate: String,
    val count: Int,
    /** 갱신 시점에 정규장이 열려 있던 종목이 하나라도 있었는지(장중 시세). */
    val marketOpen: Boolean = false,
)

data class BacktestSnapshot(
    val id: String,
    val market: Market,
    val round: Int,
    val recDate: String,
    val recNoteRes: Int,
    val holidayNoteRes: Int? = null,
    val stocks: List<StockPick>,
    val days: List<BacktestDay>,
)

/**
 * 회차 선택기용 정렬 — 최신 회차가 맨 앞(최신순).
 * 기준일(asOfDate)이 늦을수록, 같은 날짜면 회차 번호가 클수록 최신이다.
 * 진입 시·시장 전환 시 기본 선택은 항상 이 목록의 첫 번째(가장 최근 생성한 회차)다.
 */
fun snapshotsNewestFirst(snapshots: List<BacktestSnapshot>): List<BacktestSnapshot> =
    snapshots.sortedWith(
        compareByDescending<BacktestSnapshot> { it.recDate }.thenByDescending { it.round }
    )

/** 시장 1개의 화면용 메타데이터. */
data class MarketSpec(
    val market: Market,
    val nameRes: Int,
    val siteNameRes: Int,
    val asOfDate: String,
    val retrievedDate: String,
    val unitRes: Int,
    val prefixUnit: Boolean,
    val decimals: Int,
    val trimZeros: Boolean,
    val defaultPrincipal: Double,
    val candidatesCount: Int,
    val perfectCount: Int,
    val nearCount: Int,
    val picks: List<StockPick>,
    /** 기본(최신) 회차 스냅샷. */
    val snapshot: BacktestSnapshot,
    /** picks.json history 의 모든 회차 스냅샷 — 오래된 회차 → 최신 회차 순. 내장 데이터는 [snapshot] 하나. */
    val snapshots: List<BacktestSnapshot> = listOf(snapshot),
    val searchExample: String,
    val verifiedNoteRes: Int? = null,
    /** picks.json 의 해당 시장이 최신 스캔 실패로 이전 데이터를 유지한 상태인지. */
    val stale: Boolean = false,
    val staleReason: String? = null,
    /** picks.json 의 해당 시장 스캔 요약(후보/분석/조건 충족 종목 수 등). */
    val scanNote: String? = null,
    /** picks.json 이 만들어진 시각(ms, epoch) — 화면에 추천 갱신 시각으로 표시. */
    val feedGeneratedAtMillis: Long? = null,
    /** 기기가 picks.json 을 마지막으로 받아 캐시한 시각(ms, epoch). */
    val feedFetchedAtMillis: Long? = null,
    /** picks.json 의 asOfBasis — today_close(당일 종가) | prev_close(직전 확정 종가). */
    val asOfBasis: String? = null,
)

/** 계산기 결과. */
enum class CalcError { NONE, ACCOUNT, LOSS_PCT, ENTRY_STOP, STOP_GE }

enum class LimitMode { NONE, RISK_ZERO, AFFORD_ZERO, ZERO, ADJUSTED }

enum class ResistMode { NONE, CHECK_VALUE, HALF_EXIT, OK }

data class CalcResult(
    val error: CalcError = CalcError.NONE,
    val qty: Long = 0,
    val invested: Double = 0.0,
    val weightPct: Double = 0.0,
    val maxLoss: Double = 0.0,
    val stopPct: Double = 0.0,
    val r1: Double = 0.0,
    val r2: Double = 0.0,
    val target: Double = 0.0,
    val profit: Double = 0.0,
    val riskPerShare: Double = 0.0,
    val limitMode: LimitMode = LimitMode.NONE,
    val riskQty: Long = 0,
    val affordQty: Long = 0,
    val resistMode: ResistMode = ResistMode.NONE,
    val resist: Double = 0.0,
)

data class BacktestStockStat(
    val stock: StockPick,
    val r1: Double,
    val mfe: Double?,
    val mae: Double?,
    val hitStop: Boolean,
    val hit1R: Boolean,
    val hit3R: Boolean,
    val lastPrice: Double,
    val lastRet: Double,
)

data class BacktestDayComputed(
    val date: String,
    val tag: DayTag,
    val noteRes: Int?,
    val tradeCount: Int?,
    val noteText: String? = null,
    val prices: Map<String, Double>,
    val high: Map<String, Double>,
    val low: Map<String, Double>,
    val manual: Boolean,
    val isBase: Boolean,
    val rets: List<Double>,
    val port: Double,
)

data class BacktestData(
    val days: List<BacktestDayComputed>,
    val trackDays: List<BacktestDayComputed>,
    val stats: List<BacktestStockStat>,
    val latest: BacktestDayComputed?,
    val portRet: Double,
    val value: Double,
    val pnl: Double,
    val pMfe: Double?,
    val pMae: Double?,
)

/** 기기 언어에 맞는 기본 시장. */
fun defaultMarketForLocale(locale: Locale): Market {
    val lang = locale.language.lowercase(Locale.ROOT)
    return when (lang) {
        "ko" -> Market.KR
        "ja" -> Market.JP
        "zh" -> Market.TW
        "es" -> Market.ES
        "pt" -> Market.BR
        "de" -> Market.DE
        "fr" -> Market.FR
        "id", "in" -> Market.ID
        "vi" -> Market.VN
        else -> Market.US
    }
}

/**
 * VCP(변동성 축소 패턴) + 8대 추세 조건 계산 규칙.
 * 스캐너 tools/scan.py 의 analyze() 와 같은 공식이다.
 */
object VcpRules {

    /** 8대 추세 조건 수. */
    const val CONDITION_COUNT = 8

    /** 200일선 1개월 상승 확인에 필요한 최소 일봉 수(200 + 20). */
    const val MIN_BARS = 220

    /** 52주 고가·저가 계산 구간(거래일). */
    const val YEAR_BARS = 252

    /** 수축 파동 탐색 구간(최근 거래일). */
    const val BASE_WINDOW = 65

    /** 지그재그 스윙 확인 최소 반전 폭(%). */
    const val ZIGZAG_PCT = 3.0

    /** 수축 파동 최소 깊이(%). */
    const val MIN_WAVE_DEPTH = 3.0

    /** 마지막 수축 최대 깊이(%). 이보다 넓으면 VCP 로 보지 않는다. */
    const val MAX_FINAL_DEPTH = 12.0

    /** 거래량 마름 기준 — 5일 평균 ÷ 50일 평균. */
    const val MAX_DRY_UP = 0.85

    /** 피봇 대비 허용 진입 거리 — 피봇 −10% ~ +3%. */
    const val NEAR_PIVOT_LOW = 0.90
    const val NEAR_PIVOT_HIGH = 1.03

    /** 손절가 최대 폭(%). −7.5% 를 넘으면 피봇 −7.5% 로 제한한다. */
    const val MAX_STOP_PCT = 7.5

    /** 목표가 R 배수(3R). */
    const val TARGET_R = 3.0

    data class Eval(
        val ma50: Double,
        val ma150: Double,
        val ma200: Double,
        val conditions: List<Boolean>,
        val passed: Int,
        val high52: Double,
        val low52: Double,
        val r6m: Double,
        val r12m: Double,
        val rsScore: Double,
        val contractions: List<Double>,
        val pivot: Double?,
        val lastLow: Double?,
        val dryUp: Double?,
        val vcpOk: Boolean,
        val nearPivot: Boolean,
        val stop: Double?,
        val target: Double?,
        val qualified: Boolean,
    )

    fun sma(values: List<Double>, endIdx: Int, window: Int): Double? {
        if (endIdx - window + 1 < 0 || endIdx >= values.size) return null
        var sum = 0.0
        for (i in endIdx - window + 1..endIdx) sum += values[i]
        return sum / window
    }

    /**
     * 지그재그로 최근 [BASE_WINDOW]개 봉의 스윙 고점→저점 파동을 찾는다.
     * 반환: (고점, 저점) 목록 — 오래된 파동 → 최근 파동.
     */
    fun swingLegs(highs: List<Double>, lows: List<Double>): List<Pair<Double, Double>> {
        val n = highs.size
        if (n < 2) return emptyList()
        val start = max(0, n - BASE_WINDOW)
        val th = ZIGZAG_PCT / 100.0
        var dir = 0
        var peak = highs[start]
        var trough = lows[start]
        val pivots = ArrayList<Pair<Int, Double>>() // kind: 1=peak, -1=trough
        for (i in start until n) {
            val h = highs[i]
            val l = lows[i]
            if (dir == 0) {
                if (h > peak) peak = h
                if (l < trough) trough = l
                if (peak > 0.0 && (peak - l) / peak >= th) {
                    pivots.add(1 to peak)
                    dir = -1
                    trough = l
                } else if (trough > 0.0 && (h - trough) / trough >= th) {
                    pivots.add(-1 to trough)
                    dir = 1
                    peak = h
                }
                continue
            }
            if (dir == 1) {
                if (h > peak) peak = h
                if (peak > 0.0 && (peak - l) / peak >= th) {
                    pivots.add(1 to peak)
                    dir = -1
                    trough = l
                }
            } else {
                if (l < trough) trough = l
                if (trough > 0.0 && (h - trough) / trough >= th) {
                    pivots.add(-1 to trough)
                    dir = 1
                    peak = h
                }
            }
        }
        if (dir == 1) pivots.add(1 to peak)
        else if (dir == -1) pivots.add(-1 to trough)

        val legs = ArrayList<Pair<Double, Double>>()
        var lastPeak: Double? = null
        for ((kind, v) in pivots) {
            if (kind == 1) {
                lastPeak = v
            } else if (lastPeak != null) {
                val depth = (lastPeak - v) / lastPeak * 100.0
                if (depth >= MIN_WAVE_DEPTH) legs.add(lastPeak to v)
                lastPeak = null
            }
        }
        return legs
    }

    /**
     * 일봉(고가·저가·종가·거래량 배열)으로 8대 추세 조건과 VCP 를 계산한다.
     * 봉이 [MIN_BARS]개 미만이면 null(추정값을 만들지 않는다).
     */
    fun evaluate(
        highs: List<Double>,
        lows: List<Double>,
        closes: List<Double>,
        volumes: List<Double?>,
        price: Double,
    ): Eval? {
        val n = closes.size
        if (n < MIN_BARS || highs.size != n || lows.size != n) return null
        val t = n - 1
        val ma50 = sma(closes, t, 50) ?: return null
        val ma150 = sma(closes, t, 150) ?: return null
        val ma200 = sma(closes, t, 200) ?: return null
        val ma200Prev = sma(closes, t - 20, 200) ?: return null

        val from52 = max(0, t - YEAR_BARS + 1)
        var high52 = Double.MIN_VALUE
        var low52 = Double.MAX_VALUE
        for (i in from52..t) {
            if (highs[i] > high52) high52 = highs[i]
            if (lows[i] < low52) low52 = lows[i]
        }
        val idx6m = max(0, t - 126)
        val idx12m = max(0, t - 252)
        val r6m = if (closes[idx6m] > 0.0) (price / closes[idx6m] - 1.0) * 100.0 else 0.0
        val r12m = if (closes[idx12m] > 0.0) (price / closes[idx12m] - 1.0) * 100.0 else 0.0
        val rsScore = 0.4 * r6m + 0.6 * r12m

        val conditions = listOf(
            price > ma150 && price > ma200,
            ma150 > ma200,
            ma200 > ma200Prev,
            ma50 > ma150 && ma50 > ma200,
            price > ma50,
            low52 > 0.0 && price >= low52 * 1.30,
            high52 > 0.0 && price >= high52 * 0.75,
            r6m > 0.0 && r12m > 0.0,
        )
        val passed = conditions.count { it }

        val legs = swingLegs(highs, lows)
        val contractions = legs.takeLast(3).map { (pk, tr) -> (pk - tr) / pk * 100.0 }
        val pivot = legs.lastOrNull()?.first
        val lastLow = legs.lastOrNull()?.second

        // 거래량 수축비 = 최근 5일 평균 거래량 ÷ 직전 50일 평균 거래량
        val recentVols = (max(0, t - 4)..t).mapNotNull { volumes.getOrNull(it) }.filter { it > 0.0 }
        val baseFrom = max(0, t - 54)
        val baseVols = (baseFrom until max(0, t - 4)).mapNotNull { volumes.getOrNull(it) }.filter { it > 0.0 }
        val dryUp = if (recentVols.isNotEmpty() && baseVols.isNotEmpty()) {
            recentVols.average() / baseVols.average()
        } else Double.NaN

        val contracting = contractions.size >= 2 && contractions.zipWithNext().all { (a, b) -> b < a * 0.95 }
        val finalTight = contractions.isNotEmpty() && contractions.last() <= MAX_FINAL_DEPTH
        val volumeOk = !dryUp.isNaN() && dryUp <= MAX_DRY_UP
        val vcpOk = contracting && finalTight && volumeOk
        val nearPivot = pivot != null && price >= pivot * NEAR_PIVOT_LOW && price <= pivot * NEAR_PIVOT_HIGH

        var stop: Double? = null
        var target: Double? = null
        if (pivot != null && lastLow != null && lastLow > 0.0 && lastLow < pivot) {
            val capped = max(lastLow, pivot * (1.0 - MAX_STOP_PCT / 100.0))
            stop = capped
            target = pivot + TARGET_R * (pivot - capped)
        }
        val qualified = passed == CONDITION_COUNT && vcpOk && nearPivot && stop != null

        return Eval(
            ma50 = ma50, ma150 = ma150, ma200 = ma200,
            conditions = conditions, passed = passed,
            high52 = high52, low52 = low52,
            r6m = r6m, r12m = r12m, rsScore = rsScore,
            contractions = contractions, pivot = pivot, lastLow = lastLow,
            dryUp = if (dryUp.isNaN()) null else dryUp,
            vcpOk = vcpOk, nearPivot = nearPivot,
            stop = stop, target = target, qualified = qualified,
        )
    }
}
