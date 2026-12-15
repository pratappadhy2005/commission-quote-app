rootProject.name = "commission-quote-app"

// Repositories are declared once here so every module resolves from the same place.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

// JVM services. The Node.js gateway and the React frontend build with npm.
include("mock-vendor-api")
// include("quote-service")
