plugins {
    java
}

val paperApi: String = providers.gradleProperty("paperApi").get()
val apiVersion: String = providers.gradleProperty("apiVersion").get()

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
}

tasks.processResources {
    filesMatching("paper-plugin.yml") {
        expand("version" to project.version, "apiVersion" to apiVersion)
    }
}

tasks.jar {
    archiveBaseName.set("HoofprintSquaremap")
}
