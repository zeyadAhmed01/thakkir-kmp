pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com[.]android([.].*)?")
                includeGroupByRegex("com[.]google[.]testing[.]platform([.].*)?")
                includeGroupByRegex("androidx([.].*)?")
            }
        }
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com[.]android([.].*)?")
                includeGroupByRegex("com[.]google[.]android([.].*)?")
                includeGroupByRegex("com[.]google[.]testing[.]platform([.].*)?")
                includeGroupByRegex("androidx([.].*)?")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "Thakkir"
include(":androidApp", ":shared")
