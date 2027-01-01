package com.jootaanim.vcpnote

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 헤더의 ℹ️ 버튼으로 여는 `문의하기 / 앱 정보` 화면. */
@Composable
fun ContactScreen(onClose: () -> Unit, onOpenUrl: (String) -> Unit) {
    val context = LocalContext.current
    val res = context.resources
    val c = finColors
    var copied by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.ground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("contact_screen"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.contact_title),
                color = c.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            FinButton(
                text = stringResource(R.string.contact_close),
                onClick = { onClose() },
                modifier = Modifier.testTag("contact_close"),
                style = ButtonStyle.SECONDARY,
                compact = true,
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 가이드 14번 — 문의하기 / 앱 정보 화면(설정 역할)의 제일 상단(첫 카드).
            // 앱 공유하기 · 개발자의 다른 앱 보기.
            FinCard(padding = 8.dp, modifier = Modifier.testTag("contact_share_card")) {
                ShareActionRow(
                    title = stringResource(R.string.settings_share_title),
                    sub = stringResource(R.string.settings_share_sub),
                    tag = "btn_share_app",
                    onClick = { shareApp(context) },
                )
                BoxDivider()
                ShareActionRow(
                    title = stringResource(R.string.settings_more_apps_title),
                    sub = stringResource(R.string.settings_more_apps_sub),
                    tag = "btn_more_apps",
                    onClick = { openDeveloperApps(context) },
                )
            }

            FinCard(modifier = Modifier.testTag("contact_operator_card")) {
                Text(
                    text = stringResource(R.string.contact_operator_label),
                    color = c.sub,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.contact_operator_value),
                    color = c.text,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag("contact_operator"),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.contact_operator_desc),
                    color = c.sub,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(16.dp))
                BoxDivider()
                Spacer(Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.contact_email_label),
                    color = c.sub,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = AppInfo.EMAIL,
                    color = c.text,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("contact_email"),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FinButton(
                        text = stringResource(R.string.contact_email_open),
                        onClick = { onOpenUrl("mailto:${AppInfo.EMAIL}") },
                        modifier = Modifier.weight(1f).testTag("btn_email_open"),
                    )
                    FinButton(
                        text = stringResource(R.string.contact_email_copy),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("email", AppInfo.EMAIL))
                            copied = true
                        },
                        modifier = Modifier.weight(1f).testTag("btn_email_copy"),
                        style = ButtonStyle.SECONDARY,
                    )
                }
                if (copied) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.contact_email_copied),
                        color = c.green,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag("contact_email_copied"),
                    )
                }
            }

            FinCard(padding = 16.dp) {
                LinkRow(
                    label = stringResource(R.string.contact_web_label),
                    title = stringResource(R.string.contact_web_title),
                    url = AppInfo.CONTACT_URL,
                    onOpenUrl = onOpenUrl,
                    tag = "btn_contact_page",
                )
                Spacer(Modifier.height(10.dp))
                BoxDivider()
                Spacer(Modifier.height(10.dp))
                LinkRow(
                    label = stringResource(R.string.contact_privacy_label),
                    title = stringResource(R.string.contact_privacy_title),
                    url = AppInfo.PRIVACY_URL,
                    onOpenUrl = onOpenUrl,
                    tag = "btn_privacy_page",
                )
            }

            DisclaimerCard(
                text = stringResource(R.string.disclaimer_line),
                modifier = Modifier.testTag("contact_disclaimer"),
            )

            Text(
                text = stringResource(R.string.contact_unofficial),
                color = c.sub,
                fontSize = 13.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("contact_unofficial"),
            )

            FinCard {
                Text(
                    text = stringResource(R.string.contact_note_title),
                    color = c.text,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.contact_note_body),
                    color = c.sub,
                    fontSize = 13.5.sp,
                    lineHeight = 20.sp,
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.app_version_label),
                    color = c.muted,
                    fontSize = 12.5.sp,
                    modifier = Modifier.testTag("contact_version"),
                )
            }
        }
    }
}

@Composable
private fun BoxDivider() {
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(finColors.line),
    )
}

@Composable
private fun ShareActionRow(title: String, sub: String, tag: String, onClick: () -> Unit) {
    val c = finColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = c.text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(text = sub, color = c.sub, fontSize = 12.5.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(8.dp))
        Text(text = "↗", color = c.sub, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LinkRow(label: String, title: String, url: String, onOpenUrl: (String) -> Unit, tag: String) {
    val c = finColors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpenUrl(url) }
            .testTag(tag)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, color = c.sub, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(text = title, color = c.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(text = url, color = c.blue, fontSize = 12.sp)
        }
        Text(text = "↗", color = c.sub, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * 가이드 14번 — 앱 공유하기.
 * 시스템 공유 시트(ACTION_SEND · text/plain)로 앱 이름·간단 소개·Play 스토어 링크를 공유한다.
 */
fun shareApp(context: Context) {
    val appName = context.getString(R.string.app_name)
    val desc = context.getString(R.string.share_app_desc)
    val message = "$appName\n$desc\n${AppInfo.PLAY_STORE_URL}"
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, appName)
        putExtra(Intent.EXTRA_TEXT, message)
    }
    try {
        val chooser = Intent.createChooser(send, context.getString(R.string.share_chooser_title)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.toast_share_failed, Toast.LENGTH_SHORT).show()
    }
}

/**
 * 가이드 14번 — 개발자의 다른 앱 보기.
 * ACTION_VIEW 로 개발자 페이지(https://jootaanim.github.io/)를 연다.
 */
fun openDeveloperApps(context: Context) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(AppInfo.DEVELOPER_APPS_URL)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.toast_browser_failed, Toast.LENGTH_SHORT).show()
    }
}

/** 외부 브라우저·메일 앱으로 URL을 연다. */
fun openExternalUrl(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Throwable) {
        // 열 수 있는 앱이 없으면 조용히 무시한다
    }
}
