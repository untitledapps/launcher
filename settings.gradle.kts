pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "UntitledLauncher"
include(":app")
include(":baselineprofile")

// Untitled Kit, the family's shared code: the folder next door when there (its uncommitted edits
// count), else the kit/ submodule (GitHub's builds).
val kitDir = file("../Untitled Kit").takeIf { it.resolve("settings.gradle.kts").exists() } ?: file("kit")
include(":kit-contract", ":kit-ui")
project(":kit-contract").projectDir = kitDir.resolve("contract")
project(":kit-ui").projectDir = kitDir.resolve("ui")
