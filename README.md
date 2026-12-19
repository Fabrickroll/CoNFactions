# CoNFactions (Paper 26.4)

Build (needs JDK 25 + Gradle, internet):
    gradle build
Jar appears at build/libs/CoNFactions.jar -> drop into your server's plugins/ folder.

If Paper's API version string differs, edit build.gradle.kts (paper-api version) and api-version in plugin.yml.
Config: plugins/CoNFactions/config.yml

## No install? Build on GitHub
Upload this whole folder (including the hidden .github folder) to a new GitHub repo.
Open the Actions tab -> "Build CoNFactions" -> latest run -> download the "CoNFactions-jar" artifact.
