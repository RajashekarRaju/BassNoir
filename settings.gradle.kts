pluginManagement {
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.android.library") {
                // The existing AGP artifact provides both Android plugins.
                useModule("com.android.tools.build:gradle:${requested.version}")
            }
        }
    }
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "BassNoir"
include(":app")
include(":session-fixture")

include(":core:audio", ":core:designsystem", ":core:navigation", ":core:ui")
include(":feature:home", ":feature:servicestatus")

include(":core:datastore")

include(
    ":feature:onboarding",
    ":feature:settings",
    ":feature:notifications",
    ":feature:quicksettings",
    ":feature:compatibility",
    ":feature:about",
)
