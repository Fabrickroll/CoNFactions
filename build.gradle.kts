plugins { java }
group = "com.confactions"
version = "1.0.0"
repositories { maven("https://repo.papermc.io/repository/maven-public/") }
dependencies { compileOnly("io.papermc.paper:paper-api:26.2.build.+") }
java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }
tasks.jar { archiveFileName.set("CoNFactions.jar") }
