plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.2.0"
}

subprojects {
    apply(plugin = "java")

    group = "dev.example"
    version = "1.0.0"

    java {
        toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    }

    repositories {
        mavenCentral()
        maven {
            url = uri("https://" + "repo.papermc.io/repository/maven-public/")
        }
    }

    dependencies {
        compileOnly("io.papermc.paper:paper-api:26.2.build.+")
    }
}

tasks.runServer {
    minecraftVersion("26.2")
    pluginJars.from(
        subprojects
            .filter { it.path.startsWith(":plugins:") }
            .map { it.tasks.named("jar") }
    )
}
