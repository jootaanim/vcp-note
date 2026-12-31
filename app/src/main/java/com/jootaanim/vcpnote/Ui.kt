package com.jootaanim.vcpnote

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FinCard(
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    padding: Dp = 20.dp,
    color: Color = finColors.card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(corner))
            .background(color)
            .padding(padding),
        content = content,
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = finColors.sub) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.sp,
    )
}

@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier, trailing: (@Composable RowScope.() -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = finColors.text,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 24.sp,
        )
        if (trailing != null) trailing()
    }
}

/** 둥근 필 버튼(선택형 칩). */
@Composable
fun PillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectedColor: Color = finColors.blue,
    unselectedColor: Color = finColors.fill,
    selectedTextColor: Color = Color.White,
    unselectedTextColor: Color = finColors.sub,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (selected) selectedColor else unselectedColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) selectedTextColor else unselectedTextColor,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** 깔끔한 핀테크 스타일 입력 칸. */
@Composable
fun FinTextField(
    value: String,
    onValueChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    textSize: Int = 15,
    backgroundColor: Color = finColors.fill,
    trailingText: String? = null,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = singleLine,
        textStyle = TextStyle(color = finColors.text, fontSize = textSize.sp, fontWeight = FontWeight.SemiBold),
        cursorBrush = SolidColor(finColors.blue),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(backgroundColor)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = hint,
                            color = finColors.muted,
                            fontSize = textSize.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    inner()
                }
                if (!trailingText.isNullOrEmpty()) {
                    Text(
                        text = trailingText,
                        color = finColors.sub,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        },
    )
}

enum class ButtonStyle { PRIMARY, SECONDARY, OUTLINE, DANGER }

@Composable
fun FinButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ButtonStyle = ButtonStyle.PRIMARY,
    enabled: Boolean = true,
    compact: Boolean = false,
) {
    val bg = when (style) {
        ButtonStyle.PRIMARY -> if (enabled) finColors.blue else if (finColors.dark) Color(0xFF2A3B55) else Color(0xFFB9D3FB)
        ButtonStyle.SECONDARY -> finColors.fill
        ButtonStyle.OUTLINE -> finColors.card
        ButtonStyle.DANGER -> if (finColors.dark) Color(0xFF4A1F24) else Color(0xFFFFEEF0)
    }
    val fg = when (style) {
        ButtonStyle.PRIMARY -> Color.White
        ButtonStyle.SECONDARY -> finColors.sub
        ButtonStyle.OUTLINE -> finColors.blue
        ButtonStyle.DANGER -> finColors.up
    }
    val shape = RoundedCornerShape(16.dp)
    val borderModifier = if (style == ButtonStyle.OUTLINE) Modifier.border(1.5.dp, finColors.blue, shape) else Modifier
    Box(
        modifier = modifier
            .height(if (compact) 44.dp else 50.dp)
            .clip(shape)
            .then(borderModifier)
            .background(bg)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = if (compact) 14.sp else 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 눈에 잘 띄는 투자 주의·면책 카드 — 앰버 배경 + 진한 주황 테두리 + 진한 갈색/앰버 글씨. */
@Composable
fun DisclaimerCard(text: String, modifier: Modifier = Modifier) {
    val bg = finColors.amberBg
    val border = finColors.amberBorder
    val fg = finColors.amberText
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.5.dp, border, RoundedCornerShape(18.dp))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = fg,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 20.sp,
        )
    }
}

/** 작은 색 배지. */
@Composable
fun SmallBadge(
    text: String,
    fg: Color = finColors.sub,
    bg: Color = finColors.fill,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(text = text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** 시장 통화 단위를 붙인 금액 문자열. */
@Composable
fun moneyText(spec: MarketSpec, value: Double): String {
    val unit = stringResource(spec.unitRes)
    val n = Fmt.formatNumber(value, spec.decimals, spec.trimZeros)
    return if (spec.prefixUnit) "$unit$n" else "$n$unit"
}

/** 부호가 붙는 금액 표기 (+/-). */
@Composable
fun signedMoneyText(spec: MarketSpec, value: Double): String {
    val unit = stringResource(spec.unitRes)
    val absStr = Fmt.formatNumber(kotlin.math.abs(value), spec.decimals, spec.trimZeros)
    val sign = when {
        kotlin.math.abs(value) < 0.005 -> ""
        value > 0 -> "+"
        else -> "-"
    }
    return if (spec.prefixUnit) "$sign$unit$absStr" else "$sign$absStr$unit"
}

/** 종목 주의 포인트 한 줄. */
fun stockNoteRes(pick: StockPick): Int = when {
    pick.match == MatchLevel.PERFECT -> R.string.note_perfect
    pick.conditions < VcpRules.CONDITION_COUNT -> R.string.note_conditions
    pick.volRatio > VcpRules.MAX_DRY_UP -> R.string.note_volume
    pick.contractions.size < 2 || pick.contractions.zipWithNext().any { (a, b) -> b >= a } -> R.string.note_vcp
    else -> R.string.note_near
}

/** 색 점이 붙은 상태 배지. */
@Composable
fun DotBadge(text: String, fg: Color, bg: Color = finColors.fill, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .padding(end = 5.dp)
                .size(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(fg),
        )
        Text(text = text, color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/**
 * 모던 핀테크 스타일 `갱신` 칩 버튼.
 * 평소에는 연한 파란 배경 + 파란 글씨, 누르는 중에는 회색 배경 + 회전하는 화살표 + "불러오는 중…".
 * (Robolectric 테스트 환경에서는 무한 회전 애니메이션을 돌리지 않아 waitForIdle 이 멈추지 않는다.)
 */
@Composable
fun RefreshChip(
    refreshing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = finColors
    val tint = if (refreshing) c.sub else c.blueDeep
    val spin = remember { Animatable(0f) }
    val animate = refreshing && !isAdTestEnvironment()
    LaunchedEffect(animate) {
        if (animate) {
            while (true) {
                spin.snapTo(0f)
                spin.animateTo(360f, animationSpec = tween(durationMillis = 900, easing = LinearEasing))
            }
        } else if (!refreshing) {
            spin.snapTo(0f)
        }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(if (refreshing) c.fill else c.blueSoft)
            .clickable(enabled = !refreshing, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(modifier = Modifier.size(15.dp).rotate(if (animate) spin.value else 0f)) {
            val s = size.width / 24f
            val stroke = Stroke(width = 2.6f * s, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawArc(
                color = tint,
                startAngle = -30f,
                sweepAngle = 300f,
                useCenter = false,
                topLeft = Offset(3.5f * s, 3.5f * s),
                size = Size(17f * s, 17f * s),
                style = stroke,
            )
            val head = Path().apply {
                moveTo(16f * s, 3.4f * s)
                lineTo(10.4f * s, 0.6f * s)
                lineTo(10.4f * s, 6.4f * s)
                close()
            }
            drawPath(head, tint)
        }
        Spacer(Modifier.width(5.dp))
        Text(
            text = stringResource(if (refreshing) R.string.refresh_loading else R.string.refresh_btn),
            color = tint,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}
