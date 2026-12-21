import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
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
        versionCode = 8
        versionName = "1.6"
    }
    androidResources {
        // Keep the bundled LiteRT model uncompressed so AssetManager.openFd() can mmap it directly without copying into Java heap.
        noCompress += "tflite"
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

val nsfwModelUrl = "https://raw.githubusercontent.com/devzwy/open_nsfw_android/master/data/nsfw2.tflite"
val nsfwModelSha256 = "eb3b446a6a8c1a73998a76011b97cfc67bc01084c63ee195c774e71344a66442"
val nsfwModelFile = layout.projectDirectory.file("src/main/assets/nsfw_open.tflite").asFile

val ensureNsfwModel = tasks.register("ensureNsfwModel") {
    val targetFile = nsfwModelFile
    val expectedSha = nsfwModelSha256
    val sourceUrl = nsfwModelUrl
    outputs.file(targetFile)
    doLast {
        fun sha256Of(file: java.io.File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buf)
                    if (read <= 0) break
                    digest.update(buf, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        if (targetFile.isFile && sha256Of(targetFile).equals(expectedSha, ignoreCase = true)) {
            return@doLast
        }
        targetFile.parentFile?.mkdirs()
        val tmpFile = java.io.File(targetFile.parentFile, "${targetFile.name}.download")
        val conn = (URI.create(sourceUrl).toURL().openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 60_000
        }
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                throw GradleException("Failed to download OpenNSFW model ($sourceUrl): HTTP $code")
            }
            conn.inputStream.use { input ->
                tmpFile.outputStream().use { output -> input.copyTo(output) }
            }
        } finally {
            conn.disconnect()
        }
        val actualSha = sha256Of(tmpFile)
        if (!actualSha.equals(expectedSha, ignoreCase = true)) {
            tmpFile.delete()
            throw GradleException(
                "OpenNSFW model SHA-256 mismatch: expected $expectedSha, got $actualSha"
            )
        }
        Files.move(tmpFile.toPath(), targetFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }
}

tasks.configureEach {
    if (name == "preBuild" || name.startsWith("merge") && name.endsWith("Assets")) {
        dependsOn(ensureNsfwModel)
    }
}

dependencies {
    implementation("com.google.ai.edge.litert:litert:1.4.2")
    testImplementation("junit:junit:4.13.2")
}


