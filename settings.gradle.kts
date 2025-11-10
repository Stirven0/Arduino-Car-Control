pluginManagement {
  repositories {
    gradlePluginPortal()
    google()
    mavenCentral()
    //mavenLocal()
    
  }
}

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    mavenCentral()
    maven { url = uri("https://jitpack.io") }
    //mavenLocal()
  }
}

rootProject.name = "Arduino Car Control"

include(":app")