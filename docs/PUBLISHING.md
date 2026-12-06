# Publishing AnchorUI

The publication setup follows CRDI's Mod Publish Plugin 2.2.1. The publishing-only Gradle project uses Gradle 9.8.0 and consumes the tested production JAR without changing the loader's build toolchain.

Set repository Actions secrets `CURSEFORGE_TOKEN` and `MODRINTH_TOKEN`. CurseForge project ID is 1856460. Set repository variable `MODRINTH_PROJECT_ID` to the real AnchorUI Modrinth project identifier, or supply it in the manual workflow input. Tokens must never be committed.

Run **Publish CurseForge and Modrinth** from Actions. Select branch `1.21.1` (NeoForge) or `1.21.1-fabric` (Fabric), choose the destination, and leave dry run enabled to validate without uploading. Disable dry run only for an intended release. An explicit commit marker `[publish-curseforge]`, `[publish-modrinth]` or `[publish-both]` publishes only the selected destination(s) from the pushed branch. Ordinary pushes do not publish.

The build runs tests and validates the production JAR before publication. Normal CI validates both destinations in dry-run mode without tokens. The release uploads only the production JAR (not demo resource packs, sources or development artifacts), uses `CHANGELOG.md`, Java 21 and Minecraft 1.21.1, and marks CurseForge files client-only. Fabric requires Fabric API; NeoForge has no additional mod dependency.
