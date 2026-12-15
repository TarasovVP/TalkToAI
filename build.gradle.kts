import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnPlugin
import org.jetbrains.kotlin.gradle.targets.js.yarn.YarnRootExtension

buildscript {

    dependencies {
        classpath(libs.google.services)
        classpath(libs.firebase.crashlytics.gradle)
        classpath(libs.kotlin.serialization)
        classpath(libs.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.androidApplication) apply false
    alias(libs.plugins.androidLibrary) apply false
    alias(libs.plugins.kmpAndroidLibrary) apply false
    alias(libs.plugins.composeMultiplatform) apply false
    alias(libs.plugins.kotlinMultiplatform) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlinSerialization) apply false
    alias(libs.plugins.sqlDelight) apply false
    alias(libs.plugins.kotlinJvm) apply false
}

plugins.withType<YarnPlugin> {
    extensions.configure<YarnRootExtension> {
        resolution("websocket-driver", "0.8.3")
        resolution("ws", "8.23.0")
        resolution("serialize-javascript", "7.1.3")
        resolution("diff", "8.0.3")
        resolution("webpack", "5.104.1")
        resolution("webpack-dev-server", "5.2.6")
    }
}
