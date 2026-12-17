plugins {
    id("com.android.application")
    id("com.google.gms.google-services")
}

import java.util.Properties

android {
    namespace = "com.shankar7989.physioniva"
    compileSdk = 35

    val localProperties = Properties().apply {
        val file = rootProject.file("local.properties")
        if (file.exists()) {
            file.inputStream().use(::load)
        }
    }
    val keystorePath = localProperties.getProperty("keystore.path")
    val signingConfigured = keystorePath != null
        && localProperties.getProperty("keystore.storePassword") != null
        && localProperties.getProperty("keystore.keyAlias") != null
        && localProperties.getProperty("keystore.keyPassword") != null

    signingConfigs {
        if (signingConfigured) {
            create("release") {
                storeFile = rootProject.file(keystorePath)
                storePassword = localProperties.getProperty("keystore.storePassword")
                keyAlias = localProperties.getProperty("keystore.keyAlias")
                keyPassword = localProperties.getProperty("keystore.keyPassword")
            }
        }
    }

    defaultConfig {
        applicationId = "com.shankar7989.physioniva"
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            if (signingConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation("androidx.webkit:webkit:1.13.0")
    implementation(platform("com.google.firebase:firebase-bom:33.16.0"))
    implementation("com.google.firebase:firebase-auth")
}
