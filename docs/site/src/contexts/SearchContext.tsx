import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react'
import type { ReactNode } from 'react'
import type { SearchResult } from '@utils/searchIndex'

type SearchDocs = typeof import('@utils/searchIndex').searchDocs
type SearchStatus = 'loading' | 'ready' | 'error'

const MIN_QUERY_LENGTH = 2

interface SearchContextType {
  query: string
  results: SearchResult[]
  status: SearchStatus
  isOpen: boolean
  search: (q: string) => void
  openSearch: () => void
  closeSearch: () => void
}

const SearchContext = createContext<SearchContextType | undefined>(undefined)

export function SearchProvider({ children }: { children: ReactNode }) {
  const [query, setQuery] = useState('')
  const [searchDocs, setSearchDocs] = useState<SearchDocs | null>(null)
  const [loadFailed, setLoadFailed] = useState(false)
  const [isOpen, setIsOpen] = useState(false)

  const results = useMemo(
    () => (searchDocs && query.length >= MIN_QUERY_LENGTH ? searchDocs(query) : []),
    [searchDocs, query]
  )
  const status: SearchStatus = searchDocs ? 'ready' : loadFailed ? 'error' : 'loading'

  const openSearch = useCallback(() => {
    setIsOpen(true)
    // The index is large, so it is only downloaded once someone searches
    import('@utils/searchIndex')
      .then(module => setSearchDocs(() => module.searchDocs))
      .catch(() => setLoadFailed(true))
  }, [])
  const closeSearch = () => {
    setIsOpen(false)
    setQuery('')
  }

  // Keyboard shortcut (Cmd/Ctrl + K)
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if ((e.metaKey || e.ctrlKey) && e.key === 'k') {
        e.preventDefault()
        openSearch()
      }
      if (e.key === 'Escape' && isOpen) {
        closeSearch()
      }
    }

    document.addEventListener('keydown', handleKeyDown)
    return () => document.removeEventListener('keydown', handleKeyDown)
  }, [isOpen, openSearch])

  return (
    <SearchContext.Provider value={{ query, results, status, isOpen, search: setQuery, openSearch, closeSearch }}>
      {children}
    </SearchContext.Provider>
  )
}

export function useSearch() {
  const context = useContext(SearchContext)
  if (!context) throw new Error('useSearch must be used within SearchProvider')
  return context
}
