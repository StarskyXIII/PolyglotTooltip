# Test environments

| Environment | Tools and usage |
| --- | --- |
| NeoForge 1.21.1 item names | The [name audit](name-audit/README.md) compares native and Polyglot item names using JDK 21, Node.js 22+ and three dedicated Prism Launcher slots. Run `npm test` from `test-tools/name-audit` for offline runner checks. |
| Forge and Cleanroom 1.12.2 | The [fixture launcher](legacy112/launch.py) reads assets, metadata and libraries from the Prism data directory. Set the directory with `--prism` or `PT_PRISM_DATA_DIR`, and pass the Java executable for the selected profile with `--java`. |
| 1.12.2 integration matrix | The [matrix guide](matrix/README.md) covers the Gradle tests, installed-mod scan and live pack checks. |

## Legacy fixture reuse and cleanup

For a Forge fixture, supply `--prism`, `--java` and `--mixinbooter`, and repeat `--mod` for each additional mod JAR. The launcher prints the fixture directory, PID and bridge port. To measure ingredient name consistency without the product installed, start a fixture with `--baseline` and run `node test-tools/legacy112/call.mjs 19122 probe.consistency` from the repository root, using the printed port.

The launcher stores fixtures under `legacy/1.12.2/build/fixtures` by default. Set `PT_TMP_DIR` to use another fixture root. To select an existing fixture, use the same loader selection (`--forge` or `--cleanroom`), name (`--name`) and baseline setting (`--baseline`) as the original launch.

Add `--reuse` to the launch command to rebuild the selected fixture's `mods` and `config` directories while preserving saves and options. By default, the launcher rejects unexpected mods.

From the repository root, remove the stopped `forge2864-smoke` fixture with the following command. Cleanup requires neither Java nor Prism.

```sh
python test-tools/legacy112/launch.py --clean --forge 2864 --name smoke
```

If preparation is interrupted and leaves a `<fixture-name>.lock` file, confirm that both the launcher script and the fixture JVM have exited before removing the lock.
