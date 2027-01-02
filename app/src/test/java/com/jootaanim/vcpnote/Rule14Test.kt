package com.jootaanim.vcpnote

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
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
import org.robolectric.shadows.ShadowToast
import java.io.File

/**
 * v1.0.4~v1.0.5 (가이드 14번) 검증 — 하단 `앱정보` 탭(v1.0.5).
 * - 문의하기 / 앱 정보(설정 역할, 하단 `앱정보` 탭)의 제일 상단(첫 카드)에 `앱 공유하기` · `개발자의 다른 앱 보기`
 * - `앱 공유하기`: ACTION_SEND(text/plain) 시스템 공유 시트 — 앱 이름·간단 소개·Play 스토어 링크
 * - `개발자의 다른 앱 보기`: ACTION_VIEW — https://jootaanim.github.io/
 * - 두 버튼 모두 ActivityNotFoundException 안전 처리(토스트)
 * - 10개 언어 문자열 + 금지 브랜드명 0건 + 인앱 결제/광고 제거 흔적 0건
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ko-w360dp-h640dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Rule14Test {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private val storeUrl = "https://play.google.com/store/apps/details?id=com.jootaanim.vcpnote"
    private val developerUrl = "https://jootaanim.github.io/"

    // v1.0.6 규칙 16 — 두 버튼의 회색 부제(settings_*_sub)는 제거되어 제목만 남긴다.
    private val rule14Keys = listOf(
        "settings_share_title", "settings_more_apps_title",
        "share_chooser_title", "share_app_desc",
        "toast_share_failed", "toast_browser_failed",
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
        shadowOf(ctx as android.app.Application).checkActivities(false)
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

    private fun hasText(tag: String, sub: String): Boolean =
        compose.onAllNodesWithTag(tag).fetchSemanticsNodes().any { node ->
            node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.contains(sub) } == true
        }

    private fun projectRoot(): File {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile && File(dir, "app/src/main").isDirectory) return dir
            dir = dir.parentFile
        }
        error("project root not found")
    }

    private fun parseStrings(dir: String): Map<String, String> {
        val f = File(projectRoot(), "app/src/main/res/$dir/strings.xml")
        assertTrue("missing $f", f.isFile)
        val out = LinkedHashMap<String, String>()
        val re = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        for (m in re.findAll(f.readText())) out[m.groupValues[1]] = m.groupValues[2]
        return out
    }

    // ───────────── 배치: 문의하기 / 앱 정보 화면의 제일 상단 첫 카드 ─────────────

    @Test
    fun contactScreen_shareCardIsTheVeryFirstCardAtTop() {
        click("tab_info")
        compose.onNodeWithTag("contact_screen").assertIsDisplayed()

        val shareCard = compose.onNodeWithTag("contact_share_card")
        shareCard.assertIsDisplayed()
        compose.onNodeWithTag("contact_operator_card").assertIsDisplayed()

        // 첫 카드가 운영자 카드보다 위에 있다
        val share = shareCard.getUnclippedBoundsInRoot()
        val operator = compose.onNodeWithTag("contact_operator_card").getUnclippedBoundsInRoot()
        val screen = compose.onNodeWithTag("contact_screen").getUnclippedBoundsInRoot()
        assertTrue("공유 카드가 운영자 카드보다 위여야 한다: share=${share.top}, op=${operator.top}", share.top < operator.top)
        assertTrue("공유 카드가 화면 맨 위에서 시작해야 한다: share=${share.top}, screen=${screen.top}", share.top - screen.top < 120.dp)
        assertTrue("공유 카드는 첫 화면 안에 보인다: ${share.bottom}", share.bottom.value <= 640f)

        // 두 버튼이 공유 카드 안에 세로로 나란히 있고, 라벨이 요청한 문구 그대로다
        val shareBtn = compose.onNodeWithTag("btn_share_app")
        val moreBtn = compose.onNodeWithTag("btn_more_apps")
        shareBtn.assertIsDisplayed()
        moreBtn.assertIsDisplayed()
        assertTrue(hasText("btn_share_app", "앱 공유하기"))
        assertTrue(hasText("btn_more_apps", "개발자의 다른 앱 보기"))
        shareBtn.assertTextContains("앱 공유하기", substring = true)
        moreBtn.assertTextContains("개발자의 다른 앱 보기", substring = true)
        assertTrue(
            "앱 공유하기가 개발자의 다른 앱 보기보다 위",
            shareBtn.getUnclippedBoundsInRoot().top < moreBtn.getUnclippedBoundsInRoot().top,
        )
        assertTrue(
            "두 버튼 모두 공유 카드 안에 있다",
            shareBtn.getUnclippedBoundsInRoot().top >= share.top &&
                moreBtn.getUnclippedBoundsInRoot().bottom <= share.bottom + 0.5.dp,
        )
        // 공유 카드가 운영자 카드보다 먼저 노출된다(스크롤 전 첫 화면)
        assertTrue(exists("contact_share_card"))
    }

    // ───────────── 앱 공유하기 (ACTION_SEND · text/plain) ─────────────

    @Test
    fun shareButton_opensChooserWithActionSendTextAndExactStoreUrl() {
        click("tab_info")
        click("btn_share_app")

        val chooser = shadowOf(compose.activity).nextStartedActivity
        assertNotNull("공유 시트 인텐트가 시작되어야 한다", chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertEquals("앱 공유하기", chooser.getStringExtra(Intent.EXTRA_TITLE))

        @Suppress("DEPRECATION")
        val inner = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull("ACTION_SEND 인텐트가 들어 있어야 한다", inner)
        assertEquals(Intent.ACTION_SEND, inner!!.action)
        assertEquals("text/plain", inner.type)
        assertEquals("VCP돌파 투자노트", inner.getStringExtra(Intent.EXTRA_SUBJECT))
        val text = inner.getStringExtra(Intent.EXTRA_TEXT)!!
        assertTrue("앱 이름 포함: $text", text.contains("VCP돌파 투자노트"))
        assertTrue("간단 소개 포함: $text", text.contains(ctx.getString(R.string.share_app_desc)))
        assertTrue("Play 스토어 링크 포함: $text", text.contains(storeUrl))
        assertTrue("링크는 메시지 끝", text.endsWith(storeUrl))
        assertEquals(storeUrl, AppInfo.PLAY_STORE_URL)
        assertTrue("패키지명이 링크에 들어 있다", storeUrl.endsWith("id=${ctx.packageName}"))
        assertNull("공유는 ACTION_VIEW를 쓰지 않는다", shadowOf(compose.activity).nextStartedActivity)
    }

    // ───────────── 개발자의 다른 앱 보기 (ACTION_VIEW) ─────────────

    @Test
    fun moreAppsButton_opensActionViewToDeveloperPage() {
        click("tab_info")
        click("btn_more_apps")

        val started = shadowOf(compose.activity).nextStartedActivity
        assertNotNull("브라우저 인텐트가 시작되어야 한다", started)
        assertEquals(Intent.ACTION_VIEW, started.action)
        assertEquals(Uri.parse(developerUrl), started.data)
        assertEquals(developerUrl, started.dataString)
        assertEquals(developerUrl, AppInfo.DEVELOPER_APPS_URL)
        assertNull(shadowOf(compose.activity).nextStartedActivity)
    }

    // ───────────── ActivityNotFoundException 안전 처리 ─────────────

    @Test
    fun shareAndMoreApps_whenNoActivityExists_showsToastWithoutCrash() {
        click("tab_info")
        shadowOf(ctx as android.app.Application).checkActivities(true)
        try {
            click("btn_share_app")
            assertEquals("공유할 앱을 찾을 수 없어요", ShadowToast.getTextOfLatestToast())

            click("btn_more_apps")
            assertEquals("브라우저를 열 수 없어요", ShadowToast.getTextOfLatestToast())

            // 화면은 그대로 살아 있고 크래시하지 않는다
            compose.onNodeWithTag("contact_share_card").assertIsDisplayed()
        } finally {
            shadowOf(ctx as android.app.Application).checkActivities(false)
        }
    }

    // ───────────── 10개 언어 · 금지어 · 인앱 결제 0건 ─────────────

    @Test
    fun rule14Strings_existInAllTenLocales_andFollowNaming() {
        val locales = listOf(
            "en" to "values", "ko" to "values-ko", "ja" to "values-ja", "zh-TW" to "values-zh-rTW",
            "es" to "values-es", "pt-BR" to "values-pt-rBR", "de" to "values-de", "fr" to "values-fr",
            "id" to "values-in", "vi" to "values-vi",
        )
        val banned = listOf("토스", "Toss", "피클", "Pickle")
        for ((lang, dir) in locales) {
            val map = parseStrings(dir)
            for (k in rule14Keys) {
                val v = map[k]
                assertTrue("$lang/$k missing", v != null)
                assertTrue("$lang/$k blank", v!!.isNotBlank())
                for (b in banned) assertFalse("$lang/$k has banned word $b: $v", v.contains(b, ignoreCase = true))
            }
        }
        val ko = parseStrings("values-ko")
        assertEquals("앱 공유하기", ko["settings_share_title"])
        assertEquals("개발자의 다른 앱 보기", ko["settings_more_apps_title"])
        assertEquals("앱 공유하기", ko["share_chooser_title"])
        assertEquals("공유할 앱을 찾을 수 없어요", ko["toast_share_failed"])
        assertEquals("브라우저를 열 수 없어요", ko["toast_browser_failed"])
        assertEquals(10, locales.size)
    }

    @Test
    fun noBillingOrRemoveAds_andUrlsAreExact() {
        val root = projectRoot()
        val build = File(root, "app/build.gradle.kts").readText()
        assertFalse("billing in build", build.contains("billing", ignoreCase = true))
        val offenders = File(root, "app/src/main").walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "xml") }
            .filter { it.readText().contains("billing", ignoreCase = true) || it.readText().contains("remove_ads", ignoreCase = true) }
            .map { it.name }
            .toList()
        assertEquals("인앱 결제/광고 제거 흔적 0건", emptyList<String>(), offenders)
        assertEquals(storeUrl, AppInfo.PLAY_STORE_URL)
        assertEquals(developerUrl, AppInfo.DEVELOPER_APPS_URL)
    }
}
