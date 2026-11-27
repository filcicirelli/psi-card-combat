plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "psi.cardgame.android"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "psi.cardgame"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }

    // The game rules and the AI are the same files as the terminal version (card-game/src):
    // they are compiled into the app as they are, without a copy.
    sourceSets {
        getByName("main") {
            kotlin.srcDirs("../../src/psi/cardgame/engine", "../../src/psi/cardgame/agents")
        }
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.02.01"))
    implementation("androidx.activity:activity-compose:1.8.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
}
