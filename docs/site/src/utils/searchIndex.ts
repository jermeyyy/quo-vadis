import { Document, Encoder } from 'flexsearch'
import searchData from '@data/searchData.json'

export interface SearchResult {
  title: string
  route: string
  excerpt: string
}

const MAX_RESULTS = 20
const EXCERPT_LENGTH = 150
const EXCERPT_LEAD = 40

/** Splits text into lowercase words. `TabItem` gives `tabitem`, `tab` and `item`, so any of them finds it. */
function toWords(text: string): string[] {
  const words = text.match(/[\p{L}\p{N}]+/gu) ?? []
  return words.flatMap(word => {
    const parts = word.match(/\p{Lu}+(?!\p{Ll})|\p{Lu}?\p{Ll}+|\p{N}+/gu) ?? []
    return parts.length > 1 ? [word, ...parts] : [word]
  }).map(word => word.toLowerCase())
}

function createIndex() {
  const index = new Document({
    encoder: new Encoder({ normalize: false, dedupe: false, prepare: text => toWords(text).join(' ') }),
    tokenize: 'forward',
    document: { id: 'id', index: ['title', 'text'] },
  })
  searchData.forEach(({ title, content }, id) => {
    // The title is part of the text, so that a query can match words from both
    index.add({ id, title, text: `${title} ${content}` })
  })
  return index
}

const index = createIndex()

function excerptFor(content: string, query: string): string {
  const lower = content.toLowerCase()
  const positions = [query.trim().toLowerCase(), ...toWords(query)]
    .map(term => lower.indexOf(term))
    .filter(position => position >= 0)
  const match = positions[0] ?? 0
  const start = match > EXCERPT_LEAD ? content.lastIndexOf(' ', match - EXCERPT_LEAD) + 1 : 0
  const end = start + EXCERPT_LENGTH
  return `${start > 0 ? '...' : ''}${content.slice(start, end)}${end < content.length ? '...' : ''}`
}

/** Finds the sections that contain every word of the query. Title matches come first. */
export function searchDocs(query: string): SearchResult[] {
  const matches = index.search(query, { limit: MAX_RESULTS })
  const byField = (field: string) => matches.find(match => match.field === field)?.result ?? []
  const ids = new Set([...byField('title'), ...byField('text')])

  return [...ids].slice(0, MAX_RESULTS).map(id => {
    const { title, route, content } = searchData[Number(id)]
    return { title, route, excerpt: excerptFor(content, query) }
  })
}
