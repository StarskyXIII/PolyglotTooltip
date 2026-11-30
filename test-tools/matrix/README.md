# Legacy 1.12.2 test matrix

## Layer 0

From `legacy/1.12.2`, build the production and bridge JARs and run both JUnit suites. The Gradle wrapper runs on a modern JDK and selects Java 8 for the project toolchain. The independent legacy job in the build workflow runs the same targets.

```powershell
../../gradlew.bat --offline --no-daemon :test --rerun :devbridge:test --rerun build
```

The invariant tests enumerate late-loaded mixin configs, compare them with the refmap registrations and inspect compiled handlers for static visibility and unregistered redirects.

## Layer 1

From the repository root, scan installed mod JARs without starting Prism or Minecraft. Use Python 3 and set `JAVA_HOME` to JDK 17 or newer. The inspector uses ASM and Gson already present in the Gradle dependency cache. Its compiler output and per-archive class hierarchy index live under the system temporary directory. The first scan indexes every class. Later runs still read target instructions, foreign mixin configs and handlers directly from the JARs.

```powershell
python test-tools/matrix/gap-scanner.py all
python test-tools/matrix/gap-scanner.py nomiceu --jar path/to/candidate.jar
```

`slots.json` maps `nomiceu` and `dj2` to the fixed instances. On Windows the default instance directory is `%APPDATA%/PrismLauncher/instances`. Set `PT_MATRIX_INSTANCES` to select another Prism instance directory. The scanner combines mod metadata, class signatures and class hierarchy evidence. The dynamic-name inventory identifies mods with naming overrides for the live coverage check. Explicitly accepted inventory exceptions and their reasons are in `known-gaps.json`.

A missing target or a zero-hit INVOKE returns a failing exit code. The report includes the supplying JAR, target method and invocation descriptor. Check multi-target handlers against each named target when interpreting these rows. For example, the two AE2 fluid widgets use different fluid-name calls. Foreign redirect and overwrite overlaps at method granularity produce `COLLISION_RISK` warnings. Runtime plugin decisions and transformer order require live evidence.

## Layer 2

On Windows, build Layer 0 first and make Node.js 22 or newer available on PATH. Each smoke run starts one throwaway single-player world per slot. Full adds a second NomiCEu boot with HEI ultra-low-memory search enabled. Use the same output directory for subsequent comparisons.

```powershell
python test-tools/matrix/run-matrix.py all --profile full --update-baseline
python test-tools/matrix/run-matrix.py all --profile full
python test-tools/matrix/run-matrix.py dj2 --output C:/Temp/polyglot-matrix
```

The launcher defaults to `~/.local/bin/prism-agent-launch.exe`. Set `PT_MATRIX_PRISM` to override the helper path. The selected Prism data directory must own the configured instances. The runner checks instance and port availability, bridge identity and the original product JAR. It backs up config and options, runs the probes, restores the originals and checks their SHA-256 digests. A restoration failure makes the run fail. Inspect `restoration.json` and any retained backup before reusing a failed slot.

`matrix-report.md` and the per-probe evidence are under the timestamped run directory in `%TEMP%/polyglot-matrix` or `--output`. The runner retains the most recent five completed reports and preserves backups needing recovery. Each run checks integration activity and product logs, three HUD targets, recipe search before and after a language switch, installed storage terminals and add-ons, native key search, filled and empty containers and fluid widgets, and dynamic-name coverage.

`--update-baseline` writes the measured per-slot and per-mode coverage only after every selected run passes. A missing baseline fails comparison. Coverage errors, a drop greater than 0.2 percentage points, or five additional misses in any one class fail the check. Subsequent comparisons use `coverage-baselines.json` under the output root.
