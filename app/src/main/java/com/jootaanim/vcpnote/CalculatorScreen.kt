package com.jootaanim.vcpnote

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun CalculatorScreen(
    market: Market,
    account: String,
    lossPct: String,
    entry: String,
    stop: String,
    resist: String,
    contextName: String?,
    onAccountChange: (String) -> Unit,
    onLossPctChange: (String) -> Unit,
    onEntryChange: (String) -> Unit,
    onStopChange: (String) -> Unit,
    onResistChange: (String) -> Unit,
) {
    val c = finColors
    val res = LocalContext.current.resources
    val spec = AppData.spec(market)
    val unit = stringResource(spec.unitRes)

    val result = Calculator.compute(
        account = Fmt.parseNumber(account),
        lossPct = Fmt.parseNumber(lossPct),
        entry = Fmt.parseNumber(entry),
        stop = Fmt.parseNumber(stop),
        resist = Fmt.parseNumber(resist),
    )

    val maxDecimals = if (spec.decimals == 0) 0 else 2

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 28.dp)
            .testTag("calc_screen"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // ───── 입력 ─────
        FinCard(padding = 18.dp) {
            Text(
                text = stringResource(R.string.calc_title),
                color = c.text,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.calc_sub),
                color = c.sub,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
            if (contextName != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.calc_context, contextName),
                    color = c.blueDeep,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 18.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.blueSoft)
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("calc_context"),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel(stringResource(R.string.calc_account))
                    FinTextField(
                        value = account,
                        onValueChange = { onAccountChange(Fmt.sanitizeNumberInput(it, maxDecimals)) },
                        hint = "0",
                        modifier = Modifier.fillMaxWidth().testTag("calc_account"),
                        keyboardType = KeyboardType.Decimal,
                        trailingText = unit,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel(stringResource(R.string.calc_loss_pct))
                    FinTextField(
                        value = lossPct,
                        onValueChange = { onLossPctChange(Fmt.sanitizeNumberInput(it, 2)) },
                        hint = "1",
                        modifier = Modifier.fillMaxWidth().testTag("calc_loss_pct"),
                        keyboardType = KeyboardType.Decimal,
                        trailingText = "%",
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel(stringResource(R.string.calc_entry))
                    FinTextField(
                        value = entry,
                        onValueChange = { onEntryChange(Fmt.sanitizeNumberInput(it, maxDecimals)) },
                        hint = "—",
                        modifier = Modifier.fillMaxWidth().testTag("calc_entry"),
                        keyboardType = KeyboardType.Decimal,
                        trailingText = unit,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    FieldLabel(stringResource(R.string.calc_stop))
                    FinTextField(
                        value = stop,
                        onValueChange = { onStopChange(Fmt.sanitizeNumberInput(it, maxDecimals)) },
                        hint = "—",
                        modifier = Modifier.fillMaxWidth().testTag("calc_stop"),
                        keyboardType = KeyboardType.Decimal,
                        trailingText = unit,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            FieldLabel(stringResource(R.string.calc_resist))
            FinTextField(
                value = resist,
                onValueChange = { onResistChange(Fmt.sanitizeNumberInput(it, maxDecimals)) },
                hint = stringResource(R.string.calc_resist_hint),
                modifier = Modifier.fillMaxWidth().testTag("calc_resist"),
                keyboardType = KeyboardType.Decimal,
                trailingText = unit,
            )
        }

        // ───── 결과 ─────
        FinCard(padding = 18.dp) {
            CardTitle(
                text = stringResource(R.string.calc_result_title),
                trailing = {
                    if (result.error == CalcError.NONE) {
                        SmallBadge(
                            text = stringResource(R.string.calc_ratio_badge),
                            fg = c.blueDeep,
                            bg = c.blueSoft,
                            modifier = Modifier.testTag("calc_ratio_badge"),
                        )
                    }
                },
            )
            Spacer(Modifier.height(12.dp))

            if (result.error != CalcError.NONE) {
                val msgRes = when (result.error) {
                    CalcError.ACCOUNT -> R.string.calc_err_account
                    CalcError.LOSS_PCT -> R.string.calc_err_losspct
                    CalcError.ENTRY_STOP -> R.string.calc_err_entry_stop
                    CalcError.STOP_GE -> R.string.calc_err_stop_ge
                    CalcError.NONE -> R.string.calc_hint
                }
                val warn = result.error == CalcError.LOSS_PCT || result.error == CalcError.STOP_GE
                Text(
                    text = stringResource(msgRes),
                    color = if (warn) c.amberText else c.sub,
                    fontSize = 13.5.sp,
                    fontWeight = if (warn) FontWeight.Bold else FontWeight.Normal,
                    lineHeight = 20.sp,
                    modifier = Modifier.testTag("calc_hint"),
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.calc_qty), color = c.sub, fontSize = 12.5.sp)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(R.string.calc_qty_fmt, Fmt.formatNumber(result.qty.toDouble(), 0)),
                            color = c.text,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.5).sp,
                            modifier = Modifier.testTag("calc_qty"),
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(text = stringResource(R.string.calc_invest), color = c.sub, fontSize = 12.5.sp)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = moneyText(spec, result.invested),
                            color = c.text,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.testTag("calc_invest"),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.calc_weight_fmt, Fmt.formatPct(result.weightPct)),
                            color = c.sub,
                            fontSize = 12.5.sp,
                            modifier = Modifier.testTag("calc_weight"),
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcStat(
                        label = stringResource(R.string.calc_max_loss),
                        value = moneyText(spec, result.maxLoss),
                        modifier = Modifier.weight(1f).testTag("calc_max_loss"),
                    )
                    CalcStat(
                        label = stringResource(R.string.calc_stop_pct),
                        value = Fmt.formatPct(result.stopPct),
                        modifier = Modifier.weight(1f).testTag("calc_stop_pct"),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CalcStat(
                        label = stringResource(R.string.calc_r1),
                        value = moneyText(spec, result.r1),
                        modifier = Modifier.weight(1f).testTag("calc_r1"),
                    )
                    CalcStat(
                        label = stringResource(R.string.calc_r2),
                        value = moneyText(spec, result.r2),
                        modifier = Modifier.weight(1f).testTag("calc_r2"),
                    )
                    CalcStat(
                        label = stringResource(R.string.calc_target),
                        value = moneyText(spec, result.target),
                        modifier = Modifier.weight(1f).testTag("calc_target"),
                    )
                }

                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.fill)
                        .padding(horizontal = 13.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.calc_profit),
                        color = c.sub,
                        fontSize = 12.5.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = moneyText(spec, result.profit),
                        color = c.green,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.testTag("calc_profit"),
                    )
                }

                if (result.limitMode != LimitMode.NONE) {
                    Spacer(Modifier.height(8.dp))
                    val limitText = when (result.limitMode) {
                        LimitMode.RISK_ZERO -> stringResource(
                            R.string.calc_limit_riskqty0,
                            moneyText(spec, result.maxLoss),
                            moneyText(spec, result.riskPerShare),
                        )
                        LimitMode.AFFORD_ZERO -> stringResource(R.string.calc_limit_afford0, moneyText(spec, Fmt.parseNumber(entry) ?: 0.0))
                        LimitMode.ADJUSTED -> stringResource(
                            R.string.calc_limit_adjust,
                            Fmt.formatNumber(result.riskQty.toDouble(), 0),
                            Fmt.formatNumber(result.qty.toDouble(), 0),
                        )
                        else -> stringResource(R.string.calc_limit_zero)
                    }
                    Text(
                        text = limitText,
                        color = c.amberText,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 18.sp,
                        modifier = Modifier.testTag("calc_limit_note"),
                    )
                }

                when (result.resistMode) {
                    ResistMode.CHECK_VALUE -> {
                        Spacer(Modifier.height(10.dp))
                        NoticeBox(
                            title = stringResource(R.string.calc_resist_err_title),
                            text = stringResource(
                                R.string.calc_resist_err_text,
                                moneyText(spec, result.resist),
                                moneyText(spec, Fmt.parseNumber(entry) ?: 0.0),
                            ),
                            tag = "calc_resist_warn",
                        )
                    }
                    ResistMode.HALF_EXIT -> {
                        Spacer(Modifier.height(10.dp))
                        NoticeBox(
                            title = stringResource(R.string.calc_resist_warn_title),
                            text = stringResource(
                                R.string.calc_resist_warn_text,
                                moneyText(spec, result.resist),
                                moneyText(spec, result.target),
                            ),
                            tag = "calc_resist_warn",
                        )
                    }
                    ResistMode.OK -> {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(
                                R.string.calc_resist_ok_text,
                                moneyText(spec, result.resist),
                                moneyText(spec, result.target),
                            ),
                            color = c.green,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 18.sp,
                            modifier = Modifier.testTag("calc_resist_ok"),
                        )
                    }
                    ResistMode.NONE -> Unit
                }
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.calc_formula),
                color = c.muted,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
            )
        }

        DisclaimerCard(
            text = stringResource(R.string.disclaimer_line),
            modifier = Modifier.testTag("calc_disclaimer"),
        )
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        color = finColors.sub,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 6.dp),
    )
}

@Composable
private fun CalcStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(finColors.fill)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 11.dp),
    ) {
        Text(text = label, color = finColors.sub, fontSize = 11.5.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(4.dp))
        Text(text = value, color = finColors.text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun NoticeBox(title: String, text: String, tag: String) {
    val c = finColors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.amberBg)
            .border(1.5.dp, c.amberBorder, RoundedCornerShape(14.dp))
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 13.dp, vertical = 11.dp)
            .testTag(tag),
    ) {
        Text(text = title, color = c.amberText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(3.dp))
        Text(text = text, color = c.amberText, fontSize = 12.5.sp, lineHeight = 18.sp)
    }
}
