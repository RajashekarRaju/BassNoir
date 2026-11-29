plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// Keep standalone Compose library graphs on the Activity versions already resolved by the app.
val activityVersion = libs.versions.activityCompose.get()
subprojects {
    pluginManager.withPlugin("org.jetbrains.kotlin.plugin.compose") {
        dependencies.constraints.add("implementation", "androidx.activity:activity-ktx:$activityVersion")
    }
}
