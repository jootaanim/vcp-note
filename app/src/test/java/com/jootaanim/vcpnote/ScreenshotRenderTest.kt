package com.jootaanim.vcpnote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Robolectric API 35 · 1080×1920(xhdpi 360×640dp) 환경에서 핵심 화면을 실제로 렌더해 PNG 로 저장한다.
 * 저장 위치: downloads/vcp-note-store-v1.0.6/screenshots/
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenshotRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private val outDir: File
        get() {
            val env = System.getenv("SCREENSHOT_OUT_DIR")
            val candidates = listOfNotNull(
                env?.takeIf { it.isNotBlank() }?.let { File(it) },
                File("/workspace/downloads/vcp-note-store-v1.0.6/screenshots")
                    .takeIf { File("/workspace/downloads").isDirectory },
                File("build/screenshots"),
            )
            for (dir in candidates) if (dir.isDirectory || dir.mkdirs()) return dir
            return File("build/screenshots").apply { mkdirs() }
        }

    @Before
    fun setUp() {
        AdBannerTestOverride.reset()
        QuoteFetcher.resetTestOverride()
        PicksFetcher.resetTestOverride()
        PicksFetcher.testOverride = { null }
        ctx.getSharedPreferences(VcpStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
    }

    @After
    fun tearDown() {
        AdBannerTestOverride.reset()
        QuoteFetcher.resetTestOverride()
        PicksFetcher.resetTestOverride()
        ctx.getSharedPreferences(VcpStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun capture(name: String): File {
        compose.waitForIdle()
        val file = File(outDir, name)
        val decor = compose.activity.window.decorView
        val w = if (decor.width > 0) decor.width else 1080
        val h = if (decor.height > 0) decor.height else 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(242, 244, 246))
        decor.draw(canvas)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
        assertTrue(file.length() > 10_000)
        println("SCREENSHOT ${file.absolutePath} ${bmp.width}x${bmp.height} ${file.length()} bytes")
        return file
    }

    private fun waitUntil(timeoutMs: Long = 8000, cond: () -> Boolean) {
        val end = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < end) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
            compose.waitForIdle()
        }
        compose.waitForIdle()
        assertTrue("condition not met within ${timeoutMs}ms", cond())
    }

    private fun tap(tag: String) {
        runCatching { compose.onNodeWithTag(tag).performScrollTo() }
        compose.waitForIdle()
        val node = compose.onNodeWithTag(tag)
        val displayed = runCatching { node.assertIsDisplayed() }.isSuccess
        if (displayed) node.performClick() else node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    /** stocks_screen 스크롤 컨테이너를 지정한 dp 만큼 추가로 스크롤한다(음수 = 위로). */
    private fun scrollByDp(dyDp: Float, containerTag: String = "stocks_screen") {
        val px = with(compose.density) { dyDp.dp.toPx() }
        compose.onNodeWithTag(containerTag)
            .performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, px) }
        compose.waitForIdle()
    }

    /** 현재 화면 위에 다이얼로그 창을 어둡게 처리해 가운데 합성한 1080×1920 PNG 로 저장한다(v1.0.2 회차 선택 다이얼로그). */
    private fun captureWithDialog(name: String, dialogWidthPx: Int = 960): File {
        compose.waitForIdle()
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog() ?: error("no dialog shown")
        val dDecor = dialog.window!!.decorView
        dDecor.measure(
            android.view.View.MeasureSpec.makeMeasureSpec(dialogWidthPx, android.view.View.MeasureSpec.EXACTLY),
            android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED),
        )
        val dw = dDecor.measuredWidth
        val dh = dDecor.measuredHeight
        assertTrue("dialog width > 0 ($dw)", dw > 0)
        assertTrue("dialog height > 0 ($dh)", dh > 0 && dh <= 1920)
        dDecor.layout(0, 0, dw, dh)
        compose.waitForIdle()

        val decor = compose.activity.window.decorView
        val w = if (decor.width > 0) decor.width else 1080
        val h = if (decor.height > 0) decor.height else 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(242, 244, 246))
        decor.draw(canvas)
        canvas.drawColor(Color.argb(120, 0, 0, 0))
        canvas.save()
        canvas.translate(((w - dw) / 2).toFloat(), ((h - dh) / 2).toFloat())
        dDecor.draw(canvas)
        canvas.restore()
        val file = File(outDir, name)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        assertEquals(1080, bmp.width)
        assertEquals(1920, bmp.height)
        assertTrue(file.length() > 10_000)
        println("SCREENSHOT ${file.absolutePath} ${bmp.width}x${bmp.height} ${file.length()} bytes (dialog ${dw}x${dh})")
        return file
    }

    private fun sampleFeed(): String = """ 
        {
          "schemaVersion": 1,
          "generatedAt": "2026-12-31T16:05:00+09:00",
          "source": "Yahoo Finance chart API v8",
          "markets": {
            "KR": {
              "asOfDate": "2026-12-31", "asOfBasis": "today_close", "session": "closed",
              "status": "ok", "stale": false, "lastError": null,
              "note": "후보 89개 중 89개 분석 · 충족 3종목 · 당일 종가 반영",
              "candidatesCount": 89, "analyzedCount": 89, "qualifiedCount": 3,
              "updatedAt": "2026-12-31T16:05:00+09:00",
              "picks": [
                {"ticker":"005930","name":"삼성전자","price":80500.0,"changePct":1.32,"pivot":81000.0,
                 "stopPrice":75000.0,"targetPrice":99000.0,"volRatio":0.55,"match":"PERFECT","conditions":8,
                 "contractions":[10.2,6.1,4.2],"rsScore":22.5,
                 "reason":"8/8 추세 조건 / 수축 10.2%→6.1%→4.2% / 거래량 수축 0.55x / 피봇까지 +0.6% / VCP 완벽 충족"},
                {"ticker":"000660","name":"SK하이닉스","price":498000.0,"changePct":0.89,"pivot":505000.0,
                 "stopPrice":467000.0,"targetPrice":619000.0,"volRatio":0.62,"match":"PERFECT","conditions":8,
                 "contractions":[9.2,5.4,3.1],"rsScore":31.0,
                 "reason":"8/8 추세 조건 / 수축 9.2%→5.4%→3.1% / 거래량 수축 0.62x / 피봇까지 +1.4% / VCP 완벽 충족"},
                {"ticker":"035420","name":"NAVER","price":215000.0,"changePct":-0.31,"pivot":220000.0,
                 "stopPrice":207000.0,"targetPrice":259000.0,"volRatio":0.91,"match":"NEAR","conditions":8,
                 "contractions":[8.4,5.2,5.0],"rsScore":12.4,
                 "reason":"8/8 추세 조건 / 수축 8.4%→5.2%→5.0% / 거래량 수축 0.91x / 피봇까지 +2.3% / 수축 파동이 갈수록 좁아지지 않음"}
              ]
            }
          },
          "history": [
            {"id":"scan-KR-2026-12-29","market":"KR","asOfDate":"2026-12-29","source":"scan","round":1,
             "picks":[
               {"ticker":"005930","name":"삼성전자","price":78000.0,"changePct":0.8,"pivot":79000.0,"stopPrice":73000.0,
                "targetPrice":97000.0,"volRatio":0.66,"match":"NEAR","conditions":8,"contractions":[11.0,6.5,4.4]},
               {"ticker":"000660","name":"SK하이닉스","price":480000.0,"changePct":1.1,"pivot":490000.0,"stopPrice":453000.0,
                "targetPrice":601000.0,"volRatio":0.7,"match":"NEAR","conditions":8,"contractions":[10.5,6.0,4.0]}
             ],
             "track":[
               {"date":"2026-12-30","close":[79200.0,489000.0],"high":[79800.0,492000.0],"low":[78600.0,484000.0]},
               {"date":"2026-12-31","close":[80500.0,498000.0],"high":[81000.0,500000.0],"low":[80000.0,494000.0]}
             ]},
            {"id":"scan-KR-2026-12-31","market":"KR","asOfDate":"2026-12-31","source":"scan","round":2,
             "picks":[
               {"ticker":"005930","name":"삼성전자","price":80500.0,"changePct":1.32,"pivot":81000.0,"stopPrice":75000.0,
                "targetPrice":99000.0,"volRatio":0.55,"match":"PERFECT","conditions":8,"contractions":[10.2,6.1,4.2]}
             ],
             "track":[]}
          ]
        }
    """.trimIndent()

    private fun liveQuotes(): Map<String, LiveQuote> = mapOf(
        "005930" to LiveQuote(80500.0, 1.32, 0.55, "2026-12-31", 81000.0, 80000.0, false,
            ma50 = 76000.0, ma150 = 70000.0, ma200 = 66000.0, conditions = 8, contractions = listOf(10.2, 6.1, 4.2),
            pivot = 81000.0, stop = 75000.0, target = 99000.0, qualified = true),
        "000660" to LiveQuote(498000.0, 0.89, 0.62, "2026-12-31", 500000.0, 494000.0, false,
            ma50 = 470000.0, ma150 = 420000.0, ma200 = 390000.0, conditions = 8, contractions = listOf(9.2, 5.4, 3.1),
            pivot = 505000.0, stop = 467000.0, target = 619000.0, qualified = true),
        "035420" to LiveQuote(215000.0, -0.31, 0.91, "2026-12-31", 216000.0, 213500.0, false,
            ma50 = 210000.0, ma150 = 198000.0, ma200 = 190000.0, conditions = 8, contractions = listOf(8.4, 5.2, 5.0),
            pivot = 220000.0, stop = 207000.0, target = 259000.0, qualified = false),
    )

    private fun refreshWithSample() {
        PicksFetcher.testOverride = { sampleFeed() }
        QuoteFetcher.testOverride = { _, _ -> liveQuotes() }
        tap("btn_refresh_stocks")
        waitUntil { compose.onAllNodesWithTag("stocks_last_updated").fetchSemanticsNodes().isNotEmpty() }
    }

    /** v1.0.1 — 표시 개수 선택 칩(기본 5개, 3/5/10/전체) 스크린샷 2장. */
    private fun feedWithPicks(n: Int): String {
        val names = listOf("삼성전자", "SK하이닉스", "NAVER", "카카오", "현대차", "기아", "셀트리온", "LG에너지솔루션",
            "포스코홀딩스", "KB금융", "신한지주", "하나금융지주")
        val picks = (1..n).joinToString(",") { i ->
            val code = "9%05d".format(i)
            val name = names.getOrElse(i - 1) { "종목$i" }
            val match = if (i <= 6) "PERFECT" else "NEAR"
            val price = 50000.0 + i * 1200
            val pivot = price + 900
            val stop = price - 1300
            """{"ticker":"$code","name":"$name","price":$price,"changePct":${if (i % 3 == 0) -0.42 else 1.15},
               "pivot":$pivot,"stopPrice":$stop,"targetPrice":${pivot + 3 * (pivot - stop)},"volRatio":${0.45 + i * 0.03},
               "match":"$match","conditions":8,"contractions":[10.2,6.1,4.2],"rsScore":${100 - i * 3}.0,
               "reason":"8/8 추세 조건 / 수축 10.2%→6.1%→4.2% / 거래량 수축 ${0.45 + i * 0.03}x / 피봇까지 +1.4% / VCP 완벽 충족"}"""
        }
        return """
            {"schemaVersion":1,"generatedAt":"2026-12-31T16:05:00+09:00","source":"test",
             "markets":{"KR":{"asOfDate":"2026-12-31","asOfBasis":"today_close","session":"closed",
               "status":"ok","stale":false,"lastError":null,"note":"후보 89개 중 89개 분석 · 충족 8종목 · 당일 종가 반영",
               "candidatesCount":89,"analyzedCount":89,"qualifiedCount":$n,
               "updatedAt":"2026-12-31T16:05:00+09:00","picks":[$picks]}},
             "history":[]}
        """.trimIndent()
    }

    /** v1.0.2 — 17개 회차 피드(2026-12-01 ~ 12-17, 1회차 ~ 17회차). */
    private fun feedWithRounds(n: Int): String {
        val hist = (1..n).joinToString(",") { i ->
            val date = "2026-12-%02d".format(i)
            val price = 70000.0 + i * 500
            """{"id":"scan-KR-$date","market":"KR","asOfDate":"$date","source":"scan","round":$i,
               "picks":[{"ticker":"005930","name":"삼성전자","price":$price,"changePct":1.0,"pivot":${price + 1000},
                 "stopPrice":${price - 3000},"targetPrice":${price + 4000},"volRatio":0.6,"match":"PERFECT","conditions":8,
                 "contractions":[9.5,5.5,3.8]}],
               "track":[]}"""
        }
        val lastDate = "2026-12-%02d".format(n)
        val lastPrice = 70000.0 + n * 500
        return """
            {"schemaVersion":1,"generatedAt":"2026-12-31T16:05:00+09:00","source":"test",
             "markets":{"KR":{"asOfDate":"$lastDate","asOfBasis":"today_close","session":"closed",
               "status":"ok","stale":false,"lastError":null,"note":"테스트 피드",
               "candidatesCount":90,"analyzedCount":90,"qualifiedCount":1,
               "updatedAt":"2026-12-31T16:05:00+09:00",
               "picks":[{"ticker":"005930","name":"삼성전자","price":$lastPrice,"changePct":1.0,"pivot":${lastPrice + 1000},
                 "stopPrice":${lastPrice - 3000},"targetPrice":${lastPrice + 4000},"volRatio":0.6,"match":"PERFECT","conditions":8,
                 "contractions":[9.5,5.5,3.8],"rsScore":20.0,"reason":"8/8 추세 조건 / 수축 9.5%→5.5%→3.8% / 거래량 수축 0.6x / VCP 완벽 충족"}]}},
             "history":[$hist]}
        """.trimIndent()
    }

    private fun quotesFor(list: List<StockPick>): Map<String, LiveQuote> =
        list.associate {
            it.code to LiveQuote(
                it.entry, 1.15, it.volRatio, "2026-12-31", it.entry + 400, it.entry - 300, false,
                ma50 = it.entry * 0.93, ma150 = it.entry * 0.86, ma200 = it.entry * 0.80,
                conditions = 8, contractions = it.contractions,
                pivot = it.pivot, stop = it.stop, target = it.target,
                qualified = it.match == MatchLevel.PERFECT,
            )
        }

    /** v1.0.3 — 첫 화면 헤더 부제 `미국 전설적 트레이더의 VCP 돌파 매매법` 캡처·잘림 검수. */
    @Test
    fun render_v103_subtitleScreenshot() {
        refreshWithSample()
        compose.waitForIdle()
        val subNode = compose.onNodeWithTag("header_subtitle")
        subNode.assertIsDisplayed()
        subNode.assertTextEquals("미국 전설적 트레이더의 VCP 돌파 매매법")
        val b = subNode.getUnclippedBoundsInRoot()
        val w = (b.right - b.left).value
        val h = (b.bottom - b.top).value
        assertTrue("부제 폭이 화면을 넘지 않아야 한다: $w", w <= 360f && b.left.value >= 0f && b.right.value <= 360f)
        assertTrue("부제는 최대 2줄 안에 들어와야 한다: $h", h <= 34f)
        // 첫 화면(스크롤 맨 위) — 헤더 제목·새 부제·ⓘ 버튼이 모두 보이는 상태
        capture("01_stocks_subtitle.png")
    }

    @Test
    fun render_v101_pickCountScreenshots() {
        PicksFetcher.testOverride = { feedWithPicks(8) }
        QuoteFetcher.testOverride = { _, list -> quotesFor(list) }
        tap("btn_refresh_stocks")
        waitUntil { compose.onAllNodesWithTag("stocks_picks_updated").fetchSemanticsNodes().isNotEmpty() }

        // 01 기본 5개 선택 화면 — 표시 개수 칩(5 선택) + 안내 문구 + 첫 종목 카드
        runCatching { compose.onNodeWithTag("stock_card_900001").performScrollTo() }
        compose.waitForIdle()
        scrollByDp(-160f)
        capture("01_top5_default.png")

        // 02 개수 선택 칩을 눌러 10개 선택한 화면 — 칩 선택과 안내 문구가 바뀐다
        tap("pick_count_10")
        runCatching { compose.onNodeWithTag("stock_card_900001").performScrollTo() }
        compose.waitForIdle()
        scrollByDp(-160f)
        capture("02_count_selector.png")
    }

    /** v1.0.2 — 백테스트 회차 한 줄 선택 바 + 열린 전체 회차 선택 다이얼로그 스크린샷 2장. */
    @Test
    fun render_v102_roundPickerScreenshots() {
        PicksFetcher.testOverride = { feedWithRounds(17) }
        QuoteFetcher.testOverride = { _, list -> quotesFor(list) }
        tap("btn_refresh_stocks")
        waitUntil { compose.onAllNodesWithTag("stocks_picks_updated").fetchSemanticsNodes().isNotEmpty() }

        // 백테스트 탭 → 최신 회차(17회차 · 12/17)가 기본 선택된 한 줄 선택 바
        tap("tab_backtest")
        compose.waitForIdle()
        waitUntil { compose.onAllNodesWithTag("bt_round_picker").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("bt_round_current").assertIsDisplayed()
        val bar = compose.onNodeWithTag("bt_round_picker").getUnclippedBoundsInRoot()
        val barH = (bar.bottom - bar.top).value
        assertTrue("선택 바는 한 줄(46dp) 높이: $barH", barH <= 46.5f)
        runCatching { compose.onNodeWithTag("bt_round_picker").performScrollTo() }
        compose.waitForIdle()
        scrollByDp(-120f, "backtest_screen")
        capture("01_bt_single_line.png")

        // 가운데 선택 바를 눌러 전제 회차 목록(최신순) 다이얼로그를 연 화면
        tap("bt_round_current")
        compose.waitForIdle()
        assertTrue(
            "다이얼로그가 열려야 한다",
            compose.onAllNodesWithTag("bt_round_dialog").fetchSemanticsNodes().isNotEmpty(),
        )
        captureWithDialog("02_bt_picker_open.png")
    }

    /**
     * v1.0.5 — 헤더 ⓘ 버튼 제거(규칙 15) · 하단 맨 오른쪽 `앱정보` 탭.
     * ① 메인(종목) 탭: 헤더에 i 버튼이 없고 하단 탭바에 `앱정보`가 보인다.
     * ② `앱정보` 탭: 제일 상단 첫 카드에 `앱 공유하기` · `개발자의 다른 앱 보기`.
     */
    @Test
    fun render_v105_appInfoTabScreenshots() {
        // ① 메인 탭 — 하단에 종목·백테스트·원칙·계산기·앱정보 5개 탭, 헤더 우측 i 버튼 없음
        runCatching { compose.onNodeWithTag("stock_card_${AppData.builtInSpec(Market.KR).picks[0].code}").performScrollTo() }
        compose.waitForIdle()
        scrollByDp(-200f)
        compose.onNodeWithTag("tab_info").assertIsDisplayed()
        compose.onNodeWithTag("tab_label_info", useUnmergedTree = true).assertIsDisplayed()
        capture("01_main_appinfo_tab.png")

        // ② 앱정보 탭 — 제일 상단 카드에 앱 공유하기 · 개발자의 다른 앱 보기
        tap("tab_info")
        compose.waitForIdle()
        compose.onNodeWithTag("contact_screen").assertIsDisplayed()
        compose.onNodeWithTag("contact_share_card").assertIsDisplayed()
        val share = compose.onNodeWithTag("contact_share_card").getUnclippedBoundsInRoot()
        val operator = compose.onNodeWithTag("contact_operator_card").getUnclippedBoundsInRoot()
        assertTrue("공유 카드가 운영자 카드보다 위", share.top < operator.top)
        capture("02_appinfo_tab_top.png")

        // ③ 앱정보 탭 아래쪽 — 운영자·이메일·문의/개인정보처리방침 · 면책 문구
        runCatching { compose.onNodeWithTag("contact_disclaimer").performScrollTo() }
        compose.waitForIdle()
        capture("03_appinfo_tab_bottom.png")
    }

    /** v1.0.6 — 실기기 화면과 같은 KR 피드: 후보 89개 · 완벽 충족 0 · 관심 관찰 6 · 직전 확정 종가 · 1/2 11:20 스캔. */
    private fun liveLikeKrFeed(): String {
        val picks = (1..6).joinToString(",") { i ->
            val code = "9%05d".format(i)
            val price = 50000.0 + i * 1200
            val pivot = price + 900
            """{"ticker":"$code","name":"관찰종목$i","price":$price,"changePct":${if (i % 2 == 0) -0.31 else 0.84},
               "pivot":$pivot,"stopPrice":${price - 1300},"targetPrice":${pivot + 3 * (pivot - (price - 1300))},
               "volRatio":${0.48 + i * 0.03},"match":"NEAR","conditions":8,"contractions":[10.2,6.1,4.2],"rsScore":${100 - i * 3}.0,
               "reason":"8/8 추세 조건 / 수축 10.2%→6.1%→4.2% / 거래량 수축 ${0.48 + i * 0.03}x / 피봇까지 +1.8% / 관심 관찰"}"""
        }
        return """
            {"schemaVersion":1,"generatedAt":"2027-01-02T11:20:15+09:00","source":"test",
             "markets":{"KR":{"asOfDate":"2026-12-30","asOfBasis":"prev_close","session":"closed",
               "status":"ok","stale":false,"lastError":null,
               "note":"후보 89개 중 89개 분석 · 충족 6종목 · 직전 확정 종가 기준",
               "candidatesCount":89,"analyzedCount":89,"qualifiedCount":6,
               "updatedAt":"2027-01-02T11:20:15+09:00","picks":[$picks]}},
             "history":[]}
        """.trimIndent()
    }

    /**
     * v1.0.6 — 사용자 요청("기준일 한줄로 해줘. 설명들 라인 깔끔하게 정리해줘.") 반영 스크린샷.
     * ① 종목 탭 맨 위(실기기와 같은 상태) — 기준일 한 줄 + 조회일 캡션.
     * ② 요약 카드가 통째로 보이도록 살짝 스크롤 — 한 줄 후보 요약 · 짧아진 갱신 안내.
     * ③ 앱정보 탭 — 규칙 16: 회색 부제 없이 제목만 남은 `앱 공유하기` · `개발자의 다른 앱 보기`.
     */
    @Test
    fun render_v106_summaryScreenshots() {
        PicksFetcher.testOverride = { liveLikeKrFeed() }
        QuoteFetcher.testOverride = { _, list -> quotesFor(list) }
        tap("btn_refresh_stocks")
        waitUntil { compose.onAllNodesWithTag("stocks_picks_updated").fetchSemanticsNodes().isNotEmpty() }
        capture("01_stocks_top.png")

        scrollByDp(150f)
        capture("01_stocks_summary.png")

        tap("tab_info")
        compose.waitForIdle()
        capture("02_appinfo_rule16.png")
    }

    @Test
    fun render_allFourStoreScreenshots() {
        // 01 종목 — 첫 번째 VCP 완벽 충족 후보 카드가 보이도록 스크롤
        refreshWithSample()
        runCatching { compose.onNodeWithTag("stock_card_005930").performScrollTo() }
        compose.waitForIdle()
        capture("01_stocks.png")

        // 03 계산기 — 1번 종목의 피봇 진입가·손절가로 채운 결과 카드가 보이도록 스크롤
        tap("stock_calc_005930")
        compose.waitForIdle()
        runCatching { compose.onNodeWithTag("calc_disclaimer").performScrollTo() }
        compose.waitForIdle()
        capture("03_calculator.png")

        // 02 백테스트 — 한 줄 선택 바를 눌러 연 목록에서 과거 회차(12-29) 선택 + 오늘 시세 반영
        tap("tab_backtest")
        compose.waitForIdle()
        waitUntil { compose.onAllNodesWithTag("bt_round_current").fetchSemanticsNodes().isNotEmpty() }
        tap("bt_round_current")
        compose.waitForIdle()
        waitUntil { compose.onAllNodesWithTag("bt_round_option_scan-KR-2026-12-29").fetchSemanticsNodes().isNotEmpty() }
        tap("bt_round_option_scan-KR-2026-12-29")
        compose.waitForIdle()
        // → 12-29 선택 후 화면
        runCatching { compose.onNodeWithTag("bt_mae").performScrollTo() }
        compose.waitForIdle()
        capture("02_backtest.png")

        // 04 원칙 — 체크리스트 3개 체크한 상태
        tap("tab_principles")
        compose.waitForIdle()
        tap("check_1")
        tap("check_2")
        tap("check_3")
        compose.waitForIdle()
        capture("04_principles.png")
    }
}
