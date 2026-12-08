import groovy.json.JsonSlurper
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.artifacts.component.ProjectComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedDependencyResult

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

val ktlint by configurations.creating {
    isCanBeConsumed = false
    attributes.attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.SHADOWED))
}
dependencies {
    ktlint(libs.ktlint.cli)
}

listOf("ktlintCheck", "ktlintFormat").forEach { taskName ->
    val format = taskName == "ktlintFormat"
    val projectStyle = tasks.register<JavaExec>(if (format) "kotlinStyleFormat" else "kotlinStyleCheck") {
        group = "verification"
        description = if (format) "Applies project Kotlin style fixes." else "Checks project Kotlin style conventions."
        classpath = ktlint
        mainClass.set(
            layout.projectDirectory
                .file("scripts/KotlinStyle.java")
                .asFile.absolutePath,
        )
        if (format) args("--fix")
    }
    tasks.register<JavaExec>(taskName) {
        group = "verification"
        dependsOn(projectStyle)
        description = if (format) "Formats authored Kotlin." else "Checks authored Kotlin formatting."
        classpath = ktlint
        mainClass.set("com.pinterest.ktlint.Main")
        args("--relative")
        if (format) {
            args("--format")
        }
        args(
            "**/src/**/*.kt",
            "**/build.gradle.kts",
            "settings.gradle.kts",
            "implementation/**/*.kt",
            "test-support/**/*.kt",
            "!**/build/**",
            "!**/.gradle/**",
            "!work/**",
            "!research-share/**",
        )
    }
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
        val boundaries = JsonSlurper().parse(file("gradle/module-boundaries.json")) as Map<String, List<String>>
        val modules = subprojects.filter {
            it.plugins.hasPlugin("com.android.application") ||
                it.plugins.hasPlugin("com.android.library")
        }
        check(
            modules.map { it.path }.toSet() == boundaries.keys,
        ) { "Update module-boundaries.json for the Android modules." }
        for (module in modules) {
            for (variant in listOf("debug", "release")) {
                val runtime = module.configurations.findByName("${variant}RuntimeClasspath") ?: continue
                val resolved = runtime.incoming.resolutionResult.rootComponent
                    .get()
                    .dependencies
                    .filterIsInstance<ResolvedDependencyResult>()
                    .mapNotNull {
                        (it.selected.id as? ProjectComponentIdentifier)
                            ?.projectPath
                    }.toSet()
                val unexpected = resolved - boundaries
                    .getValue(module.path)
                    .toSet()
                check(
                    unexpected.isEmpty(),
                ) { "${module.path} $variant has disallowed project dependencies: $unexpected" }
            }
        }
    }
}

tasks.register("verifyPreviewRuntimeClasspaths") {
    group = "verification"
    description = "Checks each preview-owning module has its own debug renderer, excluded from release."
    notCompatibleWithConfigurationCache("Inspects preview sources and resolved variant graphs.")
    doLast {
        val owners = subprojects.filter { module ->
            module
                .file("src/debug")
                .walkTopDown()
                .any { source ->
                    source.isFile && source.extension == "kt" && source.readText().contains("@Preview(")
                }
        }
        check(owners.isNotEmpty()) { "No preview-owning modules found." }
        for (module in owners) {
            for (variant in listOf("debug", "release")) {
                val components = module.configurations
                    .getByName("${variant}RuntimeClasspath")
                    .incoming.resolutionResult.allComponents
                val hasRenderer = components.any {
                    val id = it.id as? ModuleComponentIdentifier
                    id?.group == "androidx.compose.ui" && id.module == "ui-tooling-android"
                }
                check(hasRenderer == (variant == "debug")) {
                    "${module.path} $variant: preview renderer must be present only in debug. " +
                        "Declare debugImplementation(libs.androidx.compose.ui.tooling) in each preview owner."
                }
            }
            logger.lifecycle("${module.path}: standalone preview renderer present; release excluded")
        }
    }
}
