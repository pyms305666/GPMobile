// PocketTab 主模块构建脚本
// 经典 KGP 2.4.21（AGP 9 需要在 gradle.properties 里 android.builtInKotlin=false 才能用）
import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.pockettab.app"
    // alphaTab 1.9.0 的 AAR 元数据要求 compileSdk ≥ 37（AGP 对更高 compileSdk 仅警告不拦截）
    compileSdk = 37

    defaultConfig {
        applicationId = "com.pockettab.app"
        // alphaTab Android 需要 API 26+，官方示例用 27，这里保持 27
        minSdk = 27
        targetSdk = 35
        versionCode = 5
        versionName = "0.3.2"
    }

    val keystoreProperties = Properties().apply {
        val propsFile = rootProject.file("keystore.properties")
        if (propsFile.isFile) {
            propsFile.inputStream().use { load(it) }
        }
    }
    val releaseStorePath = keystoreProperties.getProperty("storeFile")
        ?: System.getenv("POCKETTAB_STORE_FILE")
    val releaseStorePassword = keystoreProperties.getProperty("storePassword")
        ?: System.getenv("POCKETTAB_STORE_PASSWORD")
    val releaseKeyAlias = keystoreProperties.getProperty("keyAlias")
        ?: System.getenv("POCKETTAB_KEY_ALIAS")
    val releaseKeyPassword = keystoreProperties.getProperty("keyPassword")
        ?: System.getenv("POCKETTAB_KEY_PASSWORD")
    val releaseStoreFile = releaseStorePath?.let { rootProject.file(it) }?.takeIf { it.isFile }
    val hasReleaseSigning = releaseStoreFile != null &&
        !releaseStorePassword.isNullOrBlank() &&
        !releaseKeyAlias.isNullOrBlank() &&
        !releaseKeyPassword.isNullOrBlank()

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            // 自用小应用，不做混淆，省去 keep 规则维护
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            // alphaTab/alphaSkia 依赖里带的许可证元数据，避免打包冲突
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// alphaTab 的 POM 把 androidx.core 声明为 1.19.1，
// 但已解包验证其字节码完全没有引用 androidx.core 的类，属于未使用的声明性依赖。
// 这里强制对齐到与 Compose BOM 同时代的 1.13.1，避免引入过新的元数据版本。
configurations.all {
    resolutionStrategy {
        force("androidx.core:core:1.13.1")
        force("androidx.core:core-ktx:1.13.1")
    }
}

// Kotlin 2.4 起 kotlinOptions DSL 已废弃，改用 compilerOptions
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // 核心：alphaTab —— GP3~GP8 解析 + 排版渲染 + AlphaSynth 合成播放
    implementation("net.alphatab:alphaTab:1.9.0")

    // Compose UI（用 BOM 统一版本）
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    // 图标全集（音轨/速度/循环等图标）
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.13.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
