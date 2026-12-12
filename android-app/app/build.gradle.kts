import java.security.KeyStore
import java.security.MessageDigest
import java.util.Base64
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.google.services)
}

// 키 값은 android-app/local.properties에서 읽어요. 없으면 Gradle 속성(-P), 환경 변수 순서로 찾아요 (README의 "키 넣기")
val localProperties =
    Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.isFile) file.inputStream().use { load(it) }
    }

fun config(name: String): String? =
    localProperties.getProperty(name)?.trim()?.takeIf { it.isNotEmpty() }
        ?: providers.gradleProperty(name).orNull?.trim()?.takeIf { it.isNotEmpty() }
        ?: providers.environmentVariable(name).orNull?.trim()?.takeIf { it.isNotEmpty() }

fun quoted(value: String): String = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

val apiBaseUrl = config("API_BASE_URL")
val kakaoNativeAppKey = config("KAKAO_NATIVE_APP_KEY")
val googleServerClientId = config("GOOGLE_SERVER_CLIENT_ID")

// 에뮬레이터에서 내 PC의 서버(localhost:8080)로 가는 주소예요
val debugApiBaseUrl = "http://10.0.2.2:8080"
val useFakeDebugData = config("USE_FAKE_DATA")?.toBooleanStrict() ?: true

android {
    namespace = "com.kkulevel.kkulevel"
    compileSdk = 37

    defaultConfig {
        // Firebase, 구글 OAuth Android 클라이언트, 카카오 키 해시가 이 ID로 등록돼 있어요. debug에도 접미사를 붙이지 않아요
        applicationId = "com.kkulevel.kkulevel"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // 키가 없으면 매니페스트에는 자리값 disabled, BuildConfig에는 빈 문자열이 들어가요 (그 빌드에서는 카카오 로그인을 못 써요)
        manifestPlaceholders["kakaoNativeAppKey"] = kakaoNativeAppKey ?: "disabled"
        buildConfigField("String", "KAKAO_NATIVE_APP_KEY", quoted(kakaoNativeAppKey.orEmpty()))
        // 구글 로그인 ID Token의 audience가 되는 Web 클라이언트 ID예요. 없으면 빈 문자열
        buildConfigField("String", "GOOGLE_SERVER_CLIENT_ID", quoted(googleServerClientId.orEmpty()))
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", quoted(apiBaseUrl ?: debugApiBaseUrl))
            // 서버 없이 화면을 만들 수 있게 가짜 저장소를 써요 (#191)
            buildConfigField("boolean", "USE_FAKE_DATA", useFakeDebugData.toString())
        }
        release {
            // 운영 주소는 공개 문서에 적지 않아요. 없으면 release 작업이 checkReleaseConfig에서 멈춰요
            buildConfigField("String", "API_BASE_URL", quoted(apiBaseUrl.orEmpty()))
            buildConfigField("boolean", "USE_FAKE_DATA", "false")
            // 배포용 서명 키를 만들기 전까지 debug 키로 서명해요
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    jvmToolchain(17)
}

// 앱 compile·runtime classpath의 의존성 버전을 app/gradle.lockfile에 고정해요. osv-scanner가 이 파일을 읽어요 (README의 "lockfile")
dependencyLocking {
    lockAllConfigurations()
}

// lint 도구, KSP·Hilt 처리기, Kotlin 컴파일러처럼 앱에 들어가지 않는 빌드 도구 설정은 고정하지 않아요.
// osv-scanner는 설정 이름을 보지 않아서, 이 도구들의 취약점이 앱의 취약점으로 잡혀요 (#185)
configurations.configureEach {
    if (!name.endsWith("CompileClasspath") && !name.endsWith("RuntimeClasspath")) {
        resolutionStrategy.deactivateDependencyLocking()
    }
}

val checkReleaseConfig =
    tasks.register("checkReleaseConfig") {
        description = "release 빌드에 API_BASE_URL이 있는지 확인해요"
        val missing = apiBaseUrl == null
        doLast {
            if (missing) {
                throw GradleException(
                    "release 빌드에는 API_BASE_URL이 필요해요. android-app/local.properties에 " +
                        "API_BASE_URL=<운영 서버 주소>를 넣어 주세요 (android-app/README.md의 \"키 넣기\").",
                )
            }
        }
    }

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn(checkReleaseConfig)
}

// debug 키는 PC마다 달라서 팀원마다 구글 OAuth에 SHA-1을, 카카오에 키 해시를 등록해야 해요 (#186, #187).
// 카카오 키 해시는 인증서 SHA-1 바이트를 base64로 바꾼 값이에요
tasks.register("socialSigningInfo") {
    group = "help"
    description = "이 PC의 debug 서명 SHA-1과 카카오 키 해시를 보여 줘요"
    val debugSigning = android.signingConfigs.getByName("debug")
    val keystore = debugSigning.storeFile ?: File(System.getProperty("user.home"), ".android/debug.keystore")
    val storePassword = debugSigning.storePassword ?: "android"
    val keyAlias = debugSigning.keyAlias ?: "androiddebugkey"
    val packageName = android.defaultConfig.applicationId
    doLast {
        if (!keystore.isFile) {
            println("debug 키스토어가 없어요: $keystore")
            println("./gradlew assembleDebug를 한 번 실행하거나 Android Studio에서 앱을 한 번 실행하면 만들어져요. 그다음 다시 실행해 주세요.")
            return@doLast
        }
        val store = KeyStore.getInstance(keystore, storePassword.toCharArray())
        val certificate =
            store.getCertificate(keyAlias)
                ?: throw GradleException("$keystore 에 별칭 $keyAlias 인증서가 없어요.")
        val sha1 = MessageDigest.getInstance("SHA-1").digest(certificate.encoded)
        println("debug 키스토어: $keystore (별칭 $keyAlias)")
        println("패키지 이름: $packageName")
        println("SHA-1 (Google Cloud 콘솔 → OAuth 클라이언트 → Android): " + sha1.joinToString(":") { "%02X".format(it) })
        println("카카오 키 해시 (카카오 developers → 플랫폼 → Android): " + Base64.getEncoder().encodeToString(sha1))
        println()
        println("이 값은 Issue, PR, 커밋에 올리지 말고 팀 비공개 채널로 보내 주세요.")
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.exifinterface)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.navigation.compose)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging.interceptor)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.tink.android)

    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)

    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    implementation(libs.kakao.user)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)

    // Espresso 3.5.0은 API 37에서 InputManager.getInstance를 찾지 못해 모든 계측 테스트가 실패해요
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
}
