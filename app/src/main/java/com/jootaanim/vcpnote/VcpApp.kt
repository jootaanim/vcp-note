package com.jootaanim.vcpnote

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class AppTab(val key: String, val labelRes: Int) {
    STOCKS("stocks", R.string.tab_stocks),
    BACKTEST("backtest", R.string.tab_backtest),
    PRINCIPLES("principles", R.string.tab_principles),
    CALC("calc", R.string.tab_calc),
}

/** 갱신 버튼의 IO 조회 결과(네트워크만 — 캐시·화면 반영은 메인 스레드에서 한다). */
private data class RefreshFetched(
    val nowMillis: Long,
    val body: String?,
    val feed: PicksFeed?,
    val quoteResult: QuoteFetchResult?,
    val noPicks: Boolean,
)

@Composable
fun VcpApp(
    store: VcpStore,
) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    var market by remember { mutableStateOf(store.ensureMarket(locale)) }
    var tab by remember { mutableStateOf(AppTab.STOCKS) }
    var filter by remember { mutableStateOf(StockFilter.ALL) }
    // 표시 개수 — 저장된 값(기본 5개)을 읽어 칩 선택 시 즉시 저장한다.
    var pickCount by remember { mutableStateOf(store.pickCount()) }
    var showContact by remember { mutableStateOf(false) }
    var checks by remember { mutableStateOf((1..VcpStore.CHECK_COUNT).map { store.isChecked(it) }) }
    var liveVersion by remember { mutableStateOf(0) }
    var refreshing by remember { mutableStateOf(false) }
    var refreshFailed by remember { mutableStateOf(false) }
    var picksFailed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val initialSpec = AppData.spec(store.selectedMarket(locale))
    var calcAccount by remember {
        mutableStateOf(Fmt.formatNumber(initialSpec.defaultPrincipal, initialSpec.decimals, initialSpec.trimZeros))
    }
    var calcLossPct by remember { mutableStateOf("1") }
    var calcEntry by remember { mutableStateOf("") }
    var calcStop by remember { mutableStateOf("") }
    var calcResist by remember { mutableStateOf("") }
    var calcContextName by remember { mutableStateOf<String?>(null) }

    fun switchMarket(m: Market) {
        if (m == market) return
        market = m
        store.setMarket(m)
        refreshFailed = false
        picksFailed = false
        // 다른 시장 통화가 섞이지 않게 계산기 입력 초기화
        calcEntry = ""
        calcStop = ""
        calcResist = ""
        calcContextName = null
        filter = StockFilter.ALL
    }

    val openUrl: (String) -> Unit = { url -> openExternalUrl(context, url) }

    // 현재 시장의 갱신된 공개 시세(SharedPreferences) — refreshVersion 이 바뀌면 다시 읽는다.
    val liveQuotes = remember(market, liveVersion) { store.liveQuotes(market) }
    val liveMeta = remember(market, liveVersion) { store.liveMeta(market) }

    fun refreshQuotes() {
        if (refreshing) return
        val target = market
        refreshing = true
        refreshFailed = false
        picksFailed = false
        // 상태 갱신은 반드시 메인 스레드에서 — Compose 가 즉시 리컴포지션할 수 있게 한다.
        scope.launch(Dispatchers.Main) {
            // 네트워크 조회만 IO 스레드에서 하고, 캐시·화면 상태 반영은 메인 스레드로 돌아와서 한다.
            val fetched = withContext(Dispatchers.IO) {
                val now = System.currentTimeMillis()
                // 1) picks.json — 유효한 스키마면 시장별 추천 종목·기준일을 통째로 교체할 준비
                val body = runCatching { PicksFetcher.fetch() }.getOrNull()
                val feed = PicksFeedParser.parse(body)
                // 피드가 있으면 그 시장의 최신 추천 + 과거 회차 종목, 없으면(피드 업데이트 불가) 기존 스펙의 모든 회차 종목.
                // 과거 회차 종목의 오늘 시세도 함께 받아야 회차를 바꿔 볼 때 오늘 수익률이 반영된다.
                val quotePicks = AppData.quotePicksFor(target, feed)
                val quoteResult = if (quotePicks.isEmpty()) {
                    null
                } else {
                    runCatching { QuoteFetcher.fetch(target, quotePicks) }.getOrNull()
                }
                RefreshFetched(now, body, feed, quoteResult, quotePicks.isEmpty())
            }
            // 1) 추천 목록 교체·캐시 저장
            var picksOk = false
            val body = fetched.body
            val feed = fetched.feed
            if (feed != null && body != null) {
                val before = Market.displayOrder.associateWith { AppData.picksSignature(AppData.spec(it)) }
                store.savePicksFeed(body, fetched.nowMillis)
                // 추천 목록이 바뀐 시장의 이전 시세는 의미가 없으니 지운다
                for (m in Market.displayOrder) {
                    if (before[m] != AppData.picksSignature(AppData.spec(m))) store.clearLiveQuotes(m)
                }
                picksOk = true
            }
            // 2) 바뀐(또는 기존) 추천 종목의 최신 시세 반영
            val quoteResult = fetched.quoteResult
            if (quoteResult != null) store.saveLiveQuotes(target, quoteResult)
            val quotesOk = fetched.noPicks || quoteResult != null
            liveVersion++
            if (market == target) {
                // 실패해도 기존 캐시/내장 데이터는 그대로 두고 솔직한 안내만 보여 준다.
                picksFailed = !picksOk
                refreshFailed = !quotesOk
                // 부분 실패 안내 메시지(Toast) — 기존 데이터는 유지된다.
                if (!quotesOk) {
                    Toast.makeText(context, R.string.toast_quotes_fail, Toast.LENGTH_SHORT).show()
                } else if (!picksOk) {
                    Toast.makeText(context, R.string.toast_picks_fail, Toast.LENGTH_SHORT).show()
                }
            }
            refreshing = false
        }
    }

    VcpTheme {
        val c = finColors
        Box(modifier = Modifier.fillMaxSize().background(c.ground)) {
            // 세로 3단 구조 — [본문(weight 1)] / [AdMob 배너 슬롯(wrapContent)] / [하단 탭바(wrapContent)]
            // 배너가 로드되면 그 높이만큼 본문만 줄어들고, 본문·탭바를 절대 가리지 않는다.
            Column(modifier = Modifier.fillMaxSize().testTag("root_column")) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .testTag("content_host"),
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        AppHeader(onInfo = { showContact = true })
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (tab) {
                                AppTab.STOCKS -> StocksScreen(
                                    market = market,
                                    filter = filter,
                                    onFilterChange = { filter = it },
                                    pickCount = pickCount,
                                    onPickCountChange = {
                                        pickCount = it
                                        store.setPickCount(it)
                                    },
                                    onMarketChange = { switchMarket(it) },
                                    onUseInCalculator = { pick ->
                                        val spec = AppData.spec(market)
                                        // VCP 는 피봇 돌파가에 진입 — 계산기 진입가에 피봇을 채운다.
                                        calcEntry = Fmt.formatNumber(pick.pivot, spec.decimals, spec.trimZeros)
                                        calcStop = Fmt.formatNumber(pick.stop, spec.decimals, spec.trimZeros)
                                        calcResist = ""
                                        calcContextName = pick.name
                                        tab = AppTab.CALC
                                    },
                                    onOpenUrl = openUrl,
                                    liveQuotes = liveQuotes,
                                    liveMeta = liveMeta,
                                    refreshing = refreshing,
                                    refreshFailed = refreshFailed,
                                    picksFailed = picksFailed,
                                    onRefresh = { refreshQuotes() },
                                )
                                AppTab.BACKTEST -> BacktestScreen(
                                    market = market,
                                    onMarketChange = { switchMarket(it) },
                                    store = store,
                                    onOpenUrl = openUrl,
                                    liveQuotes = liveQuotes,
                                    liveMeta = liveMeta,
                                    refreshing = refreshing,
                                    refreshFailed = refreshFailed,
                                    onRefresh = { refreshQuotes() },
                                )
                                AppTab.PRINCIPLES -> PrinciplesScreen(
                                    checks = checks,
                                    onToggle = { idx, checked ->
                                        store.setChecked(idx + 1, checked)
                                        checks = checks.toMutableList().also { it[idx] = checked }
                                    },
                                    onReset = {
                                        store.resetChecklist()
                                        checks = List(VcpStore.CHECK_COUNT) { false }
                                    },
                                    onOpenUrl = openUrl,
                                )
                                AppTab.CALC -> CalculatorScreen(
                                    market = market,
                                    account = calcAccount,
                                    lossPct = calcLossPct,
                                    entry = calcEntry,
                                    stop = calcStop,
                                    resist = calcResist,
                                    contextName = calcContextName,
                                    onAccountChange = { calcAccount = it },
                                    onLossPctChange = { calcLossPct = it },
                                    onEntryChange = { calcEntry = it },
                                    onStopChange = { calcStop = it },
                                    onResistChange = { calcResist = it },
                                )
                            }
                        }
                    }
                }
                // 2) AdMob 적응형 배너 슬롯 — 로드 전·실패 시 높이 0(접힘).
                AdBannerSlot()
                // 3) 하단 탭바 — 본문·배너 아래 전용 줄.
                BottomBar(current = tab, onSelect = { tab = it })
            }

            if (showContact) {
                ContactScreen(
                    onClose = { showContact = false },
                    onOpenUrl = openUrl,
                )
            }
        }
    }
}

@Composable
private fun AppHeader(onInfo: () -> Unit) {
    val c = finColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                color = c.text,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("header_title"),
            )
            Spacer(Modifier.height(2.dp))
            // v1.0.3 — 부제가 길어도 잘리지 않게 최대 2줄까지 자연스럽게 줄바꿈한다.
            Text(
                text = stringResource(R.string.app_subtitle),
                color = c.sub,
                fontSize = 12.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("header_subtitle"),
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(c.card)
                .clickable(onClick = onInfo)
                .testTag("btn_info"),
            contentAlignment = Alignment.Center,
        ) {
            InfoGlyph(color = c.text)
        }
    }
}

@Composable
private fun InfoGlyph(color: Color) {
    Canvas(modifier = Modifier.size(22.dp)) {
        val s = size.width / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawCircle(color = color, radius = 9f * s, center = Offset(12f * s, 12f * s), style = stroke)
        drawLine(color, Offset(12f * s, 11f * s), Offset(12f * s, 16.5f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
        drawCircle(color = color, radius = 1.2f * s, center = Offset(12f * s, 7.8f * s))
    }
}

@Composable
private fun BottomBar(current: AppTab, onSelect: (AppTab) -> Unit) {
    val res = LocalContext.current.resources
    val c = finColors
    Column(modifier = Modifier.fillMaxWidth().background(c.card).testTag("bottom_bar")) {
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(c.line))
        Row(
            modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(top = 8.dp, bottom = 10.dp),
        ) {
            AppTab.entries.forEach { t ->
                val selected = t == current
                val tint = if (selected) c.blue else c.muted
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("tab_${t.key}")
                        .clickable { onSelect(t) }
                        .padding(vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TabIcon(tab = t, tint = tint)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = res.getString(t.labelRes),
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun TabIcon(tab: AppTab, tint: Color) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val s = size.width / 24f
        val stroke = Stroke(width = 2f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (tab) {
            AppTab.STOCKS -> {
                // 막대 3개 (종목 순위 느낌)
                drawRoundRect(tint, Offset(3.5f * s, 13f * s), Size(4f * s, 7.5f * s), CornerRadius(1.5f * s, 1.5f * s))
                drawRoundRect(tint, Offset(10f * s, 8f * s), Size(4f * s, 12.5f * s), CornerRadius(1.5f * s, 1.5f * s))
                drawRoundRect(tint, Offset(16.5f * s, 4f * s), Size(4f * s, 16.5f * s), CornerRadius(1.5f * s, 1.5f * s))
            }
            AppTab.BACKTEST -> {
                val p = Path().apply {
                    moveTo(3f * s, 17f * s)
                    lineTo(9f * s, 11f * s)
                    lineTo(13.5f * s, 14.5f * s)
                    lineTo(21f * s, 6f * s)
                }
                drawPath(p, tint, style = stroke)
                drawCircle(tint, radius = 2f * s, center = Offset(21f * s, 6f * s))
                drawLine(tint, Offset(3f * s, 21f * s), Offset(21f * s, 21f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
            }
            AppTab.PRINCIPLES -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(4f * s, 4f * s),
                    size = Size(16f * s, 17f * s),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                    style = stroke,
                )
                drawLine(tint, Offset(8f * s, 9.5f * s), Offset(16f * s, 9.5f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(tint, Offset(8f * s, 13f * s), Offset(16f * s, 13f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
                drawLine(tint, Offset(8f * s, 16.5f * s), Offset(12.5f * s, 16.5f * s), strokeWidth = 2f * s, cap = StrokeCap.Round)
            }
            AppTab.CALC -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(5f * s, 3f * s),
                    size = Size(14f * s, 18f * s),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s),
                    style = stroke,
                )
                drawRoundRect(tint, Offset(8f * s, 6.5f * s), Size(8f * s, 3f * s), CornerRadius(1f * s, 1f * s))
                for (x in listOf(8.5f, 12f, 15.5f)) {
                    for (y in listOf(13f, 17f)) {
                        drawCircle(tint, radius = 1.15f * s, center = Offset(x * s, y * s))
                    }
                }
            }
        }
    }
}
