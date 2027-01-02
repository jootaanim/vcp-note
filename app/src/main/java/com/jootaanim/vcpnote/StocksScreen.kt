package com.jootaanim.vcpnote

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class StockFilter(val key: String, val labelRes: Int) {
    ALL("all", R.string.filter_all),
    PERFECT("perfect", R.string.filter_perfect),
    NEAR("near", R.string.filter_near),
}

@Composable
fun MarketChipsRow(
    selected: Market,
    onSelect: (Market) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for (m in Market.displayOrder) {
            val spec = AppData.spec(m)
            PillChip(
                text = stringResource(spec.nameRes),
                selected = m == selected,
                onClick = { onSelect(m) },
                modifier = Modifier.testTag("${tagPrefix}_${m.id}"),
            )
        }
    }
}

@Composable
fun StocksScreen(
    market: Market,
    filter: StockFilter,
    onFilterChange: (StockFilter) -> Unit,
    pickCount: PickCount,
    onPickCountChange: (PickCount) -> Unit,
    onMarketChange: (Market) -> Unit,
    onUseInCalculator: (StockPick) -> Unit,
    onOpenUrl: (String) -> Unit,
    liveQuotes: Map<String, LiveQuote>,
    liveMeta: LiveMeta?,
    refreshing: Boolean,
    refreshFailed: Boolean,
    picksFailed: Boolean = false,
    onRefresh: () -> Unit,
) {
    val c = finColors
    val spec = AppData.spec(market)
    val siteName = stringResource(spec.siteNameRes)
    var searchText by remember(market) { mutableStateOf("") }
    var searchError by remember(market) { mutableStateOf(false) }

    // 표시 개수(기본 5개)만큼 상위에서 자른 뒤, 필터 칩으로 다시 걸러 낸다.
    // 충족 종목이 선택한 개수보다 적으면 있는 개수만큼만 보여 준다(억지로 채우지 않음).
    val capped = picksForDisplay(spec.picks, pickCount)
    val filtered = capped.filter {
        when (filter) {
            StockFilter.ALL -> true
            StockFilter.PERFECT -> it.match == MatchLevel.PERFECT
            StockFilter.NEAR -> it.match == MatchLevel.NEAR
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
            .testTag("stocks_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 소개 배지 + 투자 주의 문구
        FinCard(padding = 18.dp) {
            Text(
                text = stringResource(R.string.intro_badge),
                color = c.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 24.sp,
                modifier = Modifier.testTag("stocks_intro"),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.intro_sub),
                color = c.sub,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
        DisclaimerCard(
            text = stringResource(R.string.disclaimer_line),
            modifier = Modifier.testTag("stocks_disclaimer"),
        )

        // 시장 선택 칩
        MarketChipsRow(
            selected = market,
            onSelect = onMarketChange,
            tagPrefix = "market_chip",
            modifier = Modifier.testTag("market_chips"),
        )

        // 기준일 안내 카드 + 최신 시세 갱신 버튼
        FinCard(padding = 18.dp) {
            // v1.0.6 — 기준일은 항상 한 줄: `기준일: 2026-12-30 종가 · 1/2 조회`.
            // 날짜·종가는 굵게, 조회일 캡션은 작은 회색으로 한 Text 안에 이어 붙여 줄바꿈을 막는다.
            val asofMain = stringResource(R.string.stocks_asof, spec.asOfDate)
            val asofRetrieved = stringResource(R.string.stocks_asof_retrieved, Fmt.shortDate(spec.retrievedDate))
            val asofLine = buildAnnotatedString {
                append(asofMain)
                append(" · ")
                withStyle(SpanStyle(color = c.sub, fontSize = 12.sp, fontWeight = FontWeight.Medium)) {
                    append(asofRetrieved)
                }
            }
            Text(
                text = asofLine,
                color = c.text,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 20.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().testTag("stocks_asof"),
            )
            // 기준일이 당일 종가인지 직전 확정 종가인지 배지로 분명히 표시한다(asOfBasis).
            if (spec.asOfBasis == "today_close" || spec.asOfBasis == "prev_close") {
                Spacer(Modifier.height(6.dp))
                val today = spec.asOfBasis == "today_close"
                SmallBadge(
                    text = stringResource(if (today) R.string.asof_basis_today else R.string.asof_basis_prev),
                    fg = if (today) c.green else c.amberText,
                    bg = if (today) c.greenSoft else c.amberBg,
                    modifier = Modifier.testTag("stocks_asof_basis"),
                )
            }
            if (spec.feedGeneratedAtMillis != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.picks_updated_fmt, Fmt.shortDateTime(spec.feedGeneratedAtMillis)),
                    color = c.blueDeep,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("stocks_picks_updated"),
                )
            }
            if (spec.stale) {
                Spacer(Modifier.height(6.dp))
                SmallBadge(
                    text = stringResource(R.string.stale_badge),
                    fg = c.amberText,
                    bg = c.amberBg,
                    modifier = Modifier.testTag("stocks_stale_badge"),
                )
                val reason = spec.staleReason
                if (!reason.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.stale_reason_fmt, reason),
                        color = c.amberText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.testTag("stocks_stale_reason"),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.stocks_status_note),
                    color = c.sub,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.weight(1f).testTag("stocks_status_note"),
                )
                Spacer(Modifier.width(10.dp))
                RefreshChip(
                    refreshing = refreshing,
                    onClick = onRefresh,
                    modifier = Modifier.testTag("btn_refresh_stocks"),
                )
            }
            // v1.0.6 — 중복되던 두 줄(후보 요약 + 스캔 노트)을 한 줄로 합친다.
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(
                    R.string.stocks_meta,
                    spec.candidatesCount,
                    spec.perfectCount,
                    spec.nearCount,
                ),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().testTag("stocks_meta"),
            )
            if (liveMeta != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.refresh_success_fmt, Fmt.shortDateTime(liveMeta.fetchedAtMillis)),
                    color = c.blueDeep,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("stocks_last_updated"),
                )
                // 시세 기준일 — 장마감 후면 "당일 종가", 장중이면 "장중(현재가)"
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(
                        if (liveMeta.marketOpen) R.string.live_basis_open_fmt else R.string.live_basis_close_fmt,
                        liveMeta.quoteDate,
                    ),
                    color = c.blueDeep,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("stocks_live_basis"),
                )
            }
            if (refreshFailed) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.refresh_fail),
                    color = c.up,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("stocks_refresh_error"),
                )
            }
            if (picksFailed) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.refresh_picks_fail),
                    color = c.amberText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("stocks_picks_error"),
                )
            }
            if (spec.verifiedNoteRes != null) {
                Spacer(Modifier.height(8.dp))
                SmallBadge(
                    text = stringResource(spec.verifiedNoteRes),
                    fg = c.green,
                    bg = c.greenSoft,
                    modifier = Modifier.testTag("stocks_verified"),
                )
            }
        }

        // 표시 개수 선택 칩 (3 / 5 / 10 / 전체, 기본 5개) — 선택값은 SharedPreferences 에 저장
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.pick_count_label),
                color = c.text,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("pick_count_label"),
            )
            Row(
                modifier = Modifier.fillMaxWidth().testTag("pick_count_row"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (pc in PickCount.entries) {
                    PillChip(
                        text = if (pc.limit != null) pc.limit.toString() else stringResource(R.string.count_all),
                        selected = pc == pickCount,
                        onClick = { onPickCountChange(pc) },
                        modifier = Modifier.testTag("pick_count_${pc.key}"),
                    )
                }
            }
            Text(
                text = stringResource(R.string.pick_count_summary, spec.picks.size, capped.size),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.testTag("pick_count_summary"),
            )
        }

        // 필터 칩
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (f in StockFilter.entries) {
                PillChip(
                    text = stringResource(f.labelRes),
                    selected = f == filter,
                    onClick = { onFilterChange(f) },
                    modifier = Modifier.testTag("filter_${f.key}"),
                )
            }
        }

        // 종목 카드
        if (filtered.isEmpty()) {
            Text(
                text = stringResource(R.string.empty_filter),
                color = c.sub,
                fontSize = 13.5.sp,
                modifier = Modifier.padding(vertical = 12.dp).testTag("stocks_empty"),
            )
        } else {
            for (pick in filtered) {
                StockCard(
                    market = market,
                    spec = spec,
                    pick = pick,
                    live = liveQuotes[pick.code],
                    siteName = siteName,
                    onOpenUrl = { onOpenUrl(StockLinks.quoteUrl(market, pick.code)) },
                    onUseInCalculator = { onUseInCalculator(pick) },
                )
            }
        }

        if (spec.picks.size < 3) {
            Text(
                text = stringResource(R.string.picks_few, spec.picks.size, spec.asOfDate),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.testTag("picks_few"),
            )
        }

        // 다른 종목 검색
        FinCard(padding = 18.dp) {
            Text(
                text = stringResource(R.string.search_title),
                color = c.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.search_desc, siteName),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                FinTextField(
                    value = searchText,
                    onValueChange = {
                        searchText = it.uppercase()
                        searchError = false
                    },
                    hint = stringResource(R.string.search_hint, spec.searchExample),
                    modifier = Modifier.weight(1f).testTag("stocks_search_input"),
                    keyboardType = KeyboardType.Ascii,
                )
                Spacer(Modifier.width(8.dp))
                FinButton(
                    text = stringResource(R.string.search_button),
                    onClick = {
                        if (StockLinks.isPlausibleTicker(searchText)) {
                            onOpenUrl(StockLinks.quoteUrl(market, searchText))
                        } else {
                            searchError = true
                        }
                    },
                    modifier = Modifier.testTag("btn_search_open"),
                    compact = true,
                )
            }
            if (searchError) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.search_invalid),
                    color = c.up,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("search_error"),
                )
            }
        }

        Text(
            text = stringResource(R.string.stocks_footer_note),
            color = c.muted,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            modifier = Modifier.padding(horizontal = 4.dp).testTag("stocks_footer_note"),
        )
    }
}

/** 수축 파동 폭 목록 → "18.4% → 9.2% → 4.6%" (폭은 소수 1자리). */
fun wavesText(waves: List<Double>): String {
    if (waves.isEmpty()) return "—"
    return waves.joinToString(" → ") { String.format(java.util.Locale.US, "%.1f%%", it) }
}

@Composable
private fun StockCard(
    market: Market,
    spec: MarketSpec,
    pick: StockPick,
    live: LiveQuote?,
    siteName: String,
    onOpenUrl: () -> Unit,
    onUseInCalculator: () -> Unit,
) {
    val c = finColors
    // 갱신된 공개 시세가 있으면 그 값을, 없으면 기준일 데이터를 보여 준다.
    val price = live?.price ?: pick.entry
    val changePct = live?.changePct ?: pick.changePct
    val volRatio: Double? = if (live != null) live.volumeRatio else pick.volRatio
    val contractions = if (live != null && live.contractions.isNotEmpty()) live.contractions else pick.contractions
    val conditions = live?.conditions ?: pick.conditions
    // 최신 종가 기준으로 다시 계산한 피봇·손절·목표가 있으면 그 값으로 갱신한다.
    val liveEval = live?.qualified == true && live.pivot != null && live.stop != null && live.target != null
    val pivot = if (liveEval) live!!.pivot!! else pick.pivot
    val stop = if (liveEval) live!!.stop!! else pick.stop
    val target = if (liveEval) live!!.target!! else pick.target
    val match = if (live != null && live.qualified != null) {
        if (live.qualified) MatchLevel.PERFECT else pick.match
    } else {
        pick.match
    }
    val toPivotPct = (pivot - price) / price * 100.0

    FinCard(modifier = Modifier.testTag("stock_card_${pick.code}")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            // 종목명 + 코드 + 증권사 배지 → 클릭 시 국가별 증권 사이트 열기
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenUrl() }
                    .testTag("stock_link_${pick.code}")
                    .padding(vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = pick.name,
                        color = c.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 23.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = pick.code,
                        color = c.sub,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.height(4.dp))
                SmallBadge(
                    text = stringResource(R.string.site_badge, siteName),
                    fg = c.blueDeep,
                    bg = c.blueSoft,
                    modifier = Modifier.testTag("stock_site_${pick.code}"),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                when (match) {
                    MatchLevel.PERFECT -> SmallBadge(
                        text = "● " + stringResource(R.string.badge_perfect),
                        fg = c.green,
                        bg = c.greenSoft,
                        modifier = Modifier.testTag("stock_badge_${pick.code}"),
                    )
                    MatchLevel.NEAR -> SmallBadge(
                        text = "● " + stringResource(R.string.badge_near),
                        fg = c.amberText,
                        bg = c.amberBg,
                        modifier = Modifier.testTag("stock_badge_${pick.code}"),
                    )
                }
                Spacer(Modifier.height(4.dp))
                SmallBadge(
                    text = stringResource(R.string.cond_badge_fmt, conditions, VcpRules.CONDITION_COUNT),
                    fg = if (conditions >= VcpRules.CONDITION_COUNT) c.blueDeep else c.amberText,
                    bg = if (conditions >= VcpRules.CONDITION_COUNT) c.blueSoft else c.amberBg,
                    modifier = Modifier.testTag("stock_cond_${pick.code}"),
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = moneyText(spec, price),
                color = c.text,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.testTag("stock_price_${pick.code}"),
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = Fmt.formatSignedPct(changePct),
                color = if (changePct > 0) c.up else if (changePct < 0) c.down else c.sub,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("stock_change_${pick.code}"),
            )
            if (live != null) {
                Spacer(Modifier.width(8.dp))
                SmallBadge(
                    text = stringResource(
                        if (live.marketOpen) R.string.live_badge_open else R.string.live_badge_close
                    ),
                    fg = c.blueDeep,
                    bg = c.blueSoft,
                    modifier = Modifier.testTag("stock_live_${pick.code}"),
                )
            }
        }

        // 최신 종가 기준 재평가 — VCP 완벽 충족 / 관찰 필요
        val liveEvalFlag: Boolean? = live?.qualified
        if (liveEvalFlag != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(
                    if (liveEvalFlag) R.string.live_eval_ok else R.string.live_eval_bad,
                    live?.conditions ?: conditions,
                ),
                color = if (liveEvalFlag) c.green else c.amberText,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 18.sp,
                modifier = Modifier.testTag("stock_live_eval_${pick.code}"),
            )
        }

        // VCP 수축 파동 + 거래량 수축비
        Spacer(Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.fill)
                .padding(horizontal = 12.dp, vertical = 11.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text = stringResource(R.string.label_waves), color = c.sub, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                Text(
                    text = wavesText(contractions),
                    color = c.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("stock_waves_${pick.code}"),
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text = stringResource(R.string.label_volume), color = c.sub, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                Text(
                    text = if (volRatio != null) stringResource(R.string.vol_ratio_fmt, volRatio) else "—",
                    color = if (volRatio != null && volRatio <= VcpRules.MAX_DRY_UP) c.green else c.amberText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("stock_vol_${pick.code}"),
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text = stringResource(R.string.label_pivot), color = c.sub, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(
                        if (toPivotPct >= 0) R.string.pivot_gap_fmt else R.string.pivot_above_fmt,
                        moneyText(spec, pivot),
                        Fmt.formatPct(kotlin.math.abs(toPivotPct)),
                    ),
                    color = c.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("stock_pivot_${pick.code}"),
                )
            }
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text = stringResource(R.string.label_stop), color = c.sub, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = moneyText(spec, stop),
                        color = c.text,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("stock_stop_${pick.code}"),
                    )
                    Text(
                        text = stringResource(
                            R.string.stop_pct_fmt,
                            Fmt.formatPct((pivot - stop) / pivot * 100.0),
                        ),
                        color = c.sub,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(7.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(text = stringResource(R.string.label_target), color = c.sub, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                Text(
                    text = moneyText(spec, target),
                    color = c.green,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("stock_target_${pick.code}"),
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        if (!pick.reason.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.scan_reason_prefix, pick.reason),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.testTag("stock_reason_${pick.code}"),
            )
            Spacer(Modifier.height(4.dp))
        }
        Text(
            text = stringResource(R.string.caution_title) + " · " + stringResource(stockNoteRes(pick)),
            color = c.sub,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            modifier = Modifier.testTag("stock_note_${pick.code}"),
        )

        Spacer(Modifier.height(12.dp))
        FinButton(
            text = stringResource(R.string.btn_add_to_calc),
            onClick = onUseInCalculator,
            modifier = Modifier.fillMaxWidth().testTag("stock_calc_${pick.code}"),
        )
    }
}
