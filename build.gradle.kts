import dev.detekt.gradle.Detekt
import dev.detekt.gradle.extensions.FailOnSeverity
import io.appmetrica.analytics.gradle.agp8.appmetrica
import java.util.Properties

val secrets = Properties().apply {
    val file = file("secrets.properties")
    if (file.exists()) file.reader().use { load(it) }
}

fun secret(property: String): String =
    secrets.getProperty(property)?.takeIf { it.isNotBlank() } ?: ""

val appMetricaApiKey = secret("appmetrica.apiKey")
val appMetricaPostApiKey = secret("appmetrica.postApiKey")
val signingStoreFile = secret("signing.storeFile")
val signingKeyAlias = secret("signing.keyAlias")
val signingStorePassword = secret("signing.storePassword")
val signingKeyPassword = secret("signing.keyPassword")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.ksp)
    alias(libs.plugins.appmetrica)
    alias(libs.plugins.detekt)
}

kotlin {
    jvmToolchain(21)
}

android {
    bundle {
        storeArchive {
            enable = true
        }
    }

    namespace = "kolmachikhin.alexander.epictodolist"
    compileSdk = 37

    defaultConfig {
        applicationId = "kolmachikhin.alexander.epicto_dolist"
        minSdk = 31
        targetSdk = 37
        versionCode = 100
        versionName = "2.7.0"
        base.archivesName.set("epictodolist-$versionName")
        buildConfigField("String", "APPMETRICA_API_KEY", "\"$appMetricaApiKey\"")
    }

    flavorDimensions += "store"

    productFlavors {
        create("googleplay") {
            dimension = "store"
        }

        create("rustore") {
            dimension = "store"
        }
    }

    signingConfigs {
        getByName("debug") {
            storeFile = file(signingStoreFile)
            keyAlias = signingKeyAlias
            storePassword = signingStorePassword
            keyPassword = signingKeyPassword
        }
        create("release") {
            storeFile = file(signingStoreFile)
            keyAlias = signingKeyAlias
            storePassword = signingStorePassword
            keyPassword = signingKeyPassword
        }
    }

    buildFeatures {
        buildConfig = true
    }

    lint {
        warningsAsErrors = true
        checkDependencies = true
        disable.addAll(
            listOf(
                "GradleDependency",
                "NewerVersionAvailable",
                "AndroidGradlePluginVersion",
            ),
        )
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
            appmetrica {
                enable.set(false)
                enableAnalytics.set(false)
            }
        }
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            appmetrica {
                enable.set(true)
                enableAnalytics.set(false)
                postApiKey.set(appMetricaPostApiKey)
            }
        }
    }
}

dependencies {
    implementation(libs.android.coreKtx)
    implementation(libs.android.appcompat)
    implementation(libs.android.roomRuntime)
    ksp(libs.android.roomCompiler)
    implementation(libs.gson)
    implementation(libs.yandex.mobileads)
    implementation(libs.appmetrica.analytics)
    implementation(libs.vectorChildFinder)
    implementation(libs.mpAndroidChart)
    implementation(libs.swipeLayout)
    "googleplayImplementation"(libs.google.play.appUpdate)
    "googleplayImplementation"(libs.google.play.review)
    "rustoreImplementation"(libs.rustore.appupdate)
    "rustoreImplementation"(libs.rustore.review)
    detektPlugins(libs.detekt.ktlintWrapper)
}

tasks.withType<Detekt>().configureEach {
    buildUponDefaultConfig = true
    config.setFrom(rootProject.file("config/detekt/detekt.yml"))
    basePath = rootProject.projectDir.absolutePath
    jvmTarget = "21"
    failOnSeverity = FailOnSeverity.Warning
    parallel = true
}

tasks.named<Detekt>("detekt") {
    source = fileTree(projectDir) {
        include("src/**/*.kt")
    }
}

tasks.named("check") {
    dependsOn("detekt", "lintGoogleplayDebug", "lintRustoreDebug")
}

configurations.configureEach {
    exclude(group = "io.appmetrica.analytics", module = "analytics-ad-revenue")
    exclude(group = "io.appmetrica.analytics", module = "analytics-apphud")
    exclude(group = "io.appmetrica.analytics", module = "analytics-billing")
    exclude(group = "io.appmetrica.analytics", module = "analytics-id-sync")
    exclude(group = "io.appmetrica.analytics", module = "analytics-location")
    exclude(group = "io.appmetrica.analytics", module = "analytics-ndkcrashes")
    exclude(group = "io.appmetrica.analytics", module = "analytics-screenshot")
}
