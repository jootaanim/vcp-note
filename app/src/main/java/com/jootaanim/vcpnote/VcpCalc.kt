package com.jootaanim.vcpnote

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

/** 숫자·퍼센트 표기. */
object Fmt {
    fun formatNumber(value: Double, decimals: Int = 0, trimZeros: Boolean = false): String {
        var s = String.format(Locale.US, "%,.${decimals}f", value)
        if (trimZeros && s.contains('.')) {
            s = s.trimEnd('0').trimEnd('.')
        }
        if (s.startsWith("-0") && s.all { it == '-' || it == '0' || it == '.' || it == ',' }) {
            s = s.removePrefix("-")
        }
        return s
    }

    fun formatSignedPct(value: Double?): String {
        if (value == null || value.isNaN() || value.isInfinite()) return "—"
        if (abs(value) < 0.005) return "0.00%"
        val sign = if (value > 0) "+" else "-"
        return sign + String.format(Locale.US, "%.2f%%", abs(value))
    }

    fun formatPct(value: Double?): String {
        if (value == null || value.isNaN() || value.isInfinite()) return "—"
        val text = if (abs(value) >= 1) String.format(Locale.US, "%.1f", value) else String.format(Locale.US, "%.2f", value)
        return "$text%"
    }

    fun formatSignedNumber(value: Double?, decimals: Int = 0, trimZeros: Boolean = false): String {
        if (value == null || value.isNaN() || value.isInfinite()) return "—"
        val rounded = Math.round(value * 100.0) / 100.0
        if (abs(rounded) < 0.005) return formatNumber(0.0, decimals, trimZeros)
        val sign = if (rounded > 0) "+" else "-"
        return sign + formatNumber(abs(value), decimals, trimZeros)
    }

    /** "2026-12-28" → "12/28" */
    fun shortDate(date: String): String {
        val parts = date.split("-")
        if (parts.size != 3) return date
        val m = parts[1].toIntOrNull() ?: return date
        val d = parts[2].toIntOrNull() ?: return date
        return "$m/$d"
    }

    /** 밀리초 타임스탬프 → 기기 시간대 기준 "12/28 17:20" */
    fun shortDateTime(epochMillis: Long): String {
        val fmt = java.text.SimpleDateFormat("M/d HH:mm", Locale.US)
        fmt.timeZone = java.util.TimeZone.getDefault()
        return fmt.format(java.util.Date(epochMillis))
    }

    /** 밀리초 타임스탬프 → 기기 시간대 기준 "17:20" */
    fun timeHm(epochMillis: Long): String {
        val fmt = java.text.SimpleDateFormat("HH:mm", Locale.US)
        fmt.timeZone = java.util.TimeZone.getDefault()
        return fmt.format(java.util.Date(epochMillis))
    }

    fun parseNumber(text: String): Double? {
        val raw = text.trim().replace(",", "")
        if (raw.isEmpty()) return null
        val sb = StringBuilder()
        var dot = false
        for (ch in raw) {
            if (ch.isDigit()) sb.append(ch)
            else if (ch == '.' && !dot) { dot = true; sb.append(ch) }
        }
        var s = sb.toString()
        if (s.isEmpty() || s == ".") return null
        if (s.startsWith(".")) s = "0$s"
        if (s.endsWith(".")) s = s.dropLast(1)
        return s.toDoubleOrNull()
    }

    /** 입력 칸에 저장할 숫자 텍스트 — 숫자와 소수점 하나만 남긴다. */
    fun sanitizeNumberInput(text: String, maxDecimals: Int = 2): String {
        val raw = text.replace(",", "")
        val sb = StringBuilder()
        var dot = false
        var decCount = 0
        for (ch in raw) {
            if (ch.isDigit()) {
                if (dot) {
                    if (decCount < maxDecimals) { sb.append(ch); decCount++ }
                } else sb.append(ch)
            } else if (ch == '.' && !dot && maxDecimals > 0) {
                dot = true; sb.append('.')
            }
        }
        var s = sb.toString()
        // 앞자리 0 정리: "0005" → "5", "0.5" 유지
        while (s.length > 1 && s[0] == '0' && s[1] != '.') s = s.drop(1)
        if (s.length > 14) s = s.take(14)
        return s
    }
}

/** 나라별 최적 증권 사이트 링크. */
object StockLinks {
    const val NAVER_BASE = "https://m.stock.naver.com/domestic/stock/"
    const val YAHOO_JP_BASE = "https://finance.yahoo.co.jp/quote/"
    const val YAHOO_US_BASE = "https://finance.yahoo.com/quote/"
    const val YAHOO_TW_BASE = "https://tw.stock.yahoo.com/quote/"
    const val YAHOO_ES_BASE = "https://es.finance.yahoo.com/quote/"
    const val YAHOO_BR_BASE = "https://br.financas.yahoo.com/quote/"
    const val YAHOO_DE_BASE = "https://de.finance.yahoo.com/quote/"
    const val YAHOO_FR_BASE = "https://fr.finance.yahoo.com/quote/"
    const val YAHOO_ID_BASE = "https://finance.yahoo.com/quote/"
    const val TRADINGVIEW_VN_BASE = "https://vn.tradingview.com/symbols/HOSE-"

    fun quoteUrl(market: Market, code: String): String {
        val c = code.trim().uppercase(Locale.ROOT)
        return when (market) {
            Market.KR -> "$NAVER_BASE$c/total"
            Market.JP -> "$YAHOO_JP_BASE$c.T"
            Market.US -> "$YAHOO_US_BASE$c"
            Market.TW -> "$YAHOO_TW_BASE$c.TW"
            Market.ES -> "$YAHOO_ES_BASE$c"
            Market.BR -> "$YAHOO_BR_BASE$c.SA"
            Market.DE -> "$YAHOO_DE_BASE$c.DE"
            Market.FR -> "$YAHOO_FR_BASE$c.PA"
            Market.ID -> "$YAHOO_ID_BASE$c.JK"
            Market.VN -> "$TRADINGVIEW_VN_BASE$c/"
        }
    }

    /** 사용자가 검색창에 넣은 티커를 시장 접미사 없이 받아 링크를 만든다. */
    fun isPlausibleTicker(text: String): Boolean {
        val t = text.trim()
        return t.length in 1..12 && t.all {
            it in 'A'..'Z' || it in 'a'..'z' || it in '0'..'9' || it == '.' || it == '-'
        }
    }
}

/** 손절폭 기준 포지션 사이징 + R 배수(1R·2R·3R) 목표 계산기. */
object Calculator {
    fun compute(
        account: Double?,
        lossPct: Double?,
        entry: Double?,
        stop: Double?,
        resist: Double?,
    ): CalcResult {
        if (account == null || account <= 0.0) return CalcResult(error = CalcError.ACCOUNT)
        if (lossPct == null || lossPct <= 0.0 || lossPct > 100.0) return CalcResult(error = CalcError.LOSS_PCT)
        if (entry == null || entry <= 0.0 || stop == null || stop <= 0.0) return CalcResult(error = CalcError.ENTRY_STOP)
        if (stop >= entry) return CalcResult(error = CalcError.STOP_GE)

        val riskPerShare = entry - stop
        val stopPct = riskPerShare / entry * 100.0
        val maxLoss = account * lossPct / 100.0
        val riskQty = floor(maxLoss / riskPerShare).toLong()
        val affordQty = floor(account / entry).toLong()
        val qty = minOf(riskQty, affordQty)
        val invested = qty * entry
        val weightPct = invested / account * 100.0
        val r1 = entry + riskPerShare
        val r2 = entry + 2.0 * riskPerShare
        val target = entry + 3.0 * riskPerShare
        val profit = (target - entry) * qty

        val limitMode = when {
            qty > 0L && riskQty > affordQty -> LimitMode.ADJUSTED
            qty > 0L -> LimitMode.NONE
            riskQty == 0L -> LimitMode.RISK_ZERO
            affordQty == 0L -> LimitMode.AFFORD_ZERO
            else -> LimitMode.ZERO
        }

        var resistMode = ResistMode.NONE
        var resistVal = 0.0
        if (resist != null && resist > 0.0) {
            resistVal = resist
            resistMode = when {
                resist <= entry -> ResistMode.CHECK_VALUE
                resist < target -> ResistMode.HALF_EXIT
                else -> ResistMode.OK
            }
        }

        return CalcResult(
            error = CalcError.NONE,
            qty = qty,
            invested = invested,
            weightPct = weightPct,
            maxLoss = maxLoss,
            stopPct = stopPct,
            r1 = r1,
            r2 = r2,
            target = target,
            profit = profit,
            riskPerShare = riskPerShare,
            limitMode = limitMode,
            riskQty = riskQty,
            affordQty = affordQty,
            resistMode = resistMode,
            resist = resistVal,
        )
    }
}

/** 추천 이후 일별 가격으로 동일비중 포트폴리오 수익률·MFE/MAE·상태 배지를 계산한다. */
object BacktestCalc {

    private data class RawDay(
        val date: String,
        val tag: DayTag,
        val noteRes: Int?,
        val noteText: String?,
        val tradeCount: Int?,
        val prices: Map<String, Double>,
        val high: Map<String, Double>,
        val low: Map<String, Double>,
        val manual: Boolean,
        val isBase: Boolean,
    )

    fun compute(
        snapshot: BacktestSnapshot,
        principal: Double,
        manual: Map<String, Map<String, Double>>,
        liveDay: BacktestDay? = null,
    ): BacktestData {
        val stocks = snapshot.stocks
        val dayMap = LinkedHashMap<String, RawDay>()
        for (d in snapshot.days) {
            dayMap[d.date] = RawDay(
                date = d.date, tag = d.tag, noteRes = d.noteRes, noteText = d.noteText, tradeCount = d.tradeCount,
                prices = d.prices, high = d.high, low = d.low, manual = false,
                isBase = d.date == snapshot.recDate,
            )
        }
        // 갱신 버튼으로 받은 최신 시세 — 추천일 이후 날짜면 그 날의 시세로 반영한다.
        if (liveDay != null && liveDay.date > snapshot.recDate) {
            dayMap[liveDay.date] = RawDay(
                date = liveDay.date, tag = liveDay.tag, noteRes = liveDay.noteRes, noteText = liveDay.noteText,
                tradeCount = liveDay.tradeCount, prices = liveDay.prices, high = liveDay.high, low = liveDay.low,
                manual = false, isBase = false,
            )
        }
        for ((date, prices) in manual) {
            if (date <= snapshot.recDate) continue
            dayMap[date] = RawDay(
                date = date, tag = DayTag.MANUAL, noteRes = R.string.note_manual, noteText = null, tradeCount = null,
                prices = prices, high = emptyMap(), low = emptyMap(), manual = true, isBase = false,
            )
        }
        val dates = dayMap.keys.sorted()
        val days = dates.map { date ->
            val d = dayMap.getValue(date)
            val rets = stocks.map { s ->
                val price = d.prices[s.code]?.takeIf { it > 0.0 } ?: s.entry
                (price - s.entry) / s.entry * 100.0
            }
            val port = if (stocks.isEmpty()) 0.0 else rets.sum() / stocks.size
            BacktestDayComputed(
                date = d.date, tag = d.tag, noteRes = d.noteRes, noteText = d.noteText, tradeCount = d.tradeCount,
                prices = d.prices, high = d.high, low = d.low,
                manual = d.manual, isBase = d.isBase, rets = rets, port = port,
            )
        }

        val trackDays = days.filter { !it.isBase }
        val stats = stocks.mapIndexed { i, s ->
            val risk = s.entry - s.stop
            val r1 = s.entry + risk
            var mfe: Double? = null
            var mae: Double? = null
            var hitStop = false
            var hit1R = false
            var hit3R = false
            for (d in trackDays) {
                val fallback = d.prices[s.code] ?: s.entry
                val hi = d.high[s.code] ?: fallback
                val lo = d.low[s.code] ?: fallback
                val mfeR = (hi - s.entry) / s.entry * 100.0
                val maeR = (lo - s.entry) / s.entry * 100.0
                if (mfe == null || mfeR > mfe) mfe = mfeR
                if (mae == null || maeR < mae) mae = maeR
                if (lo <= s.stop) hitStop = true
                if (hi >= r1) hit1R = true
                if (hi >= s.target) hit3R = true
            }
            val last = days.lastOrNull()
            BacktestStockStat(
                stock = s, r1 = r1, mfe = mfe, mae = mae,
                hitStop = hitStop, hit1R = hit1R, hit3R = hit3R,
                lastPrice = last?.prices?.get(s.code) ?: s.entry,
                lastRet = last?.rets?.getOrNull(i) ?: 0.0,
            )
        }

        val latest = days.lastOrNull()
        val portRet = latest?.port ?: 0.0
        val value = principal * (1.0 + portRet / 100.0)
        val pnl = value - principal
        var pMfe: Double? = null
        var pMae: Double? = null
        for (d in trackDays) {
            if (pMfe == null || d.port > pMfe) pMfe = d.port
            if (pMae == null || d.port < pMae) pMae = d.port
        }
        return BacktestData(
            days = days, trackDays = trackDays, stats = stats, latest = latest,
            portRet = portRet, value = value, pnl = pnl, pMfe = pMfe, pMae = pMae,
        )
    }
}
