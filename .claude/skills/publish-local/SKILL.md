---
name: publish-local
description: Publish the Quo Vadis libraries (core, annotations, ksp, compiler-plugin, core-flow-mvi) and the Gradle plugin to Maven Local (~/.m2) to test them in another project before a release. Invoke as /publish-local [version-suffix].
argument-hint: "[optional VERSION_NAME override, e.g. 0.6.0-SNAPSHOT]"
disable-model-invocation: true
---

# Publish to Maven Local

Main session only. Ask the user before running the publish commands. This writes to `~/.m2`, outside the repo.

`publish-local.sh` exists, but it stops the Gradle daemons, cleans modules and **skips
`quo-vadis-core-flow-mvi`**. That's unsafe while workers are building, so use the explicit steps below instead (or
the script only when the user asks for it and no worker is running).

1. Version: by default the current `VERSION_NAME` from `gradle.properties`. If `$ARGUMENTS` gives one (e.g.
   `0.6.0-SNAPSHOT`), pass it as `-PVERSION_NAME=$ARGUMENTS`. **Don't** edit `gradle.properties`.
2. Libraries:
   ```sh
   .claude/scripts/gradlew-serial :quo-vadis-annotations:publishToMavenLocal :quo-vadis-core:publishToMavenLocal \
     :quo-vadis-core-flow-mvi:publishToMavenLocal :quo-vadis-ksp:publishToMavenLocal \
     :quo-vadis-compiler-plugin:publishToMavenLocal --no-configuration-cache [-PVERSION_NAME=…]
   ```
3. Gradle plugin (included build, own wrapper invocation). It has **no** `gradle.properties` of its own, so without
   `-PVERSION_NAME` it publishes as `0.0.1-SNAPSHOT` (CI writes the file before publishing). **Always** pass the version:
   ```sh
   V="<version from step 1>"   # $ARGUMENTS, or VERSION_NAME from the root gradle.properties
   (cd quo-vadis-gradle-plugin && ../gradlew publishToMavenLocal --no-configuration-cache -PVERSION_NAME="$V")
   ```
4. Verify: `ls ~/.m2/repository/io/github/jermeyyy/` lists `quo-vadis-core`, `quo-vadis-annotations`,
   `quo-vadis-ksp`, `quo-vadis-compiler-plugin`, `quo-vadis-core-flow-mvi` and the plugin artifacts with the expected version directory.
5. Tell the user how to consume it: add `mavenLocal()` first in `repositories` (plugins: in
   `pluginManagement.repositories`), use version `<version>`, and remove `mavenLocal()` again after testing.

Always report the version that was actually published, taken from the `~/.m2` path.
