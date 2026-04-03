rootProject.name = "ixel"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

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

include(":apps:api")
include(":apps:android-viewer")
include(":libs:contracts")
include(":libs:indexer")
include(":libs:ledger")
include(":libs:rules")
include(":libs:explain")
