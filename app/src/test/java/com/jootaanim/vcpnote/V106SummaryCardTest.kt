package com.jootaanim.vcpnote

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * v1.0.6 검증 — `VCP돌파 투자노트` 종목 탭 요약 카드 정리(사용자 요청: "기준일 한줄로 해줘. 설명들 라인 깔끔하게 정리해줘.").
 *
 * - 기준일은 항상 한 줄(`기준일: 2026-12-30 종가`) + 오른쪽 작은 조회일 캡션(`1/2 조회`) — 360dp에서 줄바꿈·말줄임 0
 * - 갱신 안내 문단을 1~2줄로 축소하고 낱말 중간에서 끊기지 않는다
 * - 중복되던 두 줄(후보 요약 + 스캔 노트)을 `후보 N개 · 완벽 충족 N · 관심 관찰 N` 한 줄로 합침
 * - 규칙 16: `앱정보` 탭의 `앱 공유하기` · `개발자의 다른 앱 보기` 회색 부제 제거
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V106SummaryCardTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private val locales = listOf(
        "en" to "values", "ko" to "values-ko", "ja" to "values-ja", "zh-TW" to "values-zh-rTW",
        "es" to "values-es", "pt-BR" to "values-pt-rBR", "de" to "values-de", "fr" to "values-fr",
        "id" to "values-in", "vi" to "values-vi",
    )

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

    private fun click(tag: String) {
        runCatching { compose.onNodeWithTag(tag).performScrollTo() }
        compose.waitForIdle()
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    private fun exists(tag: String): Boolean =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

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

    private fun textOf(tag: String): String {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        return node.config.getOrNull(SemanticsProperties.Text)?.joinToString("\n") { it.text } ?: ""
    }

    private fun layoutOf(tag: String): TextLayoutResult {
        val node = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
        val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
        assertNotNull("$tag TextLayoutResult action", action)
        val out = ArrayList<TextLayoutResult>()
        action!!.invoke(out)
        assertTrue("$tag layout result", out.isNotEmpty())
        return out.first()
    }

    private fun countTextNodesContaining(sub: String): Int =
        compose.onAllNodes(
            SemanticsMatcher("text contains '$sub'") { node ->
                node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(sub) } == true
            },
            useUnmergedTree = true,
        ).fetchSemanticsNodes().size

    private fun assertOneCrispLine(tag: String) {
        val layout = layoutOf(tag)
        val info = "text='${layout.layoutInput.text}' size=${layout.size} lineCount=${layout.lineCount} " +
            "overflow=${layout.hasVisualOverflow} didOverflowWidth=${layout.didOverflowWidth} " +
            "didOverflowHeight=${layout.didOverflowHeight} ellipsis=${layout.isLineEllipsized(0)} " +
            "constraints=${layout.layoutInput.constraints} mpWidth=${layout.multiParagraph.width} " +
            "maxIntrinsic=${layout.multiParagraph.maxIntrinsicWidth} height=${layout.multiParagraph.height}"
        assertEquals("$tag 한 줄 ($info)", 1, layout.lineCount)
        assertFalse("$tag 줄바꿈 없음 ($info)", layout.hasVisualOverflow)
        assertFalse("$tag 말줄임 없음 ($info)", layout.isLineEllipsized(0))
    }

    /** 실기기 화면과 같은 KR 피드 — 후보 89개 · 완벽 충족 0 · 관심 관찰 6 · 직전 확정 종가 · 1/2 11:20 스캔. */
    private fun liveLikeFeed(): String {
        val picks = (1..6).joinToString(",") { i ->
            val code = "9%05d".format(i)
            val price = 50000.0 + i * 1200
            val pivot = price + 900
            """{"ticker":"$code","name":"관찰종목$i","price":$price,"changePct":${if (i % 2 == 0) -0.31 else 0.84},
               "pivot":$pivot,"stopPrice":${price - 1300},"targetPrice":${pivot + 3 * (pivot - (price - 1300))},
               "volRatio":${0.48 + i * 0.03},"match":"NEAR","conditions":8,"contractions":[10.2,6.1,4.2],
               "rsScore":${100 - i * 3}.0,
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

    private fun quotesFor(list: List<StockPick>): Map<String, LiveQuote> =
        list.associate {
            it.code to LiveQuote(
                it.entry, 1.15, it.volRatio, "2026-12-30", it.entry + 400, it.entry - 300, false,
                ma50 = it.entry * 0.93, ma150 = it.entry * 0.86, ma200 = it.entry * 0.80,
                conditions = 8, contractions = it.contractions,
                pivot = it.pivot, stop = it.stop, target = it.target,
                qualified = it.match == MatchLevel.PERFECT,
            )
        }

    private fun refreshWithLiveLikeFeed() {
        // 기기 언어에 따라 자동 선택된 시장이 다를 수 있어(ko=KR, en=US, de=DE, fr=FR) KR 로 맞춘 뒤 갱신한다.
        click("market_chip_KR")
        PicksFetcher.testOverride = { liveLikeFeed() }
        QuoteFetcher.testOverride = { _, list -> quotesFor(list) }
        click("btn_refresh_stocks")
        waitUntil { exists("stocks_picks_updated") && exists("stocks_last_updated") }
    }

    private fun projectRoot(): File {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile && File(dir, "app/src/main").isDirectory) return dir
            dir = dir.parentFile
        }
        error("project root not found")
    }

    private fun readSource(rel: String): String = File(projectRoot(), rel).readText(Charsets.UTF_8)

    private fun parseStrings(dir: String): Map<String, String> {
        val f = File(projectRoot(), "app/src/main/res/$dir/strings.xml")
        assertTrue("missing $f", f.isFile)
        val out = LinkedHashMap<String, String>()
        val re = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        for (m in re.findAll(f.readText())) out[m.groupValues[1]] = m.groupValues[2]
        return out
    }

    // ───────────── 1. 기준일 한 줄 ─────────────

    @Test
    fun stocksTab_asOf_isOneCrispLine_withCompactRetrievedCaption() {
        assertTrue(exists("stocks_screen"))
        // 내장 시드: 기준일 2026-12-30 · 조회일 2026-12-31 → 12/31 조회
        compose.onNodeWithTag("stocks_asof", useUnmergedTree = true).assertTextContains("2026-12-30", substring = true)
        assertEquals("기준일: 2026-12-30 종가 · 12/31 조회", textOf("stocks_asof"))
        assertOneCrispLine("stocks_asof")
        // 한 Text 안에 날짜·종가(굵게) + 조회일(작은 회색) 캡션이 함께 들어간다 → 별도 조회일 노드 없음
        assertFalse("조회일 캡션은 같은 Text 안에 합쳐진다", exists("stocks_asof_retrieved"))

        // 실기기와 같은 피드(2026-12-30 종가 · 2027-01-02 11:20 스캔) → 1/2 조회
        refreshWithLiveLikeFeed()
        assertEquals("기준일: 2026-12-30 종가 · 1/2 조회", textOf("stocks_asof"))
        assertOneCrispLine("stocks_asof")
        // 기준일 아래 배지·갱신 시각은 그대로 유지된다
        compose.onNodeWithTag("stocks_asof_basis").assertTextContains("직전 확정 종가 기준", substring = true)
        assertTrue(textOf("stocks_picks_updated").startsWith("추천 갱신 시각 · "))
        // "(2027-01-02 조회)" 같은 괄호 덧붙임이 사라지고 한 줄 계약 문구로 바뀌었다
        assertFalse(textOf("stocks_asof").contains("("))
        assertTrue(textOf("stocks_asof").endsWith(" · 1/2 조회"))
        assertTrue("매일 자동 스캔 안내는 갱신 시각 줄에만 남는다", textOf("stocks_picks_updated").contains("(매일 자동 스캔)"))
    }

    // ───────────── 2. 갱신 안내 문단 축소 ─────────────

    @Test
    fun stocksTab_statusNote_isShort_andWrapsOnlyAtSpaces() {
        val note = textOf("stocks_status_note")
        assertEquals("갱신하면 최신 시세를 불러와요.", note)
        val layout = layoutOf("stocks_status_note")
        assertTrue("안내는 1~2줄 (실제 ${layout.lineCount}줄)", layout.lineCount in 1..2)
        assertFalse("안내 말줄임 없음", layout.hasVisualOverflow)
        assertFalse("안내 잘림 없음", layout.isLineEllipsized(0))
        // 낱말(괄호 목록) 중간에서 끊기지 않고 공백 경계에서만 줄이 바뀐다
        val text = layout.layoutInput.text.toString()
        for (line in 0 until layout.lineCount - 1) {
            val end = layout.getLineEnd(line)
            val before = text.getOrNull(end - 1)
            val after = text.getOrNull(end)
            assertTrue(
                "${line}번째 줄이 낱말 중간에서 끊김: '${text.substring(layout.getLineStart(line), end)}'",
                before == ' ' || before == '·' || after == ' ',
            )
        }
        // 갱신 버튼은 그대로 한 줄 안에 나란히 있다
        compose.onNodeWithTag("btn_refresh_stocks").assertIsDisplayed()
    }

    // ───────────── 3. 후보 요약 한 줄로 합치기(중복 제거) ─────────────

    @Test
    fun stocksTab_meta_isSingleDedupSummary_andScanNoteIsGone() {
        refreshWithLiveLikeFeed()
        assertEquals("후보 89개 · 완벽 충족 0 · 관심 관찰 6", textOf("stocks_meta"))
        assertOneCrispLine("stocks_meta")
        // 예전 두 번째 줄(스캔 노트)은 화면에서 사라졌고, '후보 89개' 문구는 화면에 딱 한 번만 나온다
        assertFalse("스캔 노트 노드 제거", exists("stocks_scan_note"))
        assertEquals("화면에 '후보 89개' 문구는 한 번만", 1, countTextNodesContaining("후보 89개"))
        // 소스에서도 스캔 노트 표시를 걷어 냈다
        val stocks = readSource("app/src/main/java/com/jootaanim/vcpnote/StocksScreen.kt")
        assertFalse("StocksScreen 에 stocks_scan_note 없음", stocks.contains("stocks_scan_note"))
        assertFalse("StocksScreen 에 spec.scanNote 없음", stocks.contains("spec.scanNote"))
    }

    // ───────────── 4. 360dp · 10개 언어 한 줄 보장 ─────────────

    @Test
    fun allTenLocales_asOfAndMetaFitAt360dp() {
        val dm = ctx.resources.displayMetrics
        val bold14 = Paint().apply {
            isAntiAlias = true; textSize = 14f * dm.scaledDensity; typeface = Typeface.DEFAULT_BOLD
        }
        val regular12 = Paint().apply {
            isAntiAlias = true; textSize = 12f * dm.scaledDensity; typeface = Typeface.DEFAULT
        }
        val regular125 = Paint().apply {
            isAntiAlias = true; textSize = 12.5f * dm.scaledDensity; typeface = Typeface.DEFAULT
        }
        // 360dp 화면 − 본문 좌우 패딩 16·16 − 카드 좌우 패딩 18·18 = 292dp
        val innerPx = (360f - 16f * 2 - 18f * 2) * dm.density
        val tooWide = ArrayList<String>()
        for ((lang, dir) in locales) {
            val map = parseStrings(dir)
            val asof = map.getValue("stocks_asof").replace("%1\$s", "2026-12-30")
            val retrieved = map.getValue("stocks_asof_retrieved").replace("%1\$s", "1/2")
            val meta = map.getValue("stocks_meta")
                .replace("%1\$d", "89").replace("%2\$d", "0").replace("%3\$d", "6")
            val asofW = bold14.measureText(asof)
            val sepW = bold14.measureText(" · ")
            val retrW = regular12.measureText(retrieved)
            val metaW = regular125.measureText(meta)
            println(
                "WIDTH $lang asof=${asofW / dm.density}dp sep=${sepW / dm.density}dp retrieved=${retrW / dm.density}dp " +
                    "sum=${(asofW + sepW + retrW) / dm.density}dp meta=${metaW / dm.density}dp limit=${innerPx / dm.density}dp"
            )
            if (asofW + sepW + retrW > innerPx + 0.5f) {
                tooWide += "$lang 기준일: '${asof}' ${asofW / dm.density}dp + ' · ' ${sepW / dm.density}dp + '${retrieved}' ${retrW / dm.density}dp > ${innerPx / dm.density}dp"
            }
            if (metaW > innerPx + 0.5f) {
                tooWide += "$lang 후보 요약: '${meta}' ${metaW / dm.density}dp > ${innerPx / dm.density}dp"
            }
            assertTrue("$lang stocks_asof placeholder", map.getValue("stocks_asof").contains("%1\$s"))
            assertTrue("$lang stocks_asof_retrieved placeholder", map.getValue("stocks_asof_retrieved").contains("%1\$s"))
            assertTrue("$lang stocks_meta placeholders", map.getValue("stocks_meta").contains("%1\$d") &&
                map.getValue("stocks_meta").contains("%2\$d") && map.getValue("stocks_meta").contains("%3\$d"))
            assertTrue("$lang stocks_status_note blank", map.getValue("stocks_status_note").isNotBlank())
        }
        assertTrue("360dp 한 줄 초과 언어:\n" + tooWide.joinToString("\n"), tooWide.isEmpty())
        val ko = parseStrings("values-ko")
        assertEquals("기준일: %1\$s 종가", ko["stocks_asof"])
        assertEquals("%1\$s 조회", ko["stocks_asof_retrieved"])
        assertEquals("후보 %1\$d개 · 완벽 충족 %2\$d · 관심 관찰 %3\$d", ko["stocks_meta"])
        assertEquals("추천 갱신 시각 · %1\$s (매일 자동 스캔)", ko["picks_updated_fmt"])
        assertEquals("갱신하면 최신 시세를 불러와요.", ko["stocks_status_note"])
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS-w360dp-h640dp-xxhdpi")
    fun englishLocale_asOfMetaAndNoteStayClean() {
        refreshWithLiveLikeFeed()
        compose.onNodeWithTag("stocks_asof", useUnmergedTree = true).assertTextContains("2026-12-30", substring = true)
        assertEquals("Basis: 2026-12-30 close · 1/2 retrieved", textOf("stocks_asof"))
        assertOneCrispLine("stocks_asof")
        assertEquals("89 candidates · VCP complete 0 · watch 6", textOf("stocks_meta"))
        assertOneCrispLine("stocks_meta")
        val note = layoutOf("stocks_status_note")
        assertTrue("영어 안내 1~2줄 (실제 ${note.lineCount}줄)", note.lineCount in 1..2)
        assertFalse("영어 안내 잘림 없음", note.hasVisualOverflow)
    }

    @Test
    @Config(sdk = [35], qualifiers = "de-rDE-w360dp-h640dp-xxhdpi")
    fun germanLocale_asOfMetaStayOneLine() {
        refreshWithLiveLikeFeed()
        assertOneCrispLine("stocks_asof")
        assertOneCrispLine("stocks_meta")
        val note = layoutOf("stocks_status_note")
        assertTrue("독일어 안내 1~2줄 (실제 ${note.lineCount}줄)", note.lineCount in 1..2)
        assertFalse("독일어 안내 잘림 없음", note.hasVisualOverflow)
    }

    @Test
    @Config(sdk = [35], qualifiers = "fr-rFR-w360dp-h640dp-xxhdpi")
    fun frenchLocale_asOfMetaStayOneLine() {
        refreshWithLiveLikeFeed()
        assertOneCrispLine("stocks_asof")
        assertOneCrispLine("stocks_meta")
        val note = layoutOf("stocks_status_note")
        assertTrue("프랑스어 안내 1~2줄 (실제 ${note.lineCount}줄)", note.lineCount in 1..2)
        assertFalse("프랑스어 안내 잘림 없음", note.hasVisualOverflow)
    }

    // ───────────── 5. 규칙 16 — 앱정보 탭 회색 부제 제거 ─────────────

    @Test
    fun appInfoTab_shareRowsHaveNoGraySubtitles_rule16() {
        click("tab_info")
        compose.onNodeWithTag("contact_screen").assertIsDisplayed()
        // 두 버튼은 제목 한 줄만 갖는다(clickable 행이 자식 텍스트를 합쳐 보여 준다)
        val shareTexts = compose.onNodeWithTag("btn_share_app").fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text)?.map { it.text } ?: emptyList()
        val moreTexts = compose.onNodeWithTag("btn_more_apps").fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.Text)?.map { it.text } ?: emptyList()
        assertEquals(listOf("앱 공유하기"), shareTexts.filter { it != "↗" })
        assertEquals(listOf("개발자의 다른 앱 보기"), moreTexts.filter { it != "↗" })
        // 예전 회색 부제 문구는 화면 어디에도 없다
        assertEquals(0, countTextNodesContaining("친구에게 이 앱을 소개해 보세요"))
        assertEquals(0, countTextNodesContaining("만든 사람의 다른 앱을 둘러보세요"))
        // 규칙 14 — 두 버튼은 여전히 앱정보 탭 제일 상단 첫 카드
        val share = compose.onNodeWithTag("contact_share_card").fetchSemanticsNode().boundsInRoot
        val operator = compose.onNodeWithTag("contact_operator_card").fetchSemanticsNode().boundsInRoot
        assertTrue("공유 카드가 운영자 카드보다 위", share.top < operator.top)
        // 소스·리소스에서도 부제 문자열이 사라졌다
        val contact = readSource("app/src/main/java/com/jootaanim/vcpnote/ContactScreen.kt")
        assertFalse("ContactScreen 에 settings_share_sub 없음", contact.contains("settings_share_sub"))
        assertFalse("ContactScreen 에 settings_more_apps_sub 없음", contact.contains("settings_more_apps_sub"))
        assertFalse("ContactScreen 에 sub 파라미터 없음", contact.contains("sub: String"))
        for ((lang, dir) in locales) {
            val map = parseStrings(dir)
            assertFalse("$lang settings_share_sub 제거", map.containsKey("settings_share_sub"))
            assertFalse("$lang settings_more_apps_sub 제거", map.containsKey("settings_more_apps_sub"))
        }
    }
}
