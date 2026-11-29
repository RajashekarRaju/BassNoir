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

tasks.register("verifyResolvedProjectEdges") {
    group = "verification"
    description = "Checks the direct project edges Gradle resolves for Android runtime variants."
    notCompatibleWithConfigurationCache("Reads the resolved variant graphs across projects.")
    doLast {
        @Suppress("UNCHECKED_CAST")
        val boundaries = groovy.json.JsonSlurper().parse(file("gradle/module-boundaries.json")) as Map<String, List<String>>
        val modules = subprojects.filter { it.plugins.hasPlugin("com.android.application") ||
            it.plugins.hasPlugin("com.android.library") }
        check(modules.map { it.path }.toSet() == boundaries.keys) { "Update module-boundaries.json for the Android modules." }
        for (module in modules) {
            for (variant in listOf("debug", "release")) {
                val runtime = module.configurations.findByName("${variant}RuntimeClasspath") ?: continue
                val resolved = runtime.incoming.resolutionResult.rootComponent.get().dependencies
                    .filterIsInstance<org.gradle.api.artifacts.result.ResolvedDependencyResult>()
                    .mapNotNull { (it.selected.id as? org.gradle.api.artifacts.component.ProjectComponentIdentifier)?.projectPath }
                    .toSet()
                val unexpected = resolved - boundaries.getValue(module.path).toSet()
                check(unexpected.isEmpty()) { "${module.path} $variant has disallowed project dependencies: $unexpected" }
            }
        }
    }
}
