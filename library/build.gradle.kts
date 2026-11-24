plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.spotless)
}

// The release workflow passes the version from the git tag, e.g. -PsdkVersion=0.1.0.
val sdkVersion: String = providers.gradleProperty("sdkVersion").getOrElse("0.0.0-dev")

android {
    // Only used for generated classes. It differs from the Java package (com.eidu.integration) so
    // that apps can use this library next to com.eidu:integration-library without a clash.
    namespace = "com.eidu.integration.contentsession"
    compileSdk = 35

    defaultConfig {
        minSdk = 21
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }

    lint {
        checkAllWarnings = true
        checkTestSources = true
        warningsAsErrors = false
        abortOnError = true
    }

    testOptions { unitTests.all { it.useJUnitPlatform() } }
}

dependencies {
    implementation(libs.androidx.annotation)

    testImplementation(libs.junit.jupiter)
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

val sourcesJar by
    tasks.registering(Jar::class) {
        archiveBaseName.set("content-session-sdk")
        archiveVersion.set(sdkVersion)
        archiveClassifier.set("sources")
        from("src/main/java")
    }

// Collects the files attached to a GitHub release: the library and its sources (so Android Studio
// can show the Javadoc), named after the version.
tasks.register<Copy>("releaseFiles") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.file("outputs/aar/library-release.aar")) {
        rename { "content-session-sdk-$sdkVersion.aar" }
    }
    from(sourcesJar)
    into(layout.buildDirectory.dir("release"))
}
