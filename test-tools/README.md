# Test tools

| Path | Purpose |
| --- | --- |
| [matrix/](matrix/README.md) | The Forge 1.12.2 matrix runs Gradle tests (Layer 0), scans installed mod JARs (Layer 1), and checks DJ2 and Nomi-CEu in game (Layer 2). |
| [legacy112/bridge/](legacy112/bridge/) | The 1.12.2 Gradle build includes this project as `:devbridge`. It exposes the probes used by the live tests. |
| [legacy112/launch.py](legacy112/launch.py) and [call.mjs](legacy112/call.mjs) | Start an isolated Forge or Cleanroom fixture and call individual bridge methods. See [fixture setup](TESTING-ENV.md). |
| [legacy112/diagnostics/](legacy112/diagnostics/) | Run individual bridge scenarios, including [name export](../legacy/1.12.2/NAME-EXPORT.md), or measure ingredient name consistency with the product removed. |
| [legacy112/name-table/](legacy112/name-table/) | Shared controller helpers and their tests. Layer 2 uses the fixture ownership check before it issues game commands. |
| [name-audit/](name-audit/README.md) | Compare native and translated item names in NeoForge 1.21.1. |

`legacy112/name-table-reuse/` holds the two locally protected Nova Python scripts and the default JavaScript controller used by `nova-table-check.py`. The table probe requires the archived bridge. Earlier admission and name-table research tools are available at `archive/1.12.2-admission-2026-10-22`.
