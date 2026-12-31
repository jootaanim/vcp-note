#!/usr/bin/env python3
"""docs/picks.json 의 실제 스캔 결과에서 앱 내장 시드 데이터(BuiltinData.kt)를 생성한다.

- 값은 모두 그날의 실제 조회값(Yahoo Finance 일봉)에서 나온 것이며 지어낸 수치는 없다.
- 내장 시드는 앱을 처음 켰을 때 갱신하기 전에 보여 주는 초기 데이터이고,
  `↻ 갱신` 을 누르면 GitHub Pages picks.json 으로 통째로 교체된다.
"""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
PICKS = ROOT / "docs" / "picks.json"
OUT = ROOT / "app/src/main/java/com/jootaanim/vcpnote/BuiltinData.kt"
ORDER = ["KR", "JP", "US", "TW", "BR", "DE", "FR", "ES", "ID", "VN"]


def kstr(s: str) -> str:
    return '"' + s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$").replace("\n", " ") + '"'


def num(v):
    if v is None:
        return "null"
    return repr(float(v))


def pick_code(p) -> str:
    waves = ", ".join(f"{float(x)}" for x in (p.get("contractions") or []))
    rs = p.get("rsScore")
    return (
        f"            StockPick(\n"
        f"                code = {kstr(p['ticker'])}, name = {kstr(p['name'])},\n"
        f"                entry = {num(p['price'])}, stop = {num(p['stopPrice'])}, target = {num(p['targetPrice'])},\n"
        f"                changePct = {num(p.get('changePct', 0.0))}, volRatio = {num(p.get('volRatio', 0.0))},\n"
        f"                match = MatchLevel.{p.get('match', 'NEAR')}, conditions = {int(p.get('conditions', 8))},\n"
        f"                pivot = {num(p.get('pivot', p['price']))}, contractions = listOf({waves}),\n"
        f"                rsScore = {num(rs)}, reason = null,\n"
        f"            ),"
    )


def main():
    doc = json.loads(PICKS.read_text(encoding="utf-8"))
    markets = doc["markets"]
    lines = []
    lines.append("package com.jootaanim.vcpnote")
    lines.append("")
    lines.append("/**")
    lines.append(" * 내장 시드 데이터 — docs/picks.json 의 실제 스캔 결과(tools/gen_builtin.py 생성).")
    lines.append(f" * 스캔 시각: {doc['generatedAt']} · 가격·수치는 모두 실제 공개 시세 조회값이다(지어낸 값 없음).")
    lines.append(" */")
    lines.append("object BuiltinData {")
    lines.append("    data class Seed(")
    lines.append("        val asOfDate: String,")
    lines.append("        val asOfBasis: String?,")
    lines.append("        val candidatesCount: Int,")
    lines.append("        val note: String?,")
    lines.append("        val picks: List<StockPick>,")
    lines.append("    )")
    lines.append("")
    lines.append("    const val GENERATED_AT = " + kstr(doc["generatedAt"]))
    lines.append("")
    lines.append("    val SEEDS: Map<Market, Seed> = mapOf(")
    for m in ORDER:
        e = markets.get(m)
        if not e or not e.get("picks"):
            continue
        lines.append(f"        Market.{m} to Seed(")
        lines.append(f"            asOfDate = {kstr(e['asOfDate'])},")
        lines.append(f"            asOfBasis = {kstr(e.get('asOfBasis') or '')},")
        lines.append(f"            candidatesCount = {int(e.get('candidatesCount') or 0)},")
        lines.append(f"            note = {kstr(e.get('note') or '')},")
        lines.append("            picks = listOf(")
        for p in e["picks"]:
            lines.append(pick_code(p))
        lines.append("            ),")
        lines.append("        ),")
    lines.append("    )")
    lines.append("}")
    lines.append("")
    OUT.write_text("\n".join(lines), encoding="utf-8")
    print("wrote", OUT, "markets:", sum(1 for m in ORDER if markets.get(m, {}).get("picks")))


if __name__ == "__main__":
    main()
