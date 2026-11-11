// HoofprintPaper: Surveyor landmark bridge for Paper + Squaremap addon.
// The Surveyor wire protocol is hand-written in plain Java (see
// bridge/src/main/java/garden/hestia/hoofprintpaper/wire/), so the build
// needs only paper-api and squaremap-api from Maven Central: no NMS,
// no paperweight, no vendored jars, no secrets. Plain `./gradlew build`
// works on any machine with JDK 25, including GitHub Actions.
allprojects {
    group = "garden.hestia"
    version = "1.0.0"
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}
