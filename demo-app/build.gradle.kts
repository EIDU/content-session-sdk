plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.spotless)
}

// The release workflow passes the version from the git tag, e.g. -PsdkVersion=0.2.0.
val sdkVersion: String = providers.gradleProperty("sdkVersion").getOrElse("0.0.0-dev")

android {
    namespace = "com.eidu.contentsession.demo"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.eidu.contentsession.demo"
        minSdk = 21
        targetSdk = 35
        versionCode = versionCodeOf(sdkVersion)
        versionName = sdkVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // Every build, local, CI or release, is signed with the same debug key from the repo, so a
    // newer APK installs over an older one. The key protects nothing; see RELEASING.md.
    signingConfigs {
        create("shared") {
            storeFile = rootProject.file("signing/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("shared") }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    lint {
        checkTestSources = true
        warningsAsErrors = false
        abortOnError = true
    }

    testOptions { unitTests.all { it.useJUnitPlatform() } }
}

dependencies {
    implementation(project(":library"))
    implementation(libs.androidx.annotation)

    testImplementation(libs.junit.jupiter)
    // The real org.json, because android.jar only has stubs on the JVM.
    testImplementation(libs.org.json)
    testRuntimeOnly(libs.junit.platform.launcher)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit4)
}

spotless {
    java {
        target("src/*/java/**/*.java")
        importOrder()
        removeUnusedImports()
        googleJavaFormat().aosp()
    }
}

// The release APK, named after the version, for the GitHub release.
tasks.register<Copy>("releaseFiles") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.file("outputs/apk/release/demo-app-release.apk")) {
        rename { "content-session-demo-app-$sdkVersion.apk" }
    }
    into(layout.buildDirectory.dir("release"))
}

/** 0.2.0 becomes 200 and 1.2.3 becomes 10203, so later versions always have a higher code. */
fun versionCodeOf(version: String): Int {
    val parts = version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val code = parts.getOrElse(0) { 0 } * 10_000 + parts.getOrElse(1) { 0 } * 100 + parts.getOrElse(2) { 0 }
    return maxOf(1, code)
}
