---
name: commit
description: Commit (and optionally push) Quo Vadis changes following the repo rules - stage only files the user named or --stage, conventional commit messages, ask about CHANGELOG for API/behaviour changes, push only with --push or an explicit request. Invoke as /commit [--stage] [--push] [files…].
argument-hint: "[--stage] [--push] [paths…]"
disable-model-invocation: true
---

# Commit changes

Arguments: `$ARGUMENTS`

1. **Inspect:** `git status --short`, `git diff --stat`, `git diff --cached --stat`. Never commit on behalf of running
   workers: if a worker is still running in the shared tree, say so and wait.
2. **Stage:**
   - If paths are given, stage exactly those (`git add -- <paths>`).
   - If `--stage` is given, stage all modified and new files that belong to the current task. Leave out unrelated
     files and say which ones you left out.
   - Otherwise, if nothing is staged, list the unstaged changes and ask (`AskUserQuestion`) which to stage. If
     something is already staged, commit only that.
   - Never stage `local.properties`, credentials, `build/`, `.gradle/`, `.kotlin/`, `docs/site/dist/`, `node_modules/`
     or `.claude/settings.local.json`.
3. **CHANGELOG:** if the staged diff changes public API, annotation behaviour, generated code or the Gradle plugin,
   and `CHANGELOG.md` `[Unreleased]` has no matching entry, ask whether to add one first (delegate to `docs-writer`,
   or write the one-liner if the user dictates it).
4. **Message:** conventional commits, optional scope by module: `feat(ksp): …`, `fix(core): …`, `docs: …`,
   `refactor: …`, `test: …`, `chore: …`. Imperative, ≤72-char subject; add a short body for non-obvious changes.
   End with the attribution trailer the session prescribes. Release commits (`Release vX.Y.Z`) are made only by
   `/release`.
5. **Commit:** `git commit` (use a heredoc for multi-line messages). Show `git log --oneline -1`.
6. **Push:** only with `--push` or when the user explicitly asks in this request. Then `git push` (set upstream for a
   new branch). Pushing `main` with `docs/site` changes deploys the docs site, so mention it. Never force-push.
