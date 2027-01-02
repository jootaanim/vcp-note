package com.jootaanim.vcpnote

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.google.android.gms.ads.RequestConfiguration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * v1.0.5 검증 — `VCP돌파 투자노트`.
 *
 * - 하단 맨 오른쪽 `앱정보` 탭(다섯 번째) · 360dp에서 한 줄로 잘리지 않는 탭 라벨(ko·en·10개 언어)
 * - 규칙 15: 헤더 우측 상단 i(정보) 버튼 제거 · 닫기 버튼 없이 탭으로 동작 · 문의/앱 정보 내용 보존
 * - 규칙 13: `MAX_AD_CONTENT_RATING_G` 를 `MobileAds.initialize(...)` 호출 직전에 설정
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class V105AppInfoTabRule13Rule15Test {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private val tabKeys = listOf("stocks", "backtest", "principles", "calc", "info")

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
        shadowOf(ctx as android.app.Application).checkActivities(false)
        ctx.getSharedPreferences(VcpStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun click(tag: String) {
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    private fun exists(tag: String): Boolean =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()

    private fun hasText(tag: String, sub: String): Boolean =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().any { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(sub) } == true
        }

    /** 병합되지 않은 탭 라벨 Text 노드의 실제 레이아웃 결과(줄 수 · 말줄임 · 잘림 검사). */
    private fun labelLayout(key: String): TextLayoutResult {
        val node = compose.onNodeWithTag("tab_label_$key", useUnmergedTree = true).fetchSemanticsNode()
        val action = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action
        assertNotNull("tab_label_$key TextLayoutResult action", action)
        val out = ArrayList<TextLayoutResult>()
        action!!.invoke(out)
        assertTrue("tab_label_$key layout result", out.isNotEmpty())
        return out.first()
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

    // ───────────────────────── 하단 `앱정보` 탭 (다섯 번째 · 맨 오른쪽) ─────────────────────────

    @Test
    fun bottomBar_hasFiveTabs_infoTabIsRightmost_withKoreanLabel() {
        val bar = compose.onNodeWithTag("bottom_bar").getUnclippedBoundsInRoot()
        for (key in tabKeys) {
            compose.onNodeWithTag("tab_$key").assertIsDisplayed()
            assertTrue("tab_$key missing", exists("tab_$key"))
        }
        assertFalse("예전 4탭 시절 외의 탭은 없다", exists("tab_contact"))

        // 맨 오른쪽 = tab_info, 나머지 탭보다 오른쪽에 있다
        val info = compose.onNodeWithTag("tab_info").getUnclippedBoundsInRoot()
        for (key in listOf("stocks", "backtest", "principles", "calc")) {
            val other = compose.onNodeWithTag("tab_$key").getUnclippedBoundsInRoot()
            assertTrue("tab_info 가 tab_$key 보다 오른쪽이어야 한다", info.left >= other.right - 0.5.dp)
        }
        assertTrue("tab_info 가 화면(탭바) 오른쪽 끝", info.right <= bar.right + 0.5.dp)
        // 다섯 칸이 360dp 를 꽉 채운다 — 칸당 72dp
        val cell = (bar.right - bar.left) / 5
        assertEquals("탭 칸 너비 72dp", 72f, cell.value, 1.0f)

        // 라벨은 요청한 그대로 `앱정보`
        compose.onNodeWithTag("tab_info").assertTextContains("앱정보", substring = true)
        assertTrue(hasText("tab_stocks", "종목"))
        assertTrue(hasText("tab_backtest", "백테스트"))
        assertTrue(hasText("tab_principles", "원칙"))
        assertTrue(hasText("tab_calc", "계산기"))
        assertEquals("앱정보", parseStrings("values-ko")["tab_info"])
    }

    @Test
    fun bottomBar_tabLabels_oneLineNoClip_korean() {
        val bar = compose.onNodeWithTag("bottom_bar").getUnclippedBoundsInRoot()
        val cellPx = ((bar.right - bar.left).value / 5f) * compose.density.density
        for (key in tabKeys) {
            val layout = labelLayout(key)
            assertEquals("$key 한 줄", 1, layout.lineCount)
            assertFalse("$key 말줄임 없음", layout.isLineEllipsized(0))
            assertFalse("$key 넘침 없음", layout.hasVisualOverflow)
            assertTrue(
                "$key 라벨 폭 ${layout.size.width}px <= 칸 ${cellPx}px",
                layout.size.width <= cellPx + 0.5f,
            )
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS-w360dp-h640dp-xxhdpi")
    fun bottomBar_tabLabels_oneLineNoClip_english() {
        val bar = compose.onNodeWithTag("bottom_bar").getUnclippedBoundsInRoot()
        val cellPx = ((bar.right - bar.left).value / 5f) * compose.density.density
        compose.onNodeWithTag("tab_info").assertTextContains("App info", substring = true)
        for (key in tabKeys) {
            val layout = labelLayout(key)
            assertEquals("$key 한 줄", 1, layout.lineCount)
            assertFalse("$key 말줄임 없음", layout.isLineEllipsized(0))
            assertFalse("$key 넘침 없음 (text=${layout.layoutInput.text})", layout.hasVisualOverflow)
            assertTrue(
                "$key 라벨 폭 ${layout.size.width}px <= 칸 ${cellPx}px",
                layout.size.width <= cellPx + 0.5f,
            )
        }
    }

    @Test
    fun allTenLocales_tabLabelsFitInOneLineCell() {
        val dm = ctx.resources.displayMetrics
        val cellPx = 72f * dm.density
        val paint = Paint().apply {
            isAntiAlias = true
            textSize = 11f * dm.scaledDensity
            typeface = Typeface.DEFAULT_BOLD // 선택된 탭이 가장 굵다
        }
        val locales = listOf(
            "en" to "values", "ko" to "values-ko", "ja" to "values-ja", "zh-TW" to "values-zh-rTW",
            "es" to "values-es", "pt-BR" to "values-pt-rBR", "de" to "values-de", "fr" to "values-fr",
            "id" to "values-in", "vi" to "values-vi",
        )
        val keys = listOf("tab_stocks", "tab_backtest", "tab_principles", "tab_calc", "tab_info")
        for ((lang, dir) in locales) {
            val map = parseStrings(dir)
            for (k in keys) {
                val label = map[k]
                assertNotNull("$lang/$k missing", label)
                assertTrue("$lang/$k blank", label!!.isNotBlank())
                val w = paint.measureText(label)
                assertTrue(
                    "$lang/$k '$label' 폭 ${w / dm.density}dp > 72dp 칸",
                    w <= cellPx + 0.5f,
                )
            }
            assertFalse("$lang tab_info 에 금지어", map.getValue("tab_info").contains("Toss", ignoreCase = true))
        }
        assertEquals("앱정보", parseStrings("values-ko")["tab_info"])
        assertEquals("App info", parseStrings("values")["tab_info"])
    }

    // ───────────────────────── 규칙 15 — 헤더 i 버튼 제거 · 앱정보 탭으로 이동 ─────────────────────────

    @Test
    fun header_hasNoInfoButton_andNoLegacyContactClose() {
        compose.onNodeWithTag("header_title").assertIsDisplayed()
        assertFalse("헤더 ⓘ 버튼 제거됨", exists("btn_info"))
        // ⓘ 버튼과 닫기 버튼은 소스에서도 사라졌다
        val app = readSource("app/src/main/java/com/jootaanim/vcpnote/VcpApp.kt")
        assertFalse("VcpApp 에 btn_info 없음", app.contains("btn_info"))
        assertFalse("VcpApp 에 InfoGlyph 없음", app.contains("InfoGlyph"))
        assertFalse("VcpApp 에 AppHeader(onInfo…) 없음", app.contains("AppHeader(onInfo"))
        val contact = readSource("app/src/main/java/com/jootaanim/vcpnote/ContactScreen.kt")
        assertFalse("contact_close 태그/닫기 버튼 제거", contact.contains("contact_close"))
        assertFalse("연락처 화면이 오버레이로 남아 있지 않다", app.contains("showContact"))
        // 하단 탭바는 5개
        assertEquals(5, AppTab.entries.size)
        assertEquals(AppTab.INFO, AppTab.entries.last())
        assertEquals("info", AppTab.INFO.key)
    }

    @Test
    fun infoTab_isATabNotAnOverlay_bannerAndTabBarStayVisible() {
        click("tab_info")
        compose.onNodeWithTag("contact_screen").assertIsDisplayed()
        // 다른 탭과 똑같이 헤더 아래 · 배너 슬롯 위 · 하단 탭바 위에 그려진다
        val content = compose.onNodeWithTag("content_host").getUnclippedBoundsInRoot()
        val slot = compose.onNodeWithTag("banner_slot").getUnclippedBoundsInRoot()
        val bar = compose.onNodeWithTag("bottom_bar").getUnclippedBoundsInRoot()
        val screen = compose.onNodeWithTag("contact_screen").getUnclippedBoundsInRoot()
        val header = compose.onNodeWithTag("header_title").getUnclippedBoundsInRoot()
        assertTrue("정보 탭은 헤더 아래에서 시작한다", screen.top >= header.bottom - 0.5.dp)
        assertTrue("정보 탭은 본문 영역 안에 있다", screen.bottom <= content.bottom + 0.5.dp)
        assertTrue("본문은 배너 슬롯 위에서 끝난다", content.bottom <= slot.top + 0.5.dp)
        assertTrue("배너 슬롯은 탭바 위에서 끝난다", slot.bottom <= bar.top + 0.5.dp)
        // 정보 탭에서도 하단 탭바가 그대로 보인다(오버레이처럼 탭바를 덮지 않는다)
        compose.onNodeWithTag("bottom_bar").assertIsDisplayed()
        compose.onNodeWithTag("tab_info").assertIsDisplayed()

        // 다른 탭으로 이동했다가 다시 돌아올 수 있다
        click("tab_stocks")
        compose.onNodeWithTag("stocks_screen").assertIsDisplayed()
        assertFalse("앱정보 탭을 떠나면 문의 화면은 보이지 않는다", exists("contact_screen"))
        click("tab_info")
        compose.onNodeWithTag("contact_screen").assertIsDisplayed()
    }

    @Test
    fun infoTab_preservesContactInfo_disclaimer_andRule14TopShareCard() {
        click("tab_info")
        // 제목 · 제일 상단 공유 카드(규칙 14) · 운영자/이메일 카드 순서
        compose.onNodeWithTag("contact_title").assertIsDisplayed()
        assertTrue(hasText("contact_title", "문의하기 / 앱 정보"))
        val share = compose.onNodeWithTag("contact_share_card").getUnclippedBoundsInRoot()
        val operator = compose.onNodeWithTag("contact_operator_card").getUnclippedBoundsInRoot()
        val screen = compose.onNodeWithTag("contact_screen").getUnclippedBoundsInRoot()
        assertTrue("공유 카드가 운영자 카드보다 위", share.top < operator.top)
        assertTrue("공유 카드가 내용 맨 위(첫 카드)", share.top - screen.top < 120.dp)
        assertTrue(hasText("btn_share_app", "앱 공유하기"))
        assertTrue(hasText("btn_more_apps", "개발자의 다른 앱 보기"))

        // 운영자 · 이메일 · 문의/개인정보처리방침 링크 · 면책 문구 · 버전 보존
        compose.onNodeWithTag("contact_operator").assertTextContains("psdus", substring = true)
        compose.onNodeWithTag("contact_email").assertTextContains("psdus0331@gmail.com", substring = true)
        for (tag in listOf("btn_email_open", "btn_email_copy", "btn_contact_page", "btn_privacy_page", "contact_disclaimer", "contact_unofficial", "contact_version")) {
            compose.onNodeWithTag(tag).performScrollTo()
            compose.onNodeWithTag(tag).assertIsDisplayed()
        }
        compose.onNodeWithTag("contact_disclaimer").assertTextContains("투자 판단과 책임은 본인에게 있습니다", substring = true)
        compose.onNodeWithTag("contact_version").assertTextContains("v1.0.5", substring = true)
    }

    @Test
    fun infoTab_contactAndPrivacyLinks_openExactUrls() {
        click("tab_info")
        compose.onNodeWithTag("btn_contact_page").performScrollTo()
        compose.onNodeWithTag("btn_contact_page").performClick()
        compose.waitForIdle()
        val contact = shadowOf(compose.activity).nextStartedActivity
        assertNotNull("문의 페이지 인텐트", contact)
        assertEquals(Intent.ACTION_VIEW, contact.action)
        assertEquals(Uri.parse(AppInfo.CONTACT_URL), contact.data)
        assertNull(shadowOf(compose.activity).nextStartedActivity)

        compose.onNodeWithTag("btn_privacy_page").performScrollTo()
        compose.onNodeWithTag("btn_privacy_page").performClick()
        compose.waitForIdle()
        val privacy = shadowOf(compose.activity).nextStartedActivity
        assertNotNull("개인정보처리방침 인텐트", privacy)
        assertEquals(Intent.ACTION_VIEW, privacy.action)
        assertEquals(Uri.parse(AppInfo.PRIVACY_URL), privacy.data)
        assertNull(shadowOf(compose.activity).nextStartedActivity)

        compose.onNodeWithTag("btn_email_open").performScrollTo()
        compose.onNodeWithTag("btn_email_open").performClick()
        compose.waitForIdle()
        val mail = shadowOf(compose.activity).nextStartedActivity
        assertNotNull("메일 인텐트", mail)
        assertEquals(Uri.parse("mailto:${AppInfo.EMAIL}"), mail.data)
    }

    // ───────────────────────── 규칙 13 — MAX_AD_CONTENT_RATING_G ─────────────────────────

    @Test
    fun rule13_requestConfiguration_locksMaxAdContentRatingToG() {
        assertEquals("G", RequestConfiguration.MAX_AD_CONTENT_RATING_G)
        assertEquals("G", AdSafety.MAX_CONTENT_RATING)
        val config = AdSafety.requestConfiguration()
        assertEquals("G", config.maxAdContentRating)
    }

    @Test
    fun rule13_requestConfigurationIsSetImmediatelyBeforeInitialize() {
        val calls = ArrayList<String>()
        AdSafety.configureThenInitialize(
            applyConfig = { cfg -> calls.add("setRequestConfiguration:${cfg.maxAdContentRating}") },
            initialize = { calls.add("MobileAds.initialize") },
        )
        assertEquals(listOf("setRequestConfiguration:G", "MobileAds.initialize"), calls)
    }

    @Test
    fun rule13_adBannerCallsRequestConfigurationBeforeSingleInitialize() {
        val ad = readSource("app/src/main/java/com/jootaanim/vcpnote/AdBanner.kt")
        assertEquals(
            "MobileAds.initialize 는 배너 슬롯의 딱 한 곳",
            1,
            Regex("MobileAds\\.initialize\\(").findAll(ad).count(),
        )
        assertTrue(
            "AdSafety.configureThenInitialize 로 감싸 initialize 직전에 G 등급을 설정",
            ad.contains("AdSafety.configureThenInitialize(initialize = { MobileAds.initialize("),
        )
        assertFalse(
            "배너 코드가 RequestConfiguration 을 직접 설정하지 않는다(AdSafety 한 곳에서만)",
            ad.contains("MobileAds.setRequestConfiguration("),
        )
        val safety = readSource("app/src/main/java/com/jootaanim/vcpnote/AdSafety.kt")
        assertTrue(safety.contains("RequestConfiguration.MAX_AD_CONTENT_RATING_G"))
        assertTrue(safety.contains("setMaxAdContentRating(MAX_CONTENT_RATING)"))
        assertTrue(safety.contains("MobileAds.setRequestConfiguration(it)"))
        val iSet = safety.indexOf("applyConfig(configuration)")
        val iInit = safety.indexOf("initialize()")
        assertTrue("applyConfig → initialize 순서", iSet in 0 until iInit)
        // 앱 전체에서 initialize 호출은 AdBanner 한 곳뿐이다
        val mainSrc = File(projectRoot(), "app/src/main/java/com/jootaanim/vcpnote").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }.toList()
        val total = mainSrc.sumOf { Regex("MobileAds\\.initialize\\(").findAll(it.readText()).count() }
        assertEquals("MobileAds.initialize 호출 총 1곳", 1, total)
    }
}
