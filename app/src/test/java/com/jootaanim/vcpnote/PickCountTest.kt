package com.jootaanim.vcpnote

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 종목 탭 표시 개수(3 / 5 / 10 / 전체, 기본 5) 로직·저장 단위 테스트. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PickCountTest {

    private val ctx: Context get() = ApplicationProvider.getApplicationContext()

    private fun picks(n: Int): List<StockPick> = (1..n).map { i ->
        StockPick(
            code = "C%05d".format(i),
            name = "종목$i",
            entry = 100.0,
            stop = 95.0,
            target = 115.0,
            changePct = 0.0,
            volRatio = 0.5,
            match = MatchLevel.NEAR,
        )
    }

    @Test
    fun default_isFive_andChipOrderIs3_5_10_all() {
        assertEquals(PickCount.FIVE, PickCount.DEFAULT)
        assertEquals(5, PickCount.FIVE.limit)
        assertEquals(listOf("3", "5", "10", "all"), PickCount.entries.map { it.key })
        assertEquals(listOf(3, 5, 10, null), PickCount.entries.map { it.limit })
    }

    @Test
    fun fromKey_parsesAllAndRejectsUnknown() {
        for (c in PickCount.entries) assertEquals(c, PickCount.fromKey(c.key))
        assertNull(PickCount.fromKey(null))
        assertNull(PickCount.fromKey(""))
        assertNull(PickCount.fromKey("20"))
    }

    @Test
    fun picksForDisplay_capsAtLimit_andNeverPads() {
        for (n in 0..12) {
            val list = picks(n)
            for (c in PickCount.entries) {
                val shown = picksForDisplay(list, c)
                val expected = if (c.limit == null) n else minOf(n, c.limit)
                assertEquals("n=$n count=${c.key}", expected, shown.size)
                // 순서 유지 — 상위부터 자른다
                assertEquals(list.take(expected).map { it.code }, shown.map { it.code })
            }
        }
        // 0~4개 충족이면 선택 개수와 무관하게 충족한 개수만큼만(억지로 채우지 않음)
        for (n in 0..4) {
            assertEquals(n, picksForDisplay(picks(n), PickCount.FIVE).size)
            assertEquals(n, picksForDisplay(picks(n), PickCount.TEN).size)
            assertEquals(n, picksForDisplay(picks(n), PickCount.ALL).size)
        }
    }

    @Test
    fun store_defaultsToFive_persistsAcrossInstances_andIgnoresUnknownValue() {
        ctx.getSharedPreferences(VcpStore.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
        assertEquals(PickCount.FIVE, VcpStore(ctx).pickCount())

        for (c in listOf(PickCount.THREE, PickCount.TEN, PickCount.ALL, PickCount.FIVE)) {
            VcpStore(ctx).setPickCount(c)
            // 새 저장소 인스턴스(앱 재시작과 같음)에서도 같은 값이 유지된다
            assertEquals(c, VcpStore(ctx).pickCount())
        }

        ctx.getSharedPreferences(VcpStore.PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(VcpStore.KEY_PICK_COUNT, "bogus").commit()
        assertEquals(PickCount.FIVE, VcpStore(ctx).pickCount())
        assertTrue(PickCount.ALL.limit == null)
    }
}
