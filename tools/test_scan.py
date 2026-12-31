#!/usr/bin/env python3
"""VCP돌파 투자노트 스캐너 — 8대 조건·VCP 분석과 누적 히스토리(history)·일별 추적(track) 단위 테스트.

실행: python3 -m unittest tools/test_scan.py   (저장소 루트에서)
"""
from __future__ import annotations

import datetime as dt
import importlib.util
import json
import tempfile
import types
import unittest
from pathlib import Path
from unittest import mock

ROOT = Path(__file__).resolve().parent.parent
_spec = importlib.util.spec_from_file_location("vcp_scan", ROOT / "tools" / "scan.py")
scan = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(scan)


def business_days_ending(last_date: str, n: int):
    out = []
    d = dt.date.fromisoformat(last_date)
    while len(out) < n:
        if d.weekday() < 5:
            out.append(d)
        d -= dt.timedelta(days=1)
    out.reverse()
    return out


def vcp_bars(n=260):
    """완만한 상승 → 3단 수축(18.5% → 9.3% → 4.9%) → 거래량 마름 → 피봇 직전(109.8) 합성 일봉."""
    bars = []

    def add(c):
        bars.append({"date": "", "open": c * 0.999, "high": c * 1.002, "low": c * 0.998, "close": c,
                     "volume": 400.0 if len(bars) >= n - 5 else 1000.0})

    def ramp(fr, to, k):
        for i in range(1, k + 1):
            add(fr + (to - fr) * i / k)

    add(55.0)
    ramp(55.0, 70.0, 100)
    ramp(70.0, 130.0, 95)
    ramp(130.0, 106.0, 22)
    ramp(106.0, 118.0, 6)
    ramp(118.0, 107.0, 12)
    ramp(107.0, 112.0, 5)
    ramp(112.0, 106.5, 8)
    ramp(106.5, 111.4, 11)
    bars = bars[:n]
    days = business_days_ending("2026-12-31", len(bars))
    for b, d in zip(bars, days):
        b["date"] = d.isoformat()
    return {"symbol": "TEST.KS", "name": "테스트종목", "currency": "KRW", "gmtoffset": 32400,
            "session": "closed", "localToday": "2026-12-31", "bars": bars}


def mkpick(ticker, price=100.0, pivot=105.0, stop=97.0, target=129.0, **kw):
    p = {"ticker": ticker, "name": "종목" + ticker, "price": price, "pivot": pivot, "changePct": 1.0,
         "volRatio": 0.55, "match": "PERFECT", "conditions": 8, "contractions": [10.0, 6.0, 4.0],
         "rsScore": 20.0, "stopPrice": stop, "targetPrice": target, "reason": "사유"}
    p.update(kw)
    return p


def fake_analysis(rs=10.0, passed=8, match="PERFECT", close=100.0, pivot=105.0, stop=100.0):
    """스캐너 scan_market 테스트용 — 8/8 조건·VCP 충족 분석 결과 1개."""
    return {
        "qualifies": True, "match": match, "close": close, "changePct": 1.0,
        "ma50": 90.0, "ma150": 85.0, "ma200": 80.0, "high52": 110.0, "low52": 60.0,
        "r6m": 10.0, "r12m": 20.0, "rsScore": rs,
        "conditions": [True] * 8, "passed": passed,
        "contractions": [10.0, 6.0, 4.0], "pivot": pivot, "lastLow": stop,
        "dryUp": 0.55, "contracting": True, "vcpOk": True, "nearPivot": True,
        "stop": stop, "target": pivot + 3.0 * (pivot - stop), "lastDate": "2026-12-31",
    }


def scan_args():
    return types.SimpleNamespace(workers=1, delay=0.0, lag_retry_delay=0.0, timeout=1.0, retries=0)


class AnalyzeTest(unittest.TestCase):

    def test_synthetic_vcp_passes_all_eight_conditions(self):
        a = scan.analyze(vcp_bars())
        self.assertTrue(a["qualifies"])
        self.assertEqual(a["passed"], 8)
        self.assertTrue(all(a["conditions"]))
        self.assertEqual(len(a["contractions"]), 3)
        c = a["contractions"]
        self.assertGreater(c[0], c[1])
        self.assertGreater(c[1], c[2])
        self.assertLessEqual(c[2], scan.MAX_FINAL_DEPTH)
        self.assertTrue(a["vcpOk"])
        self.assertTrue(a["nearPivot"])
        self.assertEqual(a["match"], "PERFECT")
        self.assertIsNotNone(a["pivot"])
        self.assertLess(a["stop"], a["pivot"])
        self.assertLessEqual((a["pivot"] - a["stop"]) / a["pivot"], 0.075 + 1e-9)
        self.assertAlmostEqual(a["target"], a["pivot"] + 3.0 * (a["pivot"] - a["stop"]), places=6)
        self.assertLessEqual(a["dryUp"], scan.MAX_DRY_UP)

    def test_downtrend_fails(self):
        bars = vcp_bars()
        for i, b in enumerate(bars["bars"]):
            c = 200.0 - 0.4 * i
            b.update({"open": c, "high": c * 1.01, "low": c * 0.99, "close": c, "volume": 1000.0})
        a = scan.analyze(bars)
        self.assertLessEqual(a["passed"], 2)
        self.assertFalse(a["qualifies"])
        self.assertFalse(a["conditions"][0])

    def test_too_few_bars_unavailable(self):
        bars = vcp_bars()
        bars["bars"] = bars["bars"][-100:]
        with self.assertRaises(scan.Unavailable):
            scan.analyze(bars)

    def test_to_pick_fields_and_reason(self):
        a = scan.analyze(vcp_bars())
        p = scan.to_pick("KR", "123456", "테스트", a)
        for key in ("ticker", "name", "price", "pivot", "stopPrice", "targetPrice", "volRatio",
                    "match", "conditions", "contractions", "rsScore", "reason"):
            self.assertIn(key, p)
        self.assertEqual(p["conditions"], 8)
        self.assertEqual(p["match"], "PERFECT")
        self.assertLess(p["stopPrice"], p["pivot"])
        self.assertGreater(p["targetPrice"], p["pivot"])
        self.assertEqual(len(p["contractions"]), 3)
        self.assertIn("8/8 추세 조건", p["reason"])
        self.assertIn("VCP 완벽 충족", p["reason"])
        # 반올림 후 stop >= pivot 이면 종목을 뺀다
        bad = dict(a)
        bad["pivot"] = 100.0
        bad["stop"] = 100.0
        with self.assertRaises(scan.Unavailable):
            scan.to_pick("KR", "123456", "테스트", bad)

    def test_decode_chart_drops_in_session_today_bar(self):
        bars = vcp_bars()
        payload = {
            "chart": {"result": [{
                "meta": {"symbol": "TEST.KS", "instrumentType": "EQUITY", "currency": "KRW", "gmtoffset": 32400,
                         "longName": "테스트", "currentTradingPeriod": {"regular": {"start": 1, "end": 2}}},
                "timestamp": [0] * len(bars["bars"]),
                "indicators": {"quote": [{
                    "open": [b["open"] for b in bars["bars"]],
                    "high": [b["high"] for b in bars["bars"]],
                    "low": [b["low"] for b in bars["bars"]],
                    "close": [b["close"] for b in bars["bars"]],
                    "volume": [b["volume"] for b in bars["bars"]],
                }]},
            }], "error": None},
        }
        # timestamps 0 → 1970 날짜. 세션 open 상태에서 마지막 봉 날짜 == localToday 이면 한 봉 제외
        ts0 = int(dt.datetime(2026, 3, 1, tzinfo=dt.timezone.utc).timestamp())
        payload["chart"]["result"][0]["timestamp"] = [ts0 + i * 86400 for i in range(len(bars["bars"]))]
        now = dt.datetime(2026, 3, 1, tzinfo=dt.timezone.utc) + dt.timedelta(days=len(bars["bars"]) - 1)
        regular = payload["chart"]["result"][0]["meta"]["currentTradingPeriod"]["regular"]
        regular["start"] = int(now.timestamp()) - 100
        regular["end"] = int(now.timestamp()) + 1000
        ch = scan.decode_chart(payload, now)
        self.assertEqual(ch["session"], "open")
        self.assertLess(len(ch["bars"]), len(bars["bars"]))


class HistoryTest(unittest.TestCase):

    def test_upsert_history_round_and_compact_pick(self):
        history = []
        entry = {"asOfDate": "2026-12-31", "asOfBasis": "today_close", "note": "memo", "candidatesCount": 50,
                 "qualifiedCount": 2, "updatedAt": "2026-12-31T16:05:00+09:00",
                 "picks": [mkpick("005930"), mkpick("000660", match="NEAR", conditions=7)]}
        self.assertTrue(scan.upsert_scan_history(history, "KR", entry))
        self.assertEqual(len(history), 1)
        h = history[0]
        self.assertEqual(h["id"], "scan-KR-2026-12-31")
        self.assertEqual(h["picks"][0]["pivot"], 105.0)
        self.assertEqual(h["picks"][0]["conditions"], 8)
        self.assertEqual(h["picks"][0]["contractions"], [10.0, 6.0, 4.0])
        # 같은 (시장, 기준일) 다시 반영하면 새 회차를 만들지 않고 갱신
        entry["note"] = "updated"
        self.assertTrue(scan.upsert_scan_history(history, "KR", entry))
        self.assertEqual(len(history), 1)
        self.assertEqual(history[0]["note"], "updated")

    def test_compact_pick_rejects_bad_levels(self):
        self.assertIsNone(scan.compact_history_pick(mkpick("X", stop=105.0, pivot=105.0)))
        self.assertIsNone(scan.compact_history_pick(mkpick("X", target=100.0, pivot=105.0)))
        ok = scan.compact_history_pick(mkpick("X", price=100.0, pivot=105.0, stop=97.0, target=129.0))
        self.assertIsNotNone(ok)
        self.assertEqual(ok["pivot"], 105.0)

    def test_normalize_history_and_round_numbers(self):
        raw = [
            {"id": "scan-KR-2026-12-31", "market": "KR", "asOfDate": "2026-12-31", "source": "scan",
             "picks": [mkpick("005930")], "track": [{"date": "2027-01-02", "close": [101.0], "high": [102.0], "low": [99.0]}]},
            {"id": "bad", "market": "XX", "asOfDate": "nope"},
        ]
        hist = scan.normalize_history(raw)
        self.assertEqual(len(hist), 1)
        self.assertEqual(len(hist[0]["track"]), 1)
        hist2 = scan.sort_history(hist + [
            {"id": "scan-KR-2026-12-30", "market": "KR", "asOfDate": "2026-12-30", "source": "scan",
             "updatedAt": "", "note": "", "picks": [mkpick("000660")], "track": []},
        ])
        rounds = sorted(h["round"] for h in hist2 if h["market"] == "KR")
        self.assertEqual(rounds, [1, 2])

    def test_build_track_requires_all_codes(self):
        picks = [{"ticker": "A"}, {"ticker": "B"}]
        charts = {
            "A": {"bars": [{"date": "2027-01-02", "close": 10.0, "high": 11.0, "low": 9.0}]},
            "B": {"bars": [{"date": "2027-01-02", "close": 20.0, "high": 21.0, "low": 19.0}]},
        }
        tr = scan.build_track(picks, "2026-12-31", charts, "KR", [])
        self.assertEqual(len(tr), 1)
        self.assertEqual(tr[0]["close"], [10.0, 20.0])
        charts["B"] = {"bars": []}
        tr2 = scan.build_track(picks, "2026-12-31", charts, "KR", tr)
        # 이전 track 은 보존
        self.assertEqual(len(tr2), 1)


class StoredPicksLimitTest(unittest.TestCase):

    def _run_scan(self, n):
        candidates = [{"code": f"{100000 + i}", "name": f"종목{i}"} for i in range(n)]

        def fake_fetch(market, code, args, idx, now):
            i = int(code) - 100000
            chart = {"name": f"종목{i}", "session": "closed", "localToday": "2026-12-31"}
            return ("ok", chart, fake_analysis(rs=float(i)))

        with mock.patch.object(scan, "fetch_symbol", side_effect=fake_fetch):
            return scan.scan_market("KR", candidates, scan_args(),
                                    dt.datetime(2026, 12, 31, 16, 0, tzinfo=scan.KST))

    def test_scan_market_stores_up_to_30_sorted_by_priority(self):
        self.assertEqual(scan.MAX_STORED_PICKS, 30)
        res = self._run_scan(35)
        self.assertTrue(res["ok"])
        entry = res["entry"]
        self.assertEqual(entry["qualifiedCount"], 35)
        self.assertEqual(len(entry["picks"]), 30)
        # 우선순위(_tie) 내림차순 — 가장 높은 rsScore(34)부터 30개(5까지) 저장
        self.assertEqual(entry["picks"][0]["ticker"], "100034")
        self.assertEqual(entry["picks"][-1]["ticker"], "100005")
        rs = [p["rsScore"] for p in entry["picks"]]
        self.assertEqual(rs, sorted(rs, reverse=True))
        self.assertIn("충족 35종목 중 상위 30종목", entry["note"])
        self.assertNotIn("상위 3종목", entry["note"])
        # history 에도 같은 top 30개가 그대로 들어간다
        history = []
        self.assertTrue(scan.upsert_scan_history(history, "KR", entry))
        self.assertEqual(len(history[0]["picks"]), 30)
        self.assertEqual(history[0]["picks"][0]["ticker"], "100034")

    def test_scan_market_keeps_all_when_4_or_fewer_qualified(self):
        for n in (1, 2, 4):
            res = self._run_scan(n)
            entry = res["entry"]
            self.assertEqual(entry["qualifiedCount"], n)
            self.assertEqual(len(entry["picks"]), n)
            self.assertEqual([p["ticker"] for p in entry["picks"]],
                             [f"{100000 + i}" for i in range(n - 1, -1, -1)])
            if n < 3:
                self.assertIn(f"충족 {n}종목뿐 — 억지로 채우지 않음", entry["note"])
            else:
                self.assertIn(f"충족 {n}종목", entry["note"])
                self.assertNotIn("상위", entry["note"])

    def test_note_reflects_qualified_and_stored_counts(self):
        n0 = scan.build_scan_note(50, 48, 0, 0, 0, 0, "prev_close")
        self.assertIn("충족 종목 없음", n0)
        self.assertIn("직전 확정 종가 기준", n0)
        n4 = scan.build_scan_note(50, 48, 4, 4, 0, 0, "today_close")
        self.assertIn("충족 4종목", n4)
        self.assertNotIn("상위", n4)
        self.assertIn("당일 종가 반영", n4)
        n35 = scan.build_scan_note(50, 48, 35, 30, 1, 2, "today_close")
        self.assertIn("충족 35종목 중 상위 30종목", n35)
        self.assertIn("최신 거래일 이전 종목 1개 제외", n35)
        self.assertIn("조회 불가 2개", n35)


if __name__ == "__main__":
    unittest.main()
