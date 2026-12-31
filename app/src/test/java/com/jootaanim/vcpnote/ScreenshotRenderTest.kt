package com.jootaanim.vcpnote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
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
 * Robolectric API 35 · 1080×1920(xhdpi 360×640dp) 환경에서 핵심 화면 4장을 실제로 렌더해 PNG 로 저장한다.
 * 저장 위치: downloads/vcp-note-store-v1.0.0/screenshots/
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
                File("/workspace/downloads/vcp-note-store-v1.0.0/screenshots")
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

        // 02 백테스트 — 과거 회차(12-29) 선택 + 오늘 시세 반영
        tap("tab_backtest")
        compose.waitForIdle()
        waitUntil { compose.onAllNodesWithTag("bt_round_chip_scan-KR-2026-12-29").fetchSemanticsNodes().isNotEmpty() }
        tap("bt_round_chip_scan-KR-2026-12-29")
        compose.waitForIdle()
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
