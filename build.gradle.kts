// 根构建脚本：统一声明插件版本
// AGP 9.5.1 + 经典 Kotlin Gradle Plugin 2.4.21（版本与 alphaTab 1.9.0 的编译器一致）
plugins {
    id("com.android.application") version "9.5.1" apply false
    id("org.jetbrains.kotlin.android") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
