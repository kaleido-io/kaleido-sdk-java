pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

rootProject.name = "kaleido-sdk-java"

include("core-sdk")
include("asset-manager-sdk")
include("subledger-sdk")
include("workflow-engine-sdk")
