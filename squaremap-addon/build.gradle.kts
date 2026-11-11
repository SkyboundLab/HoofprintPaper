plugins {
    java
}

val paperApi: String = providers.gradleProperty("paperApi").get()
val apiVersion: String = providers.gradleProperty("apiVersion").get()
val nmsDir = rootProject.file(providers.gradleProperty("nmsDir").get())

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
    withSourcesJar()
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release = 25
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApi")
    compileOnly("xyz.jpenilla:squaremap-api:1.4.3")
    compileOnly(project(":bridge"))
    // The bridge API exposes Mojang types (Marker.id() is an Identifier),
    // so the addon needs the same vendored NMS jars to compile against.
    compileOnly(files(nmsDir.resolve("server.jar")))
    compileOnly(fileTree(mapOf("dir" to nmsDir.resolve("libraries"), "include" to listOf("**/*.jar"))))
}

tasks.processResources {
    filesMatching("paper-plugin.yml") {
        expand("version" to project.version, "apiVersion" to apiVersion)
    }
}

tasks.jar {
    archiveBaseName.set("HoofprintSquaremap")
}
