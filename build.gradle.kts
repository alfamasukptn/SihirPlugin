plugins { java }

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://maven.maxhenkel.de/repository/public")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    compileOnly("de.maxhenkel.voicechat:voicechat-api:2.5.0")
    compileOnly("com.alphacephei:vosk:0.3.45") // dimuat saat runtime lewat "libraries:" di plugin.yml
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(21)) }
