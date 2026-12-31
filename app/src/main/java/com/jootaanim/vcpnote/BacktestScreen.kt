package com.jootaanim.vcpnote

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.abs
import kotlin.math.max

private val STOCK_COLORS = listOf(
    Color(0xFF0E8F84),
    Color(0xFF7C3AED),
    Color(0xFFD97706),
)

private fun stockColor(i: Int): Color = STOCK_COLORS[i % STOCK_COLORS.size]

@Composable
fun BacktestScreen(
    market: Market,
    onMarketChange: (Market) -> Unit,
    store: VcpStore,
    onOpenUrl: (String) -> Unit,
    liveQuotes: Map<String, LiveQuote>,
    liveMeta: LiveMeta?,
    refreshing: Boolean,
    refreshFailed: Boolean,
    onRefresh: () -> Unit,
) {
    val c = finColors
    val context = LocalContext.current
    val res = context.resources
    val spec = AppData.spec(market)
    // v1.0.5: 시장의 모든 회차(과거 회차 + 최신 회차). 회차 칩으로 골라 본다.
    // v1.0.2: 최신 회차가 맨 앞인 최신순 목록 — 진입·시장 전환 시 항상 최신 회차(가장 최근 생성)를 기본 선택한다.
    val snapshots = spec.snapshots.ifEmpty { listOf(spec.snapshot) }
    val rounds = remember(snapshots) { snapshotsNewestFirst(snapshots) }
    var selectedSnapshotId by remember(market) { mutableStateOf<String?>(null) }
    val roundIndex = rounds.indexOfFirst { it.id == selectedSnapshotId }.let { if (it >= 0) it else 0 }
    val snapshot = rounds[roundIndex]
    var pickerOpen by remember(market) { mutableStateOf(false) }
    val siteName = stringResource(spec.siteNameRes)

    var principalText by remember(market) {
        mutableStateOf(Fmt.formatNumber(store.principal(market), spec.decimals, spec.trimZeros))
    }
    var manualVersion by remember(market) { mutableStateOf(0) }
    var selectedDate by remember(market, snapshot.id) { mutableStateOf<String?>(null) }
    var dateInput by remember(market, snapshot.id) { mutableStateOf("") }
    var priceInputs by remember(market, snapshot.id) { mutableStateOf(List(snapshot.stocks.size) { "" }) }
    var msgText by remember(market, snapshot.id) { mutableStateOf<String?>(null) }
    var msgWarn by remember(market, snapshot.id) { mutableStateOf(false) }

    val principal = Fmt.parseNumber(principalText) ?: 0.0
    val manualAll = remember(market, manualVersion) { store.manualDays(market) }
    // 수동 입력은 선택한 회차의 종목이 모두 들어 있는 날만 반영한다(다른 회차 종목과 섞이지 않게).
    val manual = remember(snapshot, manualAll) {
        manualAll.filterValues { m ->
            snapshot.stocks.isNotEmpty() && snapshot.stocks.all { m.containsKey(it.code) }
        }
    }
    // 갱신 버튼으로 받아온 공개 시세 — 선택한 회차의 추천일 이후 날짜이고 그 회차 종목 값이 모두 있으면 반영한다.
    // track 에 같은 날짜의 종가가 이미 있어도 더 최신/장중 시세면 이 값이 그 날을 덮어쓴다(BacktestCalc).
    val liveDay = remember(snapshot, liveQuotes, liveMeta) {
        val meta = liveMeta
        if (meta != null && snapshot.stocks.isNotEmpty() && meta.quoteDate > snapshot.recDate &&
            snapshot.stocks.all { liveQuotes.containsKey(it.code) }) {
            val anyOpen = snapshot.stocks.any { liveQuotes.getValue(it.code).marketOpen }
            BacktestDay(
                date = meta.quoteDate,
                tag = if (anyOpen) DayTag.LIVE else DayTag.CLOSE,
                noteRes = null,
                noteText = res.getString(R.string.note_refresh_time_fmt, Fmt.timeHm(meta.fetchedAtMillis)),
                prices = snapshot.stocks.associate { it.code to liveQuotes.getValue(it.code).price },
                high = snapshot.stocks.mapNotNull { p -> liveQuotes[p.code]?.dayHigh?.let { p.code to it } }.toMap(),
                low = snapshot.stocks.mapNotNull { p -> liveQuotes[p.code]?.dayLow?.let { p.code to it } }.toMap(),
            )
        } else {
            null
        }
    }
    val data = remember(snapshot, principal, manual, liveDay) { BacktestCalc.compute(snapshot, principal, manual, liveDay) }
    val selectedIndex = data.days.indexOfFirst { it.date == selectedDate }.let { if (it >= 0) it else data.days.lastIndex }
    val latest = data.latest

    fun dayTagText(tag: DayTag): String = when (tag) {
        DayTag.BASE -> res.getString(R.string.tag_base)
        DayTag.CLOSE -> res.getString(R.string.tag_close)
        DayTag.LIVE -> res.getString(R.string.tag_live)
        DayTag.MANUAL -> res.getString(R.string.tag_manual)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
            .testTag("backtest_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ───── 상단: 최신 시세 갱신 버튼 ─────
        Row(
            modifier = Modifier.fillMaxWidth().testTag("bt_refresh_bar"),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (refreshFailed) {
                    Text(
                        text = stringResource(R.string.refresh_fail),
                        color = c.up,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 18.sp,
                        modifier = Modifier.testTag("bt_refresh_error"),
                    )
                    if (liveMeta != null) Spacer(Modifier.height(3.dp))
                }
                if (liveMeta != null) {
                    Text(
                        text = stringResource(R.string.refresh_success_fmt, Fmt.shortDateTime(liveMeta.fetchedAtMillis)),
                        color = c.blueDeep,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp,
                        modifier = Modifier.testTag("bt_refresh_status"),
                    )
                } else if (!refreshFailed) {
                    Text(
                        text = stringResource(R.string.refresh_source_note),
                        color = c.sub,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.testTag("bt_refresh_status"),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            RefreshChip(
                refreshing = refreshing,
                onClick = onRefresh,
                modifier = Modifier.testTag("btn_refresh_backtest"),
            )
        }

        DisclaimerCard(
            text = stringResource(R.string.disclaimer_line),
            modifier = Modifier.testTag("bt_disclaimer"),
        )

        MarketChipsRow(
            selected = market,
            onSelect = { onMarketChange(it) },
            tagPrefix = "bt_market_chip",
            modifier = Modifier.testTag("bt_market_chips"),
        )

        // ───── 요약 ─────
        FinCard {
            Text(
                text = stringResource(R.string.bt_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.bt_sub),
                color = c.sub,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            Spacer(Modifier.height(12.dp))
            // v1.0.2: 회차가 쌓여도 항상 한 줄 — ‹ [N회차 · MM/dd ▾] › 선택 바 + 탭하면 전체 회차 목록 다이얼로그.
            val barLabel = if (rounds.size == 1) {
                res.getString(
                    R.string.bt_round_fmt,
                    snapshot.round,
                    Fmt.shortDate(snapshot.recDate),
                    res.getString(snapshot.recNoteRes),
                )
            } else {
                res.getString(R.string.bt_round_chip_fmt, snapshot.round, Fmt.shortDate(snapshot.recDate))
            }
            BacktestRoundBar(
                label = barLabel,
                canOlder = roundIndex < rounds.lastIndex,
                canNewer = roundIndex > 0,
                onOlder = { if (roundIndex < rounds.lastIndex) selectedSnapshotId = rounds[roundIndex + 1].id },
                onNewer = { if (roundIndex > 0) selectedSnapshotId = rounds[roundIndex - 1].id },
                onOpen = { pickerOpen = true },
            )
            // v1.0.3: 보관 한도(최근 15회차)와 오래된 회차 자동 삭제 안내.
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.bt_round_retention_note),
                color = c.sub,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.testTag("bt_round_retention_note"),
            )
            if (snapshot.stocks.isEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.bt_round_empty),
                    color = c.amberText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("bt_round_empty"),
                )
            }
            Spacer(Modifier.height(10.dp))
            val basisParts = ArrayList<String>()
            basisParts += res.getString(R.string.bt_basis_rec, snapshot.recDate, res.getString(snapshot.recNoteRes))
            if (latest != null) {
                val note = latest.noteText ?: latest.noteRes?.let { res.getString(it) }
                basisParts += if (note != null) {
                    res.getString(R.string.bt_basis_latest, latest.date, dayTagText(latest.tag), note)
                } else {
                    res.getString(R.string.bt_basis_latest_nonote, latest.date, dayTagText(latest.tag))
                }
            }
            snapshot.holidayNoteRes?.let { basisParts += res.getString(it) }
            Text(
                text = basisParts.joinToString(" · "),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                modifier = Modifier.testTag("bt_basis"),
            )

            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.bt_principal_label),
                color = c.sub,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            FinTextField(
                value = principalText,
                onValueChange = { raw ->
                    val s = Fmt.sanitizeNumberInput(raw, if (spec.decimals == 0) 0 else 2)
                    principalText = s
                    val p = Fmt.parseNumber(s)
                    if (p != null && p > 0) store.setPrincipal(market, p)
                },
                hint = Fmt.formatNumber(spec.defaultPrincipal, spec.decimals, spec.trimZeros),
                modifier = Modifier.fillMaxWidth().testTag("bt_principal_input"),
                keyboardType = KeyboardType.Decimal,
                trailingText = stringResource(spec.unitRes),
            )

            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.bt_port_return), color = c.sub, fontSize = 12.5.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = Fmt.formatSignedPct(data.portRet),
                        color = toneColor(data.portRet, c),
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.5).sp,
                        modifier = Modifier.testTag("bt_port_return"),
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = stringResource(
                            R.string.bt_port_caption,
                            latest?.let { Fmt.shortDate(it.date) } ?: "—",
                            latest?.let { dayTagText(it.tag) } ?: "—",
                            moneyText(spec, principal),
                            snapshot.stocks.size,
                        ),
                        color = c.sub,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.testTag("bt_port_caption"),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(text = stringResource(R.string.bt_pnl), color = c.sub, fontSize = 12.5.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = signedMoneyText(spec, data.pnl),
                        color = toneColor(data.pnl, c),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("bt_pnl"),
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = stringResource(R.string.bt_value_label) + " ", color = c.sub, fontSize = 12.sp)
                        Text(
                            text = moneyText(spec, data.value),
                            color = c.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("bt_value"),
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatBox(
                    label = stringResource(R.string.bt_mfe),
                    value = Fmt.formatSignedPct(data.pMfe),
                    valueColor = toneColor(data.pMfe ?: 0.0, c),
                    modifier = Modifier.weight(1f).testTag("bt_mfe"),
                )
                StatBox(
                    label = stringResource(R.string.bt_mae),
                    value = Fmt.formatSignedPct(data.pMae),
                    valueColor = toneColor(data.pMae ?: 0.0, c),
                    modifier = Modifier.weight(1f).testTag("bt_mae"),
                )
            }

            if (data.trackDays.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.bt_no_track),
                    color = c.amberText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("bt_no_track"),
                )
            }
        }

        // ───── 종목별 현황 ─────
        FinCard {
            Text(
                text = stringResource(R.string.bt_stocks_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.bt_stocks_sub),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                data.stats.forEachIndexed { i, st ->
                    val s = st.stock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.fill)
                            .padding(14.dp)
                            .testTag("bt_stock_${s.code}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenUrl(StockLinks.quoteUrl(market, s.code)) }
                                    .testTag("bt_stock_link_${s.code}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(stockColor(i)),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = s.name,
                                    color = c.text,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(text = s.code, color = c.sub, fontSize = 12.sp)
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.site_badge, siteName),
                                    color = c.blueDeep,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
                                StatusBadges(st)
                            }
                            Text(
                                text = moneyText(spec, st.lastPrice),
                                color = c.text,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = Fmt.formatSignedPct(st.lastRet),
                                color = toneColor(st.lastRet, c),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = stringResource(R.string.bt_stat_mfe), color = c.sub, fontSize = 11.5.sp)
                                Text(
                                    text = Fmt.formatSignedPct(st.mfe),
                                    color = toneColor(st.mfe ?: 0.0, c),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = stringResource(R.string.bt_stat_mae), color = c.sub, fontSize = 11.5.sp)
                                Text(
                                    text = Fmt.formatSignedPct(st.mae),
                                    color = toneColor(st.mae ?: 0.0, c),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                R.string.bt_levels,
                                moneyText(spec, s.entry),
                                moneyText(spec, s.stop),
                                moneyText(spec, st.r1),
                                moneyText(spec, s.target),
                            ),
                            color = c.sub,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }

        // ───── 일별 수익률 그래프 ─────
        FinCard {
            Text(
                text = stringResource(R.string.bt_chart_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.bt_chart_sub),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendItem(stringResource(R.string.bt_legend_port), c.text)
                snapshot.stocks.forEachIndexed { i, p ->
                    LegendItem(p.name, stockColor(i))
                }
            }
            Spacer(Modifier.height(10.dp))
            ReturnChart(
                data = data,
                selectedIndex = selectedIndex,
                decimals = spec.decimals,
                trimZeros = spec.trimZeros,
                onSelectIndex = { idx -> selectedDate = data.days.getOrNull(idx)?.date },
                modifier = Modifier.fillMaxWidth().height(230.dp).testTag("bt_chart"),
            )
            Spacer(Modifier.height(8.dp))
            val sel = data.days.getOrNull(selectedIndex)
            if (sel != null) {
                val parts = data.stats.mapIndexed { i, st ->
                    st.stock.name + " " + Fmt.formatSignedPct(sel.rets.getOrNull(i) ?: 0.0)
                }
                val note = (sel.noteText ?: sel.noteRes?.let { res.getString(it) })?.let { " $it" } ?: ""
                val label = Fmt.shortDate(sel.date) + " " + dayTagText(sel.tag) + note
                val pnlSel = principal * sel.port / 100.0
                Text(
                    text = res.getString(
                        R.string.bt_tip_fmt,
                        label,
                        Fmt.formatSignedPct(sel.port),
                        signedMoneyText(spec, pnlSel),
                        parts.joinToString(" · "),
                    ),
                    color = c.sub,
                    fontSize = 12.5.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("bt_tip"),
                )
            }
        }

        // ───── 일자별 상세 ─────
        FinCard {
            Text(
                text = stringResource(R.string.bt_days_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.bt_days_sub),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                data.days.forEachIndexed { dIdx, d ->
                    val selected = dIdx == selectedIndex
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.fill)
                            .clickable { selectedDate = d.date }
                            .padding(13.dp)
                            .testTag("bt_day_${d.date}"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = d.date,
                                    color = c.text,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Spacer(Modifier.width(7.dp))
                                val note = (d.noteText ?: d.noteRes?.let { res.getString(it) })?.let { " · $it" } ?: ""
                                SmallBadge(
                                    text = dayTagText(d.tag) + note,
                                    fg = when (d.tag) {
                                        DayTag.LIVE -> c.amberText
                                        DayTag.CLOSE -> c.green
                                        DayTag.MANUAL -> c.blueDeep
                                        DayTag.BASE -> c.text
                                    },
                                    bg = c.card,
                                )
                            }
                            Text(
                                text = Fmt.formatSignedPct(d.port),
                                color = toneColor(d.port, c),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        data.stats.forEachIndexed { i, st ->
                            val s = st.stock
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(stockColor(i)),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = s.name,
                                    color = c.text,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = d.prices[s.code]?.let { moneyText(spec, it) } ?: "—",
                                    color = c.text,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("bt_day_price_${s.code}_${d.date}"),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = Fmt.formatSignedPct(d.rets.getOrNull(i) ?: 0.0),
                                    color = toneColor(d.rets.getOrNull(i) ?: 0.0, c),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.width(64.dp),
                                    textAlign = androidx.compose.ui.text.style.TextAlign.End,
                                )
                            }
                        }
                        if (d.manual) {
                            Spacer(Modifier.height(6.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                FinButton(
                                    text = stringResource(R.string.bt_delete_day),
                                    onClick = {
                                        store.deleteManualDay(market, d.date)
                                        manualVersion++
                                        selectedDate = null
                                        msgText = res.getString(R.string.bt_msg_deleted, d.date)
                                        msgWarn = false
                                    },
                                    modifier = Modifier.testTag("bt_delete_${d.date}"),
                                    style = ButtonStyle.SECONDARY,
                                    compact = true,
                                )
                            }
                        }
                    }
                }
            }
        }

        // ───── 수동 일별 가격 ─────
        FinCard {
            Text(
                text = stringResource(R.string.bt_form_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.bt_form_sub),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.bt_date_label),
                color = c.sub,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.dp))
            FinTextField(
                value = dateInput,
                onValueChange = { dateInput = it.take(10) },
                hint = "YYYY-MM-DD",
                modifier = Modifier.fillMaxWidth().testTag("bt_date_input"),
                keyboardType = KeyboardType.Ascii,
            )
            Spacer(Modifier.height(10.dp))
            snapshot.stocks.forEachIndexed { i, pick ->
                Text(
                    text = stringResource(R.string.bt_price_label, pick.name),
                    color = c.sub,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(5.dp))
                FinTextField(
                    value = priceInputs.getOrElse(i) { "" },
                    onValueChange = { raw ->
                        val s = Fmt.sanitizeNumberInput(raw, if (spec.decimals == 0) 0 else 2)
                        val copy = priceInputs.toMutableList()
                        while (copy.size <= i) copy.add("")
                        copy[i] = s
                        priceInputs = copy
                    },
                    hint = moneyText(spec, pick.entry),
                    modifier = Modifier.fillMaxWidth().testTag("bt_price_${pick.code}"),
                    keyboardType = KeyboardType.Decimal,
                    trailingText = stringResource(spec.unitRes),
                )
                Spacer(Modifier.height(8.dp))
            }
            if (msgText != null) {
                Text(
                    text = msgText.orEmpty(),
                    color = if (msgWarn) c.amberText else c.green,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    modifier = Modifier.testTag("bt_msg"),
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FinButton(
                    text = stringResource(R.string.bt_save),
                    onClick = {
                        val date = dateInput.trim()
                        if (!VcpStore.isValidDate(date)) {
                            msgText = res.getString(R.string.bt_msg_date_invalid)
                            msgWarn = true
                        } else if (date <= snapshot.recDate) {
                            msgText = res.getString(R.string.bt_msg_date_early, snapshot.recDate)
                            msgWarn = true
                        } else {
                            val prices = LinkedHashMap<String, Double>()
                            var badName: String? = null
                            snapshot.stocks.forEachIndexed { i, pick ->
                                val v = Fmt.parseNumber(priceInputs.getOrElse(i) { "" })
                                if (v == null || v <= 0.0) {
                                    if (badName == null) badName = pick.name
                                } else {
                                    prices[pick.code] = v
                                }
                            }
                            val bad = badName
                            if (bad != null) {
                                msgText = res.getString(R.string.bt_msg_price_invalid, bad)
                                msgWarn = true
                            } else {
                                store.saveManualDay(market, date, prices)
                                msgText = res.getString(R.string.bt_msg_saved, date)
                                msgWarn = false
                                priceInputs = List(snapshot.stocks.size) { "" }
                                manualVersion++
                                selectedDate = null
                            }
                        }
                    },
                    modifier = Modifier.weight(1f).testTag("btn_bt_save"),
                )
                FinButton(
                    text = stringResource(R.string.bt_reset),
                    onClick = {
                        val before = store.manualDays(market).size
                        store.resetManualDays(market)
                        manualVersion++
                        selectedDate = null
                        msgText = res.getString(if (before > 0) R.string.bt_msg_reset_done else R.string.bt_msg_reset_none)
                        msgWarn = false
                    },
                    modifier = Modifier.testTag("btn_bt_reset"),
                    style = ButtonStyle.SECONDARY,
                )
            }
        }

        // ───── 안내 ─────
        FinCard(padding = 16.dp) {
            Text(
                text = stringResource(R.string.bt_auto_note),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.bt_fee_note),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
        }
    }

    // v1.0.2: 회차 선택 다이얼로그 — 최신 회차가 맨 위(최신순), 현재 선택된 회차에 체크·청록 강조.
    if (pickerOpen) {
        RoundPickerDialog(
            rounds = rounds,
            selectedId = snapshot.id,
            onSelect = { picked ->
                selectedSnapshotId = picked.id
                pickerOpen = false
            },
            onDismiss = { pickerOpen = false },
        )
    }
}

/**
 * 백테스트 회차 한 줄 선택 바 — `‹` · `N회차 · MM/dd ▾` · `›`.
 * 회차가 아무리 쌓여도 항상 1줄 높이(46dp)를 유지한다.
 */
@Composable
private fun BacktestRoundBar(
    label: String,
    canOlder: Boolean,
    canNewer: Boolean,
    onOlder: () -> Unit,
    onNewer: () -> Unit,
    onOpen: () -> Unit,
) {
    val c = finColors
    val prevDesc = stringResource(R.string.bt_round_prev)
    val nextDesc = stringResource(R.string.bt_round_next)
    Row(
        modifier = Modifier.fillMaxWidth().height(46.dp).testTag("bt_round_picker"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RoundStepButton(
            glyph = "‹",
            desc = prevDesc,
            enabled = canOlder,
            onClick = onOlder,
            modifier = Modifier.testTag("bt_round_prev"),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(c.fill)
                .clickable(onClick = onOpen)
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = 12.dp)
                .testTag("bt_round_current"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                color = c.text,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).testTag("bt_round_current_text"),
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = "▾",
                color = c.blueDeep,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
        RoundStepButton(
            glyph = "›",
            desc = nextDesc,
            enabled = canNewer,
            onClick = onNewer,
            modifier = Modifier.testTag("bt_round_next"),
        )
    }
}

@Composable
private fun RoundStepButton(
    glyph: String,
    desc: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = finColors
    Box(
        modifier = modifier
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(c.fill)
            .clickable(enabled = enabled, onClick = onClick)
            .semantics { contentDescription = desc },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            color = if (enabled) c.text else c.muted.copy(alpha = 0.5f),
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 22.sp,
            maxLines = 1,
        )
    }
}

/** 전체 회차 선택 다이얼로그 — 최신순 목록, 각 행에 회차 · 날짜 · 종목 수, 선택된 회차는 체크·청록 강조. */
@Composable
private fun RoundPickerDialog(
    rounds: List<BacktestSnapshot>,
    selectedId: String,
    onSelect: (BacktestSnapshot) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = finColors
    val res = LocalContext.current.resources
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(c.card)
                .padding(18.dp)
                .testTag("bt_round_dialog"),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bt_round_picker_title),
                        color = c.text,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("bt_round_dialog_title"),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.bt_round_picker_sub, rounds.size),
                        color = c.sub,
                        fontSize = 12.5.sp,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.fill)
                        .clickable(onClick = onDismiss)
                        .semantics { contentDescription = res.getString(R.string.bt_round_dialog_close) }
                        .testTag("bt_round_dialog_close"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "✕", color = c.sub, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
            Spacer(Modifier.height(12.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).testTag("bt_round_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(rounds, key = { _, snap -> snap.id }) { idx, snap ->
                    val isSelected = snap.id == selectedId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) c.blueSoft else c.fill)
                            .clickable { onSelect(snap) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("bt_round_option_${snap.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = res.getString(
                                R.string.bt_round_option_fmt,
                                snap.round,
                                Fmt.shortDate(snap.recDate),
                                snap.stocks.size,
                            ),
                            color = if (isSelected) c.blueDeep else c.text,
                            fontSize = 14.5.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (idx == 0) {
                            Spacer(Modifier.width(6.dp))
                            SmallBadge(
                                text = stringResource(R.string.bt_round_latest_badge),
                                fg = c.blueDeep,
                                bg = c.card,
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSelected) "✓" else "",
                            color = c.blue,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            modifier = Modifier.testTag("bt_round_option_check_${snap.id}"),
                        )
                    }
                }
            }
            // v1.0.3: 다이얼로그 하단에도 15회차 보관 안내를 간결하게 표시.
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.bt_round_retention_note),
                color = c.sub,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                modifier = Modifier.testTag("bt_round_dialog_retention"),
            )
        }
    }
}

@Composable
private fun toneColor(v: Double, c: FinPalette): Color = when {
    abs(v) < 0.005 -> c.sub
    v > 0 -> c.up
    else -> c.down
}

@Composable
private fun StatBox(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(finColors.fill)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Text(text = label, color = finColors.sub, fontSize = 11.5.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(4.dp))
        Text(text = value, color = valueColor, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun StatusBadges(st: BacktestStockStat) {
    val c = finColors
    val res = LocalContext.current.resources
    if (st.hit3R) {
        DotBadge(res.getString(R.string.bt_badge_hit3r), c.green, c.greenSoft)
    } else if (st.hit1R) {
        DotBadge(res.getString(R.string.bt_badge_hit1r), c.green, c.greenSoft)
    }
    if (st.hitStop) {
        DotBadge(res.getString(R.string.bt_badge_stop), c.amberText, c.amberBg)
    }
    if (!st.hit3R && !st.hit1R && !st.hitStop) {
        DotBadge(res.getString(R.string.bt_badge_hold), c.sub, c.card)
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .width(14.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color),
        )
        Spacer(Modifier.width(5.dp))
        Text(text = label, color = finColors.sub, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** 네이티브 Canvas 일별 수익률 라인 차트. 차트를 누르면 가까운 날짜를 선택한다. */
@Composable
private fun ReturnChart(
    data: BacktestData,
    selectedIndex: Int,
    decimals: Int,
    trimZeros: Boolean,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = finColors
    val textMeasurer = rememberTextMeasurer()
    val days = data.days
    val n = days.size

    Canvas(
        modifier = modifier.pointerInput(n, data) {
            detectTapGestures { offset ->
                if (n <= 0) return@detectTapGestures
                val x0 = 38.dp.toPx()
                val x1 = size.width - 12.dp.toPx()
                val idx = if (n == 1) 0 else {
                    val frac = ((offset.x - x0) / max(1f, x1 - x0)).coerceIn(0f, 1f)
                    Math.round(frac * (n - 1)).toInt().coerceIn(0, n - 1)
                }
                onSelectIndex(idx)
            }
        },
    ) {
        if (n == 0) return@Canvas
        val x0 = 38.dp.toPx()
        val x1 = size.width - 12.dp.toPx()
        val y0 = 18.dp.toPx()
        val y1 = size.height - 24.dp.toPx()

        val series = ArrayList<List<Double>>()
        series.add(days.map { it.port })
        for (i in data.stats.indices) series.add(days.map { it.rets.getOrElse(i) { 0.0 } })

        var minV = 0.0
        var maxV = 0.0
        for (se in series) for (v in se) {
            if (v < minV) minV = v
            if (v > maxV) maxV = v
        }
        val pad = max(0.5, (maxV - minV) * 0.18)
        val lo = minV - pad
        val hi = maxV + pad

        fun xAt(i: Int): Float = if (n > 1) x0 + i * (x1 - x0) / (n - 1) else (x0 + x1) / 2f
        fun yAt(v: Double): Float = y1 - ((v - lo) / (hi - lo) * (y1 - y0)).toFloat()

        // 그리드
        drawLine(c.line, Offset(x0, y0), Offset(x1, y0), strokeWidth = 1.dp.toPx())
        drawLine(c.line, Offset(x0, y1), Offset(x1, y1), strokeWidth = 1.dp.toPx())
        val yZero = yAt(0.0)
        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
        drawLine(c.muted, Offset(x0, yZero), Offset(x1, yZero), strokeWidth = 1.dp.toPx(), pathEffect = dash)

        // 축 텍스트
        val axisStyle = TextStyle(color = c.sub, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
        fun drawAxis(text: String, x: Float, y: Float, endAligned: Boolean = false) {
            val layout = textMeasurer.measure(text, axisStyle)
            val left = if (endAligned) x - layout.size.width else x
            drawText(layout, topLeft = Offset(left, y - layout.size.height / 2f))
        }
        drawAxis("0%", x0 - 4.dp.toPx(), yZero, endAligned = true)
        drawAxis(Fmt.formatSignedPct(hi), x0 - 4.dp.toPx(), yAt(hi), endAligned = true)
        if (abs(yAt(lo) - yZero) > 12.dp.toPx()) {
            drawAxis(Fmt.formatSignedPct(lo), x0 - 4.dp.toPx(), yAt(lo), endAligned = true)
        }

        // 선택 가이드
        if (selectedIndex in 0 until n) {
            val gx = xAt(selectedIndex)
            drawLine(
                c.text.copy(alpha = 0.4f), Offset(gx, y0), Offset(gx, y1),
                strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
            )
        }

        // 종목 라인
        for (si in data.stats.indices) {
            val values = series[si + 1]
            if (n > 1) {
                val path = Path()
                values.forEachIndexed { j, v ->
                    if (j == 0) path.moveTo(xAt(j), yAt(v)) else path.lineTo(xAt(j), yAt(v))
                }
                drawPath(
                    path, stockColor(si),
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            values.forEachIndexed { j, v ->
                drawCircle(
                    color = stockColor(si),
                    radius = if (j == selectedIndex) 4.dp.toPx() else 3.dp.toPx(),
                    center = Offset(xAt(j), yAt(v)),
                )
            }
        }

        // 포트폴리오 라인 (굵게)
        val port = series[0]
        if (n > 1) {
            val path = Path()
            port.forEachIndexed { j, v ->
                if (j == 0) path.moveTo(xAt(j), yAt(v)) else path.lineTo(xAt(j), yAt(v))
            }
            drawPath(
                path, c.text,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        port.forEachIndexed { j, v ->
            drawCircle(
                color = c.card,
                radius = if (j == selectedIndex) 6.dp.toPx() else 5.dp.toPx(),
                center = Offset(xAt(j), yAt(v)),
            )
            drawCircle(
                color = c.text,
                radius = if (j == selectedIndex) 4.5.dp.toPx() else 3.5.dp.toPx(),
                center = Offset(xAt(j), yAt(v)),
            )
        }

        // 마지막 포트폴리오 수익률 라벨
        val endStyle = TextStyle(color = c.text, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
        val endLayout = textMeasurer.measure(Fmt.formatSignedPct(port.lastOrNull() ?: 0.0), endStyle)
        val lx = (xAt(n - 1) - endLayout.size.width).coerceAtLeast(x0)
        val ly = (yAt(port.last()) - endLayout.size.height - 4.dp.toPx()).coerceAtLeast(0f)
        drawText(endLayout, topLeft = Offset(lx, ly))

        // 날짜 축
        val step = max(1, Math.ceil(n / 6.0).toInt())
        days.forEachIndexed { j, d ->
            if (j % step == 0 || j == n - 1) {
                val layout = textMeasurer.measure(Fmt.shortDate(d.date), axisStyle)
                val left = (xAt(j) - layout.size.width / 2f).coerceIn(0f, size.width - layout.size.width)
                drawText(layout, topLeft = Offset(left, size.height - layout.size.height - 1.dp.toPx()))
            }
        }
    }
}
