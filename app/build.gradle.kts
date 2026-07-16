plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.rasya.appforrf"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rasya.appforrf"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }

    sourceSets["debug"].assets.srcDir(layout.buildDirectory.dir("generated/container-assets/debug"))
    sourceSets["release"].assets.srcDir(layout.buildDirectory.dir("generated/container-assets/release"))
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(project(":Bcore"))
    implementation("com.android.tools.build:apksig:8.9.2")
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
}

val syncDebugContainerTemplate by tasks.registering(Copy::class) {
    dependsOn(":container:assembleDebug")
    from(project(":container").layout.buildDirectory.dir("outputs/apk/debug")) {
        include("*.apk")
        rename { "container-template.apk" }
    }
    into(layout.buildDirectory.dir("generated/container-assets/debug/containers"))
}

val syncReleaseContainerTemplate by tasks.registering(Copy::class) {
    dependsOn(":container:assembleRelease")
    from(project(":container").layout.buildDirectory.dir("outputs/apk/release")) {
        include("*.apk")
        rename { "container-template.apk" }
    }
    into(layout.buildDirectory.dir("generated/container-assets/release/containers"))
}

tasks.configureEach {
    when (name) {
        "mergeDebugAssets" -> dependsOn(syncDebugContainerTemplate)
        "mergeReleaseAssets" -> dependsOn(syncReleaseContainerTemplate)
    }
}

tasks.withType<Test>().configureEach {
    dependsOn(syncDebugContainerTemplate)
    systemProperty("appforrf.rootDir", rootProject.projectDir.absolutePath)
}
