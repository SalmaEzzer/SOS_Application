plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.compose.compiler)
}

val debugApiBaseUrl = providers.gradleProperty("SOS_API_BASE_URL_DEBUG")
    .getOrElse("http://10.0.2.2:8080/api/v1/")
val releaseApiBaseUrl = providers.gradleProperty("SOS_API_BASE_URL_RELEASE").getOrElse("")
val validateReleaseApiBaseUrl = tasks.register("validateReleaseApiBaseUrl") {
    inputs.property("releaseApiBaseUrl", releaseApiBaseUrl)
    doLast {
        val configuredReleaseUrl = inputs.properties["releaseApiBaseUrl"] as String
        check(configuredReleaseUrl.startsWith("https://")) {
            "SOS_API_BASE_URL_RELEASE doit être configurée avec une URL HTTPS pour compiler la release."
        }
    }
}

tasks.configureEach {
    if (name == "preReleaseBuild") {
        dependsOn(validateReleaseApiBaseUrl)
    }
}

val offlineMap = providers.gradleProperty("sosOfflineMap").orNull == "true"
android {
    sourceSets.getByName("main").kotlin.srcDir(if (offlineMap) "src/mapOffline/java" else "src/mapLibre/java")
    namespace = "com.supmti.sos_application"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.supmti.sos_application"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"$debugApiBaseUrl\"")
        }
        release {
            buildConfigField("String", "API_BASE_URL", "\"$releaseApiBaseUrl\"")
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    if (!offlineMap) implementation(libs.maplibre.android)
    implementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.gson)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.material)
    testImplementation(libs.junit)
    testImplementation(libs.mockwebserver)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
