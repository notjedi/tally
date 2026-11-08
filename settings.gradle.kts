pluginManagement {
    includeBuild("build-logic")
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

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "tally"

include(":app")
include(":core:model")
include(":core:database")
include(":core:data")
include(":core:designsystem")
include(":core:testing")
include(":core:ui")
include(":core:contacts")
include(":feature:settings")
include(":feature:counterparty")
include(":feature:splits")
include(":feature:home")
include(":feature:activity")
include(":feature:transaction")
