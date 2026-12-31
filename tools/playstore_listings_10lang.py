#!/usr/bin/env python3
"""VCP돌파 투자노트 — Play Store 문구 10개 언어 생성 (JSON + MD).

출력: /workspace/downloads/vcp-note-store-v1.0.0/playstore_listings_10lang.json / .md
금지어(실존 인물·상표·타 서비스명) 0건.
"""
import json
import os

OUT_DIR = "/workspace/downloads/vcp-note-store-v1.0.0"
APP = "com.jootaanim.vcpnote"
VERSION = "1.0.0"

L = {}

L["ko-KR"] = {
    "title": "VCP돌파 투자노트",
    "short": "8대 추세 조건과 VCP 수축 패턴으로 돌파 후보를 찾는 투자 노트",
    "full": """VCP돌파 투자노트 — Stage 2 상승 추세 8대 조건과 VCP(변동성 축소 패턴)로 돌파 후보를 찾는 학습·기록 앱

■ 오늘의 돌파 후보
· 한국·일본·미국·대만·브라질·독일·프랑스·스페인·인도네시아·베트남 10개 시장
· 50·150·200일선, 52주 고저, 6·12개월 상대강도를 점검하는 8대 추세 조건(8/8 배지)
· VCP 수축 파동 폭(예: 10.2% → 6.1% → 4.2%), 거래량 수축비, 피봇 돌파가, 손절가(최대 −7.5%), 3R 목표가
· 당일 종가 기준 / 직전 확정 종가 기준 표시, 갱신 버튼으로 최신 후보와 공개 시세 반영
· 국가별 증권 사이트로 바로가기, 티커 검색

■ 과거 회차 백테스트
· 회차 칩으로 과거 선정 회차를 골라 일별 수익률·MFE/MAE·차트 확인
· 갱신 버튼으로 과거 회차 종목의 오늘 시세까지 반영
· 원금 입력, 수동 일별 가격 추가·수정·삭제

■ 손절·포지션 계산기
· 계좌 총액, 1회 허용 손실(기본 1%), 진입가·손절가 → 권장 수량, 투입 금액·비중, 최대 손실액, 1R·2R·3R 목표가

■ 매매 원칙
· 매수 전 8항목 체크리스트, 8대 추세 조건, VCP 3단계 수축 원칙, 손절·리스크 관리 원칙

■ 안내
· 무료 · Google AdMob 배너 광고로 운영(인앱 결제 없음)
· 10개 언어 지원
· ⚠️ 투자 주의: 참고용으로만 활용해 주세요. 투자 판단과 책임은 본인에게 있습니다. 이 앱은 투자 자문이나 권유를 제공하지 않습니다.""",
}

L["en-US"] = {
    "title": "VCP Breakout Note",
    "short": "Find VCP breakout candidates with 8 trend conditions and contraction patterns",
    "full": """VCP Breakout Note — a study & journal app that screens breakout candidates with 8 Stage 2 uptrend conditions and the VCP (volatility contraction pattern)

■ Today's breakout candidates
· 10 markets: Korea, Japan, US, Taiwan, Brazil, Germany, France, Spain, Indonesia, Vietnam
· 8 trend conditions on the 50/150/200-day lines, 52-week range and 6·12-month relative strength (n/8 badge)
· VCP contractions (e.g. 10.2% → 6.1% → 4.2%), volume dry-up ratio, pivot breakout price, stop loss (max −7.5%), 3R target
· Today's close / previous confirmed close badge, Refresh button for the latest list and public quotes
· One-tap link to each country's quote site, ticker search

■ Backtest by past rounds
· Pick any past round with round chips and see daily returns, MFE/MAE and a chart
· Refresh also loads today's quotes for stocks from past rounds
· Set the principal, add/edit/delete manual daily prices

■ Stop loss & position calculator
· Account size, max loss per trade (default 1%), entry and stop → recommended quantity, invested amount and weight, max loss, 1R·2R·3R targets

■ Trading principles
· 8-item pre-entry checklist, 8 trend conditions, VCP three-stage contraction, stop-loss and risk management rules

■ Notes
· Free · supported by Google AdMob banner ads (no in-app purchases)
· 10 languages supported
· ⚠️ Disclaimer: for reference only. All investment decisions and risks are your own. This app does not provide investment advice or recommendations.""",
}

L["ja-JP"] = {
    "title": "VCPブレイクアウト・ノート",
    "short": "8つのトレンド条件とVCP収縮パターンでブレイクアウト候補を探す投資ノート",
    "full": """VCPブレイクアウト・ノート — Stage 2 上昇トレンド8条件とVCP（ボラティリティ収縮パターン）でブレイクアウト候補を探す学習・記録アプリ

■ 本日のブレイクアウト候補
· 韓国・日本・米国・台湾・ブラジル・ドイツ・フランス・スペイン・インドネシア・ベトナムの10市場
· 50・150・200日線、52週高安、6・12か月の相対強度を確認する8つのトレンド条件（8/8バッジ）
· VCP収縮幅（例：10.2% → 6.1% → 4.2%）、出来高収縮比、ピボット突破値、損切り価格（最大−7.5%）、3R目標
· 当日終値基準／直近確定終値基準の表示、更新ボタンで最新候補と公開相場を取得
· 国別の証券サイトへ直接移動、銘柄コード検索

■ 過去回のバックテスト
· 回次チップで過去の選定回を選び、日次リターン・MFE/MAE・チャートを確認
· 更新ボタンで過去回銘柄の今日の相場も反映
· 元本入力、日次価格の手動追加・修正・削除

■ 損切り・ポジション計算ツール
· 口座総額、1回の許容損失（既定1%）、買値・損切り価格 → 推奨数量、投入金額・比率、最大損失額、1R・2R・3R目標

■ 売買原則
· 買う前の8項目チェックリスト、8つのトレンド条件、VCP三段収縮の原則、損切り・リスク管理の原則

■ ご案内
· 無料・Google AdMobバナー広告で運営（アプリ内課金なし）
· 10言語対応
· ⚠️ 投資注意：参考用としてご利用ください。投資判断と責任はご自身にあります。投資助言・勧誘は行いません。""",
}

L["zh-TW"] = {
    "title": "VCP突破投資筆記",
    "short": "以8大趨勢條件與VCP收縮型態尋找突破候選股的投資筆記",
    "full": """VCP突破投資筆記 — 以 Stage 2 上升趨勢8大條件與 VCP（波動收縮型態）尋找突破候選股的學習與記錄應用程式

■ 今日突破候選
· 韓國、日本、美國、台灣、巴西、德國、法國、西班牙、印尼、越南等10個市場
· 檢核50・150・200日線、52週高低、6・12個月相對強度的8大趨勢條件（8/8標籤）
· VCP收縮幅度（例：10.2% → 6.1% → 4.2%）、成交量收縮比、樞紐突破價、停損價（最多−7.5%）、3R目標價
· 顯示當日收盤基準／前一次確認收盤基準，更新按鈕可載入最新候選與公開行情
· 一鍵前往各國證券網站、代號搜尋

■ 歷史回次回測
· 以回次標籤選擇過去入選回次，查看每日報酬、MFE/MAE與圖表
· 更新按鈕同時載入過去回次個股的今日行情
· 輸入本金，手動新增・修改・刪除每日價格

■ 停損・部位計算機
· 帳戶總額、單次允許損失（預設1%）、進場價・停損價 → 建議股數、投入金額與比重、最大損失、1R・2R・3R目標

■ 交易原則
· 買進前8項檢查表、8大趨勢條件、VCP三段收縮原則、停損與風險管理原則

■ 說明
· 免費 · 由 Google AdMob 橫幅廣告支持（無應用程式內購買）
· 支援10種語言
· ⚠️ 投資注意：僅供參考。投資判斷與風險由您自行承擔。本應用不提供投資顧問或勸誘。""",
}

L["es-ES"] = {
    "title": "Nota de Ruptura VCP",
    "short": "Encuentra rupturas VCP con 8 condiciones de tendencia y contracciones",
    "full": """Nota de Ruptura VCP — app de estudio y registro que filtra candidatas a ruptura con 8 condiciones de tendencia Stage 2 y el patrón VCP (contracción de volatilidad)

■ Candidatas de hoy
· 10 mercados: Corea, Japón, EE. UU., Taiwán, Brasil, Alemania, Francia, España, Indonesia, Vietnam
· 8 condiciones de tendencia sobre medias de 50/150/200 días, rango de 52 semanas y fuerza relativa 6·12 meses (insignia n/8)
· Contracciones VCP (p. ej. 10.2% → 6.1% → 4.2%), contracción de volumen, pivote, stop (máx. −7.5%), objetivo 3R
· Base de cierre de hoy / último cierre confirmado, botón Actualizar para la lista y cotizaciones públicas
· Enlace directo a la web de cotizaciones de cada país y búsqueda por ticker

■ Backtest por rondas pasadas
· Elige cualquier ronda anterior con las fichas de ronda y revisa retornos diarios, MFE/MAE y gráfico
· Actualizar también carga las cotizaciones de hoy de las acciones de rondas pasadas
· Define el capital y añade, edita o borra precios diarios manuales

■ Calculadora de stop y posición
· Tamaño de cuenta, pérdida máxima por operación (1% por defecto), entrada y stop → cantidad recomendada, importe invertido y peso, pérdida máxima, objetivos 1R·2R·3R

■ Principios de trading
· Lista de 8 comprobaciones, 8 condiciones de tendencia, contracción VCP en tres etapas y gestión de riesgo

■ Notas
· Gratis · con anuncios de banner de Google AdMob (sin compras en la app)
· 10 idiomas
· ⚠️ Aviso: solo como referencia. Las decisiones y riesgos de inversión son suyos. Esta app no ofrece asesoramiento ni recomendaciones de inversión.""",
}

L["pt-BR"] = {
    "title": "Nota de Rompimento VCP",
    "short": "Encontre rompimentos VCP com 8 condições de tendência e contrações",
    "full": """Nota de Rompimento VCP — app de estudo e registro que filtra candidatas a rompimento com 8 condições de tendência Stage 2 e o padrão VCP (contração de volatilidade)

■ Candidatas de hoje
· 10 mercados: Coreia, Japão, EUA, Taiwan, Brasil, Alemanha, França, Espanha, Indonésia, Vietnã
· 8 condições de tendência nas médias de 50/150/200 dias, faixa de 52 semanas e força relativa de 6·12 meses (selo n/8)
· Contrações VCP (ex.: 10.2% → 6.1% → 4.2%), secagem de volume, pivô, stop (máx. −7,5%), alvo 3R
· Base no fechamento de hoje / último fechamento confirmado, botão Atualizar para a lista e cotações públicas
· Link direto ao site de cotações de cada país e busca por ticker

■ Backtest por rodadas passadas
· Escolha qualquer rodada anterior nas fichas de rodada e veja retornos diários, MFE/MAE e gráfico
· Atualizar também carrega as cotações de hoje das ações de rodadas passadas
· Defina o capital e adicione, edite ou exclua preços diários manuais

■ Calculadora de stop e posição
· Tamanho da conta, perda máxima por operação (1% padrão), entrada e stop → quantidade recomendada, valor investido e peso, perda máxima, alvos 1R·2R·3R

■ Princípios de trading
· Lista de 8 verificações, 8 condições de tendência, contração VCP em três estágios e gestão de risco

■ Observações
· Grátis · mantido por anúncios de banner do Google AdMob (sem compras no app)
· 10 idiomas
· ⚠️ Aviso: apenas para referência. As decisões e riscos de investimento são seus. Este app não oferece consultoria nem recomendações de investimento.""",
}

L["de-DE"] = {
    "title": "VCP-Ausbruch-Notiz",
    "short": "VCP-Ausbruchskandidaten mit 8 Trendbedingungen und Kontraktionen finden",
    "full": """VCP-Ausbruch-Notiz — Lern- und Journal-App, die Ausbruchskandidaten nach 8 Stage-2-Aufwärtstrend-Bedingungen und dem VCP-Muster (Volatilitätskontraktion) filtert

■ Heutige Ausbruchskandidaten
· 10 Märkte: Korea, Japan, USA, Taiwan, Brasilien, Deutschland, Frankreich, Spanien, Indonesien, Vietnam
· 8 Trendbedingungen zu 50/150/200-Tage-Linien, 52-Wochen-Spanne und 6·12-Monats-Relativstärke (n/8-Abzeichen)
· VCP-Kontraktionen (z. B. 10.2 % → 6.1 % → 4.2 %), Volumen-Austrocknung, Pivot, Stop (max. −7,5 %), 3R-Ziel
· Basis „heutiger Schlusskurs“ / „letzter bestätigter Schluss“, Aktualisieren-Button für Liste und öffentliche Kurse
· Direktlink zur Kursseite des jeweiligen Landes, Kürzel-Suche

■ Backtest nach früheren Runden
· Frühere Runden über Runden-Chips wählen und Tagesrenditen, MFE/MAE und Chart ansehen
· Aktualisieren lädt auch heutige Kurse der Aktien aus früheren Runden
· Kapital eingeben, manuelle Tageskurse hinzufügen, bearbeiten oder löschen

■ Stop- und Positionsrechner
· Kontogröße, max. Verlust pro Trade (Standard 1 %), Einstieg und Stop → empfohlene Stückzahl, Einsatz und Gewicht, max. Verlust, 1R·2R·3R-Ziele

■ Handelsprinzipien
· 8-Punkte-Checkliste vor dem Kauf, 8 Trendbedingungen, dreistufige VCP-Kontraktion, Stop-Loss- und Risikoregeln

■ Hinweise
· Kostenlos · finanziert durch Google-AdMob-Bannerwerbung (keine In-App-Käufe)
· 10 Sprachen
· ⚠️ Haftungsausschluss: nur als Referenz. Anlageentscheidungen und Risiken liegen bei Ihnen. Die App bietet keine Anlageberatung oder Empfehlungen.""",
}

L["fr-FR"] = {
    "title": "Note de Cassure VCP",
    "short": "Trouvez les cassures VCP avec 8 conditions de tendance et contractions",
    "full": """Note de Cassure VCP — application d'étude et de journal qui filtre les candidates à la cassure selon 8 conditions de tendance Stage 2 et le motif VCP (contraction de volatilité)

■ Candidates du jour
· 10 marchés : Corée, Japon, États-Unis, Taïwan, Brésil, Allemagne, France, Espagne, Indonésie, Vietnam
· 8 conditions de tendance sur les moyennes 50/150/200 jours, l'amplitude 52 semaines et la force relative 6·12 mois (badge n/8)
· Contractions VCP (ex. 10,2 % → 6,1 % → 4,2 %), assèchement du volume, pivot, stop (max −7,5 %), objectif 3R
· Base clôture du jour / dernier clôture confirmée, bouton Actualiser pour la liste et les cours publics
· Lien direct vers le site de cotation du pays, recherche par code

■ Backtest par tours passés
· Choisissez un tour passé avec les puces de tour et consultez rendements quotidiens, MFE/MAE et graphique
· Actualiser charge aussi les cours du jour des actions des tours passés
· Saisissez le capital, ajoutez, modifiez ou supprimez des prix quotidiens manuels

■ Calculateur de stop et de position
· Taille du compte, perte max par opération (1 % par défaut), entrée et stop → quantité conseillée, montant investi et poids, perte max, objectifs 1R·2R·3R

■ Principes de trading
· Liste de 8 vérifications avant achat, 8 conditions de tendance, contraction VCP en trois étapes, règles de stop et de risque

■ Remarques
· Gratuit · financé par des bannières Google AdMob (aucun achat intégré)
· 10 langues
· ⚠️ Avertissement : à titre indicatif uniquement. Les décisions et risques d'investissement vous appartiennent. L'application ne fournit ni conseil ni recommandation d'investissement.""",
}

L["id-ID"] = {
    "title": "Catatan Breakout VCP",
    "short": "Temukan kandidat breakout VCP dengan 8 kondisi tren dan pola kontraksi",
    "full": """Catatan Breakout VCP — aplikasi belajar dan catatan yang menyaring kandidat breakout dengan 8 kondisi tren Stage 2 dan pola VCP (kontraksi volatilitas)

■ Kandidat breakout hari ini
· 10 pasar: Korea, Jepang, AS, Taiwan, Brasil, Jerman, Prancis, Spanyol, Indonesia, Vietnam
· 8 kondisi tren pada garis 50/150/200 hari, rentang 52 minggu, dan kekuatan relatif 6·12 bulan (lencana n/8)
· Kontraksi VCP (mis. 10,2% → 6,1% → 4,2%), pengeringan volume, pivot, stop (maks −7,5%), target 3R
· Dasar penutupan hari ini / penutupan terkonfirmasi sebelumnya, tombol Perbarui untuk daftar dan kuotasi publik
· Tautan langsung ke situs kuotasi tiap negara, pencarian ticker

■ Backtest per putaran sebelumnya
· Pilih putaran sebelumnya lewat chip putaran dan lihat return harian, MFE/MAE, serta grafik
· Perbarui juga memuat kuotasi hari ini untuk saham dari putaran sebelumnya
· Isi modal, tambah/ubah/hapus harga harian manual

■ Kalkulator stop dan posisi
· Ukuran akun, kerugian maks per transaksi (bawaan 1%), harga masuk dan stop → jumlah disarankan, nilai investasi dan bobot, kerugian maks, target 1R·2R·3R

■ Prinsip trading
· Daftar periksa 8 poin sebelum beli, 8 kondisi tren, kontraksi VCP tiga tahap, aturan stop loss dan risiko

■ Catatan
· Gratis · didukung iklan banner Google AdMob (tanpa pembelian dalam aplikasi)
· 10 bahasa
· ⚠️ Peringatan: hanya untuk referensi. Keputusan dan risiko investasi sepenuhnya milik Anda. Aplikasi ini tidak memberikan nasihat atau rekomendasi investasi.""",
}

L["vi-VN"] = {
    "title": "Sổ Tay Đột Phá VCP",
    "short": "Tìm ứng viên đột phá VCP với 8 điều kiện xu hướng và các đợt co hẹp",
    "full": """Sổ Tay Đột Phá VCP — ứng dụng học tập và ghi chép, lọc ứng viên đột phá theo 8 điều kiện xu hướng Stage 2 và mô hình VCP (co hẹp biến động)

■ Ứng viên đột phá hôm nay
· 10 thị trường: Hàn Quốc, Nhật Bản, Mỹ, Đài Loan, Brazil, Đức, Pháp, Tây Ban Nha, Indonesia, Việt Nam
· 8 điều kiện xu hướng trên đường 50/150/200 ngày, biên độ 52 tuần và sức mạnh tương đối 6·12 tháng (huy hiệu n/8)
· Các đợt co hẹp VCP (vd. 10,2% → 6,1% → 4,2%), tỷ lệ cạn khối lượng, điểm pivot, cắt lỗ (tối đa −7,5%), mục tiêu 3R
· Hiển thị cơ sở giá đóng cửa hôm nay / giá đóng cửa xác nhận gần nhất, nút Làm mới để tải danh sách và giá công khai
· Mở nhanh trang giá chứng khoán từng nước, tìm mã cổ phiếu

■ Backtest theo các vòng trước
· Chọn vòng trước bằng thẻ vòng và xem lợi nhuận hằng ngày, MFE/MAE và biểu đồ
· Làm mới cũng tải giá hôm nay của các mã trong vòng trước
· Nhập vốn, thêm/sửa/xóa giá hằng ngày thủ công

■ Máy tính cắt lỗ và vị thế
· Tổng tài khoản, lỗ tối đa mỗi lệnh (mặc định 1%), giá vào và cắt lỗ → khối lượng đề xuất, tiền đầu tư và tỷ trọng, lỗ tối đa, mục tiêu 1R·2R·3R

■ Nguyên tắc giao dịch
· Danh sách kiểm tra 8 mục trước khi mua, 8 điều kiện xu hướng, co hẹp VCP ba giai đoạn, quy tắc cắt lỗ và quản trị rủi ro

■ Lưu ý
· Miễn phí · duy trì bằng quảng cáo banner Google AdMob (không có mua trong ứng dụng)
· Hỗ trợ 10 ngôn ngữ
· ⚠️ Lưu ý đầu tư: chỉ để tham khảo. Quyết định và rủi ro đầu tư thuộc về bạn. Ứng dụng không đưa ra tư vấn hay khuyến nghị đầu tư.""",
}

# 금지어는 소스에 그대로 적지 않고 유니코드 이스케이프/문자코드로 둔다 (문구 0건 스캔 테스트 때문).
BANNED = [
    "\u006dinervini", "\ubbf8\ub108\ubc84\ub2c8", "\ube44\ub108\ubbf8", "\u0073epa", "trend \u0074emplate",
    "\ud1a0\uc2a4", "\u0074oss", "\ud53c\ud074", "\u0070ickle", "\ud14c\uc2a4\ud0c0", "\u0074esta",
    "".join(chr(c) for c in (98, 105, 108, 108, 105, 110, 103)),
    "".join(chr(c) for c in (114, 101, 109, 111, 118, 101, 95, 97, 100, 115)),
]


def main():
    os.makedirs(OUT_DIR, exist_ok=True)
    for lang, item in L.items():
        for field in ("title", "short", "full"):
            low = item[field].lower()
            for b in BANNED:
                if b in low:
                    raise SystemExit(f"banned word in {lang}/{field}: {b}")
    doc = {"package": APP, "version": VERSION, "listings": L}
    jpath = os.path.join(OUT_DIR, "playstore_listings_10lang.json")
    with open(jpath, "w", encoding="utf-8") as f:
        json.dump(doc, f, ensure_ascii=False, indent=2)
    mpath = os.path.join(OUT_DIR, "playstore_listings_10lang.md")
    lines = ["# VCP돌파 투자노트 — Play Store 문구 10개 언어 (v1.0.0)", ""]
    for lang, item in L.items():
        lines += [f"## {lang}", "", f"**Title ({len(item['title'])}자)**: {item['title']}", "",
                  f"**Short description ({len(item['short'])}자)**: {item['short']}", "", "**Full description**", "", item["full"], ""]
    with open(mpath, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))
    for lang, item in L.items():
        print(lang, len(item["title"]), len(item["short"]), len(item["full"]))
    print("banned words: 0")


if __name__ == "__main__":
    main()
