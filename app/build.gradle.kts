import com.android.build.gradle.internal.api.BaseVariantOutputImpl
import java.io.FileInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.Properties

fun getPropertiesFile(path: String): Properties {
    val properties = Properties()
    properties.load(FileInputStream(file(path)))
    return properties
}

fun getLocalProps(key: String): String = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) load(file.inputStream())
}[key].toString()

fun getOptionalLocalProp(key: String): String {
    val properties = Properties()
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use(properties::load)
    }
    return properties.getProperty(key, "")
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.google.hiltAndroid)
    alias(libs.plugins.google.devtoolsKsp)
    alias(libs.plugins.google.services)
    alias(libs.plugins.google.firebase.crashlytics)
    alias(libs.plugins.kotlin.kapt)
    alias(libs.plugins.kotlin.parcelize)
    alias(libs.plugins.navigationSafeargs)
    alias(libs.plugins.firebaseAppdistribution)
}

android {
    namespace = "com.proptit.mad"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.proptit.mad"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = 1
        versionName = "1.0.0"
        vectorDrawables {
            useSupportLibrary = true
        }
        ndk {
            abiFilters.addAll(arrayOf("armeabi", "armeabi-v7a", "arm64-v8a", "x86", "x86_64"))
        }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "CLOUDINARY_CLOUD_NAME", "\"${getOptionalLocalProp("CLOUDINARY_CLOUD_NAME")}\"")
        buildConfigField("String", "CLOUDINARY_UPLOAD_PRESET", "\"${getOptionalLocalProp("CLOUDINARY_UPLOAD_PRESET")}\"")
        buildConfigField("String", "GROQ_API_KEY", "\"${getOptionalLocalProp("GROQ_API_KEY")}\"")
        buildConfigField("String", "GROQ_MODEL", "\"${getOptionalLocalProp("GROQ_MODEL")}\"")
    }
    applicationVariants.all {
        val outputFileName = rootProject.name +
                "_v${versionName}(${versionCode})" +
                "_${SimpleDateFormat("dd.MM.yyyy('('HH'h'mm')')",Locale.US).format(Date())}"+
                "_${buildType.name}"
        outputs.all {
            val output = this as? BaseVariantOutputImpl
            output?.outputFileName = "${outputFileName}.apk"
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file(getLocalProps("KEYSTORE_PATH"))
            storePassword = "storePassword"
            keyAlias = "keyAlias"
            keyPassword = "keyPassword"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("release")
        }
        debug {
            isDebuggable = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    bundle {
        language {
            enableSplit = false
        }
    }
    buildFeatures {
        dataBinding = true
        viewBinding = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += setOf("META-INF/versions/9/OSGI-INF/MANIFEST.MF")
        }
        resources.excludes.add("META-INF/*")
    }
    flavorDimensions += "environment"

    productFlavors {
        create("dev") {
            applicationIdSuffix = ".dev"
            resValue("string", "app_name", "Monex")
            firebaseAppDistribution {
                artifactType = "APK"
                releaseNotesFile = "./app/config/groups/ReleaseNote.txt"
                testersFile = "./app/config/groups/tester.txt"
            }
        }
        create("production")
        val testAdIds = listOf(
            "ca-app-pub-3940256099942544~3347511713", // Ad app id
            "ca-app-pub-3940256099942544/9257395921", // App Open
            "ca-app-pub-3940256099942544/6300978111", // Banner
            "ca-app-pub-3940256099942544/1033173712", // Interstitial
            "ca-app-pub-3940256099942544/8691691433", // Interstitial Video
            "ca-app-pub-3940256099942544/5224354917", // Rewarded
            "ca-app-pub-3940256099942544/5354046379", // Rewarded Interstitial
            "ca-app-pub-3940256099942544/2247696110", // Native Advanced
            "ca-app-pub-3940256099942544/1044960115"  // Native Advanced Video
        )

        fun configureFlavor(
            flavor: com.android.build.api.dsl.ApplicationProductFlavor,
            flavorName: String
        ) {
            val propertiesFile = getPropertiesFile("./config/environments/${flavorName}.properties")
            propertiesFile.forEach { (key, value) ->
                if (flavorName.equals("production", ignoreCase = true) && value in testAdIds) {
                    throw GradleException("Found test ad ID ($key : $value) in flavor 'production'. Please use a valid ad ID.")
                }
                println("Found property $key = $value for flavor $flavorName")
                when (key) {
                    "ad_app_id" -> flavor.manifestPlaceholders["ad_app_id"] = "$value"
                    "APP_NAME" -> {
                        flavor.buildConfigField("String", key.toString(), "\"$value\"")
                        flavor.resValue("string", "app_name", "\"$value\"")
                    }

                    else -> flavor.buildConfigField("String", key.toString(), "\"$value\"")
                }
            }
        }
        named("dev") {
            configureFlavor(this, "dev")
        }
        named("production") {
            configureFlavor(this, "production")
        }
    }
}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    implementation(libs.flexbox)
    implementation(libs.androidx.swiperefreshlayout)

    //Navigation
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    //Preference
    implementation(libs.androidx.preference.ktx)
    //Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.android.compiler)
    //lifecycle
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.lifecycle.livedata.ktx)
    //Coroutines
    implementation(libs.kotlinx.coroutines.android)
    // In-App Review
    implementation(libs.review)
    implementation(libs.review.ktx)

    implementation(libs.glide)
    ksp(libs.glide.ksp)
    implementation(libs.lottie)
    implementation(libs.androidanimations.library) { artifact { type = "aar" } }
    //GroupieAdapter
    implementation(libs.groupie)
    implementation(libs.groupie.viewbinding)
    //Dimens
    implementation(libs.sdp.android)
    //tbuomono dotIndicator
    implementation(libs.dotsindicator)
    //Timber
    implementation(libs.timber)

    //firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth.ktx)
    implementation(libs.firebase.firestore.ktx)
    implementation(libs.firebase.storage.ktx)
    implementation(libs.firebase.config.ktx)
    implementation(libs.firebase.analytics.ktx)
    implementation(libs.firebase.messaging.ktx)
    implementation(libs.firebase.crashlytics.ktx)
    implementation(libs.google.services)
    //Api
    implementation(libs.gson)
    implementation(libs.retrofit)
    implementation(libs.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.logging.interceptor)
    //Room
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.room.ktx)

    implementation(libs.dataStore)
    implementation(libs.dataStore.preferences)

    // ── ML Kit — đọc chữ từ ảnh hóa đơn ────────────────────
    implementation("com.google.mlkit:text-recognition:16.0.1")
 
    // ── Xử lý ảnh ───────────────────────────────────────────
    // Crop ảnh trước khi gửi OCR
    implementation("com.github.yalantis:ucrop:2.2.8")
 
    // ── Upload ảnh lên Cloudinary ────────────────────────────
    implementation("com.cloudinary:cloudinary-android:3.0.2")

    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
 
    // ── Activity Result API (camera/gallery) ─────────────────
    implementation("androidx.activity:activity-ktx:1.8.2")
    implementation("androidx.fragment:fragment-ktx:1.6.2")
}

tasks.register<GradleBuild>("distributionDev") {
    println("Task Distribution for Dev env")
    dependsOn("clean")
    tasks = listOf("assembleDebug", "appDistributionUploadDevDebug")
}
