# Installation and development

Use the supplied `mittens-1.0.0-alpha.1.jar` to install the alpha. Use the Gradle wrapper to rebuild it from source.

## Requirements

- Minecraft Java Edition 1.21.1
- Java Development Kit 21 for building
- Fabric Loader 0.16.14 or newer and Fabric API 0.116.6+1.21.1 or a compatible 1.21.1 release
- Access to Fabric Maven and the official Mojang dependency hosts for the first build

From the checkout, run `./gradlew build` on macOS/Linux or `gradlew.bat build` on Windows. After the build succeeds, copy the remapped mod JAR from `build/libs/` and the matching Fabric API JAR into the Minecraft instance's `mods` directory. Start the Fabric profile for 1.21.1. On dedicated servers install the same mod and API versions on the server and each client.

Use `./gradlew runClient` or `./gradlew runServer` for development smoke tests. For a first check, create a fresh world and run `/mittens chess start 1`. Then use `/mittens spawn` on open terrain, right-click the kitten, and try a crafted Chess Table.
