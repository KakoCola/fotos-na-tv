plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// O GitHub Actions passa -PversionCode=<número da execução> para cada versão nova.
val numeroVersao = (findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

android {
    namespace = "io.github.kakocola.fotosnatv.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.kakocola.fotosnatv.tv"
        minSdk = 22 // Fire TV Stick 2ª geração (Fire OS 5 = Android 5.1)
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

    lint {
        // Fire OS 5 não é Android TV da Google; alguns avisos de "TV" não se aplicam.
        abortOnError = false
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    // Sem AndroidX de propósito: o app da TV fica pequeno e roda no Android 5.1.
    implementation(project(":comum"))
}
