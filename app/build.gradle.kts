import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Release 签名配置：读取项目根目录的 keystore.properties（已被 .gitignore 忽略，不入库）。
// 文件不存在时 release 构建产物为未签名的 app-release-unsigned.apk。
val releaseKeystorePropsFile = rootProject.file("keystore.properties")
val releaseKeystoreProps = Properties().apply {
    if (releaseKeystorePropsFile.exists()) {
        FileInputStream(releaseKeystorePropsFile).use { load(it) }
    }
}

// 把根目录的 CHANGELOG.md 同步到 assets：应用内「更新日志」页直接读取打包进去的这份文件。
// 同步产物 app/src/main/assets/CHANGELOG.md 一并入库；单测 ChangelogTest 会校验它与根目录一致。
val syncChangelogAssets by tasks.registering(Copy::class) {
    from(rootProject.file("CHANGELOG.md"))
    into(layout.projectDirectory.dir("src/main/assets"))
    rename { "CHANGELOG.md" }
}

tasks.named("preBuild") {
    dependsOn(syncChangelogAssets)
}

android {
    namespace = "com.littleblackbox.app"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }
    buildToolsVersion = "37.0.0"

    defaultConfig {
        applicationId = "com.littleblackbox.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 16
        versionName = "2.2.0"
    }

    signingConfigs {
        if (releaseKeystorePropsFile.exists()) {
            create("release") {
                storeFile = rootProject.file(releaseKeystoreProps.getProperty("storeFile"))
                storePassword = releaseKeystoreProps.getProperty("storePassword")
                keyAlias = releaseKeystoreProps.getProperty("keyAlias")
                keyPassword = releaseKeystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        // 核心库脱糖：minSdk 24，而浏览历史 / 粉丝列表用了 java.time（API 26+），
        // 不脱糖的话 Android 7.0 / 7.1 上会 NoClassDefFoundError
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.miuix.ui)
    implementation(libs.miuix.blur)
    implementation(libs.miuix.glass)
    implementation(libs.miuix.material)
    implementation(libs.miuix.icons.symbol)
    implementation(libs.miuix.preference)

    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.ui)
    implementation(libs.compose.animation)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.okhttp)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    // 动图解码（GIF / 动态 WebP），通过自定义 SingletonImageLoader 注册解码器生效
    implementation(libs.coil.gif)
    implementation(libs.zxing.core)

    // 导航栏背景模糊（磨砂玻璃）：miuix 自身导航栏只有纯色背景，模糊由 Haze 实现
    implementation(libs.haze.core)
    implementation(libs.haze.blur)

    // 核心库脱糖（java.time 等 API 26+ 接口在 minSdk 24 上可用）
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
}
