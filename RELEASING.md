# Release to CurseForge

1. Set the modern mod version in `gradle.properties`. Match it in the 1.12.2 build, mod annotation and `mcmod.info`. Write modern release notes in `changelogs/<version>.md` and Forge 1.12.2 notes in `changelogs/<version>-1.12.2.md`.
2. Push the release commit to `main`, or run **Build** manually on that branch. The build stages nine Stonecutter targets and Forge 1.12.2 together. Its `curseforge-release` artifact contains ten production JARs, `changelog.md`, `changelog-1.12.2-forge.md` and `release.json`. The manifest records the commit, JAR checksum and changelog filename and checksum for each target.
3. Review the successful Build run's ten-JAR summary and both changelogs. Within the 14-day artifact retention period, run **Publish to CurseForge** on the same `main` commit and enter the Build run ID.
4. Choose `target_scope` (`all`, `modern` or `legacy`). Select `release_type` for modern targets and `legacy_release_type` for Forge 1.12.2. Both default to `beta`. For a stable modern release alongside a legacy beta, select `all`, `release` and `beta`, respectively. Every scope verifies the entire bundle before uploading the selected files with their own changelogs.
5. To publish specific builds, enter their comma-separated target names in `targets` (for example, `26.1.2-neoforge`). This overrides `target_scope` after the full bundle is verified.

Set the repository variable `CURSEFORGE_PROJECT_ID` to `1485078` and the repository secret `CURSEFORGE_TOKEN` to an author API token with upload access. Only the manual publish workflow uses the token. Fabric builds declare Fabric API as required. The 1.12.2 Forge build declares MixinBooter as required.

Each target uploads as a separate CurseForge file. The publish workflow summary records the file ID and URL. If some uploads fail, check CurseForge for those files before using **Re-run failed jobs** on the same publish run.
