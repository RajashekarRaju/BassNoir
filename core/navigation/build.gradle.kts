plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.developersbreach.bassnoir.core.navigation"
    compileSdk {
        version = release(
            libs.versions.compileSdk
                .get()
                .toInt(),
        )
    }
    defaultConfig {
        minSdk = libs.versions.minSdk
            .get()
            .toInt()
    }
    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.javaBytecode.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.javaBytecode.get())
    }
}

dependencies {
    api(libs.androidx.lifecycle.viewmodel)
    implementation(libs.koin.viewmodel)
    testImplementation(libs.junit)
}
