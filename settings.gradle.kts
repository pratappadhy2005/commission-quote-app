// The build compiles and tests with JDK 21 (see the toolchain in build.gradle.kts). If no
// JDK 21 is installed, this downloads one (Eclipse Temurin) instead of failing, so
// ./gradlew works with whatever JDK 17+ is on the machine.
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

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
include("quote-service")
