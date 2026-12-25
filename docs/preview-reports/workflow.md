# Contribution workflow for Sky's Map Exposer

This is the local working guide for contributing from `SkyExit/SkysMapExposer` to `SkyStormer1/SkysMapExposer`. It incorporates the maintainer's feedback on PR #8, merged on 2026-12-22.

## 1. Start from the current upstream main

- `origin` is our fork (`SkyExit/SkysMapExposer`); `original` is the maintainer's repository (`SkyStormer1/SkysMapExposer`).
- Before starting work or resuming an existing task, check the working tree and fetch both remotes. The maintainer sometimes works locally before pushing, and may commit directly to our PR branch while integrating it.
- Read the latest upstream changes and any new comments on active PRs. When working on a specific PR branch, inspect and pull the maintainer's additions to that branch before continuing. Preserve his changes and the existing commit history.
- After a PR is merged, use upstream `main` as the base for the next task. Keep the fork's `main` aligned by fast-forward and create a fresh branch for each change. Keep previous PR branches available as history.

For a clean working tree, with both remotes configured, for example when starting a waypoint-filter change:

```powershell
git status --short --branch
git fetch origin
git fetch original
git switch main
git merge --ff-only origin/main
git merge --ff-only original/main
git push origin main
git switch -c codex/waypoint-filter
```

If the branches have diverged, inspect `git log --left-right --oneline` and the relevant diffs before integrating. Preserve uncommitted changes and avoid force-pushing over anyone's commits. Compare implementation details with the latest upstream source, especially when it has recently rewritten affected files.

## 2. Keep pull requests small and easy to merge

- Open PRs from our feature branches into `SkyStormer1/SkysMapExposer:main`.
- The maintainer explicitly prefers several small PRs over a single large PR. Each should have one coherent purpose and be independently reviewable and testable. Deliver fixes, features and separate refactors in their own PRs when they can stand alone.
- Reuse current upstream methods, respect its feature packages and architecture, and keep the diff focused on the requested behavior. Discuss broad design changes and overlapping work with the maintainer early.
- Keep code, comments, commit messages, PR text and project documentation in English. Provide both English and German entries for changed UI strings where applicable; keep settings and command documentation consistent with the relevant contract tests.
- In each PR, explain the user-visible change, which behavior was fixed or added, how it fits upstream, and how it was tested. Include the relevant version and map/terrain mods for runtime claims, and say which checks remain open.
- Before submission, fetch upstream again and review `git diff original/main...HEAD` and `git log original/main..HEAD`. Resolve any overlap with upstream changes in the feature branch.

## 3. Verify across supported Minecraft versions

Run the same build and test matrix as CI, including lint and unit tests:

```powershell
.\gradlew.bat :26.2:build :26.3:build :26.4:build --stacktrace --console=plain
git diff --check
```

When changing the AutoTest driver or runtime hooks, also check its source-set compilation:

```powershell
.\gradlew.bat -Pautotest :26.2:compileKotlin :26.3:compileKotlin :26.4:compileKotlin --console=plain
```

Use the existing AutoTest scripts and real in-game checks where the affected integration needs them. In feedback on PR #8, the maintainer reported testing Minecraft 26.3 with Xaero's and Voxy in-game and asked for help with the remaining combinations, particularly 26.2, 26.4 and JourneyMap. Record separately which builds, unit/mock tests and actual gameplay scenarios passed. At the PR #8 baseline, Voxy was available for 26.2 and 26.3 only; check current dependency support before enabling it on 26.4.

For live sync and far-terrain changes, validate preservation of explored and shared ground, **underground/cave preservation in Voxy for physically explored chunks**, region backups and undo, incomplete replacements, memory limits, retry/resume behavior and zoomed-out Xaero gaps as relevant to the change.

## 4. Maintainer's roadmap and possible contributions

SkyStormer1 described the following priorities and ideas in PR #8. Recheck upstream before implementing any of them and split them into small proposals and PRs.

- His current priority is stabilizing Sky's Map Sync, a private project at the time of the comment.
- Waypoint tags and filters are a feature he explicitly invited us to explore. Examples include toggling farm/base groups and searching BlueMap's potentially thousands of waypoints by keywords or names.
- For Detailed map downloads paired with Bobby, Voxy or Distant Horizons, investigate sharing the downloaded BlueMap 3D regions so the same 3D data is fetched once. Confirm the overlap with the current caching and fill pipeline first.
- Investigate sharing the biome-guessing algorithm between map downloads and Bobby terrain fills so both produce consistent results and reuse suitable code.
- NeoForge support and providers beyond BlueMap are longer-term interests. Coordinate with the maintainer before starting that larger work.

## 5. Decisions from the merged PR #8 to respect

- Worldmap live sync preserves explored and shared terrain by default. It replaces BlueMap-derived terrain and terrain older than the explicitly chosen cover date, with a separate opt-in setting named **Prefer BlueMap over Explored** for writing over explored ground. The ordinary overlay preference is independent of this setting.
- The main branch uses the 1.11.0 download colours, hill shading and water depth. The expanded block palette was retained and extended with red mushroom blocks. Any further colour changes should be focused and compared in-game.
- The upstream 26.4 port is the basis for compatibility and retains the tooltip safety fix from our PR. Check the actual version's APIs with Stonecutter.
- The fill distance slider supports the entire mapped BlueMap area, and the top progress bar has its own toggle.
- Low-memory throttling and pausing, retrying skipped tiles, current-player-first fill ordering and Xaero's zoomed-out gap handling are part of the merged implementation. Preserve these behaviors when modifying the respective integrations.
- **Preserve underground/cave Voxy data on explored chunks:** Live sync (and far-terrain updates) must never overwrite underground/cave terrain in Voxy for chunks the player has physically explored. Unexplored chunks may be updated normally; for physically explored chunks, only blocks visible to BlueMap (surface/sky-visible changes) may be updated while everything underground remains intact. This is a hard requirement because the maintainer uses his underground Voxy data as his primary test source for his structure map mod (which marks structures and their bounding boxes as you encounter them). Whenever modifying live sync, `VoxyMerge`, `VoxyTarget`, `ServerSideChunks`, or terrain fill code, always verify that caves and underground blocks are not overwritten.

Sources:

- [PR #8 and its merge](https://github.com/SkyStormer1/SkysMapExposer/pull/8)
- [Maintainer's preferred contribution process and roadmap](https://github.com/SkyStormer1/SkysMapExposer/pull/8#issuecomment-7932855827)
- [Maintainer's integration changes and testing request](https://github.com/SkyStormer1/SkysMapExposer/pull/8#issuecomment-7954162966)
