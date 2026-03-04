// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.jetbrains.kotlin.android) apply false
    alias(libs.plugins.google.hiltAndroid) apply false
    alias(libs.plugins.google.devtoolsKsp) apply false
    alias(libs.plugins.google.services) apply false
    alias(libs.plugins.google.firebase.crashlytics) apply false
    alias(libs.plugins.kotlin.kapt) apply false
    alias(libs.plugins.kotlin.parcelize) apply false
    alias(libs.plugins.navigationSafeargs) apply false
    alias(libs.plugins.firebaseAppdistribution) apply false
}
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath(libs.androidx.navigation.safe.args.gradle.plugin)
        classpath(libs.firebase.appdistribution.gradle)
    }
}
tasks.register<GradleBuild>("distributionDev") {
    description = "Task Distribution for Dev env"
    dependsOn(":app:clean")
    tasks = listOf(":app:assembleDebug", ":app:appDistributionUploadDevDebug")
    doLast {
        println(description)
    }
}
