// HoofprintPaper: Surveyor landmark bridge for Paper + Squaremap addon.
// Target MC version is a Gradle property so a 1.21.8 variant can be built
// for mineflayer bot-testing the handshake:
//   ./gradlew build -PpaperDevBundle=1.21.8-R0.1-SNAPSHOT -PapiVersion=1.21.8 -PpaperApi=1.21.8-R0.1-SNAPSHOT
allprojects {
    group = "garden.hestia"
    version = "1.0.0"
    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}
