package com.jootaanim.vcpnote

import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration

/**
 * 가이드 13번 — 18세 이상 성인 광고 제외 (v1.0.5).
 *
 * 모든 광고 요청의 최대 광고 콘텐츠 등급을 전체이용가(`MAX_AD_CONTENT_RATING_G`)로 잠근다.
 * 반드시 MobileAds 초기화(MobileAds.initialize) 호출 '직전'에 전역 `RequestConfiguration` 을 설정해야 한다.
 * (AdMob 관리 화면의 '차단 제어'와 함께 이중으로 성인·도박·주류·데이팅 광고를 막는다.)
 */
internal object AdSafety {
    /** 전체이용가(G) 등급 — RequestConfiguration.MAX_AD_CONTENT_RATING_G 와 같은 값. */
    const val MAX_CONTENT_RATING: String = RequestConfiguration.MAX_AD_CONTENT_RATING_G

    /** 전역 요청 설정 — 최대 광고 콘텐츠 등급을 G 로 고정. */
    fun requestConfiguration(): RequestConfiguration =
        RequestConfiguration.Builder()
            .setMaxAdContentRating(MAX_CONTENT_RATING)
            .build()

    /**
     * ① `RequestConfiguration(G)` 적용 → ② MobileAds 초기화 호출 순서를 보장한다.
     * 테스트에서 두 단계의 호출 순서를 검증할 수 있게 콜백으로 분리했다.
     */
    fun configureThenInitialize(
        applyConfig: (RequestConfiguration) -> Unit = { MobileAds.setRequestConfiguration(it) },
        initialize: () -> Unit,
    ) {
        val configuration = requestConfiguration()
        applyConfig(configuration)
        initialize()
    }
}
