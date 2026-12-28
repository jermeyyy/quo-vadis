import { useEffect } from 'react'
import { useLocation, useNavigationType } from 'react-router-dom'

/**
 * Scrolls to the top of the page, or to the section named in the URL hash, when a link opens a page.
 * Back, forward and reload (`POP`) are left to the browser, which restores the previous position.
 *
 * Call it from a parent of `TableOfContents`: that component assigns missing heading ids in an effect,
 * and child effects run first, so hash targets exist by the time this one runs.
 */
export function useScrollOnNavigation() {
  const { key, hash } = useLocation()
  const navigationType = useNavigationType()

  useEffect(() => {
    if (navigationType === 'POP') return

    const target = hash ? document.getElementById(decodeURIComponent(hash.slice(1))) : null
    // 'instant' overrides the global `scroll-behavior: smooth`
    if (target) {
      target.scrollIntoView({ behavior: 'instant', block: 'start' })
    } else {
      window.scrollTo({ top: 0, behavior: 'instant' })
    }
  }, [key, hash, navigationType])
}
