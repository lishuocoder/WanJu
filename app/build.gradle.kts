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
        versionCode = 4
        versionName = "1.1.2"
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

    testImplementation("junit:junit:4.13.2")
}
