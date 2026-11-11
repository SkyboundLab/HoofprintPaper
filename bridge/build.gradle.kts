plugins {
    java
}

val paperApi: String = providers.gradleProperty("paperApi").get()
val apiVersion: String = providers.gradleProperty("apiVersion").get()
// Mojang-mapped NMS for the vendored Surveyor codecs: the vanilla server
// jar (paperweight's runCodebook output) plus its libraries, vendored under
// libs/ so the build does not need paperweight's memory-hungry decompile
// step. For a different MC version, point nmsDir at that version's libs
// (e.g. -PnmsDir=libs/nms-1.21.8).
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
    compileOnly(files(nmsDir.resolve("server.jar")))
    compileOnly(fileTree(mapOf("dir" to nmsDir.resolve("libraries"), "include" to listOf("**/*.jar"))))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testCompileOnly("io.papermc.paper:paper-api:$paperApi")
    testCompileOnly(files(nmsDir.resolve("server.jar")))
    testCompileOnly(fileTree(mapOf("dir" to nmsDir.resolve("libraries"), "include" to listOf("**/*.jar"))))
    testRuntimeOnly("io.papermc.paper:paper-api:$paperApi")
    testRuntimeOnly(files(nmsDir.resolve("server.jar")))
    testRuntimeOnly(fileTree(mapOf("dir" to nmsDir.resolve("libraries"), "include" to listOf("**/*.jar"))))
}

tasks.test {
    useJUnitPlatform()
}

// paper-plugin.yml is a template: version + api-version come from Gradle.
tasks.processResources {
    filesMatching("paper-plugin.yml") {
        expand("version" to project.version, "apiVersion" to apiVersion)
    }
}

tasks.jar {
    archiveBaseName.set("HoofprintPaper")
}
