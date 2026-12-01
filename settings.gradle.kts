// Root project: dinner-recipe-app
pluginManagement {
    repositories {
        google()
        mavenCentral() 
        gradlePluginPortal()
        // Android Gradle Plugin Repository (required for AGP 8.x)
        maven { url = uri("https://maven.google.com") }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // Android Gradle Plugin Repository (required for AGP 8.x)
        maven { url = uri("https://maven.google.com") }
    }
}
rootProject.name = "Dinner Recipes"
include(":app")

