#!/usr/bin/env python3
"""VCP돌파 투자노트 — 매일 자동 종목 스캐너.

Yahoo Finance chart v8 API(일봉 1년)로 10개 시장의 후보 종목을 받아
8대 추세 조건(50·150·200일선 정배열, 52주 고저 위치, 상대강도)과
VCP(변동성 축소 패턴)로 걸러 `docs/picks.json`에 저장한다.

- 데이터 진실성: 응답 원문 시계열에서 직접 계산한다. 지어낸 숫자·결측 대체값 없음.
- `instrumentType == "EQUITY"`만 사용(ETF·펀드·상폐·NaN 제외).
- 아직 장이 열려 있는 시장은 오늘의 미완성 일봉을 제외하고 직전 확정 종가를 사용한다.
- 장마감 뒤 Yahoo 일봉에 당일 종가가 반영돼 있으면 오늘 날짜를 기준일(asOfDate)로 삼아
  당일 종가로 종목을 선정한다(시장별 거래소 현지 날짜 기준).
- 시장마다 기준일이 다를 수 있다(한국 16:00 KST 실행 → KR·JP는 당일 종가, 아직 장중/개장 전인
  US·EU는 직전 확정 종가). 각 시장에 `asOfDate`·`asOfBasis`(today_close|prev_close)·`session`
  (closed|open|pre)을 기록해 어느 날짜의 종가인지 명확히 남긴다.
- 8대 추세 조건:
    1) 주가 > 150일선 & 200일선
    2) 150일선 > 200일선
    3) 200일선 최소 1개월(20거래일) 이상 상승
    4) 50일선 > 150일선 & 200일선
    5) 주가 > 50일선
    6) 52주 저가 대비 +30% 이상
    7) 52주 고가 대비 −25% 이내
    8) 상대강도 — 최근 6개월·12개월 수익률이 모두 양수
- VCP: 최근 65거래일 지그재그 스윙에서 최근 2~3개 수축 파동의 고점→저점 폭이 갈수록 좁아지고
  (최종 수축 ≤ 12%), 거래량 수축비(최근 5일 평균 ÷ 직전 50일 평균) ≤ 0.85, 종가가 피봇 −10%~+3% 안.
- 손절가는 마지막 수축 저점(최대 −7.5% 로 제한), 목표가는 피봇 + 3R.
- 조건을 충족하는 종목은 우선순위(_tie) 순으로 최대 MAX_STORED_PICKS(30)개까지 저장한다.
  충족 종목이 3개 미만이면 억지로 채우지 않고 실제 개수 + 사유(note)만 저장하며,
  앱의 종목 탭은 저장분 중 상위 5개를 기본 표시하고 3/5/10/전체로 개수를 고를 수 있다.
- 한 시장이 실패해도 나머지 시장은 갱신하고, 실패한 시장은 기존 picks.json의
  이전 정상 데이터를 유지(stale: true, lastError 기록)한다.

history: 회차별 추천(picks)과 기준일 다음 거래일부터의 일별 종가·고가·저가(track)를 누적한다.
"""
from __future__ import annotations

import argparse
import concurrent.futures
import datetime as dt
import json
import math
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

USER_AGENT = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/120.0 Safari/537.36"
)
MARKET_ORDER = ["KR", "JP", "US", "TW", "BR", "DE", "FR", "ES", "ID", "VN"]
KST = dt.timezone(dt.timedelta(hours=9))

# Yahoo Finance 심볼 접미사 (한국은 KOSPI .KS → KOSDAQ .KQ 순으로 시도)
SUFFIXES = {
    "KR": [".KS", ".KQ"],
    "JP": [".T"],
    "US": [""],
    "TW": [".TW"],
    "BR": [".SA"],
    "DE": [".DE"],
    "FR": [".PA"],
    "ES": [".MC"],
    "ID": [".JK"],
    "VN": [".VN"],
}

# 시장별 표시 소수 자릿수 (앱 AppData 의 decimals 와 동일)
DECIMALS = {"KR": 0, "JP": 1, "US": 2, "TW": 2, "BR": 2, "DE": 2, "FR": 2, "ES": 2, "ID": 0, "VN": 0}

MIN_BARS = 220         # 200일선 + 20거래일 전 200일선 계산에 필요
YEAR_BARS = 252        # 52주 고가·저가 구간(거래일)
BASE_WINDOW = 65       # 수축 파동 탐색 구간(최근 거래일)
ZIGZAG_PCT = 3.0       # 지그재그 스윙 확인 최소 반전 폭(%)
MIN_WAVE_DEPTH = 3.0   # 수축 파동 최소 깊이(%)
MAX_FINAL_DEPTH = 12.0 # 마지막 수축 최대 깊이(%)
MAX_DRY_UP = 0.85      # 거래량 수축비 상한(5일 평균 ÷ 50일 평균)
NEAR_PIVOT_LOW = 0.90  # 피봇 대비 허용 진입 거리(아래)
NEAR_PIVOT_HIGH = 1.03 # 피봇 대비 허용 진입 거리(위)
MAX_STOP_PCT = 7.5     # 손절가 최대 폭(%)
TARGET_R = 3.0         # 목표가 R 배수
CONDITION_COUNT = 8
MAX_STORED_PICKS = 30  # 시장별로 저장하는 최대 추천 종목 수 (앱에서 3/5/10/전체 표시 개수 선택)

# 누적 히스토리(history): 새 추천이 나와도 이전 회차를 지우지 않고 계속 백테스팅한다.
HISTORY_MAX_ROUNDS_PER_MARKET = 15   # 시장별로 보존하는 최근 회차 수(오래된 것부터 정리)
HISTORY_MAX_TRACK_DAYS = 60          # 회차별 일별 종가 추적 최대 거래일(도달하면 동결)


class FetchError(Exception):
    """네트워크·API 오류(재시도 후에도 실패)."""


class Unavailable(Exception):
    """종목을 쓸 수 없음(404·비주식·상장폐지·데이터 부족). 시장 실패로 세지 않는다."""


def http_get_json(url: str, timeout: float, retries: int, sleep=time.sleep) -> dict:
    last = None
    for attempt in range(retries + 1):
        req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT, "Accept": "application/json"})
        try:
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                if resp.status != 200:
                    raise urllib.error.HTTPError(url, resp.status, "HTTP", resp.headers, None)
                return json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as e:
            if e.code == 404:
                raise Unavailable("HTTP 404")
            last = f"HTTP {e.code}"
            # 429/5xx는 잠시 쉬었다 다시 시도
            if e.code in (429, 500, 502, 503, 504) and attempt < retries:
                sleep(min(20.0, 2.0 * (2 ** attempt)))
                continue
            raise FetchError(last)
        except (urllib.error.URLError, TimeoutError, OSError, json.JSONDecodeError, ValueError) as e:
            last = f"{type(e).__name__}: {e}"
            if attempt < retries:
                sleep(min(20.0, 2.0 * (2 ** attempt)))
                continue
            raise FetchError(last)
    raise FetchError(last or "unknown error")


def decode_chart(payload: dict, now: dt.datetime) -> dict:
    """Yahoo chart 응답에서 일봉 시계열을 꺼내고, 아직 진행 중인 당일 봉을 제외한다."""
    chart = payload.get("chart") or {}
    if chart.get("error"):
        raise Unavailable(f"chart.error: {chart['error']}")
    results = chart.get("result")
    if not results:
        raise Unavailable("empty chart.result")
    res = results[0]
    meta = res.get("meta") or {}
    if meta.get("instrumentType") != "EQUITY":
        raise Unavailable(f"instrumentType={meta.get('instrumentType')}")
    currency = meta.get("currency") or ""
    gmtoffset = int(meta.get("gmtoffset") or 0)
    timestamps = res.get("timestamp") or []
    quote = ((res.get("indicators") or {}).get("quote") or [{}])[0]
    closes = quote.get("close") or []
    opens = quote.get("open") or []
    highs = quote.get("high") or []
    lows = quote.get("low") or []
    volumes = quote.get("volume") or []

    bars = []
    n = min(len(timestamps), len(closes), len(opens), len(highs), len(lows))
    for i in range(n):
        c = closes[i]
        o = opens[i]
        h = highs[i]
        lo = lows[i]
        v = volumes[i] if i < len(volumes) else None
        if c is None or o is None or h is None or lo is None:
            continue
        try:
            c, o, h, lo = float(c), float(o), float(h), float(lo)
        except (TypeError, ValueError):
            continue
        if any(x != x for x in (c, o, h, lo)):  # NaN
            continue
        if c <= 0 or o <= 0 or h <= 0 or lo <= 0:
            continue
        local_dt = dt.datetime.fromtimestamp(int(timestamps[i]) + gmtoffset, tz=dt.timezone.utc)
        bars.append({
            "date": local_dt.date().isoformat(),
            "open": o, "high": h, "low": lo, "close": c,
            "volume": float(v) if isinstance(v, (int, float)) and v and v > 0 else None,
        })
    if not bars:
        raise Unavailable("no valid daily bars")

    # 아직 정규장이 열려 있으면(= 지금이 거래소 현지 정규장 시간 안) 오늘 봉은 미완성 → 제외
    now_sec = now.timestamp()
    regular = ((meta.get("currentTradingPeriod") or {}).get("regular") or {})
    start = int(regular.get("start") or 0)
    end = int(regular.get("end") or 0)
    now_local_date = dt.datetime.fromtimestamp(now_sec + gmtoffset, tz=dt.timezone.utc).date().isoformat()
    in_session = start > 0 and end > start and start <= now_sec < end
    # 거래소 현지 기준 세션 상태: open(정규장 진행 중) / pre(개장 전) / closed(마감 후)
    if in_session:
        session = "open"
    elif start > 0 and now_sec < start:
        session = "pre"
    else:
        session = "closed"
    # 정규장 진행 중이거나 개장 전이면 오늘 날짜 봉은 아직 확정 종가가 아니다 → 제외
    if session in ("open", "pre") and bars[-1]["date"] == now_local_date:
        bars = bars[:-1]
    if len(bars) < MIN_BARS:
        raise Unavailable(f"insufficient history: {len(bars)} bars")

    return {
        "symbol": meta.get("symbol") or "",
        "name": (meta.get("longName") or meta.get("shortName") or "").strip(),
        "currency": currency,
        "gmtoffset": gmtoffset,
        "session": session,
        "localToday": now_local_date,
        "bars": bars,
    }


def sma(values, end_idx, window):
    """end_idx 포함 직전 window개 종가 단순평균."""
    if end_idx - window + 1 < 0:
        return None
    return sum(values[end_idx - window + 1: end_idx + 1]) / window


def swing_legs(highs, lows):
    """지그재그로 최근 BASE_WINDOW개 봉의 스윙 고점→저점 파동을 찾는다.

    반환: [(고점, 저점), ...] 오래된 파동 → 최근 파동. 반전 폭 ZIGZAG_PCT% 이상.
    앱 VcpRules.swingLegs 와 같은 알고리즘이다.
    """
    n = len(highs)
    if n < 2:
        return []
    start = max(0, n - BASE_WINDOW)
    th = ZIGZAG_PCT / 100.0
    direction = 0
    peak = highs[start]
    trough = lows[start]
    pivots = []  # (1=peak / -1=trough, value)
    for i in range(start, n):
        h = highs[i]
        l = lows[i]
        if direction == 0:
            if h > peak:
                peak = h
            if l < trough:
                trough = l
            if peak > 0 and (peak - l) / peak >= th:
                pivots.append((1, peak))
                direction = -1
                trough = l
            elif trough > 0 and (h - trough) / trough >= th:
                pivots.append((-1, trough))
                direction = 1
                peak = h
            continue
        if direction == 1:
            if h > peak:
                peak = h
            if peak > 0 and (peak - l) / peak >= th:
                pivots.append((1, peak))
                direction = -1
                trough = l
        else:
            if l < trough:
                trough = l
            if trough > 0 and (h - trough) / trough >= th:
                pivots.append((-1, trough))
                direction = 1
                peak = h
    if direction == 1:
        pivots.append((1, peak))
    elif direction == -1:
        pivots.append((-1, trough))

    legs = []
    last_peak = None
    for kind, v in pivots:
        if kind == 1:
            last_peak = v
        elif last_peak is not None:
            depth = (last_peak - v) / last_peak * 100.0
            if depth >= MIN_WAVE_DEPTH:
                legs.append((last_peak, v))
            last_peak = None
    return legs


def analyze(chart: dict) -> dict:
    """확정 일봉 시계열로 8대 추세 조건과 VCP 를 계산한다."""
    bars = chart["bars"]
    n = len(bars)
    if n < MIN_BARS:
        raise Unavailable("insufficient bars")
    highs = [b["high"] for b in bars]
    lows = [b["low"] for b in bars]
    closes = [b["close"] for b in bars]
    volumes = [b["volume"] for b in bars]
    t = n - 1
    last = bars[t]
    close = last["close"]
    prev_close = closes[t - 1]
    change_pct = (close - prev_close) / prev_close * 100.0

    ma50 = sma(closes, t, 50)
    ma150 = sma(closes, t, 150)
    ma200 = sma(closes, t, 200)
    ma200_prev = sma(closes, t - 20, 200)
    if None in (ma50, ma150, ma200, ma200_prev):
        raise Unavailable("insufficient bars for MA")

    from52 = max(0, t - YEAR_BARS + 1)
    high52 = max(highs[from52:t + 1])
    low52 = min(lows[from52:t + 1])
    i6 = max(0, t - 126)
    i12 = max(0, t - 252)
    r6m = (close / closes[i6] - 1.0) * 100.0 if closes[i6] > 0 else 0.0
    r12m = (close / closes[i12] - 1.0) * 100.0 if closes[i12] > 0 else 0.0
    rs_score = 0.4 * r6m + 0.6 * r12m

    conditions = [
        close > ma150 and close > ma200,       # 1
        ma150 > ma200,                          # 2
        ma200 > ma200_prev,                     # 3
        ma50 > ma150 and ma50 > ma200,          # 4
        close > ma50,                           # 5
        close >= low52 * 1.30,                  # 6
        close >= high52 * 0.75,                 # 7
        r6m > 0 and r12m > 0,                   # 8
    ]
    passed = sum(1 for c in conditions if c)

    legs = swing_legs(highs, lows)
    last_legs = legs[-3:]
    contractions = [(pk - tr) / pk * 100.0 for pk, tr in last_legs]
    pivot = last_legs[-1][0] if last_legs else None
    last_low = last_legs[-1][1] if last_legs else None

    recent_vols = [v for v in volumes[max(0, t - 4):t + 1] if v and v > 0]
    base_vols = [v for v in volumes[max(0, t - 54):max(0, t - 4)] if v and v > 0]
    dry_up = None
    if recent_vols and base_vols:
        avg_base = sum(base_vols) / len(base_vols)
        if avg_base > 0:
            dry_up = (sum(recent_vols) / len(recent_vols)) / avg_base

    contracting = len(contractions) >= 2 and all(
        b < a * 0.95 for a, b in zip(contractions, contractions[1:])
    )
    final_tight = bool(contractions) and contractions[-1] <= MAX_FINAL_DEPTH
    volume_ok = dry_up is not None and dry_up <= MAX_DRY_UP
    vcp_ok = contracting and final_tight and volume_ok
    near_pivot = (
        pivot is not None and pivot * NEAR_PIVOT_LOW <= close <= pivot * NEAR_PIVOT_HIGH
    )

    stop = None
    if pivot is not None and last_low is not None and 0 < last_low < pivot:
        stop = max(last_low, pivot * (1.0 - MAX_STOP_PCT / 100.0))
    target = pivot + TARGET_R * (pivot - stop) if stop is not None else None

    qualifies = stop is not None and ((passed == CONDITION_COUNT) or (passed >= 7 and vcp_ok))
    match = "PERFECT" if (passed == CONDITION_COUNT and vcp_ok and near_pivot) else "NEAR"

    return {
        "qualifies": qualifies,
        "match": match,
        "close": close,
        "changePct": change_pct,
        "ma50": ma50, "ma150": ma150, "ma200": ma200,
        "high52": high52, "low52": low52,
        "r6m": r6m, "r12m": r12m, "rsScore": rs_score,
        "conditions": conditions, "passed": passed,
        "contractions": contractions,
        "pivot": pivot, "lastLow": last_low,
        "dryUp": dry_up,
        "contracting": contracting, "vcpOk": vcp_ok, "nearPivot": near_pivot,
        "stop": stop, "target": target,
        "lastDate": last["date"],
    }


def round_to(value: float, decimals: int) -> float:
    if value is None:
        return None
    q = round(value, decimals)
    return float(q)


def build_reason(a: dict) -> str:
    parts = []
    parts.append(f"{a['passed']}/{CONDITION_COUNT} 추세 조건")
    if a["contractions"]:
        parts.append("수축 " + "→".join(f"{d:.1f}%" for d in a["contractions"]))
    if a["dryUp"] is not None:
        parts.append(f"거래량 수축 {a['dryUp']:.2f}x")
    if a["pivot"] is not None:
        gap = (a["pivot"] / a["close"] - 1.0) * 100.0
        if gap >= 0:
            parts.append(f"피봇까지 +{gap:.1f}%")
        else:
            parts.append(f"피봇 돌파 +{-gap:.1f}%")
    if a["match"] == "PERFECT":
        parts.append("VCP 완벽 충족")
    else:
        issues = []
        if a["passed"] < CONDITION_COUNT:
            issues.append(f"추세 조건 {CONDITION_COUNT - a['passed']}개 미충족")
        if not a["contracting"]:
            issues.append("수축 파동이 갈수록 좁아지지 않음")
        if not a["contractions"] or a["contractions"][-1] > MAX_FINAL_DEPTH:
            issues.append("최종 수축이 12%보다 넓음")
        if a["dryUp"] is None or a["dryUp"] > MAX_DRY_UP:
            issues.append("거래량 마름 부족")
        if not a["nearPivot"]:
            issues.append("피봇에서 멀어짐")
        if not issues:
            issues.append("관찰 필요")
        parts.append(", ".join(issues))
    return " / ".join(parts)


def to_pick(market: str, code: str, name: str, a: dict) -> dict:
    dec = DECIMALS[market]
    price = round_to(a["close"], dec)
    pivot = round_to(a["pivot"], dec)
    stop = round_to(a["stop"], dec)
    if pivot is None or stop is None or pivot <= 0:
        raise Unavailable("invalid pivot/stop")
    if stop >= pivot:
        # 반올림 후에도 손절가가 피봇 이상이면 이 종목은 뺀다(지어낸 손절가 금지)
        raise Unavailable("invalid stop price")
    target = round_to(pivot + TARGET_R * (pivot - stop), dec)
    if target <= pivot:
        raise Unavailable("invalid target price")
    vol = round(a["dryUp"], 2) if a["dryUp"] is not None else None
    return {
        "ticker": code,
        "name": name,
        "price": price,
        "changePct": round(a["changePct"], 2),
        "pivot": pivot,
        "stopPrice": stop,
        "targetPrice": target,
        "volRatio": vol,
        "match": a["match"],
        "conditions": int(a["passed"]),
        "contractions": [round(d, 1) for d in a["contractions"]],
        "rsScore": round(a["rsScore"], 1),
        "reason": build_reason(a),
    }


def fetch_symbol(market: str, code: str, args, worker_idx: int, now: dt.datetime):
    """후보 1종목을 Yahoo chart API 에서 받아 분석한다. 반환: (status, payload)."""
    suffixes = SUFFIXES[market]
    last_unavail = None
    for si, suffix in enumerate(suffixes):
        symbol = code + suffix
        host = "query1" if (worker_idx + si) % 2 == 0 else "query2"
        url = (
            f"https://{host}.finance.yahoo.com/v8/finance/chart/"
            f"{urllib.parse.quote(symbol)}?interval=1d&range=1y"
        )
        try:
            payload = http_get_json(url, timeout=args.timeout, retries=args.retries)
            chart = decode_chart(payload, now)
            analysis = analyze(chart)
            return ("ok", chart, analysis)
        except Unavailable as e:
            last_unavail = str(e)
            continue  # KR(.KS 실패 → .KQ) 등 다음 후보 접미사 시도
        except FetchError as e:
            return ("fetch_error", str(e), None)
    return ("unavailable", last_unavail or "unavailable", None)


def load_previous(out_path: Path):
    if not out_path.is_file():
        return None
    try:
        data = json.loads(out_path.read_text(encoding="utf-8"))
        if isinstance(data, dict) and data.get("schemaVersion") == 1 and isinstance(data.get("markets"), dict):
            return data
    except Exception:
        return None
    return None


def is_valid_date_str(value) -> bool:
    if not isinstance(value, str) or len(value) != 10:
        return False
    try:
        dt.date.fromisoformat(value)
        return True
    except ValueError:
        return False


def _finite_number(value):
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        return None
    f = float(value)
    return f if math.isfinite(f) else None


def history_id(source: str, market: str, as_of: str) -> str:
    """회차 id — 내장 검증값은 r1-<시장>-<기준일>, 스캔은 scan-<시장>-<기준일>."""
    return ("r1-" if source == "builtin" else "scan-") + f"{market}-{as_of}"


def compact_history_pick(p) -> dict | None:
    """history에는 백테스팅에 필요한 필드만 담아 크기를 줄인다."""
    if not isinstance(p, dict):
        return None
    ticker = p.get("ticker")
    name = p.get("name")
    if not isinstance(ticker, str) or not ticker.strip() or not isinstance(name, str) or not name.strip():
        return None
    price = _finite_number(p.get("price"))
    pivot = _finite_number(p.get("pivot"))
    stop = _finite_number(p.get("stopPrice"))
    target = _finite_number(p.get("targetPrice"))
    if price is None or stop is None or target is None:
        return None
    if pivot is None:
        pivot = price
    if not (price > 0 and 0 < stop < pivot < target):
        return None
    out = {
        "ticker": ticker.strip(),
        "name": name.strip(),
        "price": price,
        "pivot": pivot,
        "stopPrice": stop,
        "targetPrice": target,
    }
    for key in ("changePct", "volRatio", "rsScore"):
        v = _finite_number(p.get(key))
        if v is not None:
            out[key] = v
    cond = p.get("conditions")
    if isinstance(cond, int) and not isinstance(cond, bool) and 0 <= cond <= CONDITION_COUNT:
        out["conditions"] = cond
    arr = p.get("contractions")
    if isinstance(arr, list):
        vals = []
        for v in arr[:5]:
            f = _finite_number(v)
            if f is not None and 0 < f <= 100:
                vals.append(f)
        if vals:
            out["contractions"] = vals
    match = p.get("match")
    out["match"] = "PERFECT" if isinstance(match, str) and match.upper() == "PERFECT" else "NEAR"
    return out


def normalize_track(raw, n_picks: int) -> list:
    """track: [{date, close:[..], high:[..], low:[..]}] — 날짜 오름차순, all-or-nothing."""
    out = []
    if not isinstance(raw, list):
        return out
    seen = set()
    for day in raw:
        if not isinstance(day, dict):
            continue
        date = day.get("date")
        if not is_valid_date_str(date) or date in seen:
            continue
        row = {"date": date}
        ok = True
        for key in ("close", "high", "low"):
            arr = day.get(key)
            if not isinstance(arr, list) or len(arr) != n_picks:
                ok = False
                break
            vals = []
            for v in arr:
                f = _finite_number(v)
                if f is None or f <= 0:
                    ok = False
                    break
                vals.append(f)
            if not ok:
                break
            row[key] = vals
        if not ok:
            continue
        seen.add(date)
        out.append(row)
    out.sort(key=lambda r: r["date"])
    return out


def normalize_history(raw) -> list:
    """기존 picks.json의 history를 검증·정규화한다. 깨진 항목은 조용히 버린다."""
    out = []
    if not isinstance(raw, list):
        return out
    for h in raw:
        if not isinstance(h, dict):
            continue
        market = h.get("market")
        as_of = h.get("asOfDate")
        if market not in MARKET_ORDER or not is_valid_date_str(as_of):
            continue
        picks = [cp for cp in (compact_history_pick(p) for p in (h.get("picks") or [])) if cp]
        if not picks:
            continue
        source = h.get("source") if h.get("source") in ("builtin", "scan") else "scan"
        hid = h.get("id") if isinstance(h.get("id"), str) and h.get("id") else history_id(source, market, as_of)
        candidates = h.get("candidatesCount")
        qualified = h.get("qualifiedCount")
        out.append({
            "id": hid,
            "market": market,
            "asOfDate": as_of,
            "source": source,
            "note": h.get("note") if isinstance(h.get("note"), str) else "",
            "updatedAt": h.get("updatedAt") if isinstance(h.get("updatedAt"), str) else "",
            "candidatesCount": candidates if isinstance(candidates, int) and not isinstance(candidates, bool) else None,
            "qualifiedCount": qualified if isinstance(qualified, int) and not isinstance(qualified, bool) else None,
            "picks": picks,
            "track": normalize_track(h.get("track"), len(picks)),
        })
    return out


def seed_history_from_markets(prev_markets: dict) -> list:
    """history가 없는 기존 picks.json이면 지금 markets의 회차를 첫 history 회차로 편입한다."""
    out = []
    for market in MARKET_ORDER:
        entry = prev_markets.get(market)
        if not isinstance(entry, dict):
            continue
        as_of = entry.get("asOfDate")
        if not is_valid_date_str(as_of):
            continue
        picks = [cp for cp in (compact_history_pick(p) for p in (entry.get("picks") or [])) if cp]
        if not picks:
            continue
        candidates = entry.get("candidatesCount")
        qualified = entry.get("qualifiedCount")
        out.append({
            "id": history_id("scan", market, as_of),
            "market": market,
            "asOfDate": as_of,
            "source": "scan",
            "note": entry.get("note") if isinstance(entry.get("note"), str) else "",
            "updatedAt": entry.get("updatedAt") if isinstance(entry.get("updatedAt"), str) else "",
            "candidatesCount": candidates if isinstance(candidates, int) and not isinstance(candidates, bool) else None,
            "qualifiedCount": qualified if isinstance(qualified, int) and not isinstance(qualified, bool) else None,
            "picks": picks,
            "track": [],
        })
    return out


def upsert_scan_history(history: list, market: str, entry: dict) -> bool:
    """이번 스캔 결과를 history에 반영한다.

    - 스캔 회차(source=scan) 중 (시장, 기준일)이 이미 있으면 종목·메모만 갱신하고 track은 보존.
    - 없으면 새 회차로 추가. 조건 충족 종목이 0개인 날은 회차를 만들지 않는다.
    """
    as_of = entry.get("asOfDate")
    if not is_valid_date_str(as_of):
        return False
    picks = [cp for cp in (compact_history_pick(p) for p in (entry.get("picks") or [])) if cp]
    if not picks:
        return False
    candidates = entry.get("candidatesCount")
    qualified = entry.get("qualifiedCount")
    for h in history:
        if h["market"] == market and h["source"] == "scan" and h["asOfDate"] == as_of:
            h["picks"] = picks
            h["note"] = entry.get("note") if isinstance(entry.get("note"), str) else ""
            h["updatedAt"] = entry.get("updatedAt") if isinstance(entry.get("updatedAt"), str) else ""
            h["candidatesCount"] = candidates if isinstance(candidates, int) and not isinstance(candidates, bool) else None
            h["qualifiedCount"] = qualified if isinstance(qualified, int) and not isinstance(qualified, bool) else None
            return True
    history.append({
        "id": history_id("scan", market, as_of),
        "market": market,
        "asOfDate": as_of,
        "source": "scan",
        "note": entry.get("note") if isinstance(entry.get("note"), str) else "",
        "updatedAt": entry.get("updatedAt") if isinstance(entry.get("updatedAt"), str) else "",
        "candidatesCount": candidates if isinstance(candidates, int) and not isinstance(candidates, bool) else None,
        "qualifiedCount": qualified if isinstance(qualified, int) and not isinstance(qualified, bool) else None,
        "picks": picks,
        "track": [],
    })
    return True


def _round_sort_key(h: dict):
    return (h["asOfDate"], 0 if h["source"] == "builtin" else 1, h.get("updatedAt") or "")


def prune_history(history: list) -> list:
    """시장별 최근 HISTORY_MAX_ROUNDS_PER_MARKET개 회차만 남긴다(오래된 회차부터 정리)."""
    grouped = {}
    for h in history:
        grouped.setdefault(h["market"], []).append(h)
    keep = []
    for market in MARKET_ORDER:
        arr = grouped.get(market, [])
        arr.sort(key=_round_sort_key)
        keep.extend(arr[-HISTORY_MAX_ROUNDS_PER_MARKET:])
    return keep


def sort_history(history: list) -> list:
    """시장별 회차 번호(오래된 것 = 1회차)를 매기고, 전체는 최신순으로 정렬한다."""
    grouped = {}
    for h in history:
        grouped.setdefault(h["market"], []).append(h)
    for arr in grouped.values():
        arr.sort(key=_round_sort_key)
        for i, h in enumerate(arr):
            h["round"] = i + 1
    order = {m: i for i, m in enumerate(MARKET_ORDER)}
    out = sorted(history, key=lambda h: order.get(h["market"], 99))
    out.sort(key=lambda h: (h["asOfDate"], 0 if h["source"] == "builtin" else 1), reverse=True)
    return out


def fetch_chart_for(market: str, code: str, args, worker_idx: int, now: dt.datetime, cache: dict):
    """히스토리 추적용 일봉 차트 조회(같은 실행 안에서 캐시 재사용). 실패 시 None."""
    key = (market, code)
    if key in cache:
        return cache[key]
    chart = None
    for si, suffix in enumerate(SUFFIXES[market]):
        symbol = code + suffix
        host = "query1" if (worker_idx + si) % 2 == 0 else "query2"
        url = (
            f"https://{host}.finance.yahoo.com/v8/finance/chart/"
            f"{urllib.parse.quote(symbol)}?interval=1d&range=1y"
        )
        try:
            payload = http_get_json(url, timeout=args.timeout, retries=args.retries)
            chart = decode_chart(payload, now)
            break
        except Unavailable:
            continue
        except FetchError:
            chart = None
            break
    cache[key] = chart
    return chart


def build_track(picks: list, as_of: str, charts: dict, market: str, prev_track: list):
    """기준일 다음 거래일부터의 종가·고가·저가를 picks 순서 배열로 만든다.

    - 모든 종목의 시세가 있는 날짜만 새로 기록한다(일부만 있으면 이전 정상 기록 유지).
    - 이전 track에 있던 날짜가 이번 응답에 없으면(장기 이력 등) 그대로 보존한다.
    - 어느 종목이라도 차트가 없으면 None(호출 쪽에서 이전 track 유지).
    """
    codes = [p["ticker"] for p in picks]
    per_code = {}
    for code in codes:
        chart = charts.get(code)
        if not chart:
            return None
        per_code[code] = {b["date"]: b for b in chart["bars"] if b["date"] > as_of}
    prev_by_date = {}
    for day in (prev_track or []):
        if isinstance(day, dict) and is_valid_date_str(day.get("date")):
            prev_by_date[day["date"]] = day
    fetched_dates = set()
    for code in codes:
        fetched_dates |= set(per_code[code].keys())
    dates = sorted(set(prev_by_date.keys()) | fetched_dates)
    dec = DECIMALS[market]
    out = []
    for date in dates:
        if len(out) >= HISTORY_MAX_TRACK_DAYS:
            break
        if all(date in per_code[code] for code in codes):
            out.append({
                "date": date,
                "close": [round_to(per_code[code][date]["close"], dec) for code in codes],
                "high": [round_to(per_code[code][date]["high"], dec) for code in codes],
                "low": [round_to(per_code[code][date]["low"], dec) for code in codes],
            })
        elif date in prev_by_date:
            out.append(prev_by_date[date])
    return out


def refresh_tracks(history: list, args, now: dt.datetime, chart_cache: dict) -> dict:
    """모든 history 회차의 추천 종목에 대해 최신 종가 시세(일별)를 갱신한다.

    부분 실패(종목 조회 실패·데이터 없음) 시 그 회차의 이전 정상 track을 그대로 둔다. 예외로 멈추지 않는다.
    """
    ok = failed = skipped = 0
    for idx, h in enumerate(history):
        prev_track = h.get("track") or []
        if len(prev_track) >= HISTORY_MAX_TRACK_DAYS:
            skipped += 1
            continue
        market = h["market"]
        as_of = h["asOfDate"]
        picks = h["picks"]
        charts = {}
        missing = False
        for pick in picks:
            chart = fetch_chart_for(market, pick["ticker"], args, idx, now, chart_cache)
            if not chart:
                missing = True
                break
            charts[pick["ticker"]] = chart
        if missing:
            failed += 1
            continue
        try:
            new_track = build_track(picks, as_of, charts, market, prev_track)
        except Exception:
            new_track = None
        if new_track is None:
            failed += 1
            continue
        h["track"] = new_track
        ok += 1
    return {"ok": ok, "failed": failed, "skipped": skipped}


def carry_stale(prev_market: dict, error: str, now_iso: str) -> dict:
    """실패한 시장은 기존 정상 데이터를 그대로 두고 stale 표시만 단다."""
    base = dict(prev_market) if isinstance(prev_market, dict) else {}
    entry = {
        "asOfDate": base.get("asOfDate"),
        "asOfBasis": base.get("asOfBasis"),
        "session": base.get("session"),
        "status": "stale",
        "stale": True,
        "lastError": error,
        "note": base.get("note") or "최신 스캔 실패 — 이전 데이터 유지",
        "candidatesCount": base.get("candidatesCount"),
        "analyzedCount": base.get("analyzedCount"),
        "qualifiedCount": base.get("qualifiedCount"),
        "updatedAt": base.get("updatedAt"),
        "lastAttemptAt": now_iso,
        "picks": base.get("picks") if isinstance(base.get("picks"), list) else [],
    }
    return entry


def build_scan_note(total: int, analyzed: int, qcount: int, stored: int, lagging: int = 0,
                    unavailable: int = 0, as_of_basis: str | None = None) -> str:
    """시장별 스캔 요약(note) — 실제 충족 수(qcount)와 저장 수(stored)를 그대로 반영한다."""
    if qcount == 0:
        note = f"후보 {total}개 중 {analyzed}개 분석 · 8대 추세 조건·VCP 충족 종목 없음 — 억지로 채우지 않음"
    elif qcount < 3:
        note = f"후보 {total}개 중 {analyzed}개 분석 · 충족 {qcount}종목뿐 — 억지로 채우지 않음"
    elif stored < qcount:
        note = f"후보 {total}개 중 {analyzed}개 분석 · 충족 {qcount}종목 중 상위 {stored}종목"
    else:
        note = f"후보 {total}개 중 {analyzed}개 분석 · 충족 {qcount}종목"
    if lagging > 0:
        note += f" · 최신 거래일 이전 종목 {lagging}개 제외"
    if unavailable:
        note += f" · 조회 불가 {unavailable}개"
    note += " · 당일 종가 반영" if as_of_basis == "today_close" else " · 직전 확정 종가 기준"
    return note


def scan_market(market: str, candidates: list, args, now: dt.datetime, chart_cache: dict | None = None):
    t0 = time.time()
    results = [None] * len(candidates)
    if args.workers <= 1 or len(candidates) <= 1:
        for i, cand in enumerate(candidates):
            results[i] = fetch_symbol(market, cand["code"], args, i, now)
            time.sleep(args.delay)
    else:
        # 워커별로 번갈아 배정하고, 요청 사이에 delay 를 둬 Yahoo 의 rate limit 을 피한다.
        def work(indices, wid):
            for i in indices:
                results[i] = fetch_symbol(market, candidates[i]["code"], args, wid, now)
                time.sleep(args.delay)

        chunks = [list(range(wid, len(candidates), args.workers)) for wid in range(args.workers)]
        with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as ex:
            futs = [ex.submit(work, chunk, wid) for wid, chunk in enumerate(chunks)]
            for f in futs:
                f.result()

    def collect():
        rows, errors, missing = [], [], []
        for cand, res in zip(candidates, results):
            status, first, second = res
            if status == "ok":
                rows.append((cand, second, first))
                # 같은 실행에서 히스토리 추적(track)이 다시 조회하지 않도록 차트를 재사용한다
                if chart_cache is not None:
                    chart_cache[(market, cand["code"])] = first
            elif status == "fetch_error":
                errors.append((cand["code"], first))
            else:
                missing.append((cand["code"], first))
        return rows, errors, missing

    ok_rows, fetch_errors, unavailable = collect()

    total = len(candidates)
    # 시장 실패 판정: 네트워크/API 오류가 후보의 절반 이상이거나 분석 가능한 종목이 하나도 없음
    if not ok_rows or len(fetch_errors) >= max(1, total * 0.5):
        if fetch_errors:
            msg = f"Yahoo Finance 요청 실패 {len(fetch_errors)}/{total}건: {fetch_errors[0][1]}"
        else:
            msg = "분석 가능한 종목 없음: " + (unavailable[0][1] if unavailable else "unknown")
        return {
            "ok": False,
            "error": msg,
            "elapsed": round(time.time() - t0, 1),
            "total": total,
            "fetchErrors": len(fetch_errors),
        }

    # 시장 기준일 = 분석된 종목들의 마지막 확정 거래일 중 가장 최근 날짜
    as_of = max(a["lastDate"] for _, a, _ in ok_rows)
    session = next((c.get("session") for _, _, c in ok_rows if c.get("session")), "closed")
    local_today = next((c.get("localToday") for _, _, c in ok_rows if c.get("localToday")), None)

    # 장마감 직후 Yahoo 일봉이 종목마다 조금씩 늦게 반영되는 경우:
    # 오늘 봉이 이미 보이는 종목이 있고 일부가 뒤처져 있으면, 뒤처진 종목만 잠깐 기다렸다 다시 조회한다(최대 2회).
    # 그래도 오늘 봉을 받은 종목이 과반이 아니면 오늘 봉을 쓰지 않고 직전 확정 거래일 기준으로 선정한다
    # (일부 종목만으로 오늘 후보를 고르는 억지 선정을 막는다).
    if as_of == local_today and session == "closed" and getattr(args, "lag_retry_delay", 0) > 0:
        for _attempt in range(2):
            lag_idx = [
                i for i, res in enumerate(results)
                if res and res[0] == "ok" and res[2]["lastDate"] < as_of
            ]
            if not lag_idx:
                break
            time.sleep(args.lag_retry_delay)
            for i in lag_idx:
                results[i] = fetch_symbol(market, candidates[i]["code"], args, i % max(1, args.workers), now)
            ok_rows, fetch_errors, unavailable = collect()
            new_as_of = max(a["lastDate"] for _, a, _ in ok_rows)
            if new_as_of > as_of:
                as_of = new_as_of

    on_date = [(cand, a, c) for cand, a, c in ok_rows if a["lastDate"] == as_of]
    if as_of == local_today and session == "closed" and len(on_date) * 2 < len(ok_rows):
        # 오늘 봉이 아직 과반에 못 미침 → 직전 확정 거래일 기준으로 선정
        prev_dates = [a["lastDate"] for _, a, _ in ok_rows if a["lastDate"] < as_of]
        if prev_dates:
            as_of = max(prev_dates)
            on_date = [(cand, a, c) for cand, a, c in ok_rows if a["lastDate"] == as_of]
    lagging = len(ok_rows) - len(on_date)
    as_of_basis = "today_close" if (as_of == local_today and session == "closed") else "prev_close"

    qualified = []
    for cand, a, chart in on_date:
        if not a["qualifies"]:
            continue
        name = (cand.get("name") or "").strip() or chart["name"] or cand["code"]
        try:
            pick = to_pick(market, cand["code"], name, a)
        except Unavailable:
            continue
        # 정렬용 내부 값 (출력에는 넣지 않음): 완벽 충족(VCP) → 통과 조건 수 → 수축 파동 수 → 거래량 마름 → 피봇 근접 → 상대강도
        pick["_tie"] = (
            1 if pick["match"] == "PERFECT" else 0,
            pick["conditions"],
            len(pick["contractions"]),
            -(pick["volRatio"] if pick["volRatio"] is not None else 99.0),
            1 if a["nearPivot"] else 0,
            a["rsScore"],
        )
        qualified.append(pick)

    qualified.sort(key=lambda p: p["_tie"], reverse=True)
    qcount = len(qualified)
    top = qualified[:MAX_STORED_PICKS]
    for p in top:
        p.pop("_tie", None)

    analyzed = len(on_date)
    note = build_scan_note(total, analyzed, qcount, len(top), lagging, len(unavailable), as_of_basis)

    now_iso = now.astimezone(KST).isoformat(timespec="seconds")
    entry = {
        "asOfDate": as_of,
        "asOfBasis": as_of_basis,
        "session": session,
        "status": "ok",
        "stale": False,
        "lastError": None,
        "note": note,
        "candidatesCount": total,
        "analyzedCount": analyzed,
        "qualifiedCount": qcount,
        "updatedAt": now_iso,
        "picks": top,
    }
    return {
        "ok": True,
        "entry": entry,
        "elapsed": round(time.time() - t0, 1),
        "total": total,
        "analyzed": analyzed,
        "qualified": qcount,
        "fetchErrors": len(fetch_errors),
        "unavailable": len(unavailable),
    }


def main():
    ap = argparse.ArgumentParser(description="VCP돌파 투자노트 데일리 스캐너")
    ap.add_argument("--out", default="docs/picks.json", help="출력 picks.json 경로")
    ap.add_argument("--universe", default="tools/universe.json", help="후보 종목 목록")
    ap.add_argument("--markets", default="", help="쉼표로 구분한 시장만 스캔(예: KR,US). 비우면 10개 시장 전체")
    ap.add_argument("--merge", action="store_true", help="--markets 로 고른 시장만 기존 --out 파일에 갱신")
    ap.add_argument("--workers", type=int, default=2)
    ap.add_argument("--delay", type=float, default=0.35)
    ap.add_argument("--retries", type=int, default=3)
    ap.add_argument("--timeout", type=float, default=15.0)
    ap.add_argument("--now", default="", help="테스트용 현재 시각 ISO-8601 (기본: 지금)")
    ap.add_argument("--lag-retry-delay", type=float, default=6.0,
                    help="장마감 직후 오늘 봉이 일부에만 반영됐을 때 뒤처진 종목을 다시 조회하기 전 대기(초). 0이면 재시도 안 함")
    ap.add_argument("--skip-track", action="store_true", help="히스토리 회차의 일별 종가 추적(track) 갱신을 건너뜀(테스트용)")
    args = ap.parse_args()

    root = Path(__file__).resolve().parent.parent
    out_path = Path(args.out)
    if not out_path.is_absolute():
        out_path = root / out_path
    universe_path = Path(args.universe)
    if not universe_path.is_absolute():
        universe_path = root / universe_path

    now = dt.datetime.fromisoformat(args.now) if args.now else dt.datetime.now(tz=dt.timezone.utc)
    if now.tzinfo is None:
        now = now.replace(tzinfo=dt.timezone.utc)

    universe = json.loads(universe_path.read_text(encoding="utf-8"))["markets"]
    selected = [m.strip() for m in args.markets.split(",") if m.strip()] or list(MARKET_ORDER)
    for m in selected:
        if m not in universe:
            raise SystemExit(f"unknown market: {m}")

    prev = load_previous(out_path)
    prev_markets = (prev or {}).get("markets", {}) if prev else {}

    new_markets = {}
    if args.merge:
        # 선택하지 않은 시장은 기존 파일의 값을 그대로 둔다
        for m in MARKET_ORDER:
            if m not in selected and m in prev_markets:
                new_markets[m] = prev_markets[m]

    summary = []
    failed_markets = 0
    succeeded_markets = 0
    chart_cache = {}
    for m in MARKET_ORDER:
        if m not in selected:
            continue
        result = scan_market(m, universe[m], args, now, chart_cache)
        now_iso = now.astimezone(KST).isoformat(timespec="seconds")
        if result["ok"]:
            new_markets[m] = result["entry"]
            succeeded_markets += 1
            e = result["entry"]
            top_names = ", ".join(f"{p['name']}({p['ticker']})" for p in e["picks"]) or "없음"
            line = (
                f"[{m}] OK asOf={e['asOfDate']}({e.get('asOfBasis')}/{e.get('session')}) "
                f"후보={result['total']} 분석={result['analyzed']} "
                f"조건충족={result['qualified']} 선정={len(e['picks'])} ({top_names}) "
                f"요청오류={result['fetchErrors']} 조회불가={result['unavailable']} {result['elapsed']}s"
            )
            print(line, flush=True)
            summary.append({"market": m, "ok": True, "asOfDate": e["asOfDate"],
                            "asOfBasis": e.get("asOfBasis"), "picks": len(e["picks"]),
                            "qualified": result["qualified"], "analyzed": result["analyzed"],
                            "candidates": result["total"], "note": e["note"]})
        else:
            failed_markets += 1
            stale = carry_stale(prev_markets.get(m), result["error"], now_iso)
            new_markets[m] = stale
            print(f"[{m}] FAILED — {result['error']} (이전 데이터 유지: stale={stale['stale']})", flush=True)
            summary.append({"market": m, "ok": False, "error": result["error"],
                            "stalePicks": len(stale["picks"]), "asOfDate": stale.get("asOfDate")})

    # ── 누적 히스토리: 이전 회차 보존 + 이번 회차 추가/갱신 + 일별 종가 추적 ──
    history = normalize_history((prev or {}).get("history"))
    if not history:
        # history가 없는 기존 picks.json이면 markets의 현재 회차를 첫 history 회차로 편입
        history = seed_history_from_markets(prev_markets)
    for m in MARKET_ORDER:
        if m not in selected:
            continue
        e = new_markets.get(m)
        if isinstance(e, dict) and e.get("status") == "ok" and not e.get("stale"):
            upsert_scan_history(history, m, e)
    history = prune_history(history)
    track_stats = None
    if not args.skip_track:
        track_stats = refresh_tracks(history, args, now, chart_cache)
    history = sort_history(history)
    if track_stats is not None:
        print(
            f"history: {len(history)}개 회차 · track 갱신 {track_stats['ok']} · "
            f"실패(이전값 유지) {track_stats['failed']} · 동결 {track_stats['skipped']}",
            flush=True,
        )

    now_iso = now.astimezone(KST).isoformat(timespec="seconds")
    doc = {
        "schemaVersion": 1,
        "generatedAt": now_iso,
        "source": "Yahoo Finance chart API v8 (interval=1d, range=1y), instrumentType=EQUITY only",
        "rule": (
            "8대 추세 조건: ①주가>150·200일선 ②150>200일선 ③200일선 1개월 상승 ④50>150·200일선 "
            "⑤주가>50일선 ⑥52주 저가 대비 +30% ⑦52주 고가 대비 −25% 이내 ⑧6·12개월 수익률 모두 양수. "
            "VCP: 최근 65거래일 지그재그 스윙에서 최근 2~3개 수축 파동이 갈수록 좁아지고(최종 ≤12%), "
            "거래량 수축비(5일 평균÷50일 평균) ≤ 0.85, 종가가 피봇 −10%~+3% 안 = 완벽 충족(PERFECT), "
            "그 밖의 후보 = 관심 관찰(NEAR). 손절가=마지막 수축 저점(최대 −7.5%), 목표가=피봇+3R."
        ),
        "markets": {m: new_markets[m] for m in MARKET_ORDER if m in new_markets},
        "history": history,
    }

    # 원자적 쓰기
    tmp_path = out_path.with_suffix(out_path.suffix + ".tmp")
    tmp_path.parent.mkdir(parents=True, exist_ok=True)
    tmp_path.write_text(json.dumps(doc, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    os.replace(tmp_path, out_path)

    print(f"wrote {out_path} — 성공 {succeeded_markets}개 시장 / 실패 {failed_markets}개 시장 / generatedAt {now_iso}")
    gh_summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if gh_summary:
        try:
            with open(gh_summary, "a", encoding="utf-8") as f:
                f.write(f"## VCP 자동 스캔 {now_iso}\n\n")
                f.write("| 시장 | 결과 | 기준일 | 분석/후보 | 충족 | 선정 | 비고 |\n|---|---|---|---|---|---|---|\n")
                for s in summary:
                    if s["ok"]:
                        f.write(f"| {s['market']} | OK | {s['asOfDate']} ({s.get('asOfBasis') or '-'}) | "
                                f"{s['analyzed']}/{s['candidates']} | "
                                f"{s['qualified']} | {s['picks']} | {s['note']} |\n")
                    else:
                        f.write(f"| {s['market']} | STALE(실패) | {s.get('asOfDate') or '-'} | - | - | "
                                f"{s.get('stalePicks', 0)}(이전값) | {s['error']} |\n")
                if track_stats is not None:
                    f.write(f"\n누적 히스토리: {len(history)}개 회차 · track 갱신 {track_stats['ok']} · "
                            f"실패(이전값 유지) {track_stats['failed']} · 동결 {track_stats['skipped']}\n")
        except Exception:
            pass

    # 모든 시장이 실패하면 워크플로가 눈에 띄게 실패하도록 종료 코드 1
    if succeeded_markets == 0:
        sys.exit(1)


if __name__ == "__main__":
    main()
