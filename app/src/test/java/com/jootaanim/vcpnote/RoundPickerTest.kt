package com.jootaanim.vcpnote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.2 백테스트 회차 선택기 — 회차 정렬 규칙(최신순) 순수 JUnit 테스트.
 * 진입·시장 전환 시 기본 선택은 항상 이 목록의 첫 번째(가장 최근 생성 회차)다.
 */
class RoundPickerTest {

    private fun snap(id: String, round: Int, date: String) = BacktestSnapshot(
        id = id,
        market = Market.KR,
        round = round,
        recDate = date,
        recNoteRes = R.string.rec_note_close,
        holidayNoteRes = null,
        stocks = emptyList(),
        days = emptyList(),
    )

    @Test
    fun newestFirst_latestRoundComesFirst() {
        val snapshots = listOf(
            snap("scan-KR-2026-12-29", 1, "2026-12-29"),
            snap("scan-KR-2026-12-30", 2, "2026-12-30"),
            snap("scan-KR-2026-12-31", 3, "2026-12-31"),
        )
        val ordered = snapshotsNewestFirst(snapshots)
        assertEquals(
            listOf("scan-KR-2026-12-31", "scan-KR-2026-12-30", "scan-KR-2026-12-29"),
            ordered.map { it.id },
        )
        // 기본 선택 = 첫 번째 = 가장 최근 생성 회차
        assertEquals(3, ordered.first().round)
        assertEquals("2026-12-31", ordered.first().recDate)
        // 원본 목록은 그대로 (오래된 회차 → 최신 회차 순서 유지)
        assertEquals(listOf(1, 2, 3), snapshots.map { it.round })
    }

    @Test
    fun newestFirst_sameDate_higherRoundFirst_andLaterDateWinsOverRoundNumber() {
        val sameDate = listOf(
            snap("a", 1, "2026-12-31"),
            snap("b", 2, "2026-12-31"),
            snap("c", 3, "2026-12-31"),
        )
        assertEquals(listOf("c", "b", "a"), snapshotsNewestFirst(sameDate).map { it.id })

        // 회차 번호가 뒤섞여 있어도 기준일(asOfDate)이 더 늦은 회차가 최신이다
        val mixed = listOf(
            snap("older", 5, "2026-12-29"),
            snap("newest", 4, "2026-12-31"),
            snap("middle", 9, "2026-12-30"),
        )
        assertEquals(listOf("newest", "middle", "older"), snapshotsNewestFirst(mixed).map { it.id })
    }

    @Test
    fun newestFirst_twentyRounds_firstIsLastRound_lastIsFirstRound() {
        val many = (1..20).map { i -> snap("r$i", i, "2026-12-%02d".format(i)) }
        val ordered = snapshotsNewestFirst(many)
        assertEquals(20, ordered.size)
        assertEquals(20, ordered.first().round)
        assertEquals(1, ordered.last().round)
        assertTrue(ordered.zipWithNext().all { (a, b) -> a.round > b.round })
    }

    @Test
    fun newestFirst_singleRound_returnsItself() {
        val one = listOf(snap("seed-KR-2026-12-30", 1, "2026-12-30"))
        assertEquals(listOf("seed-KR-2026-12-30"), snapshotsNewestFirst(one).map { it.id })
    }
}
