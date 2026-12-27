plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin)
    alias(libs.plugins.compose)
    alias(libs.plugins.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "app.nival"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.nival"
        minSdk = 29          // verre réfractif complet dès Android 13, repli soigné en dessous
        targetSdk = 35
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "1.0.$versionCode"
        resourceConfigurations += "fr"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // La clé n'est jamais dans le code : la compilation la reçoit par variables d'environnement.
    val keyFile = System.getenv("NIVAL_KEYSTORE")?.let(::file)
    signingConfigs {
        if (keyFile?.exists() == true) create("perso") {
            storeFile = keyFile
            storePassword = System.getenv("NIVAL_STORE_PASSWORD")
            keyAlias = System.getenv("NIVAL_KEY_ALIAS")
            keyPassword = System.getenv("NIVAL_KEY_PASSWORD")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("perso") ?: signingConfigs.getByName("debug")
        }
        debug { signingConfig = signingConfigs.findByName("perso") ?: signingConfigs.getByName("debug") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.animation.ExperimentalAnimationApi",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
        )
    }
    buildFeatures { compose = true }
    lint { checkReleaseBuilds = false; abortOnError = false }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

room { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.core)
    implementation(libs.activity)
    implementation(libs.lifecycle.vm)
    implementation(libs.lifecycle.runtime)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.datastore)
    implementation(libs.serialization)
    implementation(libs.coroutines)
    implementation(libs.splash)
    implementation(libs.profileinstaller)
    implementation(libs.glance)
    implementation(libs.health)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.test)
    androidTestImplementation(libs.test.ext)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.uiautomator)
    debugImplementation(libs.compose.test.manifest)
}
