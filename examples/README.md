# AnchorUI examples

Install one of the ready-to-use Minecraft 1.21.1 resource packs below. Both NeoForge and Fabric are supported with the matching AnchorUI mod installed on the client.

| Pack | Purpose |
| --- | --- |
| [AnchorUI-Starter](resourcepack/AnchorUI-Starter) | Small JSON-only starter: live RPG HUD, navigation and bindings. |
| [AnchorUI-Demos](resourcepack/AnchorUI-Demos) | Full collection: 24 screens, 7 HUD documents and 15 layout/test documents, shared styles, templates and textures. |

See the [installation and command guide](resourcepack/README.md). These example assets are not shipped in the AnchorUI JAR. The core default style and localization are still part of the mod. The demo command handlers and sample Java registrations remain available in AnchorUI so advanced examples can run without an extra mod. Some test scenes intentionally exercise errors; see the guide before opening them.

Developers: Gradle uses the Demos pack as a **test-only** resource directory so the same documents players install are covered by the regression suite. The example asset exclusion check runs in CI.
