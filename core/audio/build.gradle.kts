plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.developersbreach.bassnoir.core.audio"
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
    api(project(":core:datastore"))
    implementation(libs.koin.core)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.annotation)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
