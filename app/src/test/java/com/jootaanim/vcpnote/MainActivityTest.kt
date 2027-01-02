package com.jootaanim.vcpnote

import android.content.Context
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainActivityTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        AdBannerTestOverride.reset()
        QuoteFetcher.resetTestOverride()
        PicksFetcher.resetTestOverride()
        // 기본은 picks.json 없음(네트워크 미시도) — 피드 시나리오 테스트에서만 override 한다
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

    private fun scrollTo(tag: String) {
        runCatching { compose.onNodeWithTag(tag).performScrollTo() }
        compose.waitForIdle()
    }

    private fun click(tag: String) {
        scrollTo(tag)
        val node = compose.onNodeWithTag(tag)
        val displayed = runCatching { node.assertIsDisplayed() }.isSuccess
        if (displayed) {
            node.performClick()
        } else {
            node.performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        }
        compose.waitForIdle()
    }

    private fun assertShown(tag: String) {
        scrollTo(tag)
        compose.onNodeWithTag(tag).assertIsDisplayed()
    }

    private fun exists(tag: String): Boolean =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    /** 노드(병합 semantics)의 텍스트에 [sub] 가 들어 있는지. */
    private fun hasText(tag: String, sub: String): Boolean =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().any { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(sub) } == true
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
                 "contractions":[10.2,6.1,4.2],"rsScore":22.5,"reason":"8/8 추세 조건 / 수축 10.2%→6.1%→4.2% / 거래량 수축 0.55x"},
                {"ticker":"000660","name":"SK하이닉스","price":498000.0,"changePct":0.89,"pivot":505000.0,
                 "stopPrice":467000.0,"targetPrice":619000.0,"volRatio":0.91,"match":"NEAR","conditions":8,
                 "contractions":[9.2,5.4,5.1],"rsScore":31.0,"reason":"8/8 추세 조건 / 수축 파동이 갈수록 좁아지지 않음"}
              ]
            }
          },
          "history": [
            {"id":"scan-KR-2026-12-30","market":"KR","asOfDate":"2026-12-30","source":"scan","round":1,
             "picks":[
               {"ticker":"005930","name":"삼성전자","price":79000.0,"changePct":1.0,"pivot":80000.0,"stopPrice":74000.0,
                "targetPrice":98000.0,"volRatio":0.6,"match":"NEAR","conditions":8,"contractions":[9.5,5.5,3.8]}
             ],
             "track":[
               {"date":"2026-12-31","close":[80500.0],"high":[81000.0],"low":[79500.0]}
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
        "005930" to LiveQuote(80600.0, 1.32, 0.55, "2026-12-31", 81000.0, 80000.0, false,
            ma50 = 76000.0, ma150 = 70000.0, ma200 = 66000.0, conditions = 8, contractions = listOf(10.2, 6.1, 4.2),
            pivot = 81000.0, stop = 75000.0, target = 99000.0, qualified = true),
        "000660" to LiveQuote(498000.0, 0.89, 0.91, "2026-12-31", 500000.0, 494000.0, false,
            ma50 = 470000.0, ma150 = 420000.0, ma200 = 390000.0, conditions = 8, contractions = listOf(9.2, 5.4, 5.1),
            pivot = 505000.0, stop = 467000.0, target = 619000.0, qualified = false),
    )

    /** 종목 N개를 가진 KR 피드 JSON — 표시 개수(3/5/10/전체) 테스트용. */
    private fun feedWithPicks(n: Int, qualified: Int = n): String {
        val picks = (1..n).joinToString(",") { i ->
            val code = "9%05d".format(i)
            val match = if (i % 2 == 1) "PERFECT" else "NEAR"
            """{"ticker":"$code","name":"종목$i","price":${10000.0 + i},"changePct":1.0,"pivot":${10500.0 + i},
               "stopPrice":${10000.0 + i},"targetPrice":${12000.0 + 3 * i},"volRatio":0.55,"match":"$match","conditions":8,
               "contractions":[10.0,6.0,4.0],"rsScore":${100 - i}.0,"reason":"사유"}"""
        }
        return """
            {"schemaVersion":1,"generatedAt":"2026-12-31T16:05:00+09:00","source":"test",
             "markets":{"KR":{"asOfDate":"2026-12-31","asOfBasis":"today_close","session":"closed",
               "status":"ok","stale":false,"lastError":null,"note":"테스트 피드",
               "candidatesCount":120,"analyzedCount":120,"qualifiedCount":$qualified,
               "updatedAt":"2026-12-31T16:05:00+09:00","picks":[$picks]}},
             "history":[]}
        """.trimIndent()
    }

    private fun quotesFor(list: List<StockPick>): Map<String, LiveQuote> =
        list.associate { it.code to LiveQuote(10000.0, 0.0, 0.55, "2026-12-31", marketOpen = false) }

    /**
     * 회차를 [n]개 쌓은 KR 피드 — 2026-12-01 ~ 2026-12-0n (1회차 ~ n회차).
     * latestEmpty=true 이면 최신 회차(n회차)의 추천 종목이 0개다.
     */
    private fun feedWithRounds(n: Int, latestEmpty: Boolean = false): String {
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
        val latestPicks = if (latestEmpty) "" else
            """{"ticker":"005930","name":"삼성전자","price":$lastPrice,"changePct":1.0,"pivot":${lastPrice + 1000},
               "stopPrice":${lastPrice - 3000},"targetPrice":${lastPrice + 4000},"volRatio":0.6,"match":"PERFECT","conditions":8,
               "contractions":[9.5,5.5,3.8],"rsScore":20.0,"reason":"사유"}"""
        val qualified = if (latestEmpty) 0 else 1
        return """
            {"schemaVersion":1,"generatedAt":"2026-12-31T16:05:00+09:00","source":"test",
             "markets":{"KR":{"asOfDate":"$lastDate","asOfBasis":"today_close","session":"closed",
               "status":"ok","stale":false,"lastError":null,"note":"테스트 피드",
               "candidatesCount":90,"analyzedCount":90,"qualifiedCount":$qualified,
               "updatedAt":"2026-12-31T16:05:00+09:00","picks":[$latestPicks]}},
             "history":[$hist]}
        """.trimIndent()
    }

    // ───────────── 레이아웃 · 광고 ─────────────

    @Test
    fun layout_verticalColumn_bannerSlotNeverCoversContent() {
        assertShown("stocks_screen")
        val content = compose.onNodeWithTag("content_host").getUnclippedBoundsInRoot()
        val slot = compose.onNodeWithTag("banner_slot").getUnclippedBoundsInRoot()
        val bar = compose.onNodeWithTag("bottom_bar").getUnclippedBoundsInRoot()
        assertEquals("로드 전·실패 시 배너 슬롯 높이 0", 0f, (slot.bottom - slot.top).value, 0.5f)
        assertTrue("본문이 탭바 위에서 끝난다", content.bottom <= bar.top + 0.5.dp)
        assertTrue("탭바는 화면 안", bar.bottom.value <= 640f + 0.5f)

        AdBannerTestOverride.forceLoaded = true
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertShown("stocks_screen")
        val content2 = compose.onNodeWithTag("content_host").getUnclippedBoundsInRoot()
        val slot2 = compose.onNodeWithTag("banner_slot").getUnclippedBoundsInRoot()
        val bar2 = compose.onNodeWithTag("bottom_bar").getUnclippedBoundsInRoot()
        val slotHeight = slot2.bottom - slot2.top
        assertTrue("배너 슬롯이 배너 높이(60dp) 이상 차지: $slotHeight", slotHeight >= 60.dp)
        assertTrue("본문이 배너 위에서 끝난다(겹침 없음)", content2.bottom <= slot2.top + 0.5.dp)
        assertTrue("배너가 탭바 위에서 끝난다", slot2.bottom <= bar2.top + 0.5.dp)
        assertEquals(
            "배너가 차지한 높이만큼 본문이 줄어든다",
            ((content.bottom - content.top) - (content2.bottom - content2.top)).value,
            slotHeight.value,
            1.5f,
        )
        assertEquals("탭바는 배너 유무와 무관하게 화면 아래 고정", bar.bottom.value, bar2.bottom.value, 0.5f)

        click("tab_backtest")
        assertTrue(compose.onNodeWithTag("content_host").getUnclippedBoundsInRoot().bottom <= compose.onNodeWithTag("banner_slot").getUnclippedBoundsInRoot().top + 0.5.dp)
        click("tab_principles")
        assertTrue(compose.onNodeWithTag("content_host").getUnclippedBoundsInRoot().bottom <= compose.onNodeWithTag("banner_slot").getUnclippedBoundsInRoot().top + 0.5.dp)
        click("tab_calc")
        assertTrue(compose.onNodeWithTag("banner_slot").getUnclippedBoundsInRoot().bottom <= compose.onNodeWithTag("bottom_bar").getUnclippedBoundsInRoot().top + 0.5.dp)
        click("tab_info")
        assertShown("contact_screen")
        assertTrue(compose.onNodeWithTag("content_host").getUnclippedBoundsInRoot().bottom <= compose.onNodeWithTag("banner_slot").getUnclippedBoundsInRoot().top + 0.5.dp)
        assertTrue(compose.onNodeWithTag("banner_slot").getUnclippedBoundsInRoot().bottom <= compose.onNodeWithTag("bottom_bar").getUnclippedBoundsInRoot().top + 0.5.dp)
    }

    @Test
    fun admobIds_useRealAdMobIdsForReleaseAndDebug() {
        val appInfo = ctx.packageManager.getApplicationInfo(ctx.packageName, android.content.pm.PackageManager.GET_META_DATA)
        val appId = appInfo.metaData?.getString("com.google.android.gms.ads.APPLICATION_ID")
        val bannerId = ctx.getString(R.string.admob_banner_unit_id)
        assertEquals("ca-app-pub-4656291081553950~5304369239", appId)
        assertEquals("ca-app-pub-4656291081553950/8804630546", bannerId)
    }

    @Test
    fun manifest_declaresAdMobPermissionsOnly() {
        val perms = ctx.packageManager
            .getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
            .requestedPermissions?.toList() ?: emptyList()
        assertTrue(perms.contains("android.permission.INTERNET"))
        assertTrue(perms.contains("android.permission.ACCESS_NETWORK_STATE"))
        assertTrue(perms.contains("com.google.android.gms.permission.AD_ID"))
        assertFalse("알림 권한 없음", perms.contains("android.permission.POST_NOTIFICATIONS"))
        assertFalse("부팅 수신 없음", perms.contains("android.permission.RECEIVE_BOOT_COMPLETED"))
    }

    // ───────────── 헤더 · 문의 (v1.0.5: 하단 `앱정보` 탭 · 헤더 ⓘ 버튼 제거) ─────────────

    @Test
    fun headerTitle_isVcpDolpaNote_hasNoHeaderInfoButton_infoTabOpensContact() {
        compose.onNodeWithTag("header_title").assertTextContains("VCP돌파 투자노트", substring = true)
        // 규칙 15 — 헤더 우측 상단 i(정보) 버튼이 없다
        assertFalse("헤더 ⓘ 버튼 없음", exists("btn_info"))
        // 하단 맨 오른쪽 `앱정보` 탭으로 문의하기 / 앱 정보를 연다
        click("tab_info")
        assertShown("contact_screen")
        compose.onNodeWithTag("contact_operator").assertTextContains("psdus", substring = true)
        compose.onNodeWithTag("contact_email").assertTextContains("psdus0331@gmail.com", substring = true)
        assertShown("btn_email_open")
        assertShown("btn_contact_page")
        assertShown("btn_privacy_page")
        assertShown("contact_disclaimer")
        // 닫기 버튼 대신 다른 탭으로 돌아간다
        click("tab_stocks")
        assertShown("stocks_screen")
        assertFalse("앱정보 탭을 떠나면 문의 화면은 사라진다", exists("contact_screen"))
    }

    // ───────────── 종목 탭 ─────────────

    @Test
    fun stocks_showsSeedPicksWithConditionsWavesPivotStopTarget() {
        assertShown("stocks_screen")
        val spec = AppData.builtInSpec(Market.KR)
        val first = spec.picks[0]
        scrollTo("stock_card_${first.code}")
        assertShown("stock_card_${first.code}")
        compose.onNodeWithTag("stock_cond_${first.code}").assertTextContains("${first.conditions}/8", substring = true)
        compose.onNodeWithTag("stock_waves_${first.code}").assertTextContains("→", substring = true)
        compose.onNodeWithTag("stock_pivot_${first.code}").assertTextContains("73,000", substring = true)
        compose.onNodeWithTag("stock_stop_${first.code}").assertTextContains("67,525", substring = true)
        compose.onNodeWithTag("stock_target_${first.code}").assertTextContains("89,425", substring = true)
        compose.onNodeWithTag("stocks_asof").assertTextContains("2026-12-30", substring = true)
        assertShown("stocks_asof_basis")
        assertShown("stocks_disclaimer")
        assertShown("btn_refresh_stocks")
    }

    @Test
    fun marketChip_switchToUs_changesPicks() {
        click("market_chip_US")
        val usFirst = AppData.builtInSpec(Market.US).picks[0]
        scrollTo("stock_card_${usFirst.code}")
        assertShown("stock_card_${usFirst.code}")
        compose.onNodeWithTag("stocks_asof").assertTextContains(AppData.builtInSpec(Market.US).asOfDate, substring = true)
    }

    @Test
    fun filterChips_filterPerfectAndNear() {
        // 내장 KR 시드 3종목은 모두 관심 관찰(NEAR)
        assertTrue(AppData.builtInSpec(Market.KR).picks.all { it.match == MatchLevel.NEAR })
        click("filter_perfect")
        assertShown("stocks_empty")
        click("filter_all")
        scrollTo("stock_card_${AppData.builtInSpec(Market.KR).picks[0].code}")
        assertShown("stock_card_${AppData.builtInSpec(Market.KR).picks[0].code}")
        click("filter_near")
        assertShown("stock_card_${AppData.builtInSpec(Market.KR).picks[0].code}")
    }

    // ───────────── 표시 개수 선택 (3 / 5 / 10 / 전체, 기본 5) ─────────────

    @Test
    fun pickCount_defaultFive_onBuiltInSeed_showsAllThreeAndSummary() {
        assertShown("stocks_screen")
        assertShown("pick_count_label")
        assertShown("pick_count_3")
        assertShown("pick_count_5")
        assertShown("pick_count_10")
        assertShown("pick_count_all")
        compose.onNodeWithTag("pick_count_summary")
            .assertTextContains("총 3개 충족 · 상위 3개 표시", substring = true)
        assertTrue(exists("stock_card_${AppData.builtInSpec(Market.KR).picks[0].code}"))
    }

    @Test
    fun pickCount_defaultIsFive_showsTop5OfMany() {
        PicksFetcher.testOverride = { feedWithPicks(8) }
        QuoteFetcher.testOverride = { _, list -> quotesFor(list) }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") }
        compose.onNodeWithTag("pick_count_summary")
            .assertTextContains("총 8개 충족 · 상위 5개 표시", substring = true)
        assertTrue(exists("stock_card_900001"))
        assertTrue(exists("stock_card_900005"))
        assertFalse("기본 5개 초과는 표시하지 않는다", exists("stock_card_900006"))
        assertFalse(exists("stock_card_900008"))
    }

    @Test
    fun pickCount_selector_3_5_10_all_changesCardCount_andPersistsAcrossRestart() {
        PicksFetcher.testOverride = { feedWithPicks(12) }
        QuoteFetcher.testOverride = { _, list -> quotesFor(list) }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") }

        // 기본 5개
        compose.onNodeWithTag("pick_count_summary").assertTextContains("상위 5개 표시", substring = true)
        assertTrue(exists("stock_card_900005"))
        assertFalse(exists("stock_card_900006"))

        // 3개
        click("pick_count_3")
        compose.onNodeWithTag("pick_count_summary").assertTextContains("총 12개 충족 · 상위 3개 표시", substring = true)
        assertTrue(exists("stock_card_900003"))
        assertFalse(exists("stock_card_900004"))

        // 10개
        click("pick_count_10")
        compose.onNodeWithTag("pick_count_summary").assertTextContains("상위 10개 표시", substring = true)
        assertTrue(exists("stock_card_900010"))
        assertFalse(exists("stock_card_900011"))

        // 전체
        click("pick_count_all")
        compose.onNodeWithTag("pick_count_summary").assertTextContains("총 12개 충족 · 상위 12개 표시", substring = true)
        assertTrue(exists("stock_card_900012"))

        // 재시작(액티비티 재생성) 후에도 선택값 유지 — 3개를 고르고 다시 켠다
        click("pick_count_3")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertShown("stocks_screen")
        compose.onNodeWithTag("pick_count_summary").assertTextContains("상위 3개 표시", substring = true)
        assertTrue(exists("stock_card_900003"))
        assertFalse("재시작 후에도 3개만", exists("stock_card_900004"))
    }

    @Test
    fun pickCount_fewerThanSelected_showsOnlyQualifiedWithoutPadding() {
        PicksFetcher.testOverride = { feedWithPicks(2) }
        QuoteFetcher.testOverride = { _, list -> quotesFor(list) }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") }
        // 기본 5개를 골라도 충족 2개면 2개만 — 억지로 채우지 않는다
        compose.onNodeWithTag("pick_count_summary").assertTextContains("총 2개 충족 · 상위 2개 표시", substring = true)
        assertTrue(exists("stock_card_900001"))
        assertTrue(exists("stock_card_900002"))
        assertFalse(exists("stock_card_900003"))
        click("pick_count_10")
        compose.onNodeWithTag("pick_count_summary").assertTextContains("총 2개 충족 · 상위 2개 표시", substring = true)
        assertFalse(exists("stock_card_900003"))
    }

    @Test
    fun pickCount_zeroQualified_showsEmptyMessageAndZeroSummary() {
        PicksFetcher.testOverride = { feedWithPicks(0) }
        QuoteFetcher.testOverride = { _, _ -> null }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") }
        compose.onNodeWithTag("pick_count_summary").assertTextContains("총 0개 충족 · 상위 0개 표시", substring = true)
        assertShown("stocks_empty")
        assertFalse(exists("stock_card_900001"))
    }

    // ───────────── 계산기 ─────────────

    @Test
    fun useInCalculator_fillsPivotAndStop_withDefaultRisk1Percent() {
        val first = AppData.builtInSpec(Market.KR).picks[0]
        click("stock_calc_${first.code}")
        assertShown("calc_screen")
        compose.onNodeWithTag("calc_context").assertTextContains(first.name, substring = true)
        compose.onNodeWithTag("calc_entry").assertTextContains("73,000", substring = true)
        compose.onNodeWithTag("calc_stop").assertTextContains("67,525", substring = true)
        compose.onNodeWithTag("calc_loss_pct").assertTextContains("1", substring = true)
        assertShown("calc_qty")
        // 10,000,000 × 1% = 100,000 / 5,475 = 18.26 → 18주, 1,314,000원
        compose.onNodeWithTag("calc_qty").assertTextContains("18", substring = true)
        compose.onNodeWithTag("calc_invest").assertTextContains("1,314,000", substring = true)
        assertShown("calc_r1")
        assertShown("calc_r2")
        assertShown("calc_target")
        assertShown("calc_disclaimer")
    }

    @Test
    fun calculator_recomputesOnInputAndShowsErrorWhenStopAboveEntry() {
        click("tab_calc")
        assertShown("calc_screen")
        compose.onNodeWithTag("calc_entry").performTextReplacement("100000")
        compose.onNodeWithTag("calc_stop").performTextReplacement("92500")
        compose.waitForIdle()
        compose.onNodeWithTag("calc_qty").assertTextContains("13", substring = true)
        compose.onNodeWithTag("calc_r2").assertTextContains("115,000", substring = true)
        compose.onNodeWithTag("calc_target").assertTextContains("122,500", substring = true)
        compose.onNodeWithTag("calc_stop").performTextReplacement("120000")
        compose.waitForIdle()
        compose.onNodeWithTag("calc_hint").assertTextContains("손절가는 진입가보다 낮아야", substring = true)
    }

    // ───────────── 원칙 탭 ─────────────

    @Test
    fun checklist_eightItems_toggleReset_andRuleSections() {
        click("tab_principles")
        assertShown("principles_screen")
        compose.onNodeWithTag("checklist_progress").assertTextContains("0 / 8", substring = true)
        click("check_1")
        compose.onNodeWithTag("checklist_progress").assertTextContains("1 / 8", substring = true)
        click("check_8")
        compose.onNodeWithTag("checklist_progress").assertTextContains("2 / 8", substring = true)
        scrollTo("rules_a")
        assertShown("rules_a")
        scrollTo("rules_b")
        assertShown("rules_b")
        scrollTo("rules_c")
        assertShown("rules_c")
        scrollTo("btn_checklist_reset")
        click("btn_checklist_reset")
        compose.onNodeWithTag("checklist_progress").assertTextContains("0 / 8", substring = true)
    }

    // ───────────── 백테스트 탭 ─────────────

    @Test
    fun backtest_screen_showsSeedRoundAndRefreshButton() {
        click("tab_backtest")
        assertShown("backtest_screen")
        assertShown("bt_round_picker")
        assertShown("bt_round_current")
        compose.onNodeWithTag("bt_round_current").assertTextContains("1회차 · 12/30", substring = true)
        // 회차 15개 보관·초과 시 오래된 회차 자동 삭제 안내가 선택 바 바로 아래에 보인다
        assertShown("bt_round_retention_note")
        compose.onNodeWithTag("bt_round_retention_note").assertTextContains("최근 15회차까지 보관", substring = true)
        val pickerBottom = compose.onNodeWithTag("bt_round_picker").getUnclippedBoundsInRoot().bottom
        val noteTop = compose.onNodeWithTag("bt_round_retention_note").getUnclippedBoundsInRoot().top
        assertTrue("안내 문구는 회차 선택 바 아래에 있어야 한다", noteTop >= pickerBottom)
        // 회차가 1개뿐이면 ‹ / › 둘 다 비활성
        compose.onNodeWithTag("bt_round_prev").assertIsNotEnabled()
        compose.onNodeWithTag("bt_round_next").assertIsNotEnabled()
        assertShown("btn_refresh_backtest")
        assertShown("bt_disclaimer")
        compose.onNodeWithTag("bt_principal_input").performTextReplacement("5000000")
        compose.waitForIdle()
        assertShown("bt_port_return")
        assertShown("bt_no_track")
    }

    @Test
    fun roundPicker_bar_isAlwaysOneLine_andPrevNextSwitchRounds() {
        PicksFetcher.testOverride = { feedWithRounds(17) }
        QuoteFetcher.testOverride = { _, _ -> null }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") }
        click("tab_backtest")
        assertShown("bt_round_picker")

        // 진입 시 기본은 항상 가장 최근 생성 회차(17회차 · 12/17)
        compose.onNodeWithTag("bt_round_current").assertTextContains("17회차 · 12/17", substring = true)
        // 17개 회차가 쌓여도 선택 바는 한 줄(46dp) 높이 유지 — 예전처럼 여러 줄로 늘어나지 않는다
        val bar = compose.onNodeWithTag("bt_round_picker").getUnclippedBoundsInRoot()
        val barH = (bar.bottom - bar.top).value
        assertTrue("17개 회차에서도 선택 바는 한 줄 높이: $barH", barH <= 46.5f)
        assertFalse("닫힌 상태에서는 회차 목록이 없다", exists("bt_round_option_scan-KR-2026-12-17"))
        // 최신 회차에서는 › (더 최근) 비활성, ‹ (이전) 활성
        compose.onNodeWithTag("bt_round_next").assertIsNotEnabled()
        compose.onNodeWithTag("bt_round_prev").assertIsEnabled()

        // ‹ → 한 회차 이전(16회차)
        click("bt_round_prev")
        compose.onNodeWithTag("bt_round_current").assertTextContains("16회차 · 12/16", substring = true)
        compose.onNodeWithTag("bt_round_next").assertIsEnabled()

        // › → 다시 더 최근(17회차)
        click("bt_round_next")
        compose.onNodeWithTag("bt_round_current").assertTextContains("17회차 · 12/17", substring = true)
        compose.onNodeWithTag("bt_round_next").assertIsNotEnabled()

        // 맨 처음 회차까지 내려가면 ‹ 비활성
        repeat(16) { click("bt_round_prev") }
        compose.onNodeWithTag("bt_round_current").assertTextContains("1회차 · 12/1", substring = true)
        compose.onNodeWithTag("bt_round_prev").assertIsNotEnabled()
        compose.onNodeWithTag("bt_round_next").assertIsEnabled()
    }

    @Test
    fun roundPicker_tapBar_opensNewestFirstList_selectPastRound_applies() {
        PicksFetcher.testOverride = { sampleFeed() }
        QuoteFetcher.testOverride = { _, _ -> liveQuotes() }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") && exists("stocks_last_updated") }
        click("tab_backtest")
        assertShown("bt_round_picker")
        // 기본 표시는 최신 회차(2회차 · 12/31)
        compose.onNodeWithTag("bt_round_current").assertTextContains("2회차 · 12/31", substring = true)
        assertFalse("닫힌 상태에서는 다이얼로그 없음", exists("bt_round_dialog"))

        // 가운데 선택 바를 누르면 전체 회차 다이얼로그가 열린다
        click("bt_round_current")
        assertShown("bt_round_dialog")
        compose.onNodeWithTag("bt_round_dialog_title").assertTextContains("회차 선택", substring = true)
        assertShown("bt_round_dialog_retention")
        compose.onNodeWithTag("bt_round_dialog_retention").assertTextContains("최근 15회차까지 보관", substring = true)
        assertShown("bt_round_option_scan-KR-2026-12-31")
        assertShown("bt_round_option_scan-KR-2026-12-30")

        // 최신순 — 가장 최근 회차(2회차)가 맨 위, 각 행은 회차 · 날짜 · 종목 수
        val newestTop = compose.onNodeWithTag("bt_round_option_scan-KR-2026-12-31").getUnclippedBoundsInRoot().top
        val olderTop = compose.onNodeWithTag("bt_round_option_scan-KR-2026-12-30").getUnclippedBoundsInRoot().top
        assertTrue("최신 회차가 목록 맨 위여야 한다", newestTop < olderTop)
        compose.onNodeWithTag("bt_round_option_scan-KR-2026-12-31")
            .assertTextContains("2회차 · 12/31 · 종목 2개", substring = true)
        compose.onNodeWithTag("bt_round_option_scan-KR-2026-12-30")
            .assertTextContains("1회차 · 12/30 · 종목 1개", substring = true)
        // 현재 선택된 최신 회차에만 체크(✓)
        assertTrue("선택된 최신 회차 체크", hasText("bt_round_option_scan-KR-2026-12-31", "✓"))
        assertFalse("선택 안 된 과거 회차는 체크 없음", hasText("bt_round_option_scan-KR-2026-12-30", "✓"))

        // 과거 회차 선택 → 다이얼로그 닫힘 · 선택 바 갱신 · 오늘 시세 반영
        click("bt_round_option_scan-KR-2026-12-30")
        waitUntil { !exists("bt_round_dialog") }
        compose.onNodeWithTag("bt_round_current").assertTextContains("1회차 · 12/30", substring = true)
        compose.onNodeWithTag("bt_round_prev").assertIsNotEnabled()
        compose.onNodeWithTag("bt_round_next").assertIsEnabled()
        scrollTo("bt_stock_005930")
        assertShown("bt_stock_005930")
        // 12-30 추천 79,000 → 12-31 갱신 시세 80,600 (+2.03%)
        compose.onNodeWithTag("bt_port_return").assertTextContains("+2.03%", substring = true)
    }

    @Test
    fun roundPicker_defaultsToLatestAfterMarketSwitch() {
        PicksFetcher.testOverride = { sampleFeed() }
        QuoteFetcher.testOverride = { _, _ -> liveQuotes() }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") && exists("stocks_last_updated") }
        click("tab_backtest")
        compose.onNodeWithTag("bt_round_current").assertTextContains("2회차 · 12/31", substring = true)

        // 과거 회차(1회차)를 보다가 다른 시장으로 전환 → 그 시장은 내장 1회차 하나뿐
        click("bt_round_prev")
        compose.onNodeWithTag("bt_round_current").assertTextContains("1회차 · 12/30", substring = true)
        click("bt_market_chip_US")
        compose.onNodeWithTag("bt_round_current").assertTextContains("1회차", substring = true)
        compose.onNodeWithTag("bt_round_prev").assertIsNotEnabled()
        compose.onNodeWithTag("bt_round_next").assertIsNotEnabled()

        // 다시 KR로 돌아오면 기본은 항상 가장 최근 생성 회차(2회차 · 12/31)
        click("bt_market_chip_KR")
        compose.onNodeWithTag("bt_round_current").assertTextContains("2회차 · 12/31", substring = true)
    }

    @Test
    fun roundPicker_latestRoundWithNoStocks_keepsLatestDefault_andShowsNotice() {
        PicksFetcher.testOverride = { feedWithRounds(3, latestEmpty = true) }
        QuoteFetcher.testOverride = { _, _ -> null }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") }
        click("tab_backtest")
        // 최신 회차(3회차 · 12/03)에 종목이 0개여도 기본 선택은 최신 회차 그대로
        compose.onNodeWithTag("bt_round_current").assertTextContains("3회차 · 12/3", substring = true)
        assertShown("bt_round_empty")
        assertFalse(exists("bt_round_dialog"))
        // 하나 이전 회차로 내려가면 종목이 있는 회차 → 안내 사라짐
        click("bt_round_prev")
        compose.onNodeWithTag("bt_round_current").assertTextContains("2회차 · 12/2", substring = true)
        assertFalse("종목 있는 회차에서는 빈 회차 안내 없음", exists("bt_round_empty"))
        assertTrue(exists("bt_stock_005930"))
    }

    // ───────────── 갱신 ─────────────

    @Test
    fun refresh_success_loadsFeedAndLiveQuotes() {
        PicksFetcher.testOverride = { sampleFeed() }
        QuoteFetcher.testOverride = { _, _ -> liveQuotes() }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") && exists("stocks_last_updated") }
        assertShown("stocks_asof")
        compose.onNodeWithTag("stocks_asof").assertTextContains("2026-12-31", substring = true)
        compose.onNodeWithTag("stock_card_005930").assertExists()
        compose.onNodeWithTag("stock_cond_005930").assertTextContains("8/8", substring = true)
        compose.onNodeWithTag("stock_price_005930").assertTextContains("80,600", substring = true)
        assertShown("stock_live_eval_005930")
        assertShown("stocks_live_basis")
    }

    @Test
    fun refresh_failed_keepsExistingDataAndShowsError() {
        val before = AppData.builtInSpec(Market.KR).asOfDate
        PicksFetcher.testOverride = { null }
        QuoteFetcher.testOverride = { _, _ -> null }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_refresh_error") && exists("stocks_picks_error") }
        compose.onNodeWithTag("stocks_asof").assertTextContains(before, substring = true)
        assertFalse(exists("stocks_picks_updated"))
    }

    @Test
    fun refresh_backtest_showsHistoryRoundsAndLiveQuotes() {
        PicksFetcher.testOverride = { sampleFeed() }
        QuoteFetcher.testOverride = { _, _ -> liveQuotes() }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") && exists("stocks_last_updated") }
        click("tab_backtest")
        assertShown("backtest_screen")
        // 최신 회차가 기본, 선택 바를 눌러 열린 목록에서 과거 회차(12-30) 선택
        waitUntil { exists("bt_round_current") }
        compose.onNodeWithTag("bt_round_current").assertTextContains("2회차 · 12/31", substring = true)
        click("bt_round_current")
        assertShown("bt_round_option_scan-KR-2026-12-30")
        click("bt_round_option_scan-KR-2026-12-30")
        waitUntil { !exists("bt_round_dialog") }
        scrollTo("bt_stock_005930")
        assertShown("bt_stock_005930")
        // 12-30 추천 79,000 → 12-31 갱신 시세 80,600 (+2.03%)
        compose.onNodeWithTag("bt_port_return").assertTextContains("+2.03%", substring = true)
    }
}
