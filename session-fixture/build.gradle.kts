plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.developersbreach.bassnoir.sessionfixture"
    compileSdk {
        version = release(
            libs.versions.compileSdk
                .get()
                .toInt(),
        )
    }
    defaultConfig {
        applicationId = "com.developersbreach.bassnoir.sessionfixture"
        minSdk = libs.versions.minSdk
            .get()
            .toInt()
        targetSdk = libs.versions.targetSdk
            .get()
            .toInt()
        versionCode = 1
        versionName = "1.0"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.javaBytecode.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.javaBytecode.get())
    }
    sourceSets.named("debug") {
        kotlin.directories += rootProject
            .file("test-support/shared-effect")
            .absolutePath
    }
}

androidComponents {
    beforeVariants(selector().withBuildType("release")) { it.enable = false }
}

dependencies {
    testImplementation(libs.junit)
}
