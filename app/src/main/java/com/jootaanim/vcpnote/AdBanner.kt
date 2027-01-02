package com.jootaanim.vcpnote

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds

/** Robolectric 같은 테스트 환경인지 — 테스트에서는 광고 SDK를 초기화하지 않는다. */
internal fun isAdTestEnvironment(): Boolean =
    Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
        Build.MODEL.contains("robolectric", ignoreCase = true)

/** 테스트 전용 훅 — 배너가 로드된 상태를 흉내 내 레이아웃(비겹침)을 검증한다. 실제 앱에서는 항상 false. */
internal object AdBannerTestOverride {
    var forceLoaded by mutableStateOf(false)
    var forceHeightDp by mutableStateOf(60)

    fun reset() {
        forceLoaded = false
        forceHeightDp = 60
    }
}

/**
 * 하단 배너 광고 슬롯 (Google AdMob).
 *
 * 루트의 세로 3단 구조 [본문(weight 1) / 배너 슬롯(wrapContent) / 하단 탭바(wrapContent)] 에서
 * 가운데 전용 줄을 차지한다. 로드 전·실패 시에는 높이 0(접힘)이라 자리를 차지하지 않고,
 * 로드되면 배너 높이만큼 본문이 줄어들 뿐 본문·탭바를 절대 가리지 않는다.
 * 무료 + AdMob 광고 전용 앱(v1.0.5 — 인앱 결제 없음).
 * v1.0.5 — 가이드 13번: MobileAds 초기화 호출 직전에 `AdSafety.configureThenInitialize` 로
 * 전역 RequestConfiguration 의 최대 광고 콘텐츠 등급을 전체이용가(G)로 잠근다(18세 이상 성인 광고 제외).
 */
@Composable
fun AdBannerSlot(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val c = finColors
    var adView by remember { mutableStateOf<AdView?>(null) }
    var loaded by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val skip = isAdTestEnvironment() || AdBannerTestOverride.forceLoaded
        if (!skip) {
            try {
                // 규칙 13 — initialize 호출 '직전'에 최대 광고 콘텐츠 등급을 G(전체이용가)로 설정한다.
                AdSafety.configureThenInitialize(initialize = { MobileAds.initialize(context.applicationContext) {} })
                val widthDp = context.resources.configuration.screenWidthDp
                val view = AdView(context).apply {
                    adUnitId = context.getString(R.string.admob_banner_unit_id)
                    setAdSize(
                        if (widthDp > 0) {
                            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
                        } else {
                            AdSize.BANNER
                        }
                    )
                    adListener = object : AdListener() {
                        override fun onAdLoaded() {
                            loaded = true
                        }

                        override fun onAdFailedToLoad(error: LoadAdError) {
                            loaded = false
                        }
                    }
                }
                view.loadAd(AdRequest.Builder().build())
                adView = view
            } catch (_: Throwable) {
                adView = null
                loaded = false
            }
        }
        onDispose {
            adView?.destroy()
            adView = null
            loaded = false
        }
    }

    // Activity 생명주기에 맞춰 배너 갱신을 멈추고 다시 시작한다.
    DisposableEffect(lifecycleOwner, adView) {
        val view = adView
        if (view != null) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> view.resume()
                    Lifecycle.Event.ON_PAUSE -> view.pause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        } else {
            onDispose { }
        }
    }

    val show = loaded || AdBannerTestOverride.forceLoaded
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(if (show) c.card else c.ground)
            .testTag("banner_slot"),
    ) {
        if (show) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(c.line)
                    .testTag("banner_top_line"),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (show) Modifier else Modifier.height(0.dp))
                .testTag("banner_ad_container"),
        ) {
            val view = adView
            if (view != null) {
                AndroidView(
                    factory = { view },
                    modifier = if (show) {
                        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 2.dp).testTag("banner_ad")
                    } else {
                        Modifier.fillMaxWidth().height(0.dp).testTag("banner_ad")
                    },
                )
            } else if (AdBannerTestOverride.forceLoaded) {
                // 테스트 환경: 실제 AdView 대신 같은 높이의 빈 자리로 레이아웃만 흉내 낸다.
                Box(modifier = Modifier.fillMaxWidth().height(AdBannerTestOverride.forceHeightDp.dp))
            }
        }
    }
}
