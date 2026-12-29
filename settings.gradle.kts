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
        maven("https://dl.frostwire.com/maven")
    }
}

rootProject.name = "MagnetFlow"

include(":app")
include(":core:model")
include(":core:designsystem")
include(":core:database")
include(":core:network")
include(":core:search")
include(":core:metadata")
include(":core:torrent")
include(":core:player")
include(":core:updater")
include(":feature:home")
include(":feature:search")
include(":feature:detail")
include(":feature:player")
include(":feature:viewer")
include(":feature:library")
include(":feature:sources")
include(":feature:settings")
