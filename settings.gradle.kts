pluginManagement {
    repositories {
        // Google's repository is asked only about Google's own packages, so
        // every other lookup goes straight to where it lives.
        google {
            content {
                includeGroupByRegex("""com\.android(\..*)?""")
                includeGroupByRegex("""com\.google\..*""")
                includeGroupByRegex("""androidx\..*""")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // Google's repository is asked only about Google's own packages, so
        // every other lookup goes straight to where it lives.
        google {
            content {
                includeGroupByRegex("""com\.android(\..*)?""")
                includeGroupByRegex("""com\.google\..*""")
                includeGroupByRegex("""androidx\..*""")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "partydrop-droid"
include(":app")
