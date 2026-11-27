plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.developersbreach.bassnoir.sessionfixture"
    compileSdk { version = release(37) }
    defaultConfig {
        applicationId = "com.developersbreach.bassnoir.sessionfixture"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    sourceSets.named("debug") {
        kotlin.directories += rootProject.file("test-support/shared-effect").absolutePath
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enable = false }
}

dependencies { testImplementation(libs.junit) }
