plugins { id("com.android.application") version "9.1.0" }

android {
    namespace = "org.bananahealth"
    compileSdk = 36
    enableKotlin = false // Plain Java: without this the plugin bundles the Kotlin library.
    defaultConfig {
        applicationId = "org.bananahealth"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "0.1.2"
    }
    // Java 8 level skips Android's jlink step, which fails on JDKs newer than the SDK expects.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    // Published releases use a key kept outside the repository. Other builds use the machine's own debug key.
    val releaseKey = System.getenv("BANANAHEALTH_KEYSTORE")
    if (releaseKey != null) signingConfigs.create("release") {
        storeFile = file(releaseKey)
        storePassword = System.getenv("BANANAHEALTH_KEYSTORE_PASSWORD")
        keyAlias = "bananahealth"
        keyPassword = storePassword
    }
    buildTypes { release { signingConfig = signingConfigs.getByName(if (releaseKey != null) "release" else "debug") } }
    // Leave the git revision out, so that the same source always gives the same file.
    buildTypes.getByName("release").vcsInfo.include = false
    buildFeatures { buildConfig = true }
    sourceSets.getByName("main").assets.srcDir("../licenses") // The font licence must travel with the fonts.
    // The helper is a program, not a library: it must exist as a file to be run.
    packaging { jniLibs { useLegacyPackaging = true; keepDebugSymbols += "**/libbananaufs.so" } }
    // Google's encrypted dependency blob makes builds differ and is unreadable to users.
    dependenciesInfo { includeInApk = false }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
