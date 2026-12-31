import org.gradle.api.artifacts.component.ModuleComponentIdentifier

plugins {
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.thakkir.poc"
    compileSdk = libs.versions.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "com.thakkir.poc"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = 8
        versionName = "0.5.0"
    }

    sourceSets.getByName("androidTest").assets.directories.add("../shared/schemas")
    buildFeatures {
        compose = true
        buildConfig = true
    }

    buildTypes {
        debug { versionNameSuffix = "-dev" }
        release {
            // A separate, locally signed test installation. The legacy application ID is reserved.
            applicationIdSuffix = ".rc"
            versionNameSuffix = "-rc1"
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.activity.compose)
    implementation(libs.datetime)
    androidTestImplementation(libs.sqlite.bundled)
    androidTestImplementation(libs.compose.test)
    // Older transitive Espresso releases fail on Android 17 before the first UI assertion.
    androidTestImplementation(libs.test.espresso)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.junit)
    implementation(project(":shared"))
}

// Compare the packaged attribution list to the resolved external module graph, including KMP variants.
val releaseModules = configurations
val checkReleaseNotices by tasks.registering {
    val inventory = layout.projectDirectory.file("src/main/assets/licenses/modules.txt")
    inputs.file(inventory)
    doLast {
        val actual = releaseModules.getByName("releaseRuntimeClasspath").incoming.resolutionResult.allComponents.mapNotNull {
            val id = it.id as? ModuleComponentIdentifier ?: return@mapNotNull null
            "${id.group}:${id.module}:${id.version}"
        }.toSet()
        val recorded = inventory.asFile.readLines().filter { it.isNotBlank() }.map { it.substringBefore(" ") }.toSet()
        check(actual == recorded) { "Review dependency notices. Missing ${actual - recorded}, stale ${recorded - actual}" }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(checkReleaseNotices) }
