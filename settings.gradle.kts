pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository {
                maven("https://maven-central.storage-download.googleapis.com/maven2/") { name = "googleMavenCentralMirror" }
            }
            filter { includeModule("org.robolectric", "nativeruntime-dist-compat") }
        }
        google()
        mavenCentral()
    }
}

include(":core:model")
include(":core:nav")
include(":core:db")
include(":core:data")
include(":core:testing")
include(":app")
