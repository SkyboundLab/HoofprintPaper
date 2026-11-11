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
    // Paper API from Maven Central. The Surveyor wire protocol is
    // hand-written in plain Java (see garden.hestia.hoofprintpaper.wire),
    // so this build needs no NMS, no paperweight, and no vendored jars.
    compileOnly("io.papermc.paper:paper-api:$paperApi")
    // Guava (Table/Multimap) is a compile dependency of paper-api and is
    // provided by the server at runtime; declared explicitly so the build
    // does not silently depend on it arriving transitively.
    compileOnly("com.google.guava:guava:33.6.0-jre")
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // compileOnly deps are not on the test compile classpath by default.
    testCompileOnly("com.google.guava:guava:33.6.0-jre")
    testRuntimeOnly("com.google.guava:guava:33.6.0-jre")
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
