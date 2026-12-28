---
name: docs-site
description: Quo Vadis documentation website (docs/site - React 19, TypeScript, Vite, React Router, CSS Modules, highlight.js, FlexSearch) - page structure, existing components (CodeBlock and friends), how to add or update a page, routing/navigation wiring, search index, version constants, build/lint/dev commands, and content rules. Use whenever editing docs/site or turning docs/*.md content into site pages.
---

# Docs website (`docs/site`)

Deployed to GitHub Pages at https://jermeyyy.github.io/quo-vadis/ by `.github/workflows/deploy-pages.yml` on every
push to `main` that touches `docs/site/**` (see the `docs-deploy` skill). Production base path is `/quo-vadis/`
(`vite.config.ts`). The Dokka API reference is published under `/api` (`REPOSITORY_URLS.apiDocs`).

## Commands (run from `docs/site/`)

| Purpose | Command |
|---|---|
| Install | `npm ci` (lockfile is committed) |
| Dev server | `npm run dev` → http://localhost:5173 (base `/` in dev) |
| Production build (also regenerates the search index and type-checks) | `npm run build` (= `build:search && tsc -b && vite build`) |
| Search index only | `npm run build:search` (`scripts/buildSearchIndex.js` → `src/data/searchData.json`) |
| Lint | `npm run lint` |

`npm run build` must pass before reporting done. Commit the regenerated `src/data/searchData.json` with the change.

## Layout

```
src/
├── App.tsx                 # providers, router and layout
├── AppRoutes.tsx           # <Routes> – every page needs a <Route>
├── data/
│   ├── navigation.ts       # sidebar tree (navigationData: NavItem[]) – every page needs an entry
│   ├── constants.ts        # LIBRARY_VERSION, KSP_VERSION, MAVEN_ARTIFACTS, GRADLE_PLUGIN_ID, REPOSITORY_URLS, getArtifactCoordinate()
│   ├── codeExamples.ts     # shared Kotlin snippets (exported template strings)
│   └── searchData.json     # generated – don't hand-edit
├── components/             # CodeBlock, Layout (Navbar/Sidebar/TableOfContents), MobileMenu, Search, ThemeToggle,
│                           # NavNodeTypesTable, PlatformSupportGrid, ScopePropertiesTable, TransitionTypesDisplay
├── pages/
│   ├── Home/ GettingStarted/ Demo/
│   └── Features/<Page>/<Page>.tsx   # + Features.module.css shared by feature pages
├── utils/searchIndex.ts    # FlexSearch over searchData.json, loaded when the search box first opens
└── styles/                 # global.css, variables.css (design tokens – don't touch)
```

Path aliases: `@` → `src`, `@data`, `@components`, `@pages`, `@utils`, `@hooks`, `@styles`.

Feature pages map to source docs roughly as: CoreConcepts ← ARCHITECTURE/NAV-NODES · AnnotationAPI ← ANNOTATIONS ·
DSLConfig ← DSL-CONFIG · TypeSafe ← NAVIGATOR · Transitions ← TRANSITIONS · TabbedNavigation / PaneLayouts /
ModalNavigation ← ANNOTATIONS + NAV-NODES · DIIntegration (+ CoreConcepts, Usage subpages) ← FLOWMVI-KOIN ·
DeepLinks, PredictiveBack, Multiplatform, Modular, Testing ← code + README.

## Components

`CodeBlock` is a **default export** and takes the code as a prop (not as children):

```tsx
import CodeBlock from '@components/CodeBlock/CodeBlock'

const navigateCode = `navigator.navigate(HomeDestination.Article("42"))`

<CodeBlock code={navigateCode} language="kotlin" />            // optional: title="…", showLineNumbers
```

Languages are the ones registered in `CodeBlock.tsx` (kotlin, javascript, typescript, bash, xml). Use `kotlin` for
Gradle Kotlin DSL too. Declare snippets as module-level template-string constants (or import them from
`data/codeExamples.ts` when shared). Escape backticks and `${` inside them.

The table/grid components (`NavNodeTypesTable`, `PlatformSupportGrid`, `ScopePropertiesTable`,
`TransitionTypesDisplay`) render fixed content; reuse them where they fit. Otherwise use standard elements (`h2`/`h3`
for sections, since `TableOfContents` is built from headings; `p`, `ul`/`ol`, `code`, `table`, `Link` from
react-router for internal links) with the existing classes in `Features.module.css` (`styles.intro`,
`styles.features`, `styles.note`, `styles.annotationCard`, `styles.annotationGrid`, …). Copy the structure of a
neighbouring page.

**Don't** create components, CSS files or classes, change design tokens or layout, or hardcode the library version
(`import { LIBRARY_VERSION, getArtifactCoordinate } from '@data/constants'`).

## Adding a page

1. `src/pages/Features/<Name>/<Name>.tsx`: copy the structure of an existing feature page.
2. Add the `<Route path="/features/<slug>" element={<Name />} />` in `AppRoutes.tsx` (plus the import).
3. Add `{ label: '…', path: '/features/<slug>' }` to `navigationData` in `data/navigation.ts`. The search index covers
   exactly the pages listed there.
4. `npm run build` (regenerates the search index), then `npm run lint`.

The index script renders each page and makes one entry per `h1`/`h2`/`h3`, linked by heading id. The build fails if two
headings on a page end up with the same id: set an explicit, unique `id` on one of them.

## Content rules

- Derive everything from code and `docs/*.md`. Verify every API in a sample exists (`git grep`). Never invent
  features.
- Factual tone, no superlatives ("Quo Vadis provides…", not "the best…").
- Keep terminology identical to the code (`NavDestination`, `StackNode`, `TreeMutator`, `@TabItem(isDefault = true)`).
- When a site page and a `docs/*.md` file cover the same topic, update both in the same task.
