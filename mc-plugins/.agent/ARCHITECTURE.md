# Project Overview & Environment

## Environment & Toolchain
- **OS / Editor:** Kubuntu Linux, Neovim (`nvim`), Konsole
- **Java / Gradle:** System JDK 25 (`25.0.5.1`), Gradle Wrapper `9.7.0`
- **Target Platform:** PaperMC `26.3` (`io.papermc.paper:paper-api:26.3.build.+`)
- **Test Harness:** `xyz.jpenilla.run-paper` (`3.2.0`)

## Multi-Project Layout
```text
mc-plugins/
├── .agent/                   # AI & developer handoff documentation
├── build.gradle.kts          # Shared Java 25, Paper repo, and runServer task
├── settings.gradle.kts       # Includes :common and :plugins:* modules
├── common/                   # Optional shared library module
└── plugins/
    └── crown-mace/           # Active plugin module (:plugins:crown-mace)
        ├── build.gradle.kts
        └── src/main/
            ├── java/dev/example/crown/CrownPlugin.java
            └── resources/
                ├── paper-plugin.yml
                └── config.yml
```

## Build & Run Commands
- **Compile all modules:** `./gradlew compileJava`
- **Launch local test server (auto-builds & loads all `:plugins:*` JARs):** `./gradlew runServer`
- **Add a new plugin later:** Copy `plugins/crown-mace` to `plugins/<new-name>`, update `paper-plugin.yml`, and add `include("plugins:<new-name>")` to `settings.gradle.kts`.
