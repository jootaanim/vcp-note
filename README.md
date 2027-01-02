# VCP돌파 투자노트 (VCP Breakout Note)

**Stage 2 상승 추세 8대 조건 + VCP(변동성 축소 패턴, volatility contraction pattern)** 로 후보 종목을 걸러 주는 **안드로이드 학습·기록 앱**입니다.
공개 시장 데이터를 실제로 조회해 계산한 참고용 도구이며, 투자 판단과 책임은 본인에게 있습니다.

- 앱 이름: **VCP돌파 투자노트** (기본 영어: VCP Breakout Note, 日本語: VCPブレイクアウト・ノート)
- 패키지: `com.jootaanim.vcpnote` · 버전 `1.0.6` (versionCode 7) · minSdk 26 / targetSdk 36
- 첫 화면 헤더 부제: **`미국 전설적 트레이더의 VCP 돌파 매매법`** (10개 언어 현지화 · 최대 2줄 줄바꿈으로 잘림 없이 표시)
- 웹: https://jootaanim.github.io/vcp-note/ · [문의](https://jootaanim.github.io/vcp-note/contact.html) · [개인정보처리방침](https://jootaanim.github.io/vcp-note/privacy-policy.html)
- 문의: 운영자 `psdus` · psdus0331@gmail.com
- 무료 + Google AdMob 배너 광고 전용 (인앱 결제 0건). AdMob 실제 앱 ID(`ca-app-pub-4656291081553950~5304369239`)와 배너 광고 단위 `banner_main`(`ca-app-pub-4656291081553950/8804630546`)을 사용합니다.

## 기능

| 탭 | 내용 |
|---|---|
| 종목 (오늘의 돌파 후보) | 10개 시장(한국·일본·미국·대만·브라질·독일·프랑스·스페인·인도네시아·베트남) 선택 칩, 기기 언어에 맞는 시장 자동 선택, **표시 개수 선택 칩(3 / 5 / 10 / 전체, 기본 5개 — 재시작 후에도 유지, 충족 종목이 적으면 있는 만큼만 표시, `총 M개 충족 · 상위 N개 표시` 안내)**, 필터(전체/VCP 완벽 충족/관심 관찰), 종목 카드(8대 조건 `n/8` 배지 · VCP 수축 파동 폭 `18.4% → 9.2% → 4.6%` · 거래량 수축비 · 피봇 돌파가와 `돌파까지 +x%` · 손절가와 손절폭 · 3R 목표가) → 나라별 증권 사이트 바로가기, `계산기에 넣기`(피봇·손절가 채움), 티커 검색, 기준일 카드의 **`↻ 갱신`** 버튼(① 매일 자동 스캔된 `picks.json`으로 시장별 후보·기준일 통째로 교체 ② 공개 시세로 최신 가격·등락·거래량 수축비·8대 조건·수축 파동·피봇·손절·목표 재평가), `당일 종가 기준` / `직전 확정 종가 기준` 배지, 이전 데이터(stale) 배지, 선정 사유 |
| 백테스트 (과거 회차) | **한 줄 회차 선택 바(`‹` · `N회차 · MM/dd ▾` · `›`)** — 회차가 아무리 쌓여도 항상 1줄이며, 가운데를 누르면 **최신순 전체 회차 목록(회차 · 날짜 · 종목 수, 선택 회차 체크·강조)** 이 열려 바로 선택, `‹`는 더 이전(과거) 회차 · `›`는 더 최근 회차(최신 회차에서 비활성화). 백테스트 탭 진입·시장 전환 시 **항상 가장 최근 생성한 회차가 기본 표시**. 각 회차의 일별 수익률·통계·차트·일별 표를 보여 줌. 원금 입력, 동일비중 포트폴리오 수익률·평가손익·MFE/MAE, 상태 배지(`보유 중`·`+1R 도달`·`+3R 목표 도달`·`손절 도달`), Canvas 차트, 수동 일별 가격 추가/수정/삭제, 상단 **`↻ 갱신`** 버튼(최신 추천 + 모든 과거 회차 종목의 오늘 시세를 조회해 선택한 회차의 오늘 기준 수익률에 반영) |
| 원칙 | 매수 전 8항목 인터랙티브 체크리스트(진행률·초기화), A. 8대 추세 조건(Stage 2), B. VCP 3단계 수축 원칙, C. 손절·리스크 관리 원칙, 요약 안내 |
| 계산기 | 총 계좌·1회 허용 손실 %(기본 1%)·진입가·손절가·저항대(선택) → 최대 허용 손실액, 손절폭, 권장 수량, 투입금(%), 1R(본전)·2R·3R 목표가, 예상 수익금, 저항대 절반 익절 안내 |
| 앱정보 (v1.0.5~) | 하단 맨 오른쪽 다섯 번째 탭 — `앱 공유하기` · `개발자의 다른 앱 보기`(제일 상단 첫 카드) · 운영자 psdus · 이메일 `psdus0331@gmail.com`(mailto·복사) · 문의 페이지 · 개인정보처리방침 · 투자 주의·비공식 안내 · 앱 소개·버전 |

- 하단 `앱정보` 탭의 **제일 상단 카드**에 `앱 공유하기`(시스템 공유 시트 · 앱 이름·소개·Play 스토어 링크) · `개발자의 다른 앱 보기`(https://jootaanim.github.io/) 버튼, 그 아래 운영자 psdus, 이메일 mailto·복사, 문의 페이지, 개인정보처리방침, 투자 주의·비공식 안내 — 헤더 우측 상단 ⓘ 버튼은 두지 않는다(가이드 15번)
- 백테스트 회차 보관: 시장별 최근 15회차까지 보관하며 초과 시 가장 오래된 회차부터 자동 삭제 — 회차 선택 바 바로 아래와 회차 선택 다이얼로그 하단에 10개 언어 안내 문구 표시
- 10개 언어: en(기본), ko, ja, zh-TW, es, pt-BR, de, fr, id, vi + `locales_config.xml`
- Google AdMob 배너: 루트 세로 3단 `Column`(본문 weight=1 / 배너 슬롯 / 하단 탭바) — 배너 로드 전후 모두 본문·탭바를 가리지 않음
- 광고 안전(가이드 13번): `MobileAds.initialize(...)` 호출 직전에 `AdSafety.configureThenInitialize` 로 전역 `RequestConfiguration` 의 최대 광고 콘텐츠 등급을 `MAX_AD_CONTENT_RATING_G`(전체이용가)로 고정 — 18세 이상 성인 광고 제외
- 모든 입력·설정은 기기 내부 SharedPreferences에만 저장, 서버 없음

## 규칙 (스캐너 `tools/scan.py` · 앱 `VcpRules` 공통)

**8대 추세 조건** — 모두 통과해야 VCP 완벽 충족 후보가 됩니다.
1. 주가 > 150일선 & 200일선
2. 150일선 > 200일선
3. 200일선 최소 1개월(20거래일) 이상 상승
4. 50일선 > 150일선 & 200일선
5. 주가 > 50일선
6. 52주 저가 대비 +30% 이상
7. 52주 고가 대비 −25% 이내
8. 상대강도 — 최근 6개월·12개월 수익률이 모두 양수

**VCP(변동성 축소 패턴)** — 최근 65거래일 지그재그 스윙(반전 3% 이상)에서 최근 2~3개 수축 파동의 고점→저점 폭이 갈수록 좁아지고(각 파동이 직전의 95% 미만, 최종 수축 ≤ 12%), 거래량 수축비(최근 5일 평균 ÷ 직전 50일 평균) ≤ 0.85, 종가가 피봇 −10%~+3% 안.
- `VCP 완벽 충족(PERFECT)` = 8/8 조건 + VCP + 피봇 근접, `관심 관찰(NEAR)` = 8/8 조건 또는 7/8 + VCP
- 피봇 돌파가 = 마지막 수축 파동의 고점. 손절가 = 마지막 수축 저점(최대 −7.5% 로 제한). 목표가 = 피봇 + 3R

## 시장별 내장 시드 (2026-12-31 스캔)

| 시장 | 기준일 | 기준 | 통화/단위 | 후보 | VCP 완벽/관찰 |
|---|---|---|---|---|---|
| KR | 2026-12-30 | 직전 확정 종가 | 원 | 89 | 0 / 3 |
| JP | 2026-12-30 | 직전 확정 종가 | 円 | 97 | 3 / 0 |
| US | 2026-12-29 | 직전 확정 종가 | $ | 132 | 3 / 0 |
| TW | 2026-12-30 | 직전 확정 종가 | NT$ | 65 | 3 / 0 |
| BR | 2026-12-30 | 당일 종가 | R$ | 67 | 1 / 2 |
| DE | 2026-12-29 | 직전 확정 종가 | € | 50 | 2 / 1 |
| FR | 2026-12-29 | 직전 확정 종가 | € | 46 | 0 / 3 |
| ES | 2026-12-29 | 직전 확정 종가 | € | 36 | 0 / 3 |
| ID | 2026-12-30 | 직전 확정 종가 | Rp | 58 | 0 / 1 |
| VN | 2026-12-30 | 직전 확정 종가 | ₫ | 63 | 0 / 2 |

가격은 모두 실제 조회값이며 지어낸 수치는 없습니다. 내장 시드(`BuiltinData.kt`, `tools/gen_builtin.py`)는 `docs/picks.json` 스캔 결과에서 생성되었고, **`↻ 갱신`** 을 누르면 GitHub Pages `picks.json` 으로 통째로 교체됩니다.

## 매일 자동 스캔 · 누적 히스토리

- `.github/workflows/scan.yml`(매일 07:00 KST + 수동 `workflow_dispatch`) → `tools/scan.py` 가 `tools/universe.json` 의 10개 시장 후보를 Yahoo Finance 일봉 1년으로 받아 8대 조건·VCP 로 걸러 `docs/picks.json` 을 커밋·푸시합니다.
- 장마감 뒤 Yahoo 일봉에 당일 종가가 반영돼 있으면 그 날짜를 기준일로 즉시 당일 종가 선정(`today_close`), 아직 장중·개장 전인 시장은 직전 확정 종가(`prev_close`)를 씁니다. 시장별 `asOfDate`·`asOfBasis`·`session` 을 기록합니다.
- `history` 배열에 회차별 추천(`picks`)과 기준일 다음 거래일부터의 일별 종가·고가·저가(`track`)를 누적합니다(회차 id `scan-<시장>-<기준일>`, 시장별 최근 15회차, 회차별 track 최대 60거래일). 한 시장이 실패해도 나머지는 갱신하고 실패 시장은 `stale: true`·`lastError` 로 이전 데이터를 유지합니다.
- 조건 충족 종목이 3개 미만이면 억지로 채우지 않고 실제 개수와 사유(`note`)만 저장합니다.

## 빌드 · 테스트

```bash
. /workspace/tools/env.sh
./gradlew testDebugUnitTest testReleaseUnitTest --no-daemon --offline --max-workers=1 \
  -Dorg.gradle.jvmargs='-Xmx1536m -Dfile.encoding=UTF-8' -Pkotlin.daemon.jvmargs='-Xmx1024m'
./gradlew assembleDebug --no-daemon --offline
RELEASE_SIGNING_PROPERTIES=/workspace/downloads/vcp-note-keystore/keystore.properties \
  ./gradlew assembleRelease bundleRelease --no-daemon --offline
python3 -m unittest tools/test_scan.py
```

- 테스트: `VcpLogicTest`(계산기 R 배수·백테스트·링크·포맷·VcpRules 8조건/VCP 합성 시계열·내장 시드 검증), `QuoteFetcherTest`(Yahoo 1년 일봉 파싱·8조건/VCP 재평가·ETF 거부·부족한 봉), `PicksFeedTest`(picks.json 스키마·pivot/contractions/conditions 파싱·history/track·캐시 우회), `MainActivityTest`(3단 비겹침 레이아웃·AdMob 실제 ID·종목/시장/필터·계산기 기본 1%·체크리스트 8항목·백테스트 회차·갱신 성공/실패), `BrandingLocaleTest`(금지어 0건·10개 언어 완전성·앱 이름·면책·인앱 결제 0건), `ScreenshotRenderTest`(1080×1920 스크린샷 4장)
- 서명 키와 비밀번호는 저장소에 커밋하지 않습니다(`.gitignore`).

## 구조

```
app/src/main/java/com/jootaanim/vcpnote/
  VcpApp.kt          루트 3단 레이아웃·헤더·탭바·상태
  Models.kt          데이터 모델 + VcpRules(8대 조건·VCP 지그재그·손절/목표 계산)
  StocksScreen.kt    종목 탭(시장 칩·필터·VCP 카드·검색)
  BacktestScreen.kt  백테스트 탭(한 줄 회차 선택 바·전체 회차 다이얼로그·Canvas 차트·수동 가격)
  PrinciplesScreen.kt 원칙 탭(체크리스트·A/B/C 원칙)
  CalculatorScreen.kt 계산기 탭(R 배수 목표)
  ContactScreen.kt   문의하기 / 앱 정보
  AppData.kt         10개 시장 스펙·원칙·체크리스트
  BuiltinData.kt     2026-12-31 실제 스캔 시드(생성 파일)
  VcpCalc.kt         포맷·링크·계산기·백테스트 계산
  VcpStore.kt        SharedPreferences 저장
  QuoteFetcher.kt    Yahoo Finance chart JSON 조회·파싱 + 조건/VCP 재평가
  PicksFeed.kt       picks.json 스키마 검증·파싱 + GitHub Pages 조회
  AdBanner.kt / Theme.kt / Ui.kt
.github/workflows/   android.yml(테스트·빌드) · scan.yml(매일 스캔)
app/src/main/res/values*/strings.xml   10개 언어 (tools/gen_strings.py)
docs/                GitHub Pages (index · contact · privacy-policy · picks.json)
tools/               scan.py · test_scan.py · gen_builtin.py · gen_strings.py · gen_assets.py
                     gen_feature.py · playstore_listings_10lang.py · universe.json
```

## 산출물

- `downloads/vcp-note-v1.0.6.apk` / `.aab` (릴리스 서명, Google Drive `apps` 폴더 업로드·재다운로드 MD5 일치)
- 스토어 자료: `downloads/vcp-note-store-v1.0.0/` (`icon-512.png`, `feature-graphic-1024x500.png`, `screenshots/01_stocks.png` · `02_backtest.png` · `03_calculator.png` · `04_principles.png`, `playstore_listings_10lang.json/.md`, `NOTES.md`) · `downloads/vcp-note-store-v1.0.1/screenshots/` (`01_top5_default.png` · `02_count_selector.png`) · `downloads/vcp-note-store-v1.0.2/screenshots/` (`01_bt_single_line.png` · `02_bt_picker_open.png`) · `downloads/vcp-note-store-v1.0.3/screenshots/` (`01_stocks_subtitle.png` — 새 헤더 부제) · `downloads/vcp-note-store-v1.0.4/screenshots/` (`01_contact_share_top.png` — 문의하기 / 앱 정보 제일 상단 공유 카드) · `downloads/vcp-note-store-v1.0.5/screenshots/` (하단 `앱정보` 탭) · `downloads/vcp-note-store-v1.0.6/screenshots/` (`01_stocks_summary.png` — 기준일 한 줄·요약 카드 정리)
- v1.0.6: 종목 탭 요약 카드의 `기준일`을 한 줄(날짜·종가 + 오른쪽 작은 조회일 캡션)로 고정하고, 갱신 안내 문단을 1~2줄로 줄이고, 중복되던 후보 요약 두 줄을 `후보 N개 · 완벽 충족 N · 관심 관찰 N` 한 줄로 합침. `앱정보` 탭의 `앱 공유하기`·`개발자의 다른 앱 보기` 회색 부제 제거(가이드 16번)
- 키스토어(로컬 전용): `downloads/vcp-note-keystore/` (`vcp-note-upload.jks`, `keystore.properties`, `upload_certificate.pem`, `README.txt`)

## 고지

⚠️ 투자 주의 · 참고용으로만 활용해 주세요. 투자 판단과 책임은 본인에게 있습니다.
※ 본 앱은 공개적으로 알려진 기술적 분석 원칙을 정리한 비공식 학습·기록 도구입니다.
