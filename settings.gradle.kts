pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "OjoDeOdin"
include(":app", ":core-design", ":core-mode", ":core-security", ":core-bridge", ":core-mcp", ":core-agent")
