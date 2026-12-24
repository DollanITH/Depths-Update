# Depths Update and Caves & Cliffs API

This repository builds one Minecraft 1.12.2 mod JAR containing Depths Update and Caves & Cliffs API. CCAPI source remains in the `ccapi` subproject.

Install the combined JAR on the client and server. This project targets Outlands 0.13.2 and later.

Run `./gradlew build` with JDK 25 to compile, test, and remap the combined mod. The installable output is:

- `build/libs/depthsupdate-1.12.2-1.0.0.jar`

## Development client

Run `./gradlew :runClient` from the repository root to start the Depths Update development client with CCAPI on its runtime classpath. Gradle builds the CCAPI classes first, and the combined JAR contains both mods and all seven Mixin configurations. Use the root-qualified task because the `ccapi` subproject also defines a `runClient` task.

Old-world ID remapping stays in Depths Update. Deep caves use the vanilla 1.12.2 cave-carver route extended below Y=0.

Old-world chunk conversion reads the active CCAPI height context for every section-array access. This keeps deep fill and cave carving aligned with CCAPI's configured section order, including `MODERN`, where the lowest section is stored at index 0.
