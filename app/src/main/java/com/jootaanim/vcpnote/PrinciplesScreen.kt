package com.jootaanim.vcpnote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun PrinciplesScreen(
    checks: List<Boolean>,
    onToggle: (Int, Boolean) -> Unit,
    onReset: () -> Unit,
    onOpenUrl: (String) -> Unit,
) {
    val c = finColors
    val total = AppData.CHECKLIST_RES.size
    val done = checks.count { it }
    val fraction = if (total == 0) 0f else done.toFloat() / total.toFloat()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
            .testTag("principles_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        FinCard(padding = 18.dp) {
            Text(
                text = stringResource(R.string.intro_badge),
                color = c.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 24.sp,
                modifier = Modifier.testTag("principles_intro"),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.intro_sub),
                color = c.sub,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
        DisclaimerCard(
            text = stringResource(R.string.disclaimer_line),
            modifier = Modifier.testTag("principles_disclaimer"),
        )

        // ───── 매수 전 인터랙티브 체크리스트 ─────
        FinCard {
            CardTitle(
                text = stringResource(R.string.checklist_title),
                trailing = {
                    FinButton(
                        text = stringResource(R.string.checklist_reset),
                        onClick = onReset,
                        enabled = done > 0,
                        modifier = Modifier.testTag("btn_checklist_reset"),
                        style = ButtonStyle.SECONDARY,
                        compact = true,
                    )
                },
            )
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.checklist_progress, done, total),
                    color = c.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("checklist_progress"),
                )
                if (done == total) {
                    SmallBadge(
                        text = stringResource(R.string.checklist_done_badge),
                        fg = c.green,
                        bg = c.greenSoft,
                        modifier = Modifier.testTag("checklist_done"),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.fill),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(c.blue)
                        .testTag("checklist_fill"),
                )
            }
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppData.CHECKLIST_RES.forEachIndexed { idx, resId ->
                    val checked = checks.getOrElse(idx) { false }
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(if (checked) c.blueSoft else c.fill)
                            .clickable { onToggle(idx, !checked) }
                            .testTag("check_${idx + 1}")
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (checked) c.blue else c.card)
                                .border(1.5.dp, if (checked) c.blue else c.muted, RoundedCornerShape(7.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (checked) {
                                Text(text = "✓", color = androidx.compose.ui.graphics.Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(resId),
                            color = c.text,
                            fontSize = 14.sp,
                            fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium,
                            lineHeight = 20.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // ───── A. 8대 추세 조건 (Stage 2) ─────
        FinCard(modifier = Modifier.testTag("rules_a")) {
            Text(
                text = stringResource(R.string.rules_a_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.rules_a_sub),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                AppData.RULES_A.forEachIndexed { i, item ->
                    RuleBlock(number = i + 1, title = stringResource(item.titleRes), bodies = item.bodies.map { stringResource(it) })
                }
            }
        }

        // ───── B. VCP 변동성 축소 패턴 ─────
        FinCard(modifier = Modifier.testTag("rules_b")) {
            Text(
                text = stringResource(R.string.rules_b_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.rules_b_sub),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                AppData.RULES_B.forEachIndexed { i, item ->
                    RuleBlock(number = i + 1, title = stringResource(item.titleRes), bodies = item.bodies.map { stringResource(it) })
                }
            }
        }

        // ───── C. 손절·리스크 관리 ─────
        FinCard(modifier = Modifier.testTag("rules_c")) {
            Text(
                text = stringResource(R.string.rules_c_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.rules_c_sub),
                color = c.sub,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
            )
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                AppData.RULES_C.forEachIndexed { i, item ->
                    RuleBlock(number = i + 1, title = stringResource(item.titleRes), bodies = item.bodies.map { stringResource(it) })
                }
            }
        }

        // ───── 요약 안내 ─────
        FinCard(modifier = Modifier.testTag("fact_box"), color = finColors.blueSoft) {
            Text(
                text = stringResource(R.string.fact_title),
                color = c.blueDeep,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.fact_body),
                color = c.text,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            )
        }

        // ───── 문의 페이지 ─────
        FinCard(padding = 16.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenUrl(AppInfo.CONTACT_URL) }
                    .testTag("principles_contact")
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = stringResource(R.string.sources_title), color = c.sub, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(2.dp))
                    Text(text = stringResource(R.string.sources_body), color = c.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Text(text = "↗", color = c.sub, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RuleBlock(number: Int, title: String, bodies: List<String>) {
    val c = finColors
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(c.blueSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text(text = number.toString(), color = c.blueDeep, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = c.text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
            Spacer(Modifier.height(3.dp))
            bodies.forEach { body ->
                Text(text = body, color = c.sub, fontSize = 13.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(3.dp))
            }
        }
    }
}
