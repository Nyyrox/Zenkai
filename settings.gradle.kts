pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS); repositories { google(); mavenCentral(); maven { url = uri("https://jitpack.io") }; maven { url = uri("https://android-sdk.is.com/") } } }
rootProject.name = "Aniverse"
include(":app")
include(":capacitor-android")
project(":capacitor-android").projectDir = file("capacitor-android")
