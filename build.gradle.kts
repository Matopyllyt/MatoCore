plugins {
    id("java-library")
    // Gives access to the real server code, which the vanilla teleport logic needs.
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.24"
    id("xyz.jpenilla.run-paper") version "3.2.0"
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://api.modrinth.com/maven")
    maven("https://repo.extendedclip.com/releases/")
}

dependencies {
    paperweight.paperDevBundle("26.3.build.+")
    // Vanish and achievements are saved in LuckPerms' shared database. Optional at runtime.
    compileOnly("net.luckperms:api:5.5")
    // TAB owns the names in the player list. Optional at runtime.
    compileOnly("maven.modrinth:tab-was-taken:6.3.0") { isTransitive = false }
    // For the playtime leaderboard in holograms. Optional at runtime.
    compileOnly("me.clip:placeholderapi:2.12.3") { isTransitive = false }
    // Its alerts go to the proxy. Optional at runtime. "UEIlekWV" is Modrinth's id for 2.3.75-d8d7b37 on Paper.
    compileOnly("maven.modrinth:grimac:UEIlekWV") { isTransitive = false }
    // Its icons go above the players' names. Optional at runtime. "5OqsnSs7" is Modrinth's id for 2.6.25 on Paper.
    compileOnly("maven.modrinth:simple-voice-chat:5OqsnSs7") { isTransitive = false }
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
    }

    runServer {
        minecraftVersion("26.3")
        jvmArgs("-Xms2G", "-Xmx2G")
    }

    processResources {
        val props = mapOf("version" to version)
        inputs.properties(props)
        filesMatching("plugin.yml") {
            expand(props)
        }
    }
}
