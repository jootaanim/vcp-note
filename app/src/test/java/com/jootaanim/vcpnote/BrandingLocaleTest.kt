package com.jootaanim.vcpnote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 실존 인물·상표 금지어 0건 · 10개 언어 완전성 · 앱 이름 · 투자 주의 문구 · 인앱 결제 0건 검증.
 * 파일을 직접 읽는 순수 JUnit 테스트라 debug/release 양쪽 변형에서 실행된다.
 */
class BrandingLocaleTest {

    private val root: File by lazy {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            if (File(dir, "settings.gradle.kts").isFile && File(dir, "app/src/main").isDirectory) return@lazy dir
            dir = dir.parentFile
        }
        error("project root not found from ${System.getProperty("user.dir")}")
    }

    private val resDir = File(root, "app/src/main/res")

    private val locales = listOf(
        "en" to "values", "ko" to "values-ko", "ja" to "values-ja", "zh-TW" to "values-zh-rTW",
        "es" to "values-es", "pt-BR" to "values-pt-rBR", "de" to "values-de", "fr" to "values-fr",
        "id" to "values-in", "vi" to "values-vi",
    )

    /** 금지어 — 실존 인물명·상표명·타 서비스명·결제 잔재. 대소문자 구분 없이 검사한다. */
    private val banned = listOf(
        "Minervini", "미너비니", "비너미", "SEPA", "Trend Template",
        "토스", "Toss", "피클", "Pickle", "테스타", "Testa", "billing", "remove_ads",
    )

    private fun parseStrings(dir: String): Map<String, String> {
        val f = File(resDir, "$dir/strings.xml")
        assertTrue("missing $f", f.isFile)
        val text = f.readText()
        val out = LinkedHashMap<String, String>()
        val re = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        for (m in re.findAll(text)) {
            out[m.groupValues[1]] = unescape(m.groupValues[2])
        }
        return out
    }

    private fun unescape(s: String): String = s
        .replace("\\'", "'")
        .replace("&quot;", "\"")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")

    private val enStrings: Map<String, String> by lazy { parseStrings("values") }

    private fun targetFiles(): List<File> {
        val exts = setOf("kt", "kts", "xml", "html", "md", "json", "txt", "py", "yml", "yaml")
        val targets = ArrayList<File>()
        for (sub in listOf("app/src/main", "docs", "tools")) {
            val d = File(root, sub)
            if (d.isDirectory) d.walkTopDown().filter { it.isFile && it.extension in exts }.forEach { targets += it }
        }
        File(root, "README.md").takeIf { it.isFile }?.let { targets += it }
        File(root, ".github").takeIf { it.isDirectory }?.walkTopDown()
            ?.filter { it.isFile && it.extension in exts }?.forEach { targets += it }
        val storeDirs = listOf(
            File("/workspace/downloads/vcp-note-store-v1.0.0"),
            File("/workspace/downloads/vcp-note-store-v1.0.1"),
            File("/workspace/downloads/vcp-note-store-v1.0.2"),
            File("/workspace/downloads/vcp-note-store-v1.0.3"),
        )
        for (storeDir in storeDirs) {
            storeDir.listFiles()?.forEach {
                // NOTES.md 는 스토어 문구가 아닌 내부 제작 메모라 제외한다(스토어 목록 json/md 는 검사).
                if (it.isFile && it.name != "NOTES.md" && it.extension in setOf("json", "md", "txt", "html")) targets += it
            }
        }
        return targets
    }

    @Test
    fun noBannedWords_inAppResourcesCodeDocsAndListings() {
        val targets = targetFiles()
        assertTrue("scanned files: ${targets.size}", targets.size >= 40)
        val hits = ArrayList<String>()
        for (f in targets) {
            val text = f.readText()
            for (b in banned) {
                if (text.contains(b, ignoreCase = true)) hits += "${f.absolutePath}: $b"
            }
        }
        assertEquals("금지어 0건이어야 한다: $hits", emptyList<String>(), hits)
    }

    @Test
    fun appName_isFinalKoreanName_andLocalized() {
        assertEquals("VCP돌파 투자노트", parseStrings("values-ko")["app_name"])
        assertEquals("VCP Breakout Note", parseStrings("values")["app_name"])
        for ((lang, dir) in locales) {
            val name = parseStrings(dir).getValue("app_name")
            assertTrue("$lang app_name blank", name.isNotBlank())
            if (lang != "ko") assertFalse("$lang must not use the Korean title", name.contains("투자노트"))
        }
        val docsIndex = File(root, "docs/index.html").readText()
        assertTrue("docs index title", docsIndex.contains("VCP돌파 투자노트"))
        val contact = File(root, "docs/contact.html").readText()
        assertTrue("contact page title", contact.contains("VCP돌파 투자노트"))
        val privacy = File(root, "docs/privacy-policy.html").readText()
        assertTrue("privacy page title", privacy.contains("VCP돌파 투자노트"))
        assertTrue("README title", File(root, "README.md").readText().contains("VCP돌파 투자노트"))
    }

    @Test
    fun fixedKeys_notTranslated_andTestAdIds() {
        val fixedKeys = setOf(
            "admob_banner_unit_id", "app_version_label",
            "unit_kr", "unit_jp", "unit_us", "unit_tw", "unit_br",
            "unit_de", "unit_fr", "unit_es", "unit_id", "unit_vn",
        )
        val translatable = enStrings.keys.filter { it !in fixedKeys }
        for ((lang, dir) in locales) {
            val map = parseStrings(dir)
            val missing = translatable.filter { it !in map }
            val extra = if (lang == "en") emptyList() else map.keys.filter { it !in translatable }
            assertTrue("$lang missing keys: $missing", missing.isEmpty())
            assertTrue("$lang extra keys: $extra", extra.isEmpty())
            for ((k, v) in map) assertTrue("$lang/$k blank", v.isNotBlank())
        }
        assertEquals(10, locales.size)
        assertEquals("v1.0.3", enStrings["app_version_label"])
        // 2026-12-31 AdMob 에서 발급한 실제 배너 광고 단위(banner_main)
        assertEquals("ca-app-pub-4656291081553950/8804630546", enStrings["admob_banner_unit_id"])
        // 8개 체크리스트 항목
        for (i in 1..8) assertTrue("check_$i", enStrings.containsKey("check_$i"))
        assertFalse("check_9 없음", enStrings.containsKey("check_9"))
    }

    @Test
    fun localesConfig_listsAllTenLocales() {
        val text = File(resDir, "xml/locales_config.xml").readText()
        val names = Regex("""<locale\s+android:name="([^"]+)"\s*/>""").findAll(text).map { it.groupValues[1] }.toList()
        assertEquals(setOf("en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi"), names.toSet())
        assertEquals(10, names.size)
    }

    @Test
    fun disclaimerLine_inAllTenLocales() {
        val required = mapOf(
            "en" to listOf("For reference only", "risks are your own"),
            "ko" to listOf("참고용으로만 활용해 주세요", "투자 판단과 책임은 본인에게 있습니다"),
            "ja" to listOf("参考用として", "投資判断と責任はご自身"),
            "zh-TW" to listOf("僅供參考", "投資判斷與風險"),
            "es" to listOf("Solo como referencia", "riesgos"),
            "pt-BR" to listOf("apenas para referência", "riscos"),
            "de" to listOf("Nur zur Information", "Risiken"),
            "fr" to listOf("À titre indicatif", "risques"),
            "id" to listOf("hanya sebagai referensi", "risiko"),
            "vi" to listOf("Chỉ để tham khảo", "rủi ro"),
        )
        for ((lang, dir) in locales) {
            val line = parseStrings(dir).getValue("disclaimer_line")
            for (part in required.getValue(lang)) {
                assertTrue("$lang disclaimer missing '$part': $line", line.contains(part, ignoreCase = true))
            }
        }
    }

    @Test
    fun noInAppBilling_anywhereInBuildOrCode() {
        val build = File(root, "app/build.gradle.kts").readText()
        assertFalse(build.contains("billing", ignoreCase = true))
        val listed = File(root, "app/src/main").walkTopDown().filter { it.isFile && it.extension in setOf("kt", "xml") }
            .count { it.readText().contains("billing", ignoreCase = true) || it.readText().contains("remove_ads", ignoreCase = true) }
        assertEquals(0, listed)
    }

    @Test
    fun packageAndVersion_areVcpNote103() {
        val build = File(root, "app/build.gradle.kts").readText()
        assertTrue(build.contains("namespace = \"com.jootaanim.vcpnote\""))
        assertTrue(build.contains("applicationId = \"com.jootaanim.vcpnote\""))
        assertTrue(build.contains("versionCode = 4\n"))
        assertTrue(build.contains("versionName = \"1.0.3\""))
        assertTrue(build.contains("ca-app-pub-4656291081553950~5304369239"))
        // 문서·README·앱 버전 라벨도 1.0.3
        for (f in listOf("docs/index.html", "docs/privacy-policy.html", "docs/contact.html")) {
            val text = File(root, f).readText()
            assertTrue("$f missing 1.0.3", text.contains("1.0.3"))
            assertFalse("$f still has 1.0.2", text.contains("1.0.2"))
        }
        val readme = File(root, "README.md").readText()
        assertTrue(readme.contains("버전 `1.0.3` (versionCode 4)"))
    }

    @Test
    fun appSubtitle_isNewTagline_inAllTenLocales() {
        assertEquals("미국 전설적 트레이더의 VCP 돌파 매매법", parseStrings("values-ko")["app_subtitle"])
        assertEquals("Legendary US Trader's VCP Breakout Method", enStrings["app_subtitle"])
        val oldKo = "8대 추세 조건 · VCP 수축 패턴 · 손익비 3R 계산·백테스트"
        for ((lang, dir) in locales) {
            val sub = parseStrings(dir).getValue("app_subtitle")
            assertTrue("$lang app_subtitle blank", sub.isNotBlank())
            assertFalse("$lang still has old subtitle", sub == oldKo)
            assertTrue("$lang subtitle should mention VCP: $sub", sub.contains("VCP"))
        }
    }

    @Test
    fun roundPickerStrings_inAllTenLocales() {
        val keys = listOf(
            "bt_round_picker_title", "bt_round_picker_sub", "bt_round_option_fmt",
            "bt_round_latest_badge", "bt_round_empty", "bt_round_prev", "bt_round_next", "bt_round_dialog_close",
            "bt_round_retention_note",
        )
        for ((lang, dir) in locales) {
            val map = parseStrings(dir)
            for (k in keys) {
                val v = map[k]
                assertTrue("$lang/$k missing", v != null)
                assertTrue("$lang/$k blank", v!!.isNotBlank())
            }
            val option = map.getValue("bt_round_option_fmt")
            assertTrue("$lang option missing %1\$d: $option", option.contains("%1\$d"))
            assertTrue("$lang option missing %2\$s: $option", option.contains("%2\$s"))
            assertTrue("$lang option missing %3\$d: $option", option.contains("%3\$d"))
            val sub = map.getValue("bt_round_picker_sub")
            assertTrue("$lang sub missing %1\$d: $sub", sub.contains("%1\$d"))
        }
        val ko = parseStrings("values-ko")
        assertEquals("회차 선택", ko["bt_round_picker_title"])
        assertEquals("%1\$d회차 · %2\$s · 종목 %3\$d개", ko["bt_round_option_fmt"])
        assertEquals("최신", ko["bt_round_latest_badge"])
        assertEquals(
            "최근 15회차까지 보관되며, 초과 시 가장 오래된 회차부터 자동 삭제돼요.",
            ko["bt_round_retention_note"],
        )
    }

    @Test
    fun pickCountStrings_inAllTenLocales() {
        val keys = listOf("pick_count_label", "count_all", "pick_count_summary")
        for ((lang, dir) in locales) {
            val map = parseStrings(dir)
            for (k in keys) {
                val v = map[k]
                assertTrue("$lang/$k missing", v != null)
                assertTrue("$lang/$k blank", v!!.isNotBlank())
            }
            val summary = map.getValue("pick_count_summary")
            assertTrue("$lang summary missing %1\$d: $summary", summary.contains("%1\$d"))
            assertTrue("$lang summary missing %2\$d: $summary", summary.contains("%2\$d"))
        }
        assertEquals("표시 개수", parseStrings("values-ko")["pick_count_label"])
        assertEquals("전체", parseStrings("values-ko")["count_all"])
        assertEquals("총 %1\$d개 충족 · 상위 %2\$d개 표시", parseStrings("values-ko")["pick_count_summary"])
    }
}
