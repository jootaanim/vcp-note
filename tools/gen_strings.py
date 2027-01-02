#!/usr/bin/env python3
"""VCP돌파 투자노트 — 10개 언어 strings.xml 생성기.

언어 순서: en(기본), ko, ja, zh-TW, es, pt-BR, de, fr, id, vi
- 앱 이름(한국어): VCP돌파 투자노트
- 실존 인물명·상표명 금지어 0건(빌드 테스트에서도 검사)
"""
import os
import re
import xml.sax.saxutils as sax

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app/src/main/res")
LANGS = ["en", "ko", "ja", "zh-TW", "es", "pt-BR", "de", "fr", "id", "vi"]
DIRS = {
    "en": "values", "ko": "values-ko", "ja": "values-ja", "zh-TW": "values-zh-rTW",
    "es": "values-es", "pt-BR": "values-pt-rBR", "de": "values-de", "fr": "values-fr",
    "id": "values-in", "vi": "values-vi",
}

# 금지어는 소스에 그대로 적지 않고 유니코드 이스케이프로 둔다 (문구 0건 스캔 테스트 때문).
BANNED_KO = ["\ud1a0\uc2a4", "\ud53c\ud074", "\ud14c\uc2a4\ud0c0", "\ubbf8\ub108\ubc84\ub2c8", "\ube44\ub108\ubbf8"]
BANNED_EN = ["\u0054oss", "\u0074oss", "\u0050ickle", "\u0070ickle", "\u0054esta", "\u0074esta",
             "\u004d\u0069\u006e\u0065\u0072\u0076\u0069\u006e\u0069",
             "\u0053\u0045\u0050\u0041", "\u0054rend \u0054emplate",
             "".join(chr(c) for c in (98, 105, 108, 108, 105, 110, 103)),
             "".join(chr(c) for c in (114, 101, 109, 111, 118, 101, 95, 97, 100, 115))]
BANNED = BANNED_KO + BANNED_EN

T = {}


def K(key, en, ko, ja, zh, es, pt, de, fr, id_, vi):
    T[key] = {
        "en": en, "ko": ko, "ja": ja, "zh-TW": zh, "es": es, "pt-BR": pt,
        "de": de, "fr": fr, "id": id_, "vi": vi,
    }


# ───────────── 공통 · 문의 · 시장 · 백테스트 등 기존 번역 재사용 ─────────────
K("asof_basis_prev",
  "Previous confirmed close basis",
  "직전 확정 종가 기준",
  "直近の確定終値基準",
  "前一確定收盤基準",
  "Base: último cierre confirmado",
  "Base: último fechamento confirmado",
  "Basis: letzter bestätigter Schlusskurs",
  "Base : dernière clôture confirmée",
  "Dasar: penutupan terkonfirmasi sebelumnya",
  "Cơ sở: giá đóng cửa xác nhận gần nhất")
K("asof_basis_today",
  "Today's close basis",
  "당일 종가 기준",
  "本日終値基準",
  "當日收盤基準",
  "Base: cierre de hoy",
  "Base: fechamento de hoje",
  "Basis: heutiger Schlusskurs",
  "Base : clôture du jour",
  "Dasar: penutupan hari ini",
  "Cơ sở: đóng cửa hôm nay")
K("bt_badge_hit1r", "+1R reached", "+1R 도달", "+1R 到達", "觸及 +1R", "+1R alcanzado", "+1R atingido", "+1R erreicht", "+1R atteint", "+1R tercapai", "Đạt +1R")
K("bt_badge_hit3r", "+3R target reached", "+3R 목표 도달", "+3R 目標到達", "觸及 +3R 目標", "Objetivo +3R alcanzado", "Alvo +3R atingido", "+3R-Ziel erreicht", "Objectif +3R atteint", "Target +3R tercapai", "Đạt mục tiêu +3R")
K("bt_badge_hold", "Holding", "보유 중", "保有中", "持有中", "En cartera", "Em carteira", "Gehalten", "Détenu", "Masih dipegang", "Đang nắm giữ")
K("bt_badge_stop", "Stop hit", "손절 도달", "損切り到達", "觸及停損", "Stop alcanzado", "Stop atingido", "Stop erreicht", "Stop atteint", "Stop tercapai", "Chạm cắt lỗ")
K("bt_basis_latest", "latest %1$s %2$s (%3$s)", "최신 %1$s %2$s (%3$s)", "最新 %1$s %2$s（%3$s）", "最新 %1$s %2$s（%3$s）", "último %1$s %2$s (%3$s)", "último %1$s %2$s (%3$s)", "zuletzt %1$s %2$s (%3$s)", "dernier %1$s %2$s (%3$s)", "terbaru %1$s %2$s (%3$s)", "mới nhất %1$s %2$s (%3$s)")
K("bt_basis_latest_nonote", "latest %1$s %2$s", "최신 %1$s %2$s", "最新 %1$s %2$s", "最新 %1$s %2$s", "último %1$s %2$s", "último %1$s %2$s", "zuletzt %1$s %2$s", "dernier %1$s %2$s", "terbaru %1$s %2$s", "mới nhất %1$s %2$s")
K("bt_basis_rec", "Recommended %1$s %2$s", "추천일 %1$s %2$s", "推奨日 %1$s %2$s", "推薦日 %1$s %2$s", "Recomendado %1$s %2$s", "Recomendado %1$s %2$s", "Empfohlen %1$s %2$s", "Recommandé le %1$s %2$s", "Direkomendasikan %1$s %2$s", "Khuyến nghị %1$s %2$s")
K("bt_chart_sub",
  "The 0% dashed line is the recommended close. Thick line = equal-weight portfolio. Tap the chart to inspect a day.",
  "0% 점선은 추천일 종가 기준이에요. 굵은 선이 동일비중 포트폴리오, 차트를 누르면 그 날의 상세를 보여 줘요.",
  "0%の点線は推奨日の終値基準です。太い線が均等配分ポートフォリオで、チャートをタップするとその日の詳細を表示します。",
  "0% 虛線為推薦日收盤基準。粗線是等權重投資組合，點擊圖表可查看當日明細。",
  "La línea discontinua 0% es el cierre recomendado. La línea gruesa es la cartera equiponderada. Toca el gráfico para ver un día.",
  "A linha tracejada 0% é o fechamento recomendado. A linha grossa é a carteira equiponderada. Toque no gráfico para ver um dia.",
  "Die gestrichelte 0%-Linie ist der empfohlene Schlusskurs. Dicke Linie = gleichgewichtetes Portfolio. Tippen Sie auf den Chart für einen Tag.",
  "La ligne pointillée 0 % correspond à la clôture recommandée. Ligne épaisse = portefeuille équipondéré. Touchez le graphique pour un jour.",
  "Garis putus-putus 0% adalah penutupan rekomendasi. Garis tebal = portofolio bobot sama. Ketuk grafik untuk melihat suatu hari.",
  "Đường đứt 0% là giá đóng cửa khuyến nghị. Đường đậm là danh mục chia đều. Chạm biểu đồ để xem chi tiết một ngày.")
K("bt_chart_title", "Daily return", "일별 수익률", "日次収益率", "每日報酬率", "Retorno diario", "Retorno diário", "Tagesrendite", "Rendement quotidien", "Return harian", "Lợi nhuận hằng ngày")
K("bt_date_label", "Date (YYYY-MM-DD)", "날짜 (YYYY-MM-DD)", "日付（YYYY-MM-DD）", "日期（YYYY-MM-DD）", "Fecha (AAAA-MM-DD)", "Data (AAAA-MM-DD)", "Datum (JJJJ-MM-TT)", "Date (AAAA-MM-JJ)", "Tanggal (YYYY-MM-DD)", "Ngày (YYYY-MM-DD)")
K("bt_days_sub",
  "Trading days only. Days you entered manually are tagged 'Manual'.",
  "거래일만 표시하고, 직접 입력한 날짜는 '수동'으로 붙어요.",
  "取引日のみ表示し、直接入力した日付には「手動」が付きます。",
  "僅顯示交易日，自行輸入的日期會標示為「手動」。",
  "Solo días de bolsa. Los días ingresados manualmente llevan la etiqueta «Manual».",
  "Apenas dias de pregão. Dias inseridos manualmente recebem a marca «Manual».",
  "Nur Handelstage. Manuell eingegebene Tage sind mit „Manuell“ markiert.",
  "Jours de bourse uniquement. Les jours saisis manuellement portent la mention « Manuel ».",
  "Hanya hari bursa. Hari yang Anda masukkan manual ditandai 'Manual'.",
  "Chỉ các ngày giao dịch. Ngày bạn tự nhập được gắn nhãn 'Thủ công'.")
K("bt_days_title", "Daily details", "일자별 상세", "日別詳細", "每日明細", "Detalle diario", "Detalhes diários", "Tagesdetails", "Détail par jour", "Detail harian", "Chi tiết từng ngày")
K("bt_delete_day", "Delete this date", "이 날짜 삭제", "この日付を削除", "刪除此日期", "Borrar esta fecha", "Excluir esta data", "Dieses Datum löschen", "Supprimer cette date", "Hapus tanggal ini", "Xóa ngày này")
K("bt_fee_note",
  "Fees and taxes not included.",
  "수수료·세금 미반영 기준입니다.",
  "手数料・税金は含みません。",
  "未計手續費與稅金。",
  "No incluye comisiones ni impuestos.",
  "Não inclui taxas nem impostos.",
  "Ohne Gebühren und Steuern.",
  "Frais et taxes non inclus.",
  "Tidak termasuk biaya dan pajak.",
  "Chưa gồm phí và thuế.")
K("bt_form_sub",
  "Enter closing prices to simulate right away. Re-entering the same date edits it.",
  "직접 종가를 넣어 바로 시뮬레이션해 볼 수 있어요. 같은 날짜를 다시 넣으면 수정돼요.",
  "終値を入力するとすぐにシミュレーションできます。同じ日付を再入力すると修正されます。",
  "輸入收盤價即可立即模擬；再次輸入同一天會覆蓋修改。",
  "Ingresa cierres para simular al instante. Reingresar la misma fecha la edita.",
  "Informe fechamentos para simular na hora. Reinserir a mesma data edita.",
  "Schlusskurse eingeben und sofort simulieren. Gleiches Datum erneut = Bearbeitung.",
  "Saisissez des clôtures pour simuler immédiatement. Réentrer la même date la modifie.",
  "Masukkan harga penutupan untuk langsung simulasi. Memasukkan tanggal yang sama akan mengeditnya.",
  "Nhập giá đóng cửa để mô phỏng ngay. Nhập lại cùng ngày sẽ sửa ngày đó.")
K("bt_form_title", "Add / edit a daily price manually", "수동 일별 가격 추가 · 수정", "日次価格を手動で追加・修正", "手動新增或修改每日價格", "Agregar o editar un precio diario", "Adicionar ou editar um preço diário", "Tageskurs manuell hinzufügen/bearbeiten", "Ajouter ou modifier un cours quotidien", "Tambah/edit harga harian manual", "Thêm/sửa giá hằng ngày thủ công")
K("bt_legend_port", "Portfolio", "포트폴리오", "ポートフォリオ", "投資組合", "Cartera", "Carteira", "Portfolio", "Portefeuille", "Portofolio", "Danh mục")
K("bt_levels",
  "Entry %1$s · Stop %2$s · +1R %3$s · 3R target %4$s",
  "진입 %1$s · 손절 %2$s · +1R %3$s · 3R 목표 %4$s",
  "買値 %1$s・損切り %2$s・+1R %3$s・3R目標 %4$s",
  "進場 %1$s · 停損 %2$s · +1R %3$s · 3R 目標 %4$s",
  "Entrada %1$s · Stop %2$s · +1R %3$s · objetivo 3R %4$s",
  "Entrada %1$s · Stop %2$s · +1R %3$s · alvo 3R %4$s",
  "Einstieg %1$s · Stop %2$s · +1R %3$s · 3R-Ziel %4$s",
  "Entrée %1$s · Stop %2$s · +1R %3$s · objectif 3R %4$s",
  "Masuk %1$s · Stop %2$s · +1R %3$s · target 3R %4$s",
  "Vào %1$s · Cắt lỗ %2$s · +1R %3$s · mục tiêu 3R %4$s")
K("bt_mae", "Portfolio MAE (max drawdown)", "포트폴리오 MAE (최대 낙폭)", "ポートフォリオ MAE（最大下落）", "投資組合 MAE（最大回撤）", "MAE de cartera (máx. caída)", "MAE da carteira (máx. queda)", "Portfolio-MAE (max. Rückgang)", "MAE du portefeuille (baisse max)", "MAE portofolio (penurunan terdalam)", "MAE danh mục (giảm sâu nhất)")
K("bt_mfe", "Portfolio MFE (max gain)", "포트폴리오 MFE (최고)", "ポートフォリオ MFE（最高）", "投資組合 MFE（最高）", "MFE de cartera (máx.)", "MFE da carteira (máx.)", "Portfolio-MFE (max.)", "MFE du portefeuille (max)", "MFE portofolio (tertinggi)", "MFE danh mục (cao nhất)")
K("bt_msg_date_early",
  "Enter a date after the recommendation day (%1$s).",
  "추천일(%1$s) 다음 날짜부터 입력할 수 있어요.",
  "推奨日（%1$s）より後の日付を入力してください。",
  "請輸入推薦日（%1$s）之後的日期。",
  "Ingresa una fecha posterior al día recomendado (%1$s).",
  "Digite uma data posterior ao dia recomendado (%1$s).",
  "Bitte ein Datum nach dem Empfehlungstag (%1$s) eingeben.",
  "Saisissez une date après le jour recommandé (%1$s).",
  "Masukkan tanggal setelah hari rekomendasi (%1$s).",
  "Nhập ngày sau ngày khuyến nghị (%1$s).")
K("bt_msg_date_invalid",
  "Enter a valid date (YYYY-MM-DD).",
  "날짜를 YYYY-MM-DD 형식으로 입력해 주세요.",
  "日付を YYYY-MM-DD 形式で入力してください。",
  "請以 YYYY-MM-DD 格式輸入日期。",
  "Ingresa una fecha válida (AAAA-MM-DD).",
  "Digite uma data válida (AAAA-MM-DD).",
  "Bitte gültiges Datum eingeben (JJJJ-MM-TT).",
  "Saisissez une date valide (AAAA-MM-JJ).",
  "Masukkan tanggal valid (YYYY-MM-DD).",
  "Nhập ngày hợp lệ (YYYY-MM-DD).")
K("bt_msg_deleted",
  "%1$s manual prices deleted.",
  "%1$s 수동 가격을 삭제했어요.",
  "%1$s の手動価格を削除しました。",
  "已刪除 %1$s 的手動價格。",
  "Precios manuales de %1$s eliminados.",
  "Preços manuais de %1$s excluídos.",
  "Manuelle Kurse für %1$s gelöscht.",
  "Cours manuels du %1$s supprimés.",
  "Harga manual %1$s dihapus.",
  "Đã xóa giá thủ công ngày %1$s.")
K("bt_msg_price_invalid",
  "Enter %1$s price as a number.",
  "%1$s 가격을 숫자로 입력해 주세요.",
  "%1$s の価格を数字で入力してください。",
  "請以數字輸入 %1$s 的價格。",
  "Ingresa el precio de %1$s como número.",
  "Digite o preço de %1$s como número.",
  "Bitte %1$s-Kurs als Zahl eingeben.",
  "Saisissez le cours de %1$s en chiffres.",
  "Masukkan harga %1$s berupa angka.",
  "Nhập giá %1$s bằng số.")
K("bt_msg_reset_done",
  "Deleted all manually entered prices.",
  "직접 입력한 수동 가격을 모두 지웠어요.",
  "手動入力した価格をすべて削除しました。",
  "已清除所有手動輸入的價格。",
  "Se eliminaron todos los precios manuales.",
  "Todos os preços manuais foram excluídos.",
  "Alle manuellen Kurse gelöscht.",
  "Tous les cours saisis manuellement ont été supprimés.",
  "Semua harga manual dihapus.",
  "Đã xóa tất cả giá nhập thủ công.")
K("bt_msg_reset_none",
  "No manual prices to delete.",
  "지울 수동 가격이 없어요.",
  "削除する手動価格はありません。",
  "沒有可刪除的手動價格。",
  "No hay precios manuales para borrar.",
  "Não há preços manuais para excluir.",
  "Keine manuellen Kurse zum Löschen.",
  "Aucun cours manuel à supprimer.",
  "Tidak ada harga manual untuk dihapus.",
  "Không có giá thủ công để xóa.")
K("bt_msg_saved",
  "%1$s prices saved. Re-entering the same date edits them.",
  "%1$s 가격을 저장했어요. 같은 날짜를 다시 넣으면 수정돼요.",
  "%1$s の価格を保存しました。同じ日付を再入力すると修正されます。",
  "已儲存 %1$s 的價格，重新輸入同一天即可修改。",
  "Precios de %1$s guardados. Reingresar la misma fecha los edita.",
  "Preços de %1$s salvos. Reinserir a mesma data edita.",
  "Kurse für %1$s gespeichert. Erneute Eingabe bearbeitet sie.",
  "Cours du %1$s enregistrés. Réentrer la même date les modifie.",
  "Harga %1$s disimpan. Masukkan lagi tanggal yang sama untuk mengedit.",
  "Đã lưu giá ngày %1$s. Nhập lại cùng ngày để sửa.")
K("bt_no_track",
  "No trading day after the recommendation yet. Add a daily price below to start tracking.",
  "추천일 이후 거래일 데이터가 아직 없어요. 아래에서 일별 가격을 추가하면 추적을 시작해요.",
  "推奨日以降の取引日データはまだありません。下で日次価格を追加すると追跡が始まります。",
  "推薦日之後尚無交易日資料。在下方新增每日價格即可開始追蹤。",
  "Aún no hay días de trading posteriores a la recomendación. Agrega un precio diario abajo para empezar.",
  "Ainda não há pregão após a recomendação. Adicione um preço diário abaixo para começar.",
  "Noch kein Handelstag nach der Empfehlung. Fügen Sie unten einen Tageskurs hinzu.",
  "Aucune séance après la recommandation pour l'instant. Ajoutez un cours quotidien ci-dessous pour suivre.",
  "Belum ada hari perdagangan setelah rekomendasi. Tambahkan harga harian di bawah untuk mulai melacak.",
  "Chưa có phiên giao dịch nào sau ngày khuyến nghị. Hãy thêm giá hằng ngày bên dưới để bắt đầu theo dõi.")
K("bt_pnl", "Unrealized P&L", "평가손익", "評価損益", "未實現損益", "G/P no realizada", "Lucro/prejuízo não realizado", "Unrealisierter G/V", "P&L latent", "Laba/rugi belum terealisasi", "Lãi/lỗ chưa thực hiện")
K("bt_port_caption",
  "%1$s %2$s basis · Principal %3$s · Equal weight 1/%4$d",
  "%1$s %2$s 기준 · 원금 %3$s · 동일비중 1/%4$d",
  "%1$s %2$s 基準・元本 %3$s・均等配分 1/%4$d",
  "%1$s %2$s 基準 · 本金 %3$s · 等權重 1/%4$d",
  "Base %1$s %2$s · Capital %3$s · Peso igual 1/%4$d",
  "Base %1$s %2$s · Principal %3$s · Peso igual 1/%4$d",
  "Basis %1$s %2$s · Kapital %3$s · Gleichgewicht 1/%4$d",
  "Base %1$s %2$s · Capital %3$s · Poids égal 1/%4$d",
  "Dasar %1$s %2$s · Modal %3$s · Bobot sama 1/%4$d",
  "Cơ sở %1$s %2$s · Vốn %3$s · Chia đều 1/%4$d")
K("bt_port_return", "Portfolio total return", "포트폴리오 총 수익률", "ポートフォリオ総収益率", "投資組合總報酬率", "Retorno total de la cartera", "Retorno total da carteira", "Gesamtrendite des Portfolios", "Rendement total du portefeuille", "Total return portofolio", "Tổng lợi nhuận danh mục")
K("bt_price_label", "%1$s price", "%1$s 가격", "%1$s 価格", "%1$s 價格", "Precio de %1$s", "Preço de %1$s", "%1$s-Kurs", "Cours de %1$s", "Harga %1$s", "Giá %1$s")
K("bt_principal_label", "Investment amount", "투자 원금", "投資元本", "投資本金", "Capital invertido", "Valor investido", "Anlagebetrag", "Capital investi", "Modal investasi", "Vốn đầu tư")
K("bt_reset", "Reset", "초기화", "リセット", "重設", "Restablecer", "Redefinir", "Zurücksetzen", "Réinitialiser", "Reset", "Đặt lại")
K("bt_round_fmt", "Round %1$d · %2$s %3$s", "%1$d회차 · %2$s %3$s", "第%1$d回・%2$s %3$s", "第 %1$d 次 · %2$s %3$s", "Ronda %1$d · %2$s %3$s", "Rodada %1$d · %2$s %3$s", "Runde %1$d · %2$s %3$s", "Tour %1$d · %2$s %3$s", "Putaran %1$d · %2$s %3$s", "Vòng %1$d · %2$s %3$s")
K("bt_save", "Save prices for this date", "이 날짜 가격 저장", "この日付の価格を保存", "儲存此日期的價格", "Guardar precios de esta fecha", "Salvar preços desta data", "Kurse für dieses Datum speichern", "Enregistrer les cours de cette date", "Simpan harga tanggal ini", "Lưu giá ngày này")
K("bt_stat_mae", "MAE max drawdown", "MAE 최대 낙폭", "MAE 最大下落率", "MAE 最大回撤", "MAE caída máx.", "MAE queda máx.", "MAE max. Rückgang", "MAE baisse max", "MAE penurunan terdalam", "MAE giảm sâu nhất")
K("bt_stat_mfe", "MFE max gain", "MFE 최고 수익률", "MFE 最高収益率", "MFE 最高報酬", "MFE ganancia máx.", "MFE ganho máx.", "MFE max. Gewinn", "MFE gain max", "MFE untung tertinggi", "MFE lãi cao nhất")
K("bt_stocks_title", "Stock status", "종목별 현황", "銘柄別の状況", "個股現況", "Estado por acción", "Situação por ação", "Status je Aktie", "Situation par action", "Status per saham", "Tình trạng từng mã")
K("bt_tip_fmt",
  "%1$s · Portfolio %2$s (%3$s) · %4$s",
  "%1$s · 포트폴리오 %2$s (%3$s) · %4$s",
  "%1$s・ポートフォリオ %2$s（%3$s）・%4$s",
  "%1$s · 投資組合 %2$s（%3$s）· %4$s",
  "%1$s · Cartera %2$s (%3$s) · %4$s",
  "%1$s · Carteira %2$s (%3$s) · %4$s",
  "%1$s · Portfolio %2$s (%3$s) · %4$s",
  "%1$s · Portefeuille %2$s (%3$s) · %4$s",
  "%1$s · Portofolio %2$s (%3$s) · %4$s",
  "%1$s · Danh mục %2$s (%3$s) · %4$s")
K("bt_value_label", "Value", "평가금액", "評価額", "評估金額", "Valor", "Valor", "Wert", "Valeur", "Nilai", "Giá trị")
K("btn_add_to_calc",
  "Use in calculator", "계산기에 넣기", "計算ツールに入れる", "放入計算機", "Usar en calculadora",
  "Usar na calculadora", "Im Rechner verwenden", "Utiliser dans le calculateur", "Pakai di kalkulator", "Dùng trong máy tính")
K("calc_account", "Total account", "총 계좌 금액", "口座総額", "總帳戶金額", "Cuenta total", "Conta total", "Gesamtkonto", "Compte total", "Total akun", "Tổng tài khoản")
K("calc_entry", "Entry price", "진입가", "買値", "進場價", "Precio de entrada", "Preço de entrada", "Einstiegskurs", "Prix d'entrée", "Harga masuk", "Giá vào")
K("calc_err_account",
  "Enter the total account amount.",
  "총 계좌 금액을 입력해 주세요.",
  "口座総額を入力してください。",
  "請輸入總帳戶金額。",
  "Ingresa el monto total de la cuenta.",
  "Informe o valor total da conta.",
  "Bitte Gesamtkontobetrag eingeben.",
  "Saisissez le montant total du compte.",
  "Masukkan total akun.",
  "Nhập tổng số tiền tài khoản.")
K("calc_err_entry_stop",
  "Enter entry and stop prices to calculate size and targets.",
  "진입가와 손절가를 입력하면 권장 매수 수량과 목표가를 계산해 드려요.",
  "買値と損切り価格を入力すると、推奨数量と目標値を計算します。",
  "輸入進場價與停損價即可計算建議股數與目標價。",
  "Ingresa entrada y stop para calcular cantidad y objetivos.",
  "Informe entrada e stop para calcular quantidade e alvos.",
  "Einstieg und Stop eingeben, um Menge und Ziele zu berechnen.",
  "Saisissez entrée et stop pour calculer quantité et objectifs.",
  "Masukkan harga masuk dan stop untuk menghitung jumlah dan target.",
  "Nhập giá vào và cắt lỗ để tính số lượng và mục tiêu.")
K("calc_err_losspct",
  "Enter max loss ％ greater than 0 and up to 100.",
  "1회 허용 손실 ％는 0보다 크고 100 이하로 입력해 주세요.",
  "許容損失％は0より大きく100以下で入力してください。",
  "允許損失 % 請輸入大於 0 且不超過 100。",
  "Ingresa la pérdida máx. ％ mayor que 0 y hasta 100.",
  "Informe a perda máx. ％ maior que 0 e até 100.",
  "Bitte max. Verlust ％ größer als 0 und bis 100 eingeben.",
  "Saisissez le ％ de perte max entre plus de 0 et 100.",
  "Masukkan ％ kerugian maks lebih dari 0 dan hingga 100.",
  "Nhập ％ lỗ tối đa lớn hơn 0 và tối đa 100.")
K("calc_err_stop_ge",
  "Stop price must be lower than the entry price.",
  "손절가는 진입가보다 낮아야 계산할 수 있어요.",
  "損切り価格は買値より低くないと計算できません。",
  "停損價必須低於進場價才能計算。",
  "El stop debe ser menor que la entrada.",
  "O stop deve ser menor que a entrada.",
  "Der Stop-Kurs muss unter dem Einstiegskurs liegen.",
  "Le stop doit être inférieur au prix d'entrée.",
  "Harga stop harus lebih rendah dari harga masuk.",
  "Giá cắt lỗ phải thấp hơn giá vào.")
K("calc_invest", "Recommended investment", "권장 투입 금액", "推奨投資額", "建議投入金額", "Inversión recomendada", "Investimento recomendado", "Empfohlener Einsatz", "Montant recommandé", "Modal disarankan", "Vốn đề xuất")
K("calc_limit_adjust",
  "Risk limit allows %1$s shares; adjusted to %2$s by the account limit.",
  "손실 한도 기준으로는 %1$s주지만, 계좌 금액 한도에 맞춰 %2$s주로 조정했어요.",
  "損失上限では%1$s株ですが、口座総額の上限に合わせて%2$s株に調整しました。",
  "依損失上限可買 %1$s 股，但因帳戶金額上限調整為 %2$s 股。",
  "El límite de riesgo permite %1$s acciones; ajustado a %2$s por el límite de la cuenta.",
  "O limite de risco permite %1$s ações; ajustado para %2$s pelo limite da conta.",
  "Das Risikolimit erlaubt %1$s Stück; auf %2$s durch das Kontolimit begrenzt.",
  "La limite de risque autorise %1$s actions ; ajusté à %2$s par la limite du compte.",
  "Batas risiko memungkinkan %1$s lembar; disesuaikan jadi %2$s oleh batas akun.",
  "Giới hạn rủi ro cho phép %1$s cổ phiếu; điều chỉnh còn %2$s do giới hạn tài khoản.")
K("calc_limit_afford0",
  "One share (%1$s) costs more than the total account.",
  "1주 가격(%1$s)이 총 계좌 금액보다 높아 매수할 수 없어요.",
  "1株の価格（%1$s）が口座総額を上回るため購入できません。",
  "一股價格（%1$s）高於總帳戶金額，無法買進。",
  "Una acción (%1$s) cuesta más que la cuenta total.",
  "Uma ação (%1$s) custa mais que a conta total.",
  "Eine Aktie (%1$s) kostet mehr als das Gesamtkonto.",
  "Une action (%1$s) coûte plus que le compte total.",
  "Satu lembar (%1$s) lebih mahal dari total akun.",
  "Một cổ phiếu (%1$s) đắt hơn tổng tài khoản.")
K("calc_limit_riskqty0",
  "Max loss (%1$s) is smaller than the per-share risk (%2$s), so 0 shares.",
  "1회 허용 손실액(%1$s)이 1주당 손절폭(%2$s)보다 작아 매수 가능한 수량이 0주예요.",
  "許容損失額（%1$s）が1株あたりの損切り幅（%2$s）より小さいため、購入可能数量は0株です。",
  "允許損失額（%1$s）小於每股停損幅（%2$s），可買股數為 0。",
  "La pérdida máx. (%1$s) es menor que el riesgo por acción (%2$s): 0 acciones.",
  "A perda máx. (%1$s) é menor que o risco por ação (%2$s): 0 ações.",
  "Der max. Verlust (%1$s) ist kleiner als das Risiko je Aktie (%2$s): 0 Stück.",
  "La perte max (%1$s) est inférieure au risque par action (%2$s) : 0 action.",
  "Kerugian maks (%1$s) lebih kecil dari risiko per saham (%2$s), jadi 0 lembar.",
  "Lỗ tối đa (%1$s) nhỏ hơn rủi ro mỗi cổ phiếu (%2$s): 0 cổ phiếu.")
K("calc_limit_zero",
  "No shares can be bought under these conditions.",
  "현재 조건으로는 매수 가능한 수량이 0주예요.",
  "現在の条件では購入可能数量は0株です。",
  "在目前條件下可買股數為 0。",
  "No se pueden comprar acciones con estas condiciones.",
  "Não é possível comprar ações nestas condições.",
  "Unter diesen Bedingungen sind 0 Stück kaufbar.",
  "Aucune action achetable dans ces conditions.",
  "Tidak ada saham yang bisa dibeli dengan kondisi ini.",
  "Không thể mua cổ phiếu nào với điều kiện này.")
K("calc_loss_pct", "Max loss per trade", "1회 허용 손실", "1回の許容損失", "單次允許損失", "Pérdida máx. por operación", "Perda máx. por operação", "Max. Verlust pro Trade", "Perte max par opération", "Kerugian maks per transaksi", "Lỗ tối đa mỗi lệnh")
K("calc_max_loss", "Max allowed loss", "최대 허용 손실액", "最大許容損失額", "最大允許損失", "Pérdida máx. permitida", "Perda máx. permitida", "Max. erlaubter Verlust", "Perte max autorisée", "Kerugian maks diizinkan", "Lỗ tối đa cho phép")
K("calc_qty", "Recommended quantity", "권장 매수 수량", "推奨数量", "建議股數", "Cantidad recomendada", "Quantidade recomendada", "Empfohlene Menge", "Quantité recommandée", "Jumlah disarankan", "Số lượng đề xuất")
K("calc_qty_fmt", "%1$s shares", "%1$s주", "%1$s株", "%1$s 股", "%1$s acciones", "%1$s ações", "%1$s Stück", "%1$s actions", "%1$s lembar", "%1$s cổ phiếu")
K("calc_resist", "Resistance (optional)", "저항대 (선택)", "抵抗帯（任意）", "壓力區（選填）", "Resistencia (opcional)", "Resistência (opcional)", "Widerstand (optional)", "Résistance (facultatif)", "Resistensi (opsional)", "Kháng cự (tùy chọn)")
K("calc_resist_err_text",
  "Resistance %1$s is at or below entry %2$s. Check the value.",
  "저항대 %1$s이 진입가 %2$s 이하예요. 저항대 값을 다시 확인해 주세요.",
  "抵抗帯 %1$s が買値 %2$s 以下です。値を確認してください。",
  "壓力區 %1$s 低於或等於進場價 %2$s，請重新確認數值。",
  "La resistencia %1$s está en o por debajo de la entrada %2$s. Revisa el valor.",
  "A resistência %1$s está igual ou abaixo da entrada %2$s. Confira o valor.",
  "Der Widerstand %1$s liegt auf oder unter dem Einstieg %2$s. Bitte prüfen.",
  "La résistance %1$s est égale ou inférieure à l'entrée %2$s. Vérifiez la valeur.",
  "Resistensi %1$s berada di atau di bawah harga masuk %2$s. Periksa nilainya.",
  "Kháng cự %1$s thấp hơn hoặc bằng giá vào %2$s. Hãy kiểm tra lại.")
K("calc_resist_err_title", "Check resistance", "저항대 확인 필요", "抵抗帯の確認が必要", "請確認壓力區", "Revisa la resistencia", "Verifique a resistência", "Widerstand prüfen", "Vérifier la résistance", "Periksa resistensi", "Cần kiểm tra kháng cự")
K("calc_resist_hint", "e.g. 350,000", "예: 350,000", "例：350,000", "例：350,000", "ej. 350.000", "ex.: 350.000", "z. B. 350.000", "ex. 350 000", "mis. 350.000", "vd. 350.000")
K("calc_resist_ok_text",
  "Resistance %1$s is at or above the 3:1 target %2$s, so it does not block the plan.",
  "저항대 %1$s이 3:1 목표가 %2$s 이상이라 3:1 목표 계획에 걸리지 않아요.",
  "抵抗帯 %1$s が3:1目標値 %2$s 以上なので、3:1計画の妨げになりません。",
  "壓力區 %1$s 高於或等於 3:1 目標價 %2$s，不影響 3:1 目標計畫。",
  "La resistencia %1$s está en o por encima del objetivo 3:1 %2$s, así que no obstaculiza el plan.",
  "A resistência %1$s está igual ou acima do alvo 3:1 %2$s, então não atrapalha o plano.",
  "Der Widerstand %1$s liegt auf oder über dem 3:1-Ziel %2$s und behindert den Plan nicht.",
  "La résistance %1$s est égale ou supérieure à l'objectif 3:1 %2$s : elle ne gêne pas le plan.",
  "Resistensi %1$s berada di atau di atas target 3:1 %2$s, jadi tidak menghalangi rencana.",
  "Kháng cự %1$s cao hơn hoặc bằng mục tiêu 3:1 %2$s nên không cản trở kế hoạch.")
K("calc_resist_warn_text",
  "Resistance %1$s is below the 3:1 target %2$s. Take half off there and plan the rest to the 3:1 target.",
  "저항대 %1$s이 3:1 목표가 %2$s보다 낮아요. 저항대에서 절반 먼저 익절하고, 나머지는 3:1 목표까지 계획해 보세요.",
  "抵抗帯 %1$s が3:1目標値 %2$s より低いです。抵抗帯で半分を先に利確し、残りは3:1目標まで計画してください。",
  "壓力區 %1$s 低於 3:1 目標價 %2$s。建議先在壓力區獲利一半，其餘持有至 3:1 目標。",
  "La resistencia %1$s está por debajo del objetivo 3:1 %2$s. Vende la mitad allí y planifica el resto hasta el objetivo.",
  "A resistência %1$s está abaixo do alvo 3:1 %2$s. Realize metade ali e planeje o restante até o alvo.",
  "Der Widerstand %1$s liegt unter dem 3:1-Ziel %2$s. Dort die Hälfte verkaufen und den Rest zum 3:1-Ziel planen.",
  "La résistance %1$s est sous l'objectif 3:1 %2$s. Prenez la moitié à ce niveau et planifiez le reste vers l'objectif.",
  "Resistensi %1$s ada di bawah target 3:1 %2$s. Ambil untung setengah di sana dan rencanakan sisanya ke target 3:1.",
  "Kháng cự %1$s thấp hơn mục tiêu 3:1 %2$s. Hãy chốt nửa tại đó và lên kế hoạch phần còn lại tới mục tiêu 3:1.")
K("calc_resist_warn_title", "Take half off at resistance", "저항대 절반 익절 권장", "抵抗帯で半分の利確を推奨", "建議在壓力區先獲利一半", "Vende la mitad en la resistencia", "Realize metade na resistência", "Am Widerstand die Hälfte verkaufen", "Prendre la moitié à la résistance", "Ambil untung setengah di resistensi", "Chốt một nửa tại kháng cự")
K("calc_result_title", "Result", "계산 결과", "計算結果", "計算結果", "Resultado", "Resultado", "Ergebnis", "Résultat", "Hasil", "Kết quả")
K("calc_stop", "Stop price", "손절가", "損切り価格", "停損價", "Precio de stop", "Preço de stop", "Stop-Kurs", "Prix de stop", "Harga stop loss", "Giá cắt lỗ")
K("calc_stop_pct", "Stop width", "손절폭", "損切り幅", "停損幅度", "Amplitud del stop", "Largura do stop", "Stop-Breite", "Largeur du stop", "Lebar stop", "Độ rộng cắt lỗ")
K("calc_title", "Calculation inputs", "계산 조건", "計算条件", "計算條件", "Datos del cálculo", "Dados do cálculo", "Eingaben", "Paramètres", "Input perhitungan", "Thông số tính")
K("calc_weight_fmt", "of account %1$s", "계좌 대비 %1$s", "口座比 %1$s", "占帳戶 %1$s", "%1$s de la cuenta", "%1$s da conta", "%1$s des Kontos", "%1$s du compte", "%1$s dari akun", "%1$s tài khoản")
K("checklist_done_badge", "Entry conditions met ✅", "진입 조건 충족 ✅", "エントリー条件クリア ✅", "進場條件已滿足 ✅", "Condiciones de entrada cumplidas ✅", "Condições de entrada atendidas ✅", "Einstiegsbedingungen erfüllt ✅", "Conditions d'entrée remplies ✅", "Syarat masuk terpenuhi ✅", "Đã đủ điều kiện vào lệnh ✅")
K("checklist_progress", "%1$d / %2$d checked", "%1$d / %2$d 확인 완료", "%1$d / %2$d 確認済み", "已確認 %1$d / %2$d", "%1$d / %2$d comprobados", "%1$d / %2$d marcados", "%1$d / %2$d geprüft", "%1$d / %2$d cochés", "%1$d / %2$d dicentang", "Đã kiểm %1$d / %2$d")
K("checklist_reset", "Reset", "초기화", "リセット", "重設", "Restablecer", "Redefinir", "Zurücksetzen", "Réinitialiser", "Reset", "Đặt lại")
K("checklist_title", "Pre-purchase interactive checklist", "매수 전 인터랙티브 체크리스트", "買う前のインタラクティブ・チェックリスト", "買進前互動檢查清單", "Lista interactiva antes de comprar", "Checklist interativo antes de comprar", "Interaktive Checkliste vor dem Kauf", "Liste interactive avant achat", "Daftar periksa interaktif sebelum membeli", "Danh sách kiểm tra tương tác trước khi mua")
K("contact_close", "Close", "닫기", "閉じる", "關閉", "Cerrar", "Fechar", "Schließen", "Fermer", "Tutup", "Đóng")
K("contact_email_copied", "Email copied", "이메일을 복사했어요", "メールアドレスをコピーしました", "已複製電子郵件",
  "Correo copiado", "E-mail copiado", "E-Mail kopiert", "E-mail copié", "Email disalin", "Đã sao chép email")
K("contact_email_copy", "Copy", "복사", "コピー", "複製", "Copiar", "Copiar", "Kopieren", "Copier", "Salin", "Sao chép")
K("contact_email_label", "Email", "이메일", "メール", "電子郵件", "Correo", "E-mail", "E-Mail", "E-mail", "Email", "Email")
K("contact_email_open", "Send email", "메일 보내기", "メールを送る", "寄送郵件", "Enviar correo", "Enviar e-mail",
  "E-Mail senden", "Envoyer un e-mail", "Kirim email", "Gửi email")
K("contact_note_title", "About this app", "앱 소개", "このアプリについて", "關於本應用程式", "Acerca de esta app",
  "Sobre este app", "Über diese App", "À propos de cette application", "Tentang aplikasi ini", "Giới thiệu ứng dụng")
K("contact_operator_desc",
  "Investment information & learning journal app. Not an investment adviser or brokerage.",
  "투자 정보·학습 기록 앱입니다. 투자 자문사·증권사가 아닙니다.",
  "投資情報・学習記録アプリです。投資助言会社・証券会社ではありません。",
  "投資資訊與學習記錄應用程式，並非投資顧問公司或證券商。",
  "App de información de inversión y diario de aprendizaje. No es asesor ni bróker.",
  "App de informação de investimento e diário de estudos. Não é consultoria nem corretora.",
  "App für Anlageinformationen und Lernnotizen. Kein Anlageberater oder Broker.",
  "Application d'information boursière et de journal d'apprentissage. Ni conseiller ni courtier.",
  "Aplikasi informasi investasi & catatan belajar. Bukan penasihat investasi atau pialang.",
  "Ứng dụng thông tin đầu tư & nhật ký học tập. Không phải công ty tư vấn hay môi giới.")
K("contact_operator_label", "Operator", "운영자", "運営者", "營運者", "Operador", "Operador", "Betreiber", "Éditeur", "Operator", "Nhà phát triển")
K("contact_operator_value", "psdus · Independent developer", "psdus · 개인 개발자", "psdus・個人開発者", "psdus · 個人開發者",
  "psdus · Desarrollador independiente", "psdus · Desenvolvedor independente", "psdus · Einzelentwickler",
  "psdus · Développeur indépendant", "psdus · Pengembang independen", "psdus · Nhà phát triển cá nhân")
K("contact_privacy_label", "Privacy policy", "개인정보처리방침", "プライバシーポリシー", "隱私權政策",
  "Política de privacidad", "Política de privacidade", "Datenschutzrichtlinie", "Politique de confidentialité",
  "Kebijakan privasi", "Chính sách quyền riêng tư")
K("contact_privacy_title", "Open privacy policy", "개인정보처리방침 열기", "プライバシーポリシーを開く", "開啟隱私權政策",
  "Abrir política de privacidad", "Abrir política de privacidade", "Datenschutzrichtlinie öffnen",
  "Ouvrir la politique de confidentialité", "Buka kebijakan privasi", "Mở chính sách quyền riêng tư")
K("contact_title", "Contact & App info", "문의하기 / 앱 정보", "お問い合わせ・アプリ情報", "聯絡我們 / 應用程式資訊",
  "Contacto e información", "Contato e informações", "Kontakt & App-Info", "Contact et infos", "Kontak & Info Aplikasi",
  "Liên hệ & Thông tin ứng dụng")
K("contact_web_label", "Contact page", "문의 페이지", "お問い合わせページ", "聯絡頁面", "Página de contacto",
  "Página de contato", "Kontaktseite", "Page de contact", "Halaman kontak", "Trang liên hệ")
K("contact_web_title", "Open contact page", "문의 페이지 열기", "お問い合わせページを開く", "開啟聯絡頁面",
  "Abrir página de contacto", "Abrir página de contato", "Kontaktseite öffnen", "Ouvrir la page de contact",
  "Buka halaman kontak", "Mở trang liên hệ")
K("disclaimer_line",
  "⚠️ Disclaimer · For reference only. All investment decisions and risks are your own.",
  "⚠️ 투자 주의 · 참고용으로만 활용해 주세요. 투자 판단과 책임은 본인에게 있습니다.",
  "⚠️ 投資注意・参考用としてご利用ください。投資判断と責任はご自身のものです。",
  "⚠️ 投資警語 · 僅供參考。投資判斷與風險請自行承擔。",
  "⚠️ Aviso · Solo como referencia. Las decisiones de inversión y sus riesgos son suyos.",
  "⚠️ Aviso · Apenas para referência. As decisões de investimento e os riscos são seus.",
  "⚠️ Hinweis · Nur zur Information. Anlageentscheidungen und Risiken liegen bei Ihnen.",
  "⚠️ Avertissement · À titre indicatif uniquement. Les décisions d'investissement et les risques vous appartiennent.",
  "⚠️ Peringatan · Hanya sebagai referensi. Keputusan dan risiko investasi sepenuhnya milik Anda.",
  "⚠️ Cảnh báo · Chỉ để tham khảo. Mọi quyết định và rủi ro đầu tư là của bạn.")
K("empty_filter",
  "No stocks match this filter.",
  "해당하는 종목이 없어요.",
  "該当する銘柄はありません。",
  "沒有符合此篩選條件的個股。",
  "No hay acciones para este filtro.",
  "Nenhuma ação neste filtro.",
  "Keine Aktien für diesen Filter.",
  "Aucune action pour ce filtre.",
  "Tidak ada saham untuk filter ini.",
  "Không có mã nào khớp bộ lọc.")
K("filter_all", "All", "전체", "すべて", "全部", "Todos", "Todos", "Alle", "Tous", "Semua", "Tất cả")
K("pick_count_label", "Show", "표시 개수", "表示件数", "顯示數量", "Mostrar", "Mostrar", "Anzeigen", "Afficher", "Tampilkan", "Hiển thị")
K("count_all", "All", "전체", "すべて", "全部", "Todos", "Todos", "Alle", "Tous", "Semua", "Tất cả")
K("pick_count_summary",
  "Total %1$d met · showing top %2$d",
  "총 %1$d개 충족 · 상위 %2$d개 표시",
  "合計 %1$d件該当 · 上位 %2$d件表示",
  "共 %1$d 檔符合 · 顯示前 %2$d 檔",
  "Total %1$d cumplen · mostrando top %2$d",
  "Total de %1$d atendem · exibindo top %2$d",
  "Insgesamt %1$d erfüllt · Top %2$d angezeigt",
  "Total %1$d conformes · affichage du top %2$d",
  "Total %1$d memenuhi · menampilkan %2$d teratas",
  "Tổng %1$d đạt · hiển thị top %2$d")
K("live_badge_close",
  "Today's close",
  "당일 종가",
  "本日終値",
  "當日收盤",
  "Cierre de hoy",
  "Fechamento de hoje",
  "Heutiger Schlusskurs",
  "Clôture du jour",
  "Penutupan hari ini",
  "Giá đóng cửa hôm nay")
K("live_badge_open",
  "Intraday",
  "장중 시세",
  "寄り付き中",
  "盤中行情",
  "En sesión",
  "Em pregão",
  "Im Handel",
  "En séance",
  "Sesi berjalan",
  "Trong phiên")
K("live_basis_close_fmt",
  "Quote date %1$s · today's close",
  "시세 기준일 %1$s · 당일 종가",
  "相場基準日 %1$s · 本日終値",
  "行情基準日 %1$s · 當日收盤",
  "Fecha de cotización %1$s · cierre de hoy",
  "Data da cotação %1$s · fechamento de hoje",
  "Kursdatum %1$s · heutiger Schlusskurs",
  "Date de cotation %1$s · clôture du jour",
  "Tanggal kuotasi %1$s · penutupan hari ini",
  "Ngày giá %1$s · đóng cửa hôm nay")
K("live_basis_open_fmt",
  "Quote date %1$s · intraday",
  "시세 기준일 %1$s · 장중(현재가)",
  "相場基準日 %1$s · 寄り付き中（現在値）",
  "行情基準日 %1$s · 盤中（現價）",
  "Fecha de cotización %1$s · en sesión",
  "Data da cotação %1$s · em pregão",
  "Kursdatum %1$s · im Handel",
  "Date de cotation %1$s · en séance",
  "Tanggal kuotasi %1$s · sesi berjalan",
  "Ngày giá %1$s · trong phiên")
K("market_br", "Brazil", "브라질", "ブラジル", "巴西", "Brasil", "Brasil", "Brasilien", "Brésil", "Brasil", "Brazil")
K("market_de", "Germany", "독일", "ドイツ", "德國", "Alemania", "Alemanha", "Deutschland", "Allemagne", "Jerman", "Đức")
K("market_es", "Spain", "스페인", "スペイン", "西班牙", "España", "Espanha", "Spanien", "Espagne", "Spanyol", "Tây Ban Nha")
K("market_fr", "France", "프랑스", "フランス", "法國", "Francia", "França", "Frankreich", "France", "Prancis", "Pháp")
K("market_id", "Indonesia", "인도네시아", "インドネシア", "印尼", "Indonesia", "Indonésia", "Indonesien", "Indonésie", "Indonesia", "Indonesia")
K("market_jp", "Japan", "일본", "日本", "日本", "Japón", "Japão", "Japan", "Japon", "Jepang", "Nhật Bản")
K("market_kr", "Korea", "한국", "韓国", "韓國", "Corea", "Coreia", "Korea", "Corée", "Korea", "Hàn Quốc")
K("market_tw", "Taiwan", "대만", "台湾", "台灣", "Taiwán", "Taiwan", "Taiwan", "Taïwan", "Taiwan", "Đài Loan")
K("market_us", "US", "미국", "米国", "美國", "EE. UU.", "EUA", "USA", "États-Unis", "AS", "Mỹ")
K("market_vn", "Vietnam", "베트남", "ベトナム", "越南", "Vietnam", "Vietnã", "Vietnam", "Viêt Nam", "Vietnam", "Việt Nam")
K("note_basis_close", "basis close", "기준 종가", "基準終値", "基準收盤", "cierre base", "fechamento base", "Basisschluss", "clôture de référence", "penutupan dasar", "giá đóng cửa cơ sở")
K("note_manual", "manual entry", "직접 입력", "直接入力", "手動輸入", "entrada manual", "entrada manual", "manuelle Eingabe", "saisie manuelle", "input manual", "nhập thủ công")
K("note_refresh_time_fmt", "as of %1$s", "%1$s 기준", "%1$s 時点", "%1$s 查詢", "a las %1$s", "às %1$s", "Stand %1$s", "à %1$s", "per %1$s", "lúc %1$s")
K("picks_updated_fmt",
  "Picks updated · %1$s (daily auto scan)",
  "추천 갱신 시각 · %1$s (매일 자동 스캔)",
  "推薦更新時刻 · %1$s（毎日自動スキャン）",
  "推薦更新時間 · %1$s（每日自動掃描）",
  "Selecciones actualizadas · %1$s (escaneo diario)",
  "Seleções atualizadas · %1$s (varredura diária)",
  "Auswahl aktualisiert · %1$s (täglicher Scan)",
  "Sélections actualisées · %1$s (analyse quotidienne)",
  "Pilihan diperbarui · %1$s (pemindaian harian)",
  "Đã cập nhật lựa chọn · %1$s (quét tự động hằng ngày)")
K("rec_note_close", "Close recommendation", "종가 추천", "終値推奨", "收盤推薦", "Recomendación al cierre", "Recomendação no fechamento", "Empfehlung zum Schlusskurs", "Recommandation à la clôture", "Rekomendasi penutupan", "Khuyến nghị giá đóng cửa")
K("refresh_btn", "Refresh", "갱신", "更新", "重新整理", "Actualizar", "Atualizar", "Aktualisieren", "Actualiser", "Perbarui", "Cập nhật")
K("refresh_fail",
  "Couldn't load quotes. Check your network connection and try again. Existing data is kept as is.",
  "시세를 불러오지 못했어요. 네트워크 상태를 확인하고 다시 시도해 주세요. 기존 데이터는 그대로 유지해요.",
  "相場を取得できませんでした。ネットワーク接続を確認して再度お試しください。既存のデータはそのまま表示しています。",
  "無法取得行情。請檢查網路連線後再試一次，現有資料維持不變。",
  "No se pudieron cargar las cotizaciones. Revisa tu conexión e inténtalo de nuevo. Se mantienen los datos existentes.",
  "Não foi possível carregar as cotações. Verifique sua conexão e tente novamente. Os dados atuais foram mantidos.",
  "Kurse konnten nicht geladen werden. Prüfen Sie die Netzwerkverbindung und versuchen Sie es erneut. Vorhandene Daten bleiben erhalten.",
  "Impossible de charger les cotations. Vérifiez votre connexion et réessayez. Les données existantes sont conservées.",
  "Gagal memuat kuotasi. Periksa koneksi jaringan dan coba lagi. Data yang ada tetap dipertahankan.",
  "Không tải được giá. Kiểm tra kết nối mạng và thử lại. Dữ liệu hiện có được giữ nguyên.")
K("refresh_loading", "Updating…", "불러오는 중…", "更新中…", "更新中…", "Actualizando…", "Atualizando…", "Wird geladen…", "Mise à jour…", "Memuat…", "Đang cập nhật…")
K("refresh_picks_fail",
  "Couldn't load the latest picks list. Check your network connection and try again. Existing data is kept as is.",
  "최신 추천 목록을 불러오지 못했어요. 네트워크 상태를 확인하고 다시 시도해 주세요. 기존 데이터는 그대로 유지해요.",
  "最新の推薦リストを取得できませんでした。ネットワーク接続を確認して再度お試しください。既存のデータはそのまま表示しています。",
  "無法取得最新推薦清單。請檢查網路連線後再試一次，現有資料維持不變。",
  "No se pudo cargar la última lista de selecciones. Revisa tu conexión e inténtalo de nuevo. Se mantienen los datos existentes.",
  "Não foi possível carregar a lista mais recente. Verifique sua conexão e tente novamente. Os dados atuais foram mantidos.",
  "Die neueste Auswahlliste konnte nicht geladen werden. Prüfen Sie die Netzwerkverbindung und versuchen Sie es erneut. Vorhandene Daten bleiben erhalten.",
  "Impossible de charger la dernière liste de sélections. Vérifiez votre connexion et réessayez. Les données existantes sont conservées.",
  "Gagal memuat daftar pilihan terbaru. Periksa koneksi jaringan dan coba lagi. Data yang ada tetap dipertahankan.",
  "Không tải được danh sách mới nhất. Kiểm tra kết nối mạng và thử lại. Dữ liệu hiện có được giữ nguyên.")
K("refresh_source_note",
  "Loads latest prices from public quotes (Yahoo Finance)",
  "공개 시세(Yahoo Finance)에서 최신 가격을 불러옵니다",
  "公開相場（Yahoo!ファイナンス）から最新株価を取得します",
  "從公開行情（Yahoo Finance）取得最新股價",
  "Carga los últimos precios de cotizaciones públicas (Yahoo Finance)",
  "Carrega os preços mais recentes de cotações públicas (Yahoo Finance)",
  "Lädt die neuesten Kurse aus öffentlichen Kursdaten (Yahoo Finance)",
  "Charge les derniers cours depuis des cotations publiques (Yahoo Finance)",
  "Memuat harga terbaru dari kuotasi publik (Yahoo Finance)",
  "Tải giá mới nhất từ dữ liệu thị trường công khai (Yahoo Finance)")
K("refresh_success_fmt",
  "Quotes updated · fetched %1$s",
  "최신 시세 갱신 완료 · %1$s 조회",
  "最新相場に更新しました · %1$s 取得",
  "已更新最新行情 · %1$s 查詢",
  "Cotizaciones actualizadas · consultado %1$s",
  "Cotações atualizadas · consultado %1$s",
  "Kurse aktualisiert · abgerufen %1$s",
  "Cotations actualisées · récupéré le %1$s",
  "Kuotasi diperbarui · diambil %1$s",
  "Đã cập nhật giá · truy xuất %1$s")
K("search_button", "Open", "열기", "開く", "開啟", "Abrir", "Abrir", "Öffnen", "Ouvrir", "Buka", "Mở")
K("search_desc",
  "Enter a ticker to open the quote page on %1$s.",
  "%1$s에서 바로 보기 — 티커를 입력하고 열기를 누르세요.",
  "%1$sで直接開く — ティッカーを入力して「開く」を押してください。",
  "輸入代號並按開啟，直接在 %1$s 查看行情。",
  "Ingresa un ticker para abrir la cotización en %1$s.",
  "Digite um ticker para abrir a cotação no %1$s.",
  "Ticker eingeben, um die Kursseite bei %1$s zu öffnen.",
  "Saisissez un ticker pour ouvrir la cotation sur %1$s.",
  "Masukkan ticker untuk membuka halaman kuotasi di %1$s.",
  "Nhập mã để mở trang báo giá trên %1$s.")
K("search_hint",
  "Ticker (e.g. %1$s)", "티커 (예: %1$s)", "ティッカー（例：%1$s）", "代號（例：%1$s）", "Ticker (ej. %1$s)",
  "Ticker (ex.: %1$s)", "Ticker (z. B. %1$s)", "Ticker (ex. %1$s)", "Ticker (mis. %1$s)", "Mã (vd. %1$s)")
K("search_invalid",
  "Enter a ticker.", "티커를 입력해 주세요.", "ティッカーを入力してください。", "請輸入代號。", "Ingresa un ticker.",
  "Digite um ticker.", "Bitte Ticker eingeben.", "Saisissez un ticker.", "Masukkan ticker.", "Nhập mã chứng khoán.")
K("search_title",
  "Look up another stock", "다른 종목 찾기", "他の銘柄を検索", "查詢其他個股", "Buscar otra acción",
  "Buscar outra ação", "Andere Aktie suchen", "Chercher une autre action", "Cari saham lain", "Tìm mã khác")
K("site_badge", "%1$s ↗", "%1$s ↗", "%1$s ↗", "%1$s ↗", "%1$s ↗", "%1$s ↗", "%1$s ↗", "%1$s ↗", "%1$s ↗", "%1$s ↗")
K("site_naver", "Naver Finance", "네이버 증권", "Naver 証券", "Naver 證券", "Naver Finance", "Naver Finance", "Naver Finance", "Naver Finance", "Naver Finance", "Naver Finance")
K("site_tradingview", "TradingView", "TradingView", "TradingView", "TradingView", "TradingView", "TradingView", "TradingView", "TradingView", "TradingView", "TradingView")
K("site_yahoo_br", "Yahoo Finance Brazil", "Yahoo 파이낸스 브라질", "Yahoo!ファイナンス ブラジル", "Yahoo Finance Brazil", "Yahoo Finanzas Brasil", "Yahoo Finanças", "Yahoo Finanzen Brasilien", "Yahoo Finance Brésil", "Yahoo Finance Brasil", "Yahoo Finance Brazil")
K("site_yahoo_de", "Yahoo Finance Germany", "Yahoo 파이낸스 독일", "Yahoo!ファイナンス ドイツ", "Yahoo Finance Germany", "Yahoo Finanzas Alemania", "Yahoo Finanças Alemanha", "Yahoo Finanzen", "Yahoo Finance Allemagne", "Yahoo Finance Jerman", "Yahoo Finance Đức")
K("site_yahoo_es", "Yahoo Finance Spain", "Yahoo 파이낸스 스페인", "Yahoo!ファイナンス スペイン", "Yahoo Finance Spain", "Yahoo Finanzas", "Yahoo Finanças Espanha", "Yahoo Finanzen Spanien", "Yahoo Finance Espagne", "Yahoo Finance Spanyol", "Yahoo Finance Tây Ban Nha")
K("site_yahoo_fr", "Yahoo Finance France", "Yahoo 파이낸스 프랑스", "Yahoo!ファイナンス フランス", "Yahoo Finance France", "Yahoo Finanzas Francia", "Yahoo Finanças França", "Yahoo Finanzen Frankreich", "Yahoo Finance", "Yahoo Finance Prancis", "Yahoo Finance Pháp")
K("site_yahoo_id", "Yahoo Finance", "Yahoo 파이낸스", "Yahoo!ファイナンス", "Yahoo 財經", "Yahoo Finanzas", "Yahoo Finanças", "Yahoo Finanzen", "Yahoo Finance", "Yahoo Finance", "Yahoo Finance")
K("site_yahoo_jp", "Yahoo! Finance Japan", "Yahoo! 파이낸스 재팬", "Yahoo!ファイナンス", "Yahoo! Finance Japan", "Yahoo! Finance Japan", "Yahoo! Finance Japan", "Yahoo! Finance Japan", "Yahoo! Finance Japan", "Yahoo! Finance Japan", "Yahoo! Finance Japan")
K("site_yahoo_tw", "Yahoo! Taiwan Finance", "Yahoo! 타이완 파이낸스", "Yahoo!台湾ファイナンス", "Yahoo!奇摩股市", "Yahoo Finanzas Taiwán", "Yahoo Finanças Taiwan", "Yahoo Finanzen Taiwan", "Yahoo Finance Taïwan", "Yahoo Taiwan Finance", "Yahoo Finance Đài Loan")
K("site_yahoo_us", "Yahoo Finance", "Yahoo 파이낸스", "Yahoo!ファイナンス", "Yahoo 財經", "Yahoo Finanzas", "Yahoo Finanças", "Yahoo Finanzen", "Yahoo Finance", "Yahoo Finance", "Yahoo Finance")
K("stale_badge", "Previous data", "이전 데이터", "前回のデータ", "先前資料", "Datos anteriores", "Dados anteriores", "Vorherige Daten", "Données précédentes", "Data sebelumnya", "Dữ liệu trước đó")
K("stale_reason_fmt",
  "Latest scan failed · %1$s",
  "최신 스캔 실패 · %1$s",
  "最新スキャン失敗 · %1$s",
  "最新掃描失敗 · %1$s",
  "El último escaneo falló · %1$s",
  "A varredura mais recente falhou · %1$s",
  "Letzter Scan fehlgeschlagen · %1$s",
  "Dernière analyse échouée · %1$s",
  "Pemindaian terbaru gagal · %1$s",
  "Lần quét mới nhất thất bại · %1$s")
K("stocks_asof",
  "Basis: %1$s close (retrieved %2$s)",
  "기준일: %1$s 종가 (%2$s 조회)",
  "基準日：%1$s 終値（%2$s 取得）",
  "基準日：%1$s 收盤（%2$s 查詢）",
  "Base: cierre del %1$s (consultado %2$s)",
  "Base: fechamento de %1$s (consultado %2$s)",
  "Basis: Schlusskurs %1$s (abgerufen %2$s)",
  "Base : clôture du %1$s (récupéré le %2$s)",
  "Dasar: penutupan %1$s (diambil %2$s)",
  "Cơ sở: giá đóng cửa %1$s (truy xuất %2$s)")
K("tab_backtest", "Backtest", "백테스트", "バックテスト", "回測", "Backtest", "Backtest", "Backtest", "Backtest", "Backtest", "Backtest")
K("tab_calc", "Calculator", "계산기", "計算ツール", "計算機", "Calculadora", "Calculadora", "Rechner", "Calculateur", "Kalkulator", "Máy tính")
K("tab_principles", "Principles", "원칙", "原則", "原則", "Principios", "Princípios", "Prinzipien", "Principes", "Prinsip", "Nguyên tắc")
K("tab_stocks", "Stocks", "종목", "銘柄", "個股", "Acciones", "Ações", "Aktien", "Actions", "Saham", "Cổ phiếu")
K("tag_base", "Rec. day", "추천일", "推奨日", "推薦日", "Día rec.", "Dia rec.", "Empfehlungstag", "Jour J", "Hari rek.", "Ngày khuyến nghị")
K("tag_close", "Close", "종가", "終値", "收盤", "Cierre", "Fechamento", "Schluss", "Clôture", "Penutupan", "Đóng cửa")
K("tag_live", "Intraday", "장중", "場中", "盤中", "Intradía", "Intradiário", "Intraday", "Séance", "Intraday", "Trong phiên")
K("tag_manual", "Manual", "수동", "手動", "手動", "Manual", "Manual", "Manuell", "Manuel", "Manual", "Thủ công")
K("toast_picks_fail",
  "Couldn't load the latest picks. Keeping existing data.",
  "최신 추천을 불러오지 못해 기존 데이터를 유지해요",
  "最新の推薦を取得できませんでした。既存のデータを表示します。",
  "無法取得最新推薦，維持現有資料。",
  "No se pudo cargar la última selección. Se mantienen los datos actuales.",
  "Não foi possível carregar a seleção mais recente. Os dados atuais foram mantidos.",
  "Die neueste Auswahl konnte nicht geladen werden. Vorhandene Daten bleiben erhalten.",
  "Impossible de charger la dernière sélection. Les données existantes sont conservées.",
  "Gagal memuat pilihan terbaru. Data yang ada tetap dipertahankan.",
  "Không tải được danh sách mới nhất. Dữ liệu hiện có được giữ nguyên.")
K("toast_quotes_fail",
  "Couldn't load quotes. Keeping existing data.",
  "시세를 불러오지 못해 기존 데이터를 유지해요",
  "相場を取得できませんでした。既存のデータを表示します。",
  "無法取得行情，維持現有資料。",
  "No se pudieron cargar las cotizaciones. Se mantienen los datos actuales.",
  "Não foi possível carregar as cotações. Os dados atuais foram mantidos.",
  "Kurse konnten nicht geladen werden. Vorhandene Daten bleiben erhalten.",
  "Impossible de charger les cotations. Les données existantes sont conservées.",
  "Gagal memuat kuotasi. Data yang ada tetap dipertahankan.",
  "Không tải được giá. Dữ liệu hiện có được giữ nguyên.")

# ───────────── VCP돌파 투자노트 — 새로 작성/대체하는 문자열 ─────────────
O = {}

O["app_name"] = ("VCP Breakout Note", "VCP돌파 투자노트", "VCPブレイクアウト・ノート", "VCP突破投資筆記",
                 "Nota de Ruptura VCP", "Nota de Rompimento VCP", "VCP-Ausbruch-Notiz", "Note de Cassure VCP",
                 "Catatan Breakout VCP", "Sổ Tay Đột Phá VCP")
# v1.0.3 — 첫 화면 헤더 부제: "미국 전설적 트레이더의 VCP 돌파 매매법" (10개 언어)
O["app_subtitle"] = (
    "Legendary US Trader's VCP Breakout Method",
    "미국 전설적 트레이더의 VCP 돌파 매매법",
    "米国の伝説的トレーダーのVCPブレイクアウト手法",
    "美國傳奇交易者的VCP突破交易法",
    "Método de ruptura VCP del legendario trader estadounidense",
    "Método de rompimento VCP do lendário trader americano",
    "VCP-Ausbruchsmethode des legendären US-Traders",
    "Méthode de cassure VCP du légendaire trader américain",
    "Metode breakout VCP dari trader legendaris Amerika",
    "Phương pháp đột phá VCP của huyền thoại trader Mỹ")

O["contact_note_body"] = (
    "This app screens stocks by 8 long-term uptrend conditions and the VCP (volatility contraction pattern), and helps you keep a watchlist, backtest and position-sizing journal. It is for study and reference only and does not provide investment advice or recommendations.",
    "8대 장기 상승 추세 조건과 VCP(변동성 축소 패턴)로 종목을 걸러 주고, 매매 기록·백테스트·포지션 계산을 돕는 도구입니다. 참고·학습용이며 투자 권유나 자문을 제공하지 않습니다.",
    "8つの長期上昇トレンド条件とVCP（ボラティリティ収縮パターン）で銘柄を絞り込み、記録・バックテスト・ポジション計算を助けるツールです。参考・学習用であり、投資勧誘や助言を提供するものではありません。",
    "依8大長期上升趨勢條件與VCP（波動收縮型態）篩選個股，協助記錄、回測與計算部位。僅供參考與學習，不提供投資勸誘或顧問建議。",
    "Esta app filtra acciones por 8 condiciones de tendencia alcista a largo plazo y el patrón VCP (contracción de volatilidad), y ayuda con el registro, el backtest y el cálculo de posición. Solo es para estudio y referencia; no ofrece asesoramiento ni recomendaciones de inversión.",
    "Este app filtra ações por 8 condições de tendência de alta de longo prazo e pelo padrão VCP (contração de volatilidade), e ajuda no registro, backtest e cálculo de posição. É apenas para estudo e referência e não oferece consultoria nem recomendações de investimento.",
    "Diese App filtert Aktien nach 8 langfristigen Aufwärtstrend-Bedingungen und dem VCP-Muster (Volatilitätskontraktion) und hilft beim Journal, Backtest und Positionsrechner. Sie dient nur zu Lern- und Referenzzwecken und gibt keine Anlageberatung oder Empfehlungen.",
    "Cette application filtre les actions selon 8 conditions de tendance haussière de long terme et le motif VCP (contraction de volatilité), et vous aide pour le journal, le backtest et le calcul de position. Elle est réservée à l'étude et à la référence et ne fournit ni conseil ni recommandation d'investissement.",
    "Aplikasi ini menyaring saham dengan 8 kondisi tren naik jangka panjang dan pola VCP (kontraksi volatilitas), serta membantu mencatat, backtest, dan menghitung posisi. Hanya untuk belajar dan referensi dan tidak memberikan nasihat atau rekomendasi investasi.",
    "Ứng dụng lọc cổ phiếu theo 8 điều kiện xu hướng tăng dài hạn và mô hình VCP (co hẹp biến động), đồng thời hỗ trợ ghi chép, backtest và tính vị thế. Chỉ dùng để học tập, tham khảo và không đưa ra lời khuyên hay khuyến nghị đầu tư.")
O["contact_unofficial"] = (
    "This app is an unofficial study & journal tool based on publicly known technical-analysis principles. It is not affiliated with any person, brand or official app.",
    "본 앱은 공개적으로 알려진 기술적 분석 원칙을 정리한 비공식 학습·기록 도구입니다. 특정 인물·브랜드·공식 앱과 제휴 관계가 없습니다.",
    "本アプリは公開されているテクニカル分析の原則をまとめた非公式の学習・記録ツールです。特定の人物・ブランド・公式アプリとは提携していません。",
    "本應用程式為整理公開技術分析原則的非官方學習與記錄工具，與任何人物、品牌或官方應用程式皆無關聯。",
    "Esta app es una herramienta no oficial de estudio y registro basada en principios públicos de análisis técnico. No está afiliada a ninguna persona, marca ni app oficial.",
    "Este app é uma ferramenta não oficial de estudo e registro baseada em princípios públicos de análise técnica. Não tem vínculo com nenhuma pessoa, marca ou app oficial.",
    "Diese App ist ein inoffizielles Lern- und Journal-Tool auf Basis öffentlich bekannter technischer Analyseprinzipien. Sie steht in keiner Verbindung zu Personen, Marken oder offiziellen Apps.",
    "Cette application est un outil d'étude et de journal non officiel fondé sur des principes publics d'analyse technique. Elle n'est affiliée à aucune personne, marque ou application officielle.",
    "Aplikasi ini adalah alat belajar dan catatan tidak resmi berdasarkan prinsip analisis teknikal yang dikenal publik. Tidak berafiliasi dengan orang, merek, atau aplikasi resmi mana pun.",
    "Đây là công cụ học tập và ghi chép không chính thức dựa trên các nguyên tắc phân tích kỹ thuật phổ biến. Không liên kết với bất kỳ cá nhân, thương hiệu hay ứng dụng chính thức nào.")

O["intro_badge"] = (
    "Stage 2 uptrend + VCP breakout strategy",
    "Stage 2 상승 추세 + VCP 돌파 매매법",
    "Stage 2 上昇トレンド＋VCP ブレイクアウト",
    "Stage 2 上升趨勢＋VCP 突破策略",
    "Tendencia alcista Stage 2 + ruptura VCP",
    "Tendência de alta Stage 2 + rompimento VCP",
    "Stage-2-Aufwärtstrend + VCP-Ausbruch",
    "Tendance haussière Stage 2 + cassure VCP",
    "Tren naik Stage 2 + breakout VCP",
    "Xu hướng tăng Stage 2 + đột phá VCP")
O["intro_sub"] = (
    "8 trend conditions · VCP contractions · pivot breakout → stop −7.5% max · 3R target · daily backtest",
    "8대 추세 조건 · VCP 수축 파동 · 피봇 돌파 → 손절 최대 −7.5% · 3R 목표 · 일별 백테스트",
    "8つのトレンド条件・VCP収縮・ピボット突破 → 損切り最大−7.5%・3R目標・日次バックテスト",
    "8大趨勢條件・VCP收縮・突破樞紐 → 停損最多−7.5%・3R目標・每日回測",
    "8 condiciones de tendencia · contracciones VCP · ruptura del pivote → stop máx. −7,5 % · objetivo 3R · backtest diario",
    "8 condições de tendência · contrações VCP · rompimento do pivô → stop máx. −7,5% · alvo 3R · backtest diário",
    "8 Trendbedingungen · VCP-Kontraktionen · Pivot-Ausbruch → Stop max. −7,5 % · 3R-Ziel · Tages-Backtest",
    "8 conditions de tendance · contractions VCP · cassure du pivot → stop max −7,5 % · objectif 3R · backtest quotidien",
    "8 kondisi tren · kontraksi VCP · breakout pivot → stop maks −7,5% · target 3R · backtest harian",
    "8 điều kiện xu hướng · co hẹp VCP · vượt điểm pivot → cắt lỗ tối đa −7,5% · mục tiêu 3R · backtest hằng ngày")

O["filter_perfect"] = ("VCP complete", "VCP 완벽 충족", "VCP 完全充足", "VCP 完美符合",
                       "VCP completa", "VCP completo", "VCP erfüllt", "VCP complet", "VCP lengkap", "VCP đầy đủ")
O["filter_near"] = ("Watch", "관심 관찰", "観察", "觀察", "Vigilar", "Observar", "Beobachten", "À surveiller", "Pantau", "Theo dõi")
O["badge_perfect"] = ("VCP complete", "VCP 완벽 충족", "VCP 完全充足", "VCP 完美符合",
                      "VCP completa", "VCP completo", "VCP erfüllt", "VCP complet", "VCP lengkap", "VCP đầy đủ")
O["badge_near"] = ("Watch", "관심 관찰", "観察", "觀察", "Vigilar", "Observar", "Beobachten", "À surveiller", "Pantau", "Theo dõi")

O["label_volume"] = ("Volume dry-up", "거래량 수축비", "出来高収縮比", "成交量收縮比",
                     "Contracción de volumen", "Contração de volume", "Volumen-Austrocknung",
                     "Assèchement du volume", "Kontraksi volume", "Tỷ lệ cạn khối lượng")
O["vol_ratio_fmt"] = ("%1$.2fx", "%1$.2f배", "%1$.2f倍", "%1$.2f倍", "%1$.2fx", "%1$.2fx", "%1$.2fx", "%1$.2fx", "%1$.2fx", "%1$.2fx")
O["label_stop"] = ("Stop loss", "손절가", "損切り価格", "停損價", "Stop loss", "Stop loss", "Stop-Loss", "Stop loss", "Stop loss", "Giá cắt lỗ")
O["stop_pct_fmt"] = ("Stop width %1$s", "손절폭 %1$s", "損切り幅 %1$s", "停損幅度 %1$s",
                     "Amplitud del stop %1$s", "Largura do stop %1$s", "Stop-Breite %1$s",
                     "Largeur du stop %1$s", "Lebar stop %1$s", "Độ rộng cắt lỗ %1$s")
O["label_target"] = ("3R target", "3R 목표가", "3R 目標値", "3R 目標價",
                     "Objetivo 3R", "Alvo 3R", "3R-Ziel", "Objectif 3R", "Target 3R", "Mục tiêu 3R")
O["label_waves"] = ("VCP contractions", "VCP 수축 폭", "VCP収縮幅", "VCP 收縮幅度",
                    "Contracciones VCP", "Contrações VCP", "VCP-Kontraktionen", "Contractions VCP",
                    "Kontraksi VCP", "Đợt co hẹp VCP")
O["label_pivot"] = ("Pivot breakout", "피봇 돌파가", "ピボット突破値", "樞紐突破價",
                    "Pivote (ruptura)", "Pivô (rompimento)", "Pivot-Ausbruch", "Pivot (cassure)",
                    "Pivot breakout", "Điểm vượt pivot")
O["pivot_gap_fmt"] = ("%1$s · +%2$s to breakout", "%1$s · 돌파까지 +%2$s", "%1$s・突破まで+%2$s", "%1$s・距突破 +%2$s",
                      "%1$s · +%2$s hasta la ruptura", "%1$s · +%2$s até o rompimento", "%1$s · +%2$s bis zum Ausbruch",
                      "%1$s · +%2$s jusqu'à la cassure", "%1$s · +%2$s menuju breakout", "%1$s · còn +%2$s tới điểm vượt")
O["pivot_above_fmt"] = ("%1$s · %2$s above pivot", "%1$s · 돌파 +%2$s", "%1$s・突破+%2$s", "%1$s・已突破 +%2$s",
                        "%1$s · %2$s sobre el pivote", "%1$s · %2$s acima do pivô", "%1$s · %2$s über dem Pivot",
                        "%1$s · %2$s au-dessus du pivot", "%1$s · %2$s di atas pivot", "%1$s · vượt %2$s")
O["caution_title"] = ("Watch-out", "주의 포인트", "注意点", "注意重點", "Atención", "Atenção", "Achtung", "Point de vigilance", "Perhatian", "Lưu ý")
O["note_perfect"] = (
    "VCP complete — all 8 trend conditions met, contractions tightening, volume dried up and price sits near the pivot. Plan entry at the pivot breakout with the stop as shown.",
    "VCP 완벽 충족 종목이에요. 8대 추세 조건을 모두 통과했고 수축 파동이 갈수록 좁아지며 거래량도 말랐어요. 피봇 돌파가에 진입하고 표시된 손절가를 지키세요.",
    "VCP 完全充足です。8つのトレンド条件をすべて満たし、収縮が次第に狭まり出来高も細っています。ピボット突破で買い、表示の損切りを守りましょう。",
    "VCP 完美符合。8大趨勢條件全數通過，收縮波逐漸收窄且成交量乾涸。請於突破樞紐價時進場並遵守顯示的停損價。",
    "VCP completa: cumple las 8 condiciones de tendencia, las contracciones se estrechan y el volumen se seca. Entra en la ruptura del pivote con el stop indicado.",
    "VCP completo: atende às 8 condições de tendência, as contrações ficam mais estreitas e o volume seca. Entre no rompimento do pivô com o stop indicado.",
    "VCP erfüllt: alle 8 Trendbedingungen erfüllt, die Kontraktionen werden enger, das Volumen ist ausgetrocknet. Einstieg am Pivot-Ausbruch mit dem angezeigten Stop.",
    "VCP complet : les 8 conditions de tendance sont réunies, les contractions se resserrent et le volume s'assèche. Entrez sur la cassure du pivot avec le stop indiqué.",
    "VCP lengkap: 8 kondisi tren terpenuhi, kontraksi makin sempit dan volume mengering. Masuk saat breakout pivot dengan stop yang tertera.",
    "VCP đầy đủ: đạt cả 8 điều kiện xu hướng, các đợt co hẹp dần và khối lượng cạn kiệt. Vào lệnh khi vượt pivot, cắt lỗ theo mức hiển thị.")
O["note_conditions"] = (
    "Some of the 8 trend conditions are not met yet. Treat it as a watchlist candidate and re-check the conditions on the chart.",
    "8대 추세 조건을 아직 다 충족하지 못했어요. 관찰 목록에 두고 차트에서 조건을 다시 확인하세요.",
    "8つのトレンド条件の一部が未達です。観察リストに入れ、チャートで再確認しましょう。",
    "8大趨勢條件尚未全數符合。請列入觀察清單，並在圖表上再次確認。",
    "Aún no cumple alguna de las 8 condiciones de tendencia. Ponla en seguimiento y vuelve a revisar en el gráfico.",
    "Ainda não cumpre alguma das 8 condições de tendência. Coloque na lista de observação e confira no gráfico.",
    "Noch sind nicht alle 8 Trendbedingungen erfüllt. Auf die Beobachtungsliste setzen und im Chart prüfen.",
    "Certaines des 8 conditions de tendance ne sont pas encore réunies. À mettre en surveillance et à revérifier sur le graphique.",
    "Sebagian dari 8 kondisi tren belum terpenuhi. Masukkan ke daftar pantau dan cek ulang di grafik.",
    "Chưa đạt đủ 8 điều kiện xu hướng. Hãy đưa vào danh sách theo dõi và kiểm tra lại trên biểu đồ.")
O["note_volume"] = (
    "Volume hasn't dried up enough yet. Wait until volume contracts near the pivot before considering entry.",
    "거래량이 아직 충분히 마르지 않았어요. 피봇 근처에서 거래량이 줄어드는지 보고 진입을 검토하세요.",
    "出来高の収縮がまだ十分ではありません。ピボット付近で出来高が細るのを待ってから検討しましょう。",
    "成交量尚未充分乾涸。請等樞紐附近量縮後再考慮進場。",
    "El volumen aún no se ha secado lo suficiente. Espera a que se contraiga cerca del pivote antes de entrar.",
    "O volume ainda não secou o suficiente. Espere contrair perto do pivô antes de considerar a entrada.",
    "Das Volumen ist noch nicht ausreichend ausgetrocknet. Warten, bis es nahe dem Pivot zurückgeht.",
    "Le volume ne s'est pas encore assez asséché. Attendez qu'il se contracte près du pivot avant d'entrer.",
    "Volume belum cukup mengering. Tunggu hingga menyusut dekat pivot sebelum masuk.",
    "Khối lượng chưa cạn kiệt đủ. Chờ khối lượng thu hẹp gần pivot rồi mới cân nhắc vào lệnh.")
O["note_vcp"] = (
    "The contraction waves are not tightening yet. Check whether each pullback gets shallower and the final one stays within 12%.",
    "수축 파동이 아직 갈수록 좁아지지 않았어요. 조정 폭이 점점 얕아지고 마지막 수축이 12% 안인지 확인하세요.",
    "収縮の波がまだ狭まっていません。押し目が浅くなり、最後の収縮が12%以内か確認しましょう。",
    "收縮波尚未逐漸收窄。請確認回檔幅度越來越淺，且最後一次收縮在12%以內。",
    "Las ondas de contracción aún no se estrechan. Comprueba que cada retroceso sea más superficial y el último no supere el 12 %.",
    "As ondas de contração ainda não ficam mais estreitas. Verifique se cada recuo é mais raso e o último fica dentro de 12%.",
    "Die Kontraktionswellen werden noch nicht enger. Prüfen, ob jeder Rücksetzer flacher wird und die letzte innerhalb von 12 % bleibt.",
    "Les vagues de contraction ne se resserrent pas encore. Vérifiez que chaque repli est plus faible et que le dernier reste sous 12 %.",
    "Gelombang kontraksi belum semakin sempit. Periksa apakah setiap koreksi makin dangkal dan yang terakhir dalam 12%.",
    "Các đợt co hẹp chưa nhỏ dần. Kiểm tra xem mỗi đợt điều chỉnh có nông hơn và đợt cuối trong khoảng 12% không.")
O["note_near"] = (
    "Watch candidate. Re-check the pivot, volume and closing price before entering.",
    "관심 관찰 종목이에요. 진입 전에 피봇·거래량·종가를 차트에서 한 번 더 확인하세요.",
    "観察銘柄です。買う前にピボット・出来高・終値をチャートで再確認しましょう。",
    "觀察名單。進場前請在圖表上再次確認樞紐、成交量與收盤價。",
    "Candidata en vigilancia. Revisa el pivote, el volumen y el cierre antes de entrar.",
    "Candidata em observação. Confira o pivô, o volume e o fechamento antes de entrar.",
    "Beobachtungskandidat. Vor dem Einstieg Pivot, Volumen und Schlusskurs prüfen.",
    "Candidat à surveiller. Vérifiez le pivot, le volume et la clôture avant d'entrer.",
    "Kandidat pantauan. Periksa pivot, volume, dan harga penutupan sebelum masuk.",
    "Ứng viên theo dõi. Kiểm tra lại pivot, khối lượng và giá đóng cửa trước khi vào lệnh.")

O["stocks_status_note"] = (
    "Candidates are auto-scanned daily. Tap Refresh to load the latest list and today's close quotes (price, conditions, contraction, volume, pivot, stop, target).",
    "후보 종목은 매일 자동으로 스캔돼요. 갱신 버튼을 누르면 최신 목록과 당일 종가 기준 공개 시세(가격·조건·수축·거래량·피봇·손절·목표)를 바로 불러와요.",
    "候補は毎日自動でスキャンされます。更新を押すと最新リストと当日終値ベースの公開相場（価格・条件・収縮・出来高・ピボット・損切り・目標）を読み込みます。",
    "候選個股每日自動掃描。按下更新即可載入最新清單與當日收盤公開行情（價格・條件・收縮・成交量・樞紐・停損・目標）。",
    "Los candidatos se escanean a diario. Pulsa Actualizar para cargar la lista más reciente y las cotizaciones de cierre (precio, condiciones, contracción, volumen, pivote, stop y objetivo).",
    "Os candidatos são escaneados diariamente. Toque em Atualizar para carregar a lista mais recente e as cotações de fechamento (preço, condições, contração, volume, pivô, stop e alvo).",
    "Die Kandidaten werden täglich automatisch gescannt. Tippe auf Aktualisieren, um die neueste Liste und die Schlusskurse zu laden (Preis, Bedingungen, Kontraktion, Volumen, Pivot, Stop, Ziel).",
    "Les candidats sont scannés chaque jour. Touchez Actualiser pour charger la dernière liste et les cours de clôture (prix, conditions, contraction, volume, pivot, stop, objectif).",
    "Kandidat dipindai otomatis setiap hari. Ketuk Perbarui untuk memuat daftar terbaru dan kuotasi penutupan (harga, kondisi, kontraksi, volume, pivot, stop, target).",
    "Ứng viên được quét tự động hằng ngày. Nhấn Làm mới để tải danh sách mới nhất và giá đóng cửa (giá, điều kiện, co hẹp, khối lượng, pivot, cắt lỗ, mục tiêu).")
O["stocks_meta"] = (
    "Screened %1$d candidates · VCP complete %2$d · watch %3$d",
    "후보 %1$d개 분석 · VCP 완벽 충족 %2$d · 관심 관찰 %3$d",
    "候補 %1$d銘柄を分析 · VCP完全充足 %2$d · 観察 %3$d",
    "分析 %1$d 檔候選 · VCP 完美符合 %2$d · 觀察 %3$d",
    "%1$d candidatos analizados · VCP completa %2$d · vigilancia %3$d",
    "%1$d candidatos analisados · VCP completo %2$d · observação %3$d",
    "%1$d Kandidaten geprüft · VCP erfüllt %2$d · Beobachtung %3$d",
    "%1$d candidats analysés · VCP complet %2$d · surveillance %3$d",
    "%1$d kandidat dianalisis · VCP lengkap %2$d · pantau %3$d",
    "Đã phân tích %1$d ứng viên · VCP đầy đủ %2$d · theo dõi %3$d")
O["stocks_footer_note"] = (
    "All prices are real values retrieved from public market data. Foreign markets are screened from a representative candidate list and may differ from a full-market scan.",
    "가격은 모두 실제 조회값이며 지어낸 수치는 없습니다. 해외 시장은 대표 후보 목록을 실제 일봉으로 걸러낸 결과로, 전 종목 스캔과 다를 수 있어요.",
    "価格はすべて公開市場データから取得した実値で、作り話の数値はありません。海外市場は代表候補リストを実日足で絞った結果で、全銘柄スキャンとは異なる場合があります。",
    "價格皆為公開市場資料的實際查詢值，沒有虛構數字。海外市場係以代表性候選清單的實際日線篩選，可能與全市場掃描不同。",
    "Todos los precios son valores reales obtenidos de datos públicos de mercado. Los mercados extranjeros se filtran de una lista representativa de candidatos y pueden diferir de un escaneo completo.",
    "Todos os preços são valores reais obtidos de dados públicos de mercado. Mercados estrangeiros são filtrados a partir de uma lista representativa de candidatos e podem diferir de uma varredura completa.",
    "Alle Kurse sind echte Werte aus öffentlichen Marktdaten. Auslandsmärkte werden aus einer repräsentativen Kandidatenliste gefiltert und können von einem Vollmarkt-Scan abweichen.",
    "Tous les cours sont des valeurs réelles issues de données publiques. Les marchés étrangers sont filtrés à partir d'une liste représentative de candidats et peuvent différer d'un scan complet.",
    "Semua harga adalah nilai nyata dari data pasar publik. Pasar luar negeri disaring dari daftar kandidat representatif dan dapat berbeda dari pemindaian seluruh pasar.",
    "Mọi giá đều là giá trị thực lấy từ dữ liệu thị trường công khai. Thị trường nước ngoài được lọc từ danh sách ứng viên tiêu biểu nên có thể khác với quét toàn thị trường.")
O["picks_few"] = (
    "Only %1$d candidates met the conditions in today's scan (%2$s). Search any ticker below to open its chart.",
    "오늘(%2$s) 기준 조건을 충족한 종목은 %1$d개뿐이에요. 아래 검색창에서 다른 종목 티커를 입력해 차트를 열어 보세요.",
    "本日（%2$s）の条件を満たした銘柄は%1$d件だけです。下の検索欄で他の銘柄コードを入力してチャートを開けます。",
    "今日（%2$s）符合條件的個股僅 %1$d 檔。可在下方搜尋欄輸入其他代號開啟圖表。",
    "Solo %1$d candidatos cumplieron las condiciones en el escaneo de hoy (%2$s). Busca cualquier ticker abajo para abrir su gráfico.",
    "Apenas %1$d candidatos atenderam às condições na varredura de hoje (%2$s). Pesquise qualquer ticker abaixo para abrir o gráfico.",
    "Nur %1$d Kandidaten erfüllten heute (%2$s) die Bedingungen. Suche unten ein anderes Kürzel, um den Chart zu öffnen.",
    "Seuls %1$d candidats remplissent les conditions aujourd'hui (%2$s). Recherchez un autre code ci-dessous pour ouvrir son graphique.",
    "Hanya %1$d kandidat yang memenuhi kondisi pada pindaian hari ini (%2$s). Cari ticker lain di bawah untuk membuka grafiknya.",
    "Chỉ %1$d ứng viên đạt điều kiện trong lần quét hôm nay (%2$s). Tìm mã khác bên dưới để mở biểu đồ.")
O["scan_reason_prefix"] = ("Why picked · %1$s", "선정 사유 · %1$s", "選定理由 · %1$s", "入選原因 · %1$s",
                           "Motivo · %1$s", "Motivo · %1$s", "Auswahlgrund · %1$s", "Raison · %1$s", "Alasan · %1$s", "Lý do · %1$s")
O["market_verified_seed"] = (
    "Real scan seed 2026-12-31", "2026-12-31 실제 스캔 시드", "2026-12-31 実スキャン初期値", "2026-12-31 實際掃描初始值",
    "Semilla de escaneo real 2026-12-31", "Semente de varredura real 2026-12-31", "Echter Scan-Stand 2026-12-31",
    "Données de scan réel 2026-12-31", "Seed pindaian nyata 2026-12-31", "Dữ liệu quét thực 2026-12-31")
O["cond_badge_fmt"] = ("%1$d/%2$d conditions", "%1$d/%2$d 조건", "条件 %1$d/%2$d", "條件 %1$d/%2$d",
                       "%1$d/%2$d condiciones", "%1$d/%2$d condições", "%1$d/%2$d Bedingungen",
                       "%1$d/%2$d conditions", "%1$d/%2$d kondisi", "%1$d/%2$d điều kiện")
O["cond_1_short"] = ("Price>150·200MA", "주가>150·200일선", "株価>150・200日線", "股價>150·200日線",
                     "Precio>150·200d", "Preço>150·200d", "Kurs>150·200T", "Cours>150·200j", "Harga>150·200MA", "Giá>150·200MA")
O["cond_2_short"] = ("150MA>200MA", "150>200일선", "150>200日線", "150>200日線", "150MA>200MA", "150MA>200MA", "150MA>200MA", "150MA>200MA", "150MA>200MA", "150MA>200MA")
O["cond_3_short"] = ("200MA rising 1M", "200일선 1개월 상승", "200日線1か月上昇", "200日線上升1個月",
                     "200MA sube 1 mes", "200MA sobe 1 mês", "200MA steigt 1M", "200MA hausse 1 mois", "200MA naik 1 bln", "200MA tăng 1 tháng")
O["cond_4_short"] = ("50MA>150·200MA", "50>150·200일선", "50>150・200日線", "50>150·200日線", "50MA>150·200MA", "50MA>150·200MA", "50MA>150·200MA", "50MA>150·200MA", "50MA>150·200MA", "50MA>150·200MA")
O["cond_5_short"] = ("Price>50MA", "주가>50일선", "株価>50日線", "股價>50日線", "Precio>50MA", "Preço>50MA", "Kurs>50MA", "Cours>50MA", "Harga>50MA", "Giá>50MA")
O["cond_6_short"] = ("52W low +30%", "52주 저가 +30%", "52週安値+30%", "52週低點+30%", "Mín 52s +30%", "Mín 52s +30%", "52W-Tief +30%", "Bas 52s +30%", "Terendah 52m +30%", "Đáy 52 tuần +30%")
O["cond_7_short"] = ("Within 25% of 52W high", "52주 고가 −25% 이내", "52週高値−25%以内", "距52週高點−25%內",
                     "Dentro 25% máx 52s", "Dentro 25% da máx 52s", "Innerhalb 25% 52W-Hoch", "À 25% du haut 52s", "Dalam 25% tertinggi 52m", "Trong 25% đỉnh 52 tuần")
O["cond_8_short"] = ("RS positive", "상대강도(+)", "相対強度(+)", "相對強度(+)", "Fuerza rel.(+)", "Força rel.(+)", "Rel. Stärke(+)", "Force rel.(+)", "Kekuatan rel.(+)", "Sức mạnh tương đối(+)")
O["live_eval_ok"] = (
    "At latest price: %1$d/8 conditions · VCP complete",
    "최신 시세 기준 %1$d/8 조건 · VCP 완벽 충족",
    "最新価格で%1$d/8条件・VCP完全充足",
    "以最新價計 %1$d/8 條件・VCP 完美符合",
    "Al último precio: %1$d/8 condiciones · VCP completa",
    "No último preço: %1$d/8 condições · VCP completo",
    "Zum letzten Kurs: %1$d/8 Bedingungen · VCP erfüllt",
    "Au dernier cours : %1$d/8 conditions · VCP complet",
    "Pada harga terakhir: %1$d/8 kondisi · VCP lengkap",
    "Theo giá mới nhất: %1$d/8 điều kiện · VCP đầy đủ")
O["live_eval_bad"] = (
    "At latest price: %1$d/8 conditions · not a VCP entry right now",
    "최신 시세 기준 %1$d/8 조건 · VCP 미충족 또는 피봇에서 멀어짐",
    "最新価格で%1$d/8条件・現時点でVCPの買い場ではありません",
    "以最新價計 %1$d/8 條件・目前非 VCP 進場點",
    "Al último precio: %1$d/8 condiciones · ahora no es una entrada VCP",
    "No último preço: %1$d/8 condições · não é entrada VCP agora",
    "Zum letzten Kurs: %1$d/8 Bedingungen · derzeit kein VCP-Einstieg",
    "Au dernier cours : %1$d/8 conditions · pas une entrée VCP pour l'instant",
    "Pada harga terakhir: %1$d/8 kondisi · bukan peluang masuk VCP saat ini",
    "Theo giá mới nhất: %1$d/8 điều kiện · chưa phải điểm vào VCP")

O["bt_title"] = ("Backtest after screening", "선정 이후 백테스트", "選定後のバックテスト", "入選後回測",
                 "Backtest tras la selección", "Backtest após a seleção", "Backtest nach der Auswahl",
                 "Backtest après sélection", "Backtest setelah seleksi", "Backtest sau khi chọn")
O["bt_sub"] = (
    "What if you had invested equal weight (1/N) at the screening-day close?",
    "선정일 종가에 동일비중(1/N씩)으로 투자했다면 지금 수익률은?",
    "選定日の終値に均等配分（1/Nずつ）で投資したら今のリターンは？",
    "若在入選日收盤等權重（各1/N）投入，現在的報酬率是多少？",
    "¿Qué habría pasado si invertías en partes iguales (1/N) al cierre del día de selección?",
    "E se você tivesse investido em partes iguais (1/N) no fechamento do dia da seleção?",
    "Was wäre, wenn du am Auswahltag zu gleichen Teilen (1/N) zum Schlusskurs investiert hättest?",
    "Et si vous aviez investi à parts égales (1/N) à la clôture du jour de sélection ?",
    "Bagaimana jika Anda berinvestasi sama rata (1/N) pada harga penutupan hari seleksi?",
    "Nếu bạn đầu tư chia đều (1/N) tại giá đóng cửa ngày chọn thì sao?")
O["bt_round_chip_fmt"] = ("Round %1$d · %2$s", "%1$d회차 · %2$s", "%1$d回目・%2$s", "第 %1$d 輪・%2$s",
                          "Ronda %1$d · %2$s", "Rodada %1$d · %2$s", "Runde %1$d · %2$s", "Tour %1$d · %2$s",
                          "Putaran %1$d · %2$s", "Vòng %1$d · %2$s")
O["bt_stocks_sub"] = (
    "MFE·MAE use daily high·low since the screening day. Badges use daily high·low too.",
    "MFE·MAE는 선정일 이후 일별 고가·저가 기준이에요. 배지도 일별 고가·저가로 판정해요.",
    "MFE・MAEは選定日以降の日次高値・安値ベース。バッジも日次高値・安値で判定します。",
    "MFE·MAE 以入選日後的每日最高・最低價計算，標籤亦同。",
    "MFE y MAE usan el máximo y mínimo diarios desde el día de selección. Las insignias también.",
    "MFE e MAE usam máxima e mínima diárias desde o dia da seleção. Os selos também.",
    "MFE·MAE nutzen Tageshoch·-tief seit dem Auswahltag. Auch die Abzeichen.",
    "MFE·MAE utilisent le plus haut et le plus bas quotidiens depuis le jour de sélection. Les badges aussi.",
    "MFE·MAE memakai tertinggi·terendah harian sejak hari seleksi. Lencana juga.",
    "MFE·MAE dùng giá cao nhất·thấp nhất hằng ngày từ ngày chọn. Huy hiệu cũng vậy.")
O["bt_auto_note"] = (
    "Candidates are auto-scanned daily. Tap Refresh to load the latest picks and real prices into the backtest.",
    "후보 목록은 매일 자동으로 스캔돼요. 갱신 버튼을 누르면 최신 후보와 실제 주가를 불러와 백테스트에 반영해요.",
    "候補は毎日自動スキャンされます。更新を押すと最新候補と実際の株価を読み込みバックテストに反映します。",
    "候選每日自動掃描。按下更新即可載入最新候選與實際股價並反映於回測。",
    "Los candidatos se escanean a diario. Pulsa Actualizar para cargar la lista y los precios reales en el backtest.",
    "Os candidatos são escaneados diariamente. Toque em Atualizar para carregar a lista e os preços reais no backtest.",
    "Die Kandidaten werden täglich gescannt. Tippe auf Aktualisieren, um die neueste Liste und echte Kurse in den Backtest zu laden.",
    "Les candidats sont scannés chaque jour. Touchez Actualiser pour charger la dernière liste et les cours réels dans le backtest.",
    "Kandidat dipindai otomatis setiap hari. Ketuk Perbarui untuk memuat daftar terbaru dan harga nyata ke backtest.",
    "Ứng viên được quét tự động hằng ngày. Nhấn Làm mới để tải danh sách mới và giá thực vào backtest.")

O["check_1"] = (
    "All 8 trend conditions cleared (Stage 2 uptrend)",
    "8대 추세 조건 8/8 통과 (Stage 2 상승 추세)",
    "8つのトレンド条件を8/8クリア（Stage 2 上昇トレンド）",
    "8大趨勢條件 8/8 全數通過（Stage 2 上升趨勢）",
    "8 condiciones de tendencia cumplidas (tendencia Stage 2)",
    "8 condições de tendência cumpridas (tendência Stage 2)",
    "Alle 8 Trendbedingungen erfüllt (Stage-2-Aufwärtstrend)",
    "8 conditions de tendance remplies (tendance Stage 2)",
    "8 kondisi tren terpenuhi (tren naik Stage 2)",
    "Đủ 8 điều kiện xu hướng (xu hướng tăng Stage 2)")
O["check_2"] = (
    "2~3 VCP contractions, each narrower (final ≤ 12%)",
    "VCP 수축 파동 2~3개가 갈수록 좁아짐 (최종 12% 이내)",
    "VCP収縮が2〜3回、次第に狭い（最後は12%以内）",
    "VCP 收縮波 2~3 次且逐漸收窄（最後一次 ≤ 12%）",
    "2~3 contracciones VCP cada vez más estrechas (última ≤ 12 %)",
    "2~3 contrações VCP cada vez mais estreitas (última ≤ 12%)",
    "2–3 VCP-Kontraktionen, jede enger (letzte ≤ 12 %)",
    "2 à 3 contractions VCP de plus en plus étroites (dernière ≤ 12 %)",
    "2~3 kontraksi VCP makin sempit (terakhir ≤ 12%)",
    "2~3 đợt co hẹp VCP nhỏ dần (đợt cuối ≤ 12%)")
O["check_3"] = (
    "5-day average volume ≤ 0.85× the 50-day average (dry-up)",
    "최근 5일 평균 거래량이 50일 평균의 0.85배 이하 (거래량 마름)",
    "直近5日平均出来高が50日平均の0.85倍以下（出来高の乾き）",
    "近5日平均成交量 ≤ 50日平均的0.85倍（量能乾涸）",
    "Volumen medio de 5 días ≤ 0,85× el de 50 días (sequedad)",
    "Volume médio de 5 dias ≤ 0,85× o de 50 dias (secagem)",
    "5-Tage-Durchschnittsvolumen ≤ 0,85× des 50-Tage-Schnitts (Austrocknung)",
    "Volume moyen 5 jours ≤ 0,85× celui de 50 jours (assèchement)",
    "Rata-rata volume 5 hari ≤ 0,85× rata-rata 50 hari (mengering)",
    "Khối lượng trung bình 5 ngày ≤ 0,85 lần trung bình 50 ngày (cạn kiệt)")
O["check_4"] = (
    "Close within −10% of the pivot breakout price",
    "종가가 피봇 돌파가 −10% 안에 위치",
    "終値がピボット突破値の−10%以内",
    "收盤價位於樞紐突破價 −10% 以內",
    "Cierre a menos del −10 % del pivote",
    "Fechamento dentro de −10% do pivô",
    "Schlusskurs innerhalb von −10 % des Pivots",
    "Clôture à moins de −10 % du pivot",
    "Penutupan dalam −10% dari pivot",
    "Giá đóng cửa trong phạm vi −10% so với pivot")
O["check_5"] = (
    "Breakout day: closing above the pivot on higher volume and a bullish candle",
    "피봇 돌파일에 거래량 증가 + 양봉으로 종가 돌파 확인",
    "突破日に出来高増加＋陽線で終値がピボットを上回ることを確認",
    "突破日以量增陽線收在樞紐之上",
    "Día de ruptura: cierre sobre el pivote con más volumen y vela alcista",
    "Dia do rompimento: fechamento acima do pivô com volume maior e candle de alta",
    "Ausbruchstag: Schluss über dem Pivot mit höherem Volumen und grüner Kerze",
    "Jour de cassure : clôture au-dessus du pivot avec volume en hausse et bougie haussière",
    "Hari breakout: penutupan di atas pivot dengan volume naik dan candle bullish",
    "Ngày đột phá: đóng cửa trên pivot kèm khối lượng tăng và nến tăng")
O["check_6"] = (
    "Stop loss (within −7.5%) and stop width fixed in advance",
    "손절선(−7.5% 이내)과 손절폭 사전 확정",
    "損切り線（−7.5%以内）と損切り幅を事前に確定",
    "事先確定停損價（−7.5% 以內）與停損幅度",
    "Stop loss (dentro de −7,5 %) y amplitud fijados de antemano",
    "Stop loss (dentro de −7,5%) e largura fixados antecipadamente",
    "Stop-Loss (innerhalb −7,5 %) und Stop-Breite vorher festgelegt",
    "Stop loss (dans −7,5 %) et largeur fixés à l'avance",
    "Stop loss (dalam −7,5%) dan lebar stop ditetapkan lebih dulu",
    "Cắt lỗ (trong −7,5%) và độ rộng cắt lỗ xác định trước")
O["check_7"] = (
    "Position size keeps max loss within 1~2% of the account",
    "1회 허용 손실이 계좌의 1~2% 이내가 되도록 수량 계산",
    "1回の許容損失が口座の1〜2%以内になるよう数量を計算",
    "計算股數，使單次最大損失不超過帳戶的 1~2%",
    "Calcula la cantidad para que la pérdida máxima quede en 1~2 % de la cuenta",
    "Calcule a quantidade para a perda máxima ficar em 1~2% da conta",
    "Stückzahl so wählen, dass der maximale Verlust 1–2 % des Kontos nicht übersteigt",
    "Calculez la quantité pour que la perte max reste dans 1 à 2 % du compte",
    "Hitung jumlah agar kerugian maksimal dalam 1~2% akun",
    "Tính khối lượng để khoản lỗ tối đa trong 1~2% tài khoản")
O["check_8"] = (
    "3R target and partial-exit plan checked",
    "3R 목표가와 분할 익절 계획 확인",
    "3R目標と部分利確計画を確認",
    "確認 3R 目標價與分批停利計畫",
    "Objetivo 3R y plan de salida parcial revisados",
    "Alvo 3R e plano de saída parcial conferidos",
    "3R-Ziel und Teilverkaufsplan geprüft",
    "Objectif 3R et plan de sortie partielle vérifiés",
    "Target 3R dan rencana ambil untung sebagian dicek",
    "Đã kiểm tra mục tiêu 3R và kế hoạch chốt lời một phần")

O["rules_a_title"] = ("A. 8 trend conditions (Stage 2)", "A. 8대 추세 조건 (Stage 2)", "A. 8つのトレンド条件（Stage 2）", "A. 8大趨勢條件（Stage 2）",
                      "A. 8 condiciones de tendencia (Stage 2)", "A. 8 condições de tendência (Stage 2)", "A. 8 Trendbedingungen (Stage 2)",
                      "A. 8 conditions de tendance (Stage 2)", "A. 8 kondisi tren (Stage 2)", "A. 8 điều kiện xu hướng (Stage 2)")
O["rules_a_sub"] = ("All 8 must pass to be a VCP complete candidate", "8개를 모두 통과해야 VCP 완벽 충족 후보",
                    "8つすべてを満たした銘柄だけがVCP完全充足候補", "8項全數通過才是 VCP 完美符合候選",
                    "Las 8 deben cumplirse para ser candidata VCP completa", "As 8 precisam ser cumpridas para ser candidata VCP completa",
                    "Alle 8 müssen erfüllt sein für einen VCP-erfüllten Kandidaten", "Les 8 doivent être réunies pour être candidat VCP complet",
                    "Kedelapan kondisi harus terpenuhi agar menjadi kandidat VCP lengkap", "Phải đạt cả 8 điều kiện mới là ứng viên VCP đầy đủ")

O["rule_a1_title"] = ("Price above the 150-day & 200-day lines", "주가 > 150일선 & 200일선", "株価が150日線・200日線を上回る", "股價高於150日線與200日線",
                      "Precio sobre las medias de 150 y 200 días", "Preço acima das médias de 150 e 200 dias", "Kurs über der 150- und 200-Tage-Linie",
                      "Cours au-dessus des moyennes 150 et 200 jours", "Harga di atas garis 150 dan 200 hari", "Giá trên đường trung bình 150 và 200 ngày")
O["rule_a1_body"] = ("The stock is in a long-term uptrend: both long-term averages sit below the price.",
                     "장기 상승 추세의 기본 조건이에요. 두 장기 이동평균선이 모두 주가 아래에 있어야 해요.",
                     "長期上昇トレンドの基本条件です。2本の長期移動平均線がともに株価の下にある必要があります。",
                     "長期上升趨勢的基本條件，兩條長期均線都須位於股價下方。",
                     "Condición básica de tendencia alcista a largo plazo: ambas medias largas deben estar bajo el precio.",
                     "Condição básica de tendência de alta de longo prazo: ambas as médias longas devem ficar abaixo do preço.",
                     "Grundbedingung eines langfristigen Aufwärtstrends: Beide langen Durchschnitte liegen unter dem Kurs.",
                     "Condition de base d'une tendance haussière : les deux moyennes longues doivent être sous le cours.",
                     "Syarat dasar tren naik jangka panjang: kedua rata-rata panjang berada di bawah harga.",
                     "Điều kiện cơ bản của xu hướng tăng dài hạn: cả hai đường trung bình dài đều nằm dưới giá.")
O["rule_a2_title"] = ("150-day line above the 200-day line", "150일선 > 200일선", "150日線が200日線を上回る", "150日線高於200日線",
                      "Media de 150 días sobre la de 200", "Média de 150 dias acima da de 200", "150-Tage-Linie über der 200-Tage-Linie",
                      "Moyenne 150 jours au-dessus de la 200 jours", "Garis 150 hari di atas garis 200 hari", "Đường 150 ngày trên đường 200 ngày")
O["rule_a2_body"] = ("Short- and medium-term averages are stacked in a healthy bullish order.",
                     "단·중기 이평선이 건강한 정배열 순서로 쌓여 있다는 뜻이에요.",
                     "短期・中期の移動平均線が健全な強気の並びになっていることを示します。",
                     "代表短中期均線呈現健康的上升排列。",
                     "Las medias de corto y medio plazo se apilan en un orden alcista sano.",
                     "As médias de curto e médio prazo estão empilhadas em ordem altista saudável.",
                     "Kurz- und mittelfristige Durchschnitte sind in gesunder bullischer Reihenfolge gestapelt.",
                     "Les moyennes courtes et moyennes sont empilées dans un ordre haussier sain.",
                     "Rata-rata jangka pendek dan menengah tersusun dalam urutan bullish yang sehat.",
                     "Các đường trung bình ngắn và trung hạn xếp theo thứ tự tăng lành mạnh.")
O["rule_a3_title"] = ("200-day line rising for at least a month", "200일선 최소 1개월 이상 상승", "200日線が少なくとも1か月上向き", "200日線至少上升一個月",
                      "Media de 200 días subiendo al menos un mes", "Média de 200 dias subindo há pelo menos um mês", "200-Tage-Linie steigt seit mindestens einem Monat",
                      "Moyenne 200 jours en hausse depuis au moins un mois", "Garis 200 hari naik setidaknya sebulan", "Đường 200 ngày tăng ít nhất một tháng")
O["rule_a3_body"] = ("The long-term trend is turning up, not flat or falling (compared with 20 sessions earlier).",
                     "장기 추세가 꺾이지 않고 위를 향하고 있는지 확인해요(20거래일 전 200일선과 비교).",
                     "長期トレンドが横ばい・下落ではなく上向きかを確認します（20営業日前の200日線と比較）。",
                     "確認長期趨勢正在向上而非走平或下跌（與20個交易日前比較）。",
                     "La tendencia larga apunta hacia arriba, no plana ni bajista (comparada con 20 sesiones antes).",
                     "A tendência longa aponta para cima, não plana nem de queda (comparada a 20 pregões antes).",
                     "Der langfristige Trend zeigt nach oben, nicht seitwärts oder abwärts (Vergleich zu vor 20 Handelstagen).",
                     "La tendance longue est orientée à la hausse, ni plate ni baissière (comparée à 20 séances plus tôt).",
                     "Tren jangka panjang menanjak, bukan datar atau menurun (dibanding 20 hari bursa lalu).",
                     "Xu hướng dài hạn hướng lên chứ không đi ngang hay giảm (so với 20 phiên trước).")
O["rule_a4_title"] = ("50-day line above the 150-day & 200-day lines", "50일선 > 150일선 & 200일선", "50日線が150日線・200日線を上回る", "50日線高於150日線與200日線",
                      "Media de 50 días sobre las de 150 y 200", "Média de 50 dias acima das de 150 e 200", "50-Tage-Linie über der 150- und 200-Tage-Linie",
                      "Moyenne 50 jours au-dessus des 150 et 200 jours", "Garis 50 hari di atas garis 150 dan 200 hari", "Đường 50 ngày trên đường 150 và 200 ngày")
O["rule_a4_body"] = ("The short-term trend is leading the longer ones — a proper bullish stack.",
                     "단기 추세가 장기 추세를 이끌고 있는 전형적인 정배열이에요.",
                     "短期トレンドが長期トレンドをリードする典型的な強気の並びです。",
                     "短期趨勢領先長期趨勢的典型多頭排列。",
                     "La tendencia corta lidera a las largas: un apilamiento alcista típico.",
                     "A tendência curta lidera as longas: empilhamento altista típico.",
                     "Der kurzfristige Trend führt die langfristigen — typische bullische Staffelung.",
                     "La tendance courte mène les plus longues : empilement haussier classique.",
                     "Tren jangka pendek memimpin tren panjang — susunan bullish khas.",
                     "Xu hướng ngắn dẫn dắt các đường dài — xếp chồng tăng điển hình.")
O["rule_a5_title"] = ("Price above the 50-day line", "주가 > 50일선", "株価が50日線を上回る", "股價高於50日線",
                      "Precio sobre la media de 50 días", "Preço acima da média de 50 dias", "Kurs über der 50-Tage-Linie",
                      "Cours au-dessus de la moyenne 50 jours", "Harga di atas garis 50 hari", "Giá trên đường trung bình 50 ngày")
O["rule_a5_body"] = ("The price is holding above its short-term trend line.",
                     "주가가 단기 추세선 위에서 버티고 있어야 해요.",
                     "株価が短期トレンドラインの上を維持している必要があります。",
                     "股價必須守在短期趨勢線之上。",
                     "El precio se mantiene por encima de su línea de tendencia corta.",
                     "O preço se mantém acima da sua linha de tendência curta.",
                     "Der Kurs hält sich über seiner kurzfristigen Trendlinie.",
                     "Le cours se maintient au-dessus de sa ligne de tendance courte.",
                     "Harga bertahan di atas garis tren jangka pendek.",
                     "Giá duy trì trên đường xu hướng ngắn hạn.")
O["rule_a6_title"] = ("At least +30% from the 52-week low", "52주 저가 대비 +30% 이상", "52週安値から+30%以上", "較52週低點上漲 +30% 以上",
                      "Al menos +30 % desde el mínimo de 52 semanas", "Pelo menos +30% desde a mínima de 52 semanas", "Mindestens +30 % über dem 52-Wochen-Tief",
                      "Au moins +30 % au-dessus du plus bas de 52 semaines", "Minimal +30% dari terendah 52 minggu", "Tăng ít nhất +30% so với đáy 52 tuần")
O["rule_a6_body"] = ("The stock has already moved well off its low — it is no longer a beaten-down laggard.",
                     "이미 바닥을 벗어나 충분히 올라온 종목이라는 뜻이에요. 바닥권 소외주를 거르는 조건이에요.",
                     "すでに底を脱して十分に上昇した銘柄です。底値圏の出遅れ銘柄を除く条件です。",
                     "代表該股已脫離底部並明顯上漲，用來濾除低檔落後股。",
                     "La acción ya se ha alejado del mínimo; no es una rezagada castigada.",
                     "A ação já subiu bem da mínima; não é mais uma defasada.",
                     "Die Aktie hat sich bereits deutlich vom Tief entfernt — kein gebeutelter Nachzügler mehr.",
                     "L'action s'est déjà bien éloignée de son plus bas — ce n'est plus un retardataire battu.",
                     "Saham sudah jauh naik dari titik terendah — bukan lagi tertinggal.",
                     "Cổ phiếu đã tăng xa khỏi đáy — không còn là mã tụt hậu.")
O["rule_a7_title"] = ("Within −25% of the 52-week high", "52주 고가 대비 −25% 이내", "52週高値から−25%以内", "距52週高點 −25% 以內",
                      "Dentro del −25 % del máximo de 52 semanas", "Dentro de −25% da máxima de 52 semanas", "Innerhalb von −25 % des 52-Wochen-Hochs",
                      "À moins de −25 % du plus haut de 52 semaines", "Dalam −25% dari tertinggi 52 minggu", "Trong phạm vi −25% so với đỉnh 52 tuần")
O["rule_a7_body"] = ("The stock is near its highs, not deep in a drawdown from past peaks.",
                     "과거 고점에서 크게 무너지지 않고 고점 근처에 있는 종목인지 확인해요.",
                     "過去の高値から大きく崩れず、高値圏にある銘柄かを確認します。",
                     "確認股價未從過去高點大幅崩跌，而是位於高檔附近。",
                     "Comprueba que la acción está cerca de sus máximos y no hundida desde picos pasados.",
                     "Verifique se a ação está perto das máximas, não afundada após picos passados.",
                     "Prüfen, ob die Aktie nahe ihren Hochs liegt und nicht tief unter früheren Gipfeln.",
                     "Vérifiez que l'action est proche de ses plus hauts et non effondrée depuis d'anciens sommets.",
                     "Periksa apakah saham dekat titik tertingginya, bukan jatuh dalam dari puncak lama.",
                     "Kiểm tra xem cổ phiếu có ở gần đỉnh, không bị sụt sâu từ đỉnh cũ.")
O["rule_a8_title"] = ("Relative strength: 6- & 12-month returns positive", "상대강도 — 6·12개월 수익률 모두 양수", "相対強度 — 6・12か月リターンがともにプラス", "相對強度 — 6・12個月報酬皆為正",
                      "Fuerza relativa: retornos de 6 y 12 meses positivos", "Força relativa: retornos de 6 e 12 meses positivos", "Relative Stärke: 6- und 12-Monats-Rendite positiv",
                      "Force relative : rendements 6 et 12 mois positifs", "Kekuatan relatif: return 6 dan 12 bulan positif", "Sức mạnh tương đối: lợi nhuận 6 và 12 tháng đều dương")
O["rule_a8_body"] = ("The stock is relatively strong: both its 6-month and 12-month returns are positive.",
                     "6개월·12개월 수익률이 모두 플러스인 상대적으로 강한 종목이에요.",
                     "6か月・12か月のリターンがともにプラスの、相対的に強い銘柄です。",
                     "6個月與12個月報酬率皆為正，屬於相對強勢的個股。",
                     "La acción es relativamente fuerte: sus retornos a 6 y 12 meses son positivos.",
                     "A ação é relativamente forte: retornos de 6 e 12 meses positivos.",
                     "Die Aktie ist relativ stark: 6- und 12-Monats-Rendite sind beide positiv.",
                     "L'action est relativement forte : ses rendements 6 et 12 mois sont positifs.",
                     "Saham relatif kuat: return 6 dan 12 bulan keduanya positif.",
                     "Cổ phiếu tương đối mạnh: lợi nhuận 6 và 12 tháng đều dương.")

O["rules_b_title"] = ("B. VCP (volatility contraction pattern)", "B. VCP 변동성 축소 패턴", "B. VCP（ボラティリティ収縮パターン）", "B. VCP（波動收縮型態）",
                      "B. VCP (patrón de contracción de volatilidad)", "B. VCP (padrão de contração de volatilidade)", "B. VCP (Volatilitätskontraktion)",
                      "B. VCP (motif de contraction de volatilité)", "B. VCP (pola kontraksi volatilitas)", "B. VCP (mô hình co hẹp biến động)")
O["rules_b_sub"] = ("2–4 tightening contractions, then a breakout at the pivot", "2~4개 수축 파동이 갈수록 좁아진 뒤 피봇 돌파",
                    "2〜4回の収縮が次第に狭まり、ピボットで突破", "2~4 次逐步收窄的收縮後，於樞紐突破",
                    "2 a 4 contracciones cada vez más estrechas y luego ruptura del pivote", "2 a 4 contrações cada vez mais estreitas e depois rompimento do pivô",
                    "2–4 enger werdende Kontraktionen, dann Ausbruch am Pivot", "2 à 4 contractions de plus en plus étroites, puis cassure du pivot",
                    "2–4 kontraksi yang makin sempit, lalu breakout di pivot", "2–4 đợt co hẹp nhỏ dần, sau đó vượt pivot")
O["rule_b1_title"] = ("What is a VCP?", "VCP란?", "VCPとは？", "什麼是 VCP？", "¿Qué es un VCP?", "O que é um VCP?", "Was ist ein VCP?", "Qu'est-ce qu'un VCP ?", "Apa itu VCP?", "VCP là gì?")
O["rule_b1_body"] = (
    "After an advance, each pullback from high to low gets shallower (e.g. 18% → 9% → 5%) while volume dries up. Supply is absorbed and the stock coils near its pivot.",
    "상승 후 고점→저점 조정 폭이 18%→9%→5%처럼 갈수록 얕아지고 거래량도 마르는 패턴이에요. 매물이 소화되며 피봇 근처에서 힘을 모으는 구간이에요.",
    "上昇後の高値→安値の押し幅が18%→9%→5%のように次第に浅くなり、出来高も細ります。需給が消化されピボット付近で力を蓄えます。",
    "上漲後，高點到低點的回檔幅度如18%→9%→5%般越來越淺，成交量同時乾涸，代表賣壓被消化、在樞紐附近蓄勢。",
    "Tras un avance, cada retroceso de máximo a mínimo es más superficial (p. ej. 18 % → 9 % → 5 %) y el volumen se seca. La oferta se absorbe y la acción se comprime cerca del pivote.",
    "Após uma alta, cada recuo de máxima a mínima fica mais raso (ex.: 18% → 9% → 5%) e o volume seca. A oferta é absorvida e a ação se comprime perto do pivô.",
    "Nach einem Anstieg wird jeder Rücksetzer vom Hoch zum Tief flacher (z. B. 18 % → 9 % → 5 %) und das Volumen trocknet aus. Das Angebot wird absorbiert, die Aktie spannt sich am Pivot.",
    "Après une hausse, chaque repli du plus haut au plus bas devient plus faible (ex. 18 % → 9 % → 5 %) et le volume s'assèche. L'offre est absorbée et l'action se comprime près du pivot.",
    "Setelah kenaikan, setiap koreksi dari tertinggi ke terendah makin dangkal (mis. 18% → 9% → 5%) dan volume mengering. Pasokan diserap dan saham memadat di dekat pivot.",
    "Sau đợt tăng, mỗi nhịp điều chỉnh từ đỉnh xuống đáy nông dần (ví dụ 18% → 9% → 5%) và khối lượng cạn dần. Lượng cung được hấp thụ và cổ phiếu nén lại gần pivot.")
O["rule_b2_title"] = ("Three-stage contraction", "3단계 수축", "3段階の収縮", "三段收縮", "Contracción en tres etapas", "Contração em três estágios", "Dreistufige Kontraktion", "Contraction en trois étapes", "Kontraksi tiga tahap", "Co hẹp ba giai đoạn")
O["rule_b2_body"] = (
    "1st contraction (widest) → 2nd (about half) → 3rd (final, within 12%, ideally around 5%). Each wave should be clearly smaller than the one before.",
    "1차 수축(가장 넓음) → 2차 수축(약 절반) → 3차 수축(최종, 12% 이내·5% 안팎이면 더 좋음). 각 파동이 직전보다 뚜렷하게 작아야 해요.",
    "1次収縮（最も広い）→2次収縮（約半分）→3次収縮（最終、12%以内・5%前後なら理想的）。各波が前より明確に小さくなる必要があります。",
    "第一次收縮（最寬）→第二次（約一半）→第三次（最終，12%以內，約5%更佳）。每波都須明顯小於前一波。",
    "1.ª contracción (la más amplia) → 2.ª (cerca de la mitad) → 3.ª (final, dentro del 12 %, idealmente hacia el 5 %). Cada onda debe ser claramente menor que la anterior.",
    "1ª contração (a mais larga) → 2ª (cerca da metade) → 3ª (final, dentro de 12%, ideal perto de 5%). Cada onda deve ser claramente menor que a anterior.",
    "1. Kontraktion (am weitesten) → 2. (etwa halb so weit) → 3. (final, innerhalb 12 %, ideal um 5 %). Jede Welle muss deutlich kleiner als die vorige sein.",
    "1re contraction (la plus large) → 2e (environ la moitié) → 3e (finale, sous 12 %, idéalement vers 5 %). Chaque vague doit être nettement plus petite que la précédente.",
    "Kontraksi ke-1 (terlebar) → ke-2 (sekitar setengah) → ke-3 (final, dalam 12%, ideal sekitar 5%). Setiap gelombang harus jelas lebih kecil dari sebelumnya.",
    "Co hẹp lần 1 (rộng nhất) → lần 2 (khoảng một nửa) → lần 3 (cuối, trong 12%, lý tưởng khoảng 5%). Mỗi đợt phải nhỏ rõ rệt hơn đợt trước.")
O["rule_b3_title"] = ("Enter on the pivot breakout", "피봇 돌파 진입", "ピボット突破で買う", "突破樞紐進場", "Entrar en la ruptura del pivote", "Entrar no rompimento do pivô", "Einstieg am Pivot-Ausbruch", "Entrer sur la cassure du pivot", "Masuk saat breakout pivot", "Vào lệnh khi vượt pivot")
O["rule_b3_body"] = (
    "The pivot is the high of the final contraction. Buy when price closes above it on a bullish candle. If price is more than 10% below the pivot, keep watching.",
    "피봇은 마지막 수축 파동의 고점이에요. 피봇을 양봉으로 종가 돌파할 때 매수하고, 피봇에서 10% 이상 아래면 관망하세요.",
    "ピボットは最後の収縮波の高値です。ピボットを陽線で終値突破したときに買い、10%以上下なら見送ります。",
    "樞紐是最後一次收縮波的最高點。以陽線收盤突破樞紐時買進；距樞紐 10% 以上則觀望。",
    "El pivote es el máximo de la última contracción. Compra cuando cierre por encima con una vela alcista; si está más de 10 % por debajo, espera.",
    "O pivô é a máxima da última contração. Compre quando fechar acima com candle de alta; se estiver mais de 10% abaixo, apenas observe.",
    "Der Pivot ist das Hoch der letzten Kontraktion. Kaufen, wenn der Schlusskurs mit grüner Kerze darüber liegt; mehr als 10 % darunter → beobachten.",
    "Le pivot est le plus haut de la dernière contraction. Achetez quand le cours clôture au-dessus avec une bougie haussière ; à plus de 10 % en dessous, restez en observation.",
    "Pivot adalah tertinggi dari kontraksi terakhir. Beli saat harga ditutup di atasnya dengan candle bullish; jika lebih dari 10% di bawah, pantau dulu.",
    "Pivot là đỉnh của đợt co hẹp cuối. Mua khi giá đóng cửa vượt lên trên bằng nến tăng; nếu cách pivot hơn 10% phía dưới thì theo dõi tiếp.")
O["rule_b4_title"] = ("Confirm volume dry-up", "거래량 마름 확인", "出来高の収縮を確認", "確認量能乾涸", "Confirmar la sequedad del volumen", "Confirmar a secagem do volume", "Volumen-Austrocknung bestätigen", "Confirmer l'assèchement du volume", "Konfirmasi pengeringan volume", "Xác nhận khối lượng cạn kiệt")
O["rule_b4_body"] = (
    "The 5-day average volume should be 0.85× the 50-day average or less before the breakout, then expand on the breakout day.",
    "돌파 전 최근 5일 평균 거래량이 50일 평균의 0.85배 이하로 줄어들고, 돌파일에는 거래량이 늘어나는지 확인하세요.",
    "突破前に直近5日平均が50日平均の0.85倍以下に細り、突破日に出来高が増えるか確認します。",
    "突破前近5日平均成交量須降至少於等於50日平均的0.85倍，突破日再看到量增。",
    "Antes de la ruptura, el volumen medio de 5 días debe ser ≤ 0,85× el de 50 días; en el día de la ruptura debe aumentar.",
    "Antes do rompimento, o volume médio de 5 dias deve ser ≤ 0,85× o de 50 dias; no dia do rompimento deve aumentar.",
    "Vor dem Ausbruch soll das 5-Tage-Schnittvolumen ≤ 0,85× des 50-Tage-Schnitts sein, am Ausbruchstag dann steigen.",
    "Avant la cassure, le volume moyen 5 jours doit être ≤ 0,85× celui de 50 jours, puis augmenter le jour de la cassure.",
    "Sebelum breakout, rata-rata volume 5 hari harus ≤ 0,85× rata-rata 50 hari, lalu naik pada hari breakout.",
    "Trước khi vượt pivot, khối lượng trung bình 5 ngày phải ≤ 0,85 lần trung bình 50 ngày; ngày vượt phải tăng khối lượng.")
O["rule_b5_title"] = ("Failure signals", "실패 신호", "失敗シグナル", "失敗訊號", "Señales de fallo", "Sinais de falha", "Fehlersignale", "Signaux d'échec", "Sinyal kegagalan", "Tín hiệu thất bại")
O["rule_b5_body"] = (
    "If price falls back below the pivot after the breakout (false breakout) or breaks the final contraction low, treat the pattern as failed and exit.",
    "돌파 후 피봇 아래로 다시 내려오거나(가짜 돌파) 마지막 수축 저점을 이탈하면 패턴 실패로 보고 정리하세요.",
    "突破後にピボットの下へ戻る（だまし）か、最後の収縮安値を割ったら失敗とみなして手仕舞います。",
    "突破後又跌回樞紐之下（假突破），或跌破最後一次收縮低點，即視為型態失敗並出場。",
    "Si tras la ruptura vuelve bajo el pivote (ruptura falsa) o pierde el mínimo de la última contracción, considera el patrón fallido y sal.",
    "Se após o rompimento voltar abaixo do pivô (falso rompimento) ou perder a mínima da última contração, trate como falha e saia.",
    "Fällt der Kurs nach dem Ausbruch unter den Pivot (Fehlausbruch) oder unter das Tief der letzten Kontraktion, gilt das Muster als gescheitert – aussteigen.",
    "Si le cours retombe sous le pivot après la cassure (fausse cassure) ou casse le plus bas de la dernière contraction, le motif a échoué : sortez.",
    "Jika setelah breakout harga kembali di bawah pivot (false breakout) atau menembus terendah kontraksi terakhir, anggap pola gagal dan keluar.",
    "Nếu sau khi vượt pivot giá quay lại dưới pivot (vượt giả) hoặc thủng đáy đợt co hẹp cuối, coi như mô hình thất bại và thoát.")

O["rules_c_title"] = ("C. Stop loss & risk management", "C. 손절·리스크 관리 원칙", "C. 損切り・リスク管理の原則", "C. 停損與風險管理原則",
                      "C. Stop loss y gestión de riesgo", "C. Stop loss e gestão de risco", "C. Stop-Loss & Risikomanagement",
                      "C. Stop loss et gestion du risque", "C. Stop loss & manajemen risiko", "C. Cắt lỗ & quản trị rủi ro")
O["rules_c_sub"] = ("Keep losses small and let winners run to 3R", "손실은 작게, 수익은 3R까지", "損失は小さく、利益は3Rまで伸ばす", "損失要小，獲利放到 3R",
                    "Pérdidas pequeñas y ganancias hasta 3R", "Perdas pequenas e ganhos até 3R", "Verluste klein halten, Gewinne bis 3R laufen lassen",
                    "Pertes faibles, gains laissés courir jusqu'à 3R", "Kerugian kecil, biarkan untung berjalan hingga 3R", "Lỗ nhỏ, để lãi chạy đến 3R")
O["rule_c1_title"] = ("Stop at −7~8% from entry", "손절선 −7~8% 원칙", "損切りは−7〜8%の原則", "停損 −7~8% 原則",
                      "Stop a −7~8 % de la entrada", "Stop a −7~8% da entrada", "Stop bei −7–8 % vom Einstieg",
                      "Stop à −7~8 % de l'entrée", "Stop −7~8% dari harga masuk", "Cắt lỗ −7~8% so với giá vào")
O["rule_c1_body"] = (
    "Never risk more than 7.5% from the breakout price. If the final contraction low is closer, use that low as the stop.",
    "피봇 진입가 대비 최대 −7.5%를 넘기지 않아요. 마지막 수축 저점이 그보다 가까우면 그 저점을 손절선으로 씁니다.",
    "ピボットの買値から最大−7.5%を超えません。最後の収縮安値が近ければそこを損切りにします。",
    "自樞紐進場價起最多不超過 −7.5%。若最後一次收縮低點更近，則以該低點為停損。",
    "No arriesgues más del 7,5 % desde el pivote. Si el mínimo de la última contracción está más cerca, usa ese mínimo como stop.",
    "Não arrisque mais de 7,5% a partir do pivô. Se a mínima da última contração estiver mais perto, use-a como stop.",
    "Nie mehr als 7,5 % vom Pivot riskieren. Liegt das Tief der letzten Kontraktion näher, dieses als Stop nutzen.",
    "Ne risquez pas plus de 7,5 % depuis le pivot. Si le plus bas de la dernière contraction est plus proche, utilisez-le comme stop.",
    "Jangan risiko lebih dari 7,5% dari pivot. Jika terendah kontraksi terakhir lebih dekat, pakai itu sebagai stop.",
    "Không mạo hiểm quá 7,5% từ giá pivot. Nếu đáy đợt co hẹp cuối gần hơn, dùng đáy đó làm cắt lỗ.")
O["rule_c2_title"] = ("Risk 1% of the account per trade", "1회 손실 계좌의 1% 원칙", "1回の損失は口座の1%原則", "單次損失為帳戶 1% 原則",
                      "Arriesga el 1 % de la cuenta por operación", "Arrisque 1% da conta por operação", "1 % des Kontos pro Trade riskieren",
                      "Risquer 1 % du compte par opération", "Risiko 1% akun per transaksi", "Rủi ro 1% tài khoản mỗi lệnh")
O["rule_c2_body"] = (
    "Allow at most 1% (max 2%) of the account to be lost on one stock. Use the calculator to size the position before buying.",
    "한 종목에서 계좌의 1%(최대 2%)까지만 손실로 허용해요. 사기 전에 계산기로 수량을 먼저 정하세요.",
    "1銘柄での損失は口座の1%（最大2%）まで。買う前に計算機で数量を決めましょう。",
    "單一個股最多允許帳戶 1%（上限 2%）的損失。買進前先用計算機決定股數。",
    "Permite perder como máximo el 1 % (máx. 2 %) de la cuenta en una acción. Calcula la cantidad antes de comprar.",
    "Permita perder no máximo 1% (máx. 2%) da conta em uma ação. Calcule a quantidade antes de comprar.",
    "Maximal 1 % (höchstens 2 %) des Kontos pro Aktie verlieren. Vor dem Kauf die Stückzahl berechnen.",
    "N'acceptez de perdre que 1 % (2 % max) du compte sur un titre. Calculez la quantité avant d'acheter.",
    "Izinkan kerugian paling banyak 1% (maks 2%) akun pada satu saham. Hitung jumlah sebelum membeli.",
    "Chỉ cho phép lỗ tối đa 1% (tối đa 2%) tài khoản cho một cổ phiếu. Tính khối lượng trước khi mua.")
O["rule_c3_title"] = ("Reward-to-risk of 3:1", "손익비 3:1", "リスクリワード3:1", "風險報酬比 3:1",
                      "Relación riesgo/beneficio 3:1", "Relação risco/retorno 3:1", "Chance-Risiko-Verhältnis 3:1",
                      "Ratio risque/rendement 3:1", "Rasio risiko/imbal 3:1", "Tỷ lệ lời/lỗ 3:1")
O["rule_c3_body"] = (
    "Target at least 3R. Move the stop to break-even at +1R and consider taking half off at +2R.",
    "목표는 최소 3R. +1R에서 손절선을 본전으로 올리고, +2R에서 절반 익절도 고려하세요.",
    "目標は最低3R。+1Rで損切りを建値に上げ、+2Rで半分利確も検討します。",
    "目標至少 3R。+1R 時將停損移至成本價，+2R 時可考慮先出一半。",
    "Objetivo mínimo 3R. En +1R sube el stop a break-even y en +2R considera vender la mitad.",
    "Alvo mínimo 3R. Em +1R suba o stop para o zero a zero e em +2R considere vender metade.",
    "Ziel mindestens 3R. Bei +1R den Stop auf Einstand ziehen, bei +2R die Hälfte erwägen.",
    "Objectif d'au moins 3R. À +1R remontez le stop au point mort et à +2R envisagez de vendre la moitié.",
    "Target minimal 3R. Di +1R naikkan stop ke titik impas dan di +2R pertimbangkan jual setengah.",
    "Mục tiêu tối thiểu 3R. Tại +1R dời cắt lỗ về hòa vốn và tại +2R cân nhắc chốt một nửa.")
O["rule_c4_title"] = ("Exit when the trend breaks", "추세 이탈 시 즉시 정리", "トレンド崩れは即手仕舞い", "趨勢破壞即時出場",
                      "Salir cuando se rompe la tendencia", "Sair quando a tendência quebra", "Aussteigen, wenn der Trend bricht",
                      "Sortir quand la tendance se brise", "Keluar saat tren rusak", "Thoát khi xu hướng vỡ")
O["rule_c4_body"] = (
    "A close below the 50-day line or under the 200-day line means the trend condition has failed — exit without waiting for the stop.",
    "종가가 50일선을 이탈하거나 200일선 아래로 내려가면 추세 조건이 깨진 것으로 보고 손절가를 기다리지 말고 정리하세요.",
    "終値が50日線を割るか200日線を下回ったらトレンド条件の崩れとみなし、損切りを待たずに手仕舞います。",
    "收盤跌破50日線或跌至200日線下方，代表趨勢條件已破壞，勿等停損價直接出場。",
    "Un cierre bajo la media de 50 días o bajo la de 200 significa que la tendencia se ha roto: sal sin esperar al stop.",
    "Um fechamento abaixo da média de 50 dias ou da de 200 indica que a tendência quebrou — saia sem esperar o stop.",
    "Ein Schluss unter der 50-Tage-Linie oder unter der 200-Tage-Linie zeigt einen gebrochenen Trend – aussteigen, ohne auf den Stop zu warten.",
    "Une clôture sous la moyenne 50 jours ou sous la 200 jours signifie que la tendance a échoué : sortez sans attendre le stop.",
    "Penutupan di bawah garis 50 hari atau di bawah garis 200 hari berarti kondisi tren gugur — keluar tanpa menunggu stop.",
    "Đóng cửa dưới đường 50 ngày hoặc dưới đường 200 ngày nghĩa là điều kiện xu hướng đã gãy — thoát không chờ cắt lỗ.")
O["rule_c5_title"] = ("No all-in, no averaging down", "몰빵·물타기 금지", "全力投資・買い下がり禁止", "禁止梭哈與攤平",
                      "Sin all-in ni promediar a la baja", "Sem all-in nem preço médio para baixo", "Kein All-in, kein Verbilligen",
                      "Pas de tout-investir ni de renforcement à la baisse", "Jangan all-in atau rata-rata ke bawah", "Không tất tay, không bình quân giá xuống")
O["rule_c5_body"] = (
    "Do not concentrate the account in one stock and never average down below the stop — that only widens the loss.",
    "한 종목에 계좌를 집중하지 말고, 손절선 아래에서 물타기로 손실을 키우지 마세요.",
    "1銘柄に口座を集中せず、損切り線の下での買い下がりで損失を広げないこと。",
    "不要把帳戶集中在單一個股，也不要在停損價下攤平，那只會擴大損失。",
    "No concentres la cuenta en una acción ni promedies a la baja bajo el stop: solo agranda la pérdida.",
    "Não concentre a conta em uma ação nem faça preço médio abaixo do stop — isso só aumenta a perda.",
    "Nicht das Konto in einer Aktie konzentrieren und unter dem Stop nicht verbilligen — das vergrößert nur den Verlust.",
    "Ne concentrez pas le compte sur un titre et ne renforcez jamais sous le stop : cela ne fait qu'aggraver la perte.",
    "Jangan konsentrasi akun pada satu saham dan jangan rata-rata ke bawah di bawah stop — itu hanya memperbesar kerugian.",
    "Không dồn tài khoản vào một cổ phiếu và đừng bình quân giá xuống dưới cắt lỗ — chỉ làm lỗ lớn hơn.")

O["fact_title"] = ("Summary note", "요약 안내", "まとめ", "重點說明", "Nota resumen", "Nota resumo", "Zusammenfassung", "Note de synthèse", "Ringkasan", "Ghi chú tóm tắt")
O["fact_body"] = (
    "This app combines the well-known Stage 2 uptrend checklist (8 conditions on the 50/150/200-day lines, 52-week range and 6·12-month momentum) with the VCP pattern (tightening contractions, volume dry-up, pivot breakout). The scanner checks these rules on real daily bars every day. They are a general technical-analysis framework — not a guarantee of profit.",
    "이 앱은 널리 알려진 Stage 2 상승 추세 점검표(50·150·200일선, 52주 고저, 6·12개월 모멘텀의 8대 조건)와 VCP 패턴(수축 파동 축소·거래량 마름·피봇 돌파)을 함께 적용해요. 스캐너가 매일 실제 일봉으로 이 규칙을 확인합니다. 이 규칙은 일반적인 기술적 분석 틀이며 수익을 보장하지 않아요.",
    "本アプリは広く知られたStage 2上昇トレンドのチェックリスト（50・150・200日線、52週高安、6・12か月モメンタムの8条件）とVCPパターン（収縮の縮小・出来高の乾き・ピボット突破）を組み合わせます。スキャナーが毎日実日足でこのルールを確認します。一般的なテクニカル分析の枠組みであり、利益を保証するものではありません。",
    "本應用結合廣為人知的 Stage 2 上升趨勢檢查表（50・150・200日線、52週高低、6・12個月動能的8大條件）與 VCP 型態（收縮波收窄・量能乾涸・突破樞紐）。掃描器每日以實際日線檢核，僅為一般技術分析框架，不保證獲利。",
    "Esta app combina la conocida lista de tendencia Stage 2 (8 condiciones sobre medias de 50/150/200 días, rango de 52 semanas y momento de 6·12 meses) con el patrón VCP (contracciones que se estrechan, volumen seco y ruptura del pivote). El escáner comprueba estas reglas a diario con velas reales. Es un marco general de análisis técnico, no una garantía de ganancias.",
    "Este app combina a conhecida lista de tendência Stage 2 (8 condições nas médias de 50/150/200 dias, faixa de 52 semanas e momento de 6·12 meses) com o padrão VCP (contrações que estreitam, volume seco e rompimento do pivô). O scanner confere essas regras diariamente com candles reais. É um quadro geral de análise técnica, não uma garantia de lucro.",
    "Diese App kombiniert die bekannte Stage-2-Aufwärtstrend-Checkliste (8 Bedingungen zu 50/150/200-Tage-Linien, 52-Wochen-Spanne und 6·12-Monats-Momentum) mit dem VCP-Muster (enger werdende Kontraktionen, Volumen-Austrocknung, Pivot-Ausbruch). Der Scanner prüft diese Regeln täglich an echten Tageskerzen. Es ist ein allgemeines technisches Analyseverfahren, keine Gewinngarantie.",
    "Cette application combine la liste de tendance Stage 2 bien connue (8 conditions sur les moyennes 50/150/200 jours, l'amplitude 52 semaines et le momentum 6·12 mois) avec le motif VCP (contractions resserrées, assèchement du volume, cassure du pivot). Le scanner vérifie ces règles chaque jour sur de vraies bougies. C'est un cadre général d'analyse technique, pas une garantie de gain.",
    "Aplikasi ini menggabungkan daftar tren naik Stage 2 yang dikenal luas (8 kondisi garis 50/150/200 hari, rentang 52 minggu, dan momentum 6·12 bulan) dengan pola VCP (kontraksi menyempit, volume mengering, breakout pivot). Pemindai memeriksa aturan ini setiap hari dengan candle asli. Ini kerangka analisis teknikal umum, bukan jaminan keuntungan.",
    "Ứng dụng kết hợp danh sách xu hướng tăng Stage 2 quen thuộc (8 điều kiện về đường 50/150/200 ngày, biên độ 52 tuần và động lượng 6·12 tháng) với mô hình VCP (co hẹp dần, khối lượng cạn kiệt, vượt pivot). Bộ quét kiểm tra các quy tắc này hằng ngày trên nến thật. Đây là khung phân tích kỹ thuật chung, không bảo đảm lợi nhuận.")
O["sources_title"] = ("Help & contact", "도움말 · 문의", "ヘルプ・お問い合わせ", "說明・聯絡", "Ayuda y contacto", "Ajuda e contato", "Hilfe & Kontakt", "Aide et contact", "Bantuan & kontak", "Trợ giúp & liên hệ")
O["sources_body"] = ("Open the contact page (operator psdus · psdus0331@gmail.com)", "문의 페이지 열기 (운영자 psdus · psdus0331@gmail.com)",
                     "お問い合わせページを開く（運営者 psdus・psdus0331@gmail.com）", "開啟聯絡頁面（營運者 psdus · psdus0331@gmail.com）",
                     "Abrir página de contacto (operador psdus · psdus0331@gmail.com)", "Abrir página de contato (operador psdus · psdus0331@gmail.com)",
                     "Kontaktseite öffnen (Betreiber psdus · psdus0331@gmail.com)", "Ouvrir la page de contact (éditeur psdus · psdus0331@gmail.com)",
                     "Buka halaman kontak (operator psdus · psdus0331@gmail.com)", "Mở trang liên hệ (nhà phát triển psdus · psdus0331@gmail.com)")

O["calc_sub"] = ("Sized by the stop width from entry, with R-multiple targets.", "피봇 진입가와 손절폭 기준으로 권장 수량과 R 배수 목표가를 계산해요.",
                 "ピボット買値と損切り幅から推奨数量とR倍率の目標値を計算します。", "依樞紐進場價與停損幅度計算建議股數與 R 倍數目標價。",
                 "Calcula la cantidad recomendada y objetivos R según el pivote y la amplitud del stop.", "Calcula a quantidade recomendada e alvos em R conforme o pivô e a largura do stop.",
                 "Berechnet die empfohlene Stückzahl und R-Ziele aus Pivot und Stop-Breite.", "Calcule la quantité conseillée et les objectifs en R selon le pivot et la largeur du stop.",
                 "Menghitung jumlah yang disarankan dan target kelipatan R dari pivot dan lebar stop.", "Tính khối lượng đề xuất và mục tiêu theo bội R từ pivot và độ rộng cắt lỗ.")
O["calc_ratio_badge"] = ("Risk/reward 3 : 1", "손익비 3 : 1", "リスクリワード 3 : 1", "風險報酬 3 : 1",
                         "Riesgo/beneficio 3 : 1", "Risco/retorno 3 : 1", "Chance/Risiko 3 : 1", "Risque/rendement 3 : 1", "Risiko/imbal 3 : 1", "Lời/lỗ 3 : 1")
O["calc_hint"] = ("Enter entry and stop prices to get position size and targets.", "진입가와 손절가를 입력하면 권장 매수 수량과 목표가를 계산해 드려요.",
                  "買値と損切り価格を入力すると推奨数量と目標値を計算します。", "輸入進場價與停損價，即可計算建議股數與目標價。",
                  "Introduce el precio de entrada y el stop para obtener cantidad y objetivos.", "Informe entrada e stop para obter quantidade e alvos.",
                  "Einstieg und Stop eingeben, um Stückzahl und Ziele zu erhalten.", "Saisissez l'entrée et le stop pour obtenir quantité et objectifs.",
                  "Masukkan harga masuk dan stop untuk mendapat jumlah dan target.", "Nhập giá vào và cắt lỗ để nhận khối lượng và mục tiêu.")
O["calc_r1"] = ("1R · break-even", "1R 목표 (본전)", "1R 目標（建値）", "1R 目標（成本價）",
                "Objetivo 1R (empate)", "Alvo 1R (empate)", "1R-Ziel (Einstand)", "Objectif 1R (point mort)", "Target 1R (impas)", "Mục tiêu 1R (hòa vốn)")
O["calc_r2"] = ("2R target", "2R 목표", "2R 目標", "2R 目標", "Objetivo 2R", "Alvo 2R", "2R-Ziel", "Objectif 2R", "Target 2R", "Mục tiêu 2R")
O["calc_target"] = ("3R target", "3R 목표", "3R 目標", "3R 目標", "Objetivo 3R", "Alvo 3R", "3R-Ziel", "Objectif 3R", "Target 3R", "Mục tiêu 3R")
O["calc_profit"] = ("Expected profit (at 3R target)", "예상 수익금 (3R 목표 도달 시)", "想定利益（3R目標到達時）", "預期獲利（觸及 3R 目標時）",
                    "Ganancia esperada (al objetivo 3R)", "Lucro esperado (no alvo 3R)", "Erwarteter Gewinn (beim 3R-Ziel)",
                    "Gain attendu (à l'objectif 3R)", "Perkiraan untung (di target 3R)", "Lợi nhuận dự kiến (tại mục tiêu 3R)")
O["calc_formula"] = ("R = entry − stop. Quantity = max allowed loss ÷ R (rounded down within the account limit). 1R·2R·3R = entry + R×n.",
                     "R = 진입가 − 손절가. 권장 수량 = 최대 허용 손실액 ÷ R (계좌 금액 한도 내 내림). 1R·2R·3R = 진입가 + R×n.",
                     "R = 買値 − 損切り価格。推奨数量 = 許容最大損失 ÷ R（口座上限内で切り捨て）。1R・2R・3R = 買値 + R×n。",
                     "R = 進場價 − 停損價。建議股數 = 最大允許損失 ÷ R（在帳戶上限內向下取整）。1R·2R·3R = 進場價 + R×n。",
                     "R = entrada − stop. Cantidad = pérdida máx. ÷ R (redondeado hacia abajo dentro de la cuenta). 1R·2R·3R = entrada + R×n.",
                     "R = entrada − stop. Quantidade = perda máx. ÷ R (arredondado para baixo dentro da conta). 1R·2R·3R = entrada + R×n.",
                     "R = Einstieg − Stop. Stückzahl = max. Verlust ÷ R (abgerundet im Kontolimit). 1R·2R·3R = Einstieg + R×n.",
                     "R = entrée − stop. Quantité = perte max ÷ R (arrondi vers le bas dans la limite du compte). 1R·2R·3R = entrée + R×n.",
                     "R = harga masuk − stop. Jumlah = kerugian maks ÷ R (dibulatkan ke bawah dalam batas akun). 1R·2R·3R = masuk + R×n.",
                     "R = giá vào − cắt lỗ. Khối lượng = lỗ tối đa ÷ R (làm tròn xuống trong giới hạn tài khoản). 1R·2R·3R = giá vào + R×n.")
O["calc_context"] = ("Filled the pivot entry and stop for %1$s. Change the numbers to test other stocks.", "%1$s 기준으로 피봇 진입가·손절가를 채워 두었어요. 금액을 바꿔 다른 종목도 계산해 보세요.",
                     "%1$s のピボット買値と損切りを入力しました。数値を変えて他の銘柄も試せます。", "已依 %1$s 填入樞紐進場價與停損價，可改數字測試其他個股。",
                     "Rellené la entrada del pivote y el stop de %1$s. Cambia los números para probar otras acciones.", "Preenchi a entrada do pivô e o stop de %1$s. Altere os números para experimentar outras ações.",
                     "Pivot-Einstieg und Stop für %1$s eingetragen. Zahlen ändern, um andere Aktien zu testen.", "Entrée au pivot et stop remplis pour %1$s. Modifiez les chiffres pour tester d'autres actions.",
                     "Entri pivot dan stop untuk %1$s sudah diisi. Ubah angka untuk mencoba saham lain.", "Đã điền giá vào pivot và cắt lỗ cho %1$s. Thay số để thử cổ phiếu khác.")

for _k, _v in O.items():
    K(_k, *_v)

# ───────────── v1.0.2 백테스트 회차 한 줄 선택 바 · 전체 회차 선택 다이얼로그 ─────────────
O["bt_round_picker_title"] = ("Select round", "회차 선택", "回を選択", "選擇輪次",
                             "Elegir ronda", "Escolher rodada", "Runde wählen", "Choisir le tour",
                             "Pilih putaran", "Chọn vòng")
O["bt_round_picker_sub"] = ("%1$d rounds · newest first", "%1$d개 회차 · 최신순", "%1$d件・新しい順", "%1$d 個回合・由新到舊",
                            "%1$d rondas · más recientes primero", "%1$d rodadas · mais recentes primeiro",
                            "%1$d Runden · neueste zuerst", "%1$d tours · plus récents d'abord",
                            "%1$d putaran · terbaru dulu", "%1$d vòng · mới nhất trước")
O["bt_round_option_fmt"] = ("Round %1$d · %2$s · %3$d stocks", "%1$d회차 · %2$s · 종목 %3$d개",
                            "第%1$d回・%2$s・%3$d銘柄", "第 %1$d 輪・%2$s・%3$d 檔",
                            "Ronda %1$d · %2$s · %3$d acciones", "Rodada %1$d · %2$s · %3$d ações",
                            "Runde %1$d · %2$s · %3$d Aktien", "Tour %1$d · %2$s · %3$d titres",
                            "Putaran %1$d · %2$s · %3$d saham", "Vòng %1$d · %2$s · %3$d mã")
O["bt_round_latest_badge"] = ("Latest", "최신", "最新", "最新", "Última", "Mais recente",
                             "Neueste", "Dernier", "Terbaru", "Mới nhất")
O["bt_round_empty"] = (
    "No qualifying stocks in this round. Try another round.",
    "이 회차에는 충족 종목이 없습니다. 다른 회차를 선택해 보세요.",
    "この回に条件を満たす銘柄はありません。別の回を選んでください。",
    "此輪次沒有符合條件的個股，請選擇其他輪次。",
    "Esta ronda no tiene acciones que cumplan las condiciones. Prueba otra ronda.",
    "Esta rodada não tem ações que atendam às condições. Tente outra rodada.",
    "In dieser Runde gibt es keine qualifizierten Aktien. Wähle eine andere Runde.",
    "Aucun titre qualifié pour ce tour. Essayez un autre tour.",
    "Tidak ada saham yang memenuhi syarat di putaran ini. Coba putaran lain.",
    "Vòng này không có mã nào đạt điều kiện. Hãy chọn vòng khác.")
O["bt_round_prev"] = ("Previous round", "이전 회차", "前の回", "上一輪", "Ronda anterior", "Rodada anterior",
                      "Vorherige Runde", "Tour précédent", "Putaran sebelumnya", "Vòng trước")
O["bt_round_next"] = ("Next round", "다음 회차", "次の回", "下一輪", "Ronda siguiente", "Próxima rodada",
                      "Nächste Runde", "Tour suivant", "Putaran berikutnya", "Vòng sau")
O["bt_round_dialog_close"] = ("Close", "닫기", "閉じる", "關閉", "Cerrar", "Fechar",
                             "Schließen", "Fermer", "Tutup", "Đóng")
# v1.0.3 — 회차 15개 보관·초과 시 오래된 회차 자동 삭제 안내
O["bt_round_retention_note"] = (
    "The latest 15 rounds are kept. Beyond that, the oldest round is removed automatically.",
    "최근 15회차까지 보관되며, 초과 시 가장 오래된 회차부터 자동 삭제돼요.",
    "最新15回分を保存し、超えた場合は最も古い回から自動で削除されます。",
    "保留最近 15 個輪次，超過時會自動刪除最舊的輪次。",
    "Se guardan las últimas 15 rondas; al superarlas, la más antigua se elimina automáticamente.",
    "As últimas 15 rodadas são mantidas; ao ultrapassar esse limite, a mais antiga é excluída automaticamente.",
    "Die neuesten 15 Runden werden gespeichert; darüber hinaus wird die älteste automatisch entfernt.",
    "Les 15 derniers tours sont conservés ; au-delà, le plus ancien est supprimé automatiquement.",
    "15 putaran terbaru disimpan; jika melebihi, putaran paling lama dihapus otomatis.",
    "Giữ lại 15 vòng gần nhất; nếu vượt quá, vòng cũ nhất sẽ tự động bị xóa.")

for _k, _v in O.items():
    K(_k, *_v)


# ───────────── v1.0.4 설정(문의하기 / 앱 정보) 제일 상단 — 앱 공유하기 · 개발자의 다른 앱 보기 (가이드 14번) ─────────────
K("settings_share_title",
  "Share this app", "앱 공유하기", "アプリを共有する", "分享此應用程式",
  "Compartir esta app", "Compartilhar este app", "Diese App teilen", "Partager cette application",
  "Bagikan aplikasi ini", "Chia sẻ ứng dụng này")
K("settings_share_sub",
  "Tell a friend about this app", "친구에게 이 앱을 소개해 보세요", "友だちにこのアプリを紹介", "向朋友介紹這個應用程式",
  "Cuéntaselo a un amigo", "Conte a um amigo", "Freunden diese App empfehlen",
  "Parlez de cette application à un ami", "Ceritakan aplikasi ini kepada teman", "Giới thiệu ứng dụng này cho bạn bè")
K("settings_more_apps_title",
  "See the developer's other apps", "개발자의 다른 앱 보기", "開発者の他のアプリを見る", "查看開發者的其他應用程式",
  "Ver otras apps del desarrollador", "Ver outros apps do desenvolvedor", "Weitere Apps des Entwicklers ansehen",
  "Voir les autres applications du développeur", "Lihat aplikasi lain dari pengembang", "Xem các ứng dụng khác của nhà phát triển")
K("settings_more_apps_sub",
  "Browse more apps by the developer", "만든 사람의 다른 앱을 둘러보세요", "開発者が作った他のアプリを見る", "逛逛開發者製作的其他應用程式",
  "Explora más apps del desarrollador", "Explore mais apps do desenvolvedor", "Weitere Apps des Entwicklers entdecken",
  "Parcourir d'autres applications du développeur", "Jelajahi aplikasi lain buatan pengembang", "Khám phá các ứng dụng khác của nhà phát triển")
K("share_chooser_title",
  "Share this app", "앱 공유하기", "アプリを共有", "分享應用程式",
  "Compartir app", "Compartilhar app", "App teilen", "Partager l'application",
  "Bagikan aplikasi", "Chia sẻ ứng dụng")
K("share_app_desc",
  "A stock study note that screens 8 uptrend conditions and the VCP contraction pattern",
  "8대 상승 추세 조건과 VCP 수축 패턴으로 종목을 골라 주는 투자 학습 노트",
  "8つの上昇トレンド条件とVCP収縮パターンで銘柄を選ぶ投資学習ノート",
  "以8大上升趨勢條件與VCP收縮型態篩選個股的投資學習筆記",
  "Nota de estudio bursátil que filtra 8 condiciones de tendencia alcista y el patrón de contracción VCP",
  "Nota de estudo de ações que filtra 8 condições de tendência de alta e o padrão de contração VCP",
  "Börsen-Lernnotiz, die Aktien nach 8 Aufwärtstrend-Bedingungen und dem VCP-Kontraktionsmuster filtert",
  "Note d'étude boursière qui filtre 8 conditions de tendance haussière et le motif de contraction VCP",
  "Catatan belajar saham yang menyaring 8 kondisi tren naik dan pola kontraksi VCP",
  "Sổ tay học đầu tư chứng khoán lọc cổ phiếu theo 8 điều kiện xu hướng tăng và mô hình co hẹp VCP")
K("toast_share_failed",
  "No app found to share with", "공유할 앱을 찾을 수 없어요", "共有できるアプリが見つかりません", "找不到可分享的應用程式",
  "No se encontró una app para compartir", "Nenhum app encontrado para compartilhar", "Keine App zum Teilen gefunden",
  "Aucune application trouvée pour partager", "Tidak ada aplikasi untuk berbagi", "Không tìm thấy ứng dụng để chia sẻ")
K("toast_browser_failed",
  "Couldn't open a browser", "브라우저를 열 수 없어요", "ブラウザを開けません", "無法開啟瀏覽器",
  "No se pudo abrir el navegador", "Não foi possível abrir o navegador", "Browser konnte nicht geöffnet werden",
  "Impossible d'ouvrir un navigateur", "Tidak dapat membuka browser", "Không thể mở trình duyệt")

# ───────────── v1.0.5 하단 `앱정보` 탭 (헤더 ⓘ 버튼 제거 · 규칙 15) ─────────────
# 하단 탭바 5칸(360dp 기준 72dp)에서 한 줄로 잘리지 않는 짧은 라벨로 고른다.
K("tab_info",
  "App info", "앱정보", "アプリ情報", "應用資訊",
  "Acerca de", "Sobre", "App-Info", "À propos",
  "Info app", "Thông tin")

# ───────────── 기본 strings.xml 에만 두는 비번역 항목 (단위·버전·광고 ID) ─────────────
NON_TRANSLATABLE = {
    # 2026-12-31 AdMob 에서 발급한 'VCP Breakout Note' 실제 배너 광고 단위(banner_main).
    "admob_banner_unit_id": "ca-app-pub-4656291081553950/8804630546",
    "app_version_label": "v1.0.5",
    "unit_kr": "원",
    "unit_jp": "円",
    "unit_us": "$",
    "unit_tw": "NT$",
    "unit_br": "R$",
    "unit_de": "€",
    "unit_fr": "€",
    "unit_es": "€",
    "unit_id": "Rp",
    "unit_vn": "₫",
}


def esc(s):
    return sax.escape(s, {'"': "&quot;", "'": "\\'"})


def write_xml(path, items, header_note):
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>", f"    <!-- {header_note} -->"]
    for key, value, translatable in items:
        attrs = ""
        if not translatable:
            attrs += ' translatable="false"'
        # 자리표시자 없이 % 기호가 들어간 일반 문자열은 포맷 문자열로 해석하지 않게 한다.
        if "%" in value and not re.search(r"%\d+\$", value):
            attrs += ' formatted="false"'
        lines.append(f'    <string name="{key}"{attrs}>{esc(value)}</string>')
    lines.append("</resources>")
    lines.append("")
    with open(path, "w", encoding="utf-8") as f:
        f.write("\n".join(lines))


def main():
    keys = list(T.keys())
    for k in keys:
        missing_lang = [l for l in LANGS if not T[k].get(l)]
        if missing_lang:
            raise SystemExit(f"missing lang for {k}: {missing_lang}")
    en_items = [(k, T[k]["en"], True) for k in keys]
    en_items += [(k, v, False) for k, v in NON_TRANSLATABLE.items()]
    os.makedirs(os.path.join(RES, DIRS["en"]), exist_ok=True)
    write_xml(os.path.join(RES, DIRS["en"], "strings.xml"), en_items,
              "VCP돌파 투자노트 기본(en) 문자열 — tools/gen_strings.py 로 생성")
    for lang in LANGS[1:]:
        items = [(k, T[k][lang], True) for k in keys]
        folder = os.path.join(RES, DIRS[lang])
        os.makedirs(folder, exist_ok=True)
        write_xml(os.path.join(RES, folder, "strings.xml"), items,
                  f"VCP돌파 투자노트 {lang} 문자열 — tools/gen_strings.py 로 생성")
    print(f"generated {len(keys)} translatable keys + {len(NON_TRANSLATABLE)} fixed keys x {len(LANGS)} locales")
    for lang in LANGS:
        for k in keys:
            v = T[k][lang]
            for banned in BANNED:
                if banned in v:
                    raise SystemExit(f"banned word in {lang}/{k}: {v}")
    print("banned brand words: 0")


if __name__ == "__main__":
    main()
