---
name: docs-deploy
description: Deploy the Quo Vadis documentation (React site in docs/site + Dokka API reference) to GitHub Pages - verify the site and Dokka build locally, then ship via push to main (automatic) or a manual workflow_dispatch of deploy-pages.yml, and check the run. Invoke as /docs-deploy.
disable-model-invocation: true
---

# Deploy docs to GitHub Pages

Main session only. `.github/workflows/deploy-pages.yml` builds `docs/site` (`npm ci && npm run build`), runs
`./gradlew dokkaGeneratePublicationHtml`, copies `docs/site/dist/*` → `_site/` and `build/dokka/html` → `_site/api`,
and deploys. It runs **automatically on every push to `main` that touches `docs/site/**`**, and manually through
`workflow_dispatch`. Site: https://jermeyyy.github.io/quo-vadis/ · API: https://jermeyyy.github.io/quo-vadis/api/

## 1. Local verification (always)

```sh
(cd docs/site && npm ci --silent && npm run build && npm run lint) 2>&1 | tail -20
.claude/scripts/gradlew-serial dokkaGeneratePublicationHtml -q 2>&1 | tail -20      # only when KDoc/public API changed
```

A worker (`docs-writer` or `developer-lite`) can run these. Failures → stop and report.

Optional full preview (ask the user whether they want it): `cd docs/site && npx vite preview` after a build
(serves `dist` with the `/quo-vadis/` base), plus `open build/dokka/html/index.html`.

## 2. Ship (ask first)

Check what's pending: `git status --short docs/site` and `git log origin/main..HEAD --oneline`.

- **Site changes not on `main` yet:** commit them (use `/commit`), then ask "Push to origin/main? This deploys the docs
  site." Pushing to `main` triggers the deploy.
- **Only KDoc/API reference changed, or a redeploy is needed** (path filter didn't fire): ask "Trigger the Deploy GitHub
  Pages workflow on main?", then on a yes run `gh workflow run deploy-pages.yml --ref main`.

## 3. Check the run (once, no polling)

```sh
gh run list --workflow deploy-pages.yml --limit 1
gh run view <id> --log-failed        # only if it failed
```

Report the run URL and status. If it's still running, give the URL and stop. The user can check later, or ask you to
look again.
