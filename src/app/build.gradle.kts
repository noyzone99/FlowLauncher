import com.android.build.api.dsl.ApplicationBuildType

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "dev.noyzone99.flowlauncher"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "dev.noyzone99.flowlauncher"
        minSdk = 31
        targetSdk = 36
        versionCode = 19
        versionName = "0.2.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The release key comes from the environment: without it the APK stays unsigned.
    val keystore = providers.environmentVariable("FLOW_KEYSTORE_FILE").orNull
    if (!keystore.isNullOrEmpty()) {
        signingConfigs.create("release") {
            storeFile = file(keystore)
            storePassword = providers.environmentVariable("FLOW_KEYSTORE_PASSWORD").get()
            keyAlias = providers.environmentVariable("FLOW_KEY_ALIAS").getOrElse("flowlauncher")
            keyPassword = storePassword
        }
    }

    // Every build but the release is a separate app, installed next to the published one.
    fun ApplicationBuildType.asDevelopment() {
        applicationIdSuffix = ".development"
        versionNameSuffix = "-development"
    }

    buildTypes {
        debug {
            asDevelopment()
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // As fast as the release, signed with the debug key of the machine.
        create("development") {
            initWith(getByName("release"))
            asDevelopment()
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // Name and icon of the development app.
    sourceSets.getByName("debug").res.directories.add("src/development/res")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    androidResources {
        generateLocaleConfig = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons)
    implementation(libs.activity.compose)
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.media)
    implementation(libs.datastore)
    implementation(libs.navigation3.runtime)
    implementation(libs.navigation3.ui)
    implementation(libs.material)
    implementation(libs.serialization.json)
    implementation(libs.coroutines.android)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)

    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext)
    androidTestImplementation(libs.androidx.test.runner)
    debugImplementation(libs.compose.ui.test.manifest)
}
