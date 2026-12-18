import java.util.Properties

plugins { id("com.android.application") }

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

android {
    namespace = "com.example.blocker"
    compileSdk = 35
    defaultConfig {
        applicationId = "io.github.h1177111.blockerolli"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.0.0"
    }
    signingConfigs {
        create("release") {
            val path = keystoreProperties.getProperty("storeFile")
                ?: System.getenv("BLOCKEROLLI_STORE_FILE")
            if (!path.isNullOrBlank()) {
                val resolved = file(path).let { if (it.exists()) it else rootProject.file(path) }
                if (resolved.exists()) {
                    storeFile = resolved
                    storePassword = keystoreProperties.getProperty("storePassword")
                        ?: System.getenv("BLOCKEROLLI_STORE_PASSWORD")
                    keyAlias = keystoreProperties.getProperty("keyAlias")
                        ?: System.getenv("BLOCKEROLLI_KEY_ALIAS")
                    keyPassword = keystoreProperties.getProperty("keyPassword")
                        ?: System.getenv("BLOCKEROLLI_KEY_PASSWORD")
                }
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val releaseSigning = signingConfigs.getByName("release")
            if (releaseSigning.storeFile != null) {
                signingConfig = releaseSigning
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
    }
    lint {
        checkReleaseBuilds = true
        abortOnError = true
        warningsAsErrors = false
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}

