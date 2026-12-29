pluginManagement { repositories { maven { url = uri("file:///home/hatch/workspace/maven-local") }; google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement { repositories { maven { url = uri("file:///home/hatch/workspace/maven-local") }; google(); mavenCentral() } }
rootProject.name = "Water"
include(":app")
