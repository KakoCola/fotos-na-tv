plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// O GitHub Actions passa -PversionCode=<número da execução> para cada versão nova.
val numeroVersao = (findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

android {
    namespace = "io.github.kakocola.fotosnatv.celular"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.kakocola.fotosnatv.celular"
        minSdk = 26
        targetSdk = 36
        versionCode = numeroVersao
        versionName = "1.0.$numeroVersao"
    }

    signingConfigs {
        // Chave fixa guardada no repositório: uso só em casa, e assim cada
        // versão nova instala por cima da anterior sem precisar desinstalar.
        create("casa") {
            storeFile = rootProject.file("keystore/fotosnatv.jks")
            storePassword = "fotosnatv"
            keyAlias = "fotosnatv"
            keyPassword = "fotosnatv"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("casa")
        }
        debug {
            signingConfig = signingConfigs.getByName("casa")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    lint {
        abortOnError = false
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":comum"))

    val composeBom = platform("androidx.compose:compose-bom:2025.10.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("io.coil-kt.coil3:coil-compose:3.3.0")
}
