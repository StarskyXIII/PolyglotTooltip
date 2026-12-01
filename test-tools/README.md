# Test tools

| Path | Purpose |
| --- | --- |
| [matrix/](matrix/README.md) | The Forge 1.12.2 matrix runs Gradle tests (Layer 0), scans installed mod JARs (Layer 1), and checks DJ2 and Nomi-CEu in game (Layer 2). |
| [legacy112/bridge/](legacy112/bridge/) | The 1.12.2 Gradle build includes this project as `:devbridge`. It exposes the probes used by the live tests. |
| [legacy112/launch.py](legacy112/launch.py) and [call.mjs](legacy112/call.mjs) | Start an isolated Forge or Cleanroom fixture and call individual bridge methods. See [fixture setup](TESTING-ENV.md). |
| [name-audit/](name-audit/README.md) | Compare native and translated item names in NeoForge 1.21.1. |

For a TSV of resolved names in a 1.12.2 fixture, follow the [name export guide](../legacy/1.12.2/NAME-EXPORT.md).
