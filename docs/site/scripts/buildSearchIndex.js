// Builds src/data/searchData.json by rendering every page listed in src/data/navigation.ts
// and splitting it into sections, one search entry for each h1, h2 and h3.
import fs from 'node:fs'
import path from 'node:path'
import { createElement } from 'react'
import { renderToStaticMarkup } from 'react-dom/server'
import { StaticRouter } from 'react-router-dom'
import { createServer } from 'vite'

const siteDir = path.join(import.meta.dirname, '..')
const outputPath = path.join(siteDir, 'src/data/searchData.json')

const ENTITIES = { '&amp;': '&', '&lt;': '<', '&gt;': '>', '&quot;': '"', '&#x27;': "'" }
const INLINE_TAGS = /<\/?(a|b|code|em|i|span|strong)\b[^>]*>/g

function toText(html) {
  return html
    .replace(/<(button|svg)\b[\s\S]*?<\/\1>/g, ' ')
    .replace(INLINE_TAGS, '')
    .replace(/<[^>]+>/g, ' ')
    .replace(/&(amp|lt|gt|quot|#x27);/g, entity => ENTITIES[entity])
    .replace(/\s+/g, ' ')
    .trim()
}

function collectPages(items, parents = []) {
  return items.flatMap(({ label, path: route, children }) => {
    if (children) return collectPages(children, [...parents, label])
    // The top-level group is only "Features"; deeper groups are needed to tell pages apart
    return route ? [{ route, title: [...parents.slice(1), label].join(' › ') }] : []
  })
}

function extractSections(html, page, headingId) {
  const headings = [...html.matchAll(/<h([1-3])\b([^>]*)>([\s\S]*?)<\/h\1>/g)]
  const intro = toText(html.slice(0, headings[0]?.index))
  let parentTitle = page.title
  const sections = headings.map((heading, i) => {
    const [tag, level, attributes, inner] = heading
    const text = toText(inner)
    const content = toText(html.slice(heading.index + tag.length, headings[i + 1]?.index))
    if (level === '1') return { title: page.title, route: page.route, content: `${text} ${content}`.trim() }

    const id = attributes.match(/\bid="([^"]+)"/)?.[1] ?? headingId(text)
    const title = `${level === '3' ? parentTitle : page.title} › ${text}`
    if (level === '2') parentTitle = title
    return { title, route: `${page.route}#${id}`, content }
  })
  if (sections[0]?.route !== page.route) throw new Error(`${page.route} does not start with an h1`)
  if (intro) sections[0].content = `${intro} ${sections[0].content}`
  return sections
}

console.log('Building search index...')
const server = await createServer({
  root: siteDir,
  appType: 'custom',
  logLevel: 'error',
  server: { middlewareMode: true, ws: false },
  optimizeDeps: { noDiscovery: true },
})

try {
  const { default: AppRoutes } = await server.ssrLoadModule('/src/AppRoutes.tsx')
  const { navigationData } = await server.ssrLoadModule('/src/data/navigation.ts')
  const { headingId } = await server.ssrLoadModule('/src/components/Layout/headingId.ts')

  const render = route => renderToStaticMarkup(
    createElement(StaticRouter, { location: route }, createElement(AppRoutes)),
  )
  const home = render('/')
  const pages = collectPages(navigationData)
  const searchData = pages.flatMap(page => {
    const html = render(page.route)
    // Unknown URLs show the home page
    if (page.route !== '/' && html === home) throw new Error(`${page.route} has no route in AppRoutes.tsx`)
    return extractSections(html, page, headingId)
  })

  const routes = searchData.map(section => section.route)
  const duplicates = routes.filter((route, i) => routes.indexOf(route) !== i)
  if (duplicates.length > 0) throw new Error(`Several headings share an id, set a unique one: ${duplicates.join(', ')}`)

  fs.writeFileSync(outputPath, `${JSON.stringify(searchData, null, 2)}\n`)
  console.log(`✓ Search index built: ${searchData.length} sections of ${pages.length} pages`)
} catch (err) {
  console.error('✗ Failed to build search index:', err.message)
  process.exitCode = 1
} finally {
  await server.close()
}
