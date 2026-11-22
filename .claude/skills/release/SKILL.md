---
name: release
description: Execute the full Quo Vadis release - pre-flight checks, bump VERSION_NAME, docs-site LIBRARY_VERSION and README coordinates, roll the CHANGELOG [Unreleased] section into a dated version section, verify the build, create the release commit and tag, push (with approval), and create the GitHub Release that triggers Maven Central publishing. Invoke as /release <version>.
argument-hint: <version, e.g. 0.6.0>
disable-model-invocation: true
---

# Release Quo Vadis `$ARGUMENTS`

Run this in the **main session** (architect), never in a worker. Each push, tag and GitHub Release needs the user's
explicit approval at that step. Stop and report at the first failed check. Don't work around it.

Let `NEW=$ARGUMENTS` and `OLD=` the current `VERSION_NAME` from `gradle.properties`.

## 0. Pre-flight

1. `NEW` is valid semver (`0.6.0`, `1.0.0-beta.1`) and greater than `OLD`. If it's missing, ask for it.
2. `git branch --show-current` is `main`, and `git status --porcelain` is empty (otherwise list the changes and stop).
3. `git fetch origin && git status -sb` shows `main` is not behind `origin/main`.
4. Tag `v$NEW` doesn't exist yet (`git tag -l "v$NEW"`, `gh release view "v$NEW"` fails).
5. Show the user the `## [Unreleased]` section of `CHANGELOG.md` and the commits since the last tag
   (`git log --oneline $(git describe --tags --abbrev=0)..HEAD`). Ask (`AskUserQuestion`) whether to add or edit
   entries first. If entries are needed, delegate them to `docs-writer`, review the result, then continue. Also
   propose the bump level that matches the entries (breaking → minor while < 1.0) if `NEW` looks off.

## 1. Bump versions

| File | Change |
|---|---|
| `gradle.properties` | `VERSION_NAME=$OLD` → `VERSION_NAME=$NEW` (all modules and the Gradle plugin read it) |
| `docs/site/src/data/constants.ts` | `LIBRARY_VERSION = '$OLD'` → `'$NEW'` (the site's single source of truth) |
| `README.md` | every `quo-vadis-*:$OLD` coordinate and `id("io.github.jermeyyy.quo-vadis") version "$OLD"` → `$NEW` |

Then check that nothing still hardcodes the old version:
`git grep -n "$OLD" -- README.md docs/site/src ':!docs/site/src/data/searchData.json'`. Site matches must import from
`constants.ts`. Fix them, or list them for the user.

Also compare `KSP_VERSION` in `constants.ts` and the KSP plugin version in README with `ksp` in
`gradle/libs.versions.toml`. If they differ, ask the user whether to align them in this release.

## 2. CHANGELOG

In `CHANGELOG.md` (Keep a Changelog):
1. Insert `## [$NEW] - <today, YYYY-MM-DD>` below `## [Unreleased]`, and move the non-empty `[Unreleased]`
   subsections into it. Drop empty subsections in the new version section.
2. Leave an empty `## [Unreleased]` with `### Added`, `### Changed`, `### Fixed` headings above it.
3. If `[Unreleased]` was empty, stop and ask: releasing without notes is the user's call.

## 3. Verify

```sh
.claude/scripts/gradlew-serial assemble --no-configuration-cache -q 2>&1 | tail -20
.claude/scripts/gradlew-serial :quo-vadis-core:desktopTest :quo-vadis-ksp:test -q 2>&1 | tail -20
(cd docs/site && npm ci --silent && npm run build) 2>&1 | tail -15
```

Delegate these to `developer-lite` ("run, fix nothing, report") if you want to keep the architect context clean. Any
failure → stop, report, and leave the working tree as it is for the user to decide.

## 4. Commit and tag (local)

```sh
git add gradle.properties docs/site/src/data/constants.ts docs/site/src/data/searchData.json README.md CHANGELOG.md
git status --short     # only release files should be staged; ask before staging anything else
git commit -m "Release v$NEW"
git tag "v$NEW"
```

The commit message is exactly `Release v$NEW` (repo convention), so don't add trailers to it.

## 5. Push (ask first)

Ask: "Push `main` and tag `v$NEW` to origin?" Only on a yes:

```sh
git push origin main
git push origin "v$NEW"
```

A pushed tag does **not** publish anything. The `docs/site` change triggers the GitHub Pages deploy, though.

## 6. GitHub Release → Maven Central (ask first)

Prepare the notes from the `[$NEW]` CHANGELOG section into a scratch file (e.g. `build/release-notes-$NEW.md`) and
show them. Ask: "Create GitHub Release v$NEW now? This triggers `publish-release.yml` (Maven Central: libraries +
Gradle plugin)." Offer these options:

- **Create it with gh:** `gh release create "v$NEW" --title "v$NEW" --notes-file build/release-notes-$NEW.md --verify-tag`
- **User creates it manually:** give https://github.com/jermeyyy/quo-vadis/releases/new?tag=v$NEW&title=v$NEW and tell
  them to paste the notes

Then point to the workflow: https://github.com/jermeyyy/quo-vadis/actions/workflows/publish-release.yml. Check it
once with `gh run list --workflow publish-release.yml --limit 1` (don't poll). Maven Central sync takes ~15–30 min
after the job succeeds.

## Summary to report

Files changed (`gradle.properties`, `constants.ts`, `searchData.json`, `README.md`, `CHANGELOG.md`), commit SHA, tag,
what was pushed, release URL or the manual link, workflow run URL, and any open items (version mismatches, docs
follow-ups).
