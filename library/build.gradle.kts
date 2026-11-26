plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.spotless)
    `maven-publish`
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

    publishing { singleVariant("release") { withSourcesJar() } }
}

dependencies {
    implementation(libs.androidx.annotation)
    // The library is plain Java. Declaring kotlin-stdlib ourselves stops AGP's built-in Kotlin
    // from adding it as an api dependency, which the published POM would pass on to every app.
    compileOnly(kotlin("stdlib"))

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

publishing {
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/EIDU/content-session-sdk")
            credentials {
                username = System.getenv("GITHUB_USER")
                password = System.getenv("GITHUB_TOKEN")
            }
        }
    }
    publications {
        create<MavenPublication>("release") {
            groupId = "com.eidu"
            artifactId = "content-session-sdk"
            version = sdkVersion

            afterEvaluate { from(components["release"]) }

            pom {
                name.set("Content Session SDK")
                description.set(
                    "Lets the school app open a learning app for a learner's content session."
                )
                url.set("https://github.com/EIDU/content-session-sdk")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }
            }
        }
    }
}

val versionFromTag = providers.gradleProperty("sdkVersion").isPresent

tasks.withType<PublishToMavenRepository>().configureEach {
    val canPublish = versionFromTag
    doFirst {
        check(canPublish) { "Pass the version to publish, e.g. -PsdkVersion=0.2.0" }
    }
}
