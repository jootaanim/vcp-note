import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 고정 업로드 서명 키 — 키 파일(.jks)과 비밀번호는 저장소에 커밋하지 않고
// 로컬 파일(RELEASE_SIGNING_PROPERTIES)이나 환경 변수로만 주입한다.
val releaseProps = Properties().apply {
    val path = System.getenv("RELEASE_SIGNING_PROPERTIES")
        ?: (project.findProperty("RELEASE_SIGNING_PROPERTIES") as String?)
    if (!path.isNullOrBlank()) {
        val f = File(path)
        if (f.isFile) f.inputStream().use { load(it) }
    }
}
fun signingValue(env: String, key: String): String =
    System.getenv(env)?.takeIf { it.isNotBlank() } ?: releaseProps.getProperty(key).orEmpty()

val uploadKeystoreFile = File(signingValue("RELEASE_KEYSTORE_FILE", "KEYSTORE_FILE"))
val uploadStorePassword = signingValue("RELEASE_KEYSTORE_PASSWORD", "KEYSTORE_PASSWORD")
val uploadKeyAlias = signingValue("RELEASE_KEY_ALIAS", "KEY_ALIAS")
val uploadKeyPassword = signingValue("RELEASE_KEY_PASSWORD", "KEY_PASSWORD")
val hasUploadKey = uploadKeystoreFile.isFile && uploadStorePassword.isNotEmpty() &&
    uploadKeyAlias.isNotEmpty() && uploadKeyPassword.isNotEmpty()

android {
    namespace = "com.jootaanim.vcpnote"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jootaanim.vcpnote"
        minSdk = 26
        targetSdk = 36
        versionCode = 7
        versionName = "1.0.6"
        // Google AdMob 앱 ID — 2026-12-31 AdMob(psdus0331@gmail.com) 에서 발급한
        // 'VCP Breakout Note' 실제 앱 ID(앱 페이지 ID 5304369239).
        // AndroidManifest.xml 의 com.google.android.gms.ads.APPLICATION_ID 로 들어간다.
        manifestPlaceholders["admobAppId"] = "ca-app-pub-4656291081553950~5304369239"
    }

    signingConfigs {
        if (hasUploadKey) {
            create("upload") {
                storeFile = uploadKeystoreFile
                storePassword = uploadStorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
                // v1(JAR) + v2 + v3 서명을 모두 켠다.
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            if (hasUploadKey) signingConfig = signingConfigs.getByName("upload")
        }
        release {
            isMinifyEnabled = false
            if (hasUploadKey) signingConfig = signingConfigs.getByName("upload")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { test ->
                test.jvmArgs("-Xmx1024m")
                test.maxHeapSize = "2g"
                // 이 작업 환경(오프라인 Robolectric 캐시)에서만 적용되는 설정 — GitHub Actions 등 일반 환경에서는 건너뛴다.
                val tmpDir = File("/workspace/tmp/jt")
                if (tmpDir.isDirectory) test.systemProperty("java.io.tmpdir", tmpDir.absolutePath)
                val offlineDir = File("/workspace/.m2/repository/org/robolectric/android-all-instrumented/15-robolectric-14663667-2-i7")
                if (offlineDir.isDirectory && File("/workspace/.m2").isDirectory) {
                    test.systemProperty("user.home", "/workspace")
                    test.systemProperty("robolectric.offline", "true")
                    test.systemProperty("robolectric.dependency.dir", offlineDir.absolutePath)
                }
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.06.00"))
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    // Google AdMob (하단 배너 광고) — Kotlin 2.1.21 호환 검증된 24.9.0
    implementation("com.google.android.gms:play-services-ads:24.9.0")
    // 무료 + AdMob 광고 전용(v1.0.2) — 인앱 결제 라이브러리 없음.

    testImplementation(platform("androidx.compose:compose-bom:2025.06.00"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test:core:1.6.1")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
