import { Film, Search } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router-dom'
import { getMovies, type Movie } from './catalogApi'

type SearchResult = {
  term: string
  attempt: number
  state: { kind: 'loaded'; movies: Movie[] } | { kind: 'error' }
}

export function HeaderMovieSearch() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [open, setOpen] = useState(false)
  const [value, setValue] = useState('')
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState<SearchResult>()
  const root = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const input = useRef<HTMLInputElement>(null)
  const firstLink = useRef<HTMLAnchorElement>(null)
  const focusOnOpen = useRef(false)
  const id = useId()
  const formId = `${id}-form`
  const resultsId = `${id}-results`
  const term = value.trim()
  const showResults = open && term.length >= 2
  const state = result?.term === term && result.attempt === attempt ? result.state : undefined
  const query = term ? `?${new URLSearchParams({ q: term, status: 'ALL' })}` : ''

  useEffect(() => {
    if (!open) return
    if (focusOnOpen.current) {
      input.current?.focus()
      focusOnOpen.current = false
    }
    const dismiss = (event: PointerEvent) => {
      if (event.target instanceof Node && !root.current?.contains(event.target)) setOpen(false)
    }
    document.addEventListener('pointerdown', dismiss)
    return () => document.removeEventListener('pointerdown', dismiss)
  }, [open])

  useEffect(() => {
    if (!showResults) return
    const controller = new AbortController()
    const timer = window.setTimeout(() => {
      void getMovies({ q: term, size: 5 }, controller.signal).then(
        (page) => { if (!controller.signal.aborted) setResult({ term, attempt, state: { kind: 'loaded', movies: page.content } }) },
        () => { if (!controller.signal.aborted) setResult({ term, attempt, state: { kind: 'error' } }) },
      )
    }, 250)
    return () => {
      window.clearTimeout(timer)
      controller.abort()
    }
  }, [showResults, term, attempt])

  return <div className="customer-search" data-open={open || undefined} ref={root}
    onBlur={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false) }}
    onKeyDown={(event) => {
      if (event.key !== 'Escape' || !open) return
      event.preventDefault()
      event.stopPropagation()
      if (trigger.current?.getClientRects().length) trigger.current.focus()
      else input.current?.focus()
      setOpen(false)
    }}>
    <button type="button" ref={trigger} className="customer-search-trigger" aria-label={t('searchLabel')}
      aria-expanded={open} aria-controls={formId} onClick={() => {
        if (!open) focusOnOpen.current = true
        setOpen(!open)
      }}><Search size={21} aria-hidden="true" /></button>
    <form id={formId} className="customer-search-form" role="search" onSubmit={(event) => {
      event.preventDefault()
      setOpen(false)
      setValue('')
      navigate(`/movies${query}`)
    }}>
      <Search className="customer-search-icon" size={18} aria-hidden="true" />
      <input ref={input} name="q" type="search" aria-label={t('searchMovie')} placeholder={t('searchMovie')}
        autoComplete="off" enterKeyHint="search" value={value} aria-controls={showResults ? resultsId : undefined} onFocus={() => setOpen(true)}
        onClick={() => setOpen(true)} onChange={(event) => { setValue(event.currentTarget.value); setOpen(true) }}
        onKeyDown={(event) => {
          if (event.key !== 'ArrowDown' || !firstLink.current) return
          event.preventDefault()
          firstLink.current.focus()
        }} />
      {showResults && <div id={resultsId} className="customer-search-results" role="region" aria-label={t('headerSearchResults')}>
        {!state ? <p className="customer-search-message" role="status">{t('headerSearchLoading')}</p>
          : state.kind === 'error' ? <div className="customer-search-message" role="status">
            <p>{t('moviesError')}</p>
            <button type="button" className="catalog-text-action" onClick={() => { input.current?.focus(); setAttempt((current) => current + 1) }}>{t('retry')}</button>
          </div>
            : state.movies.length === 0 ? <p className="customer-search-message" role="status">{t('noMovies')}</p>
              : <>
                <p className="sr-only" role="status">{t('filmCount', { count: state.movies.length })}</p>
                <ul>
                  {state.movies.map((movie, index) => <li key={movie.id}>
                    <Link ref={index === 0 ? firstLink : undefined} className="customer-search-item" to={`/movies/${movie.id}${query}`}>
                      {movie.posterUrl ? <img src={movie.posterUrl} alt="" width="36" height="48" />
                        : <span className="customer-search-placeholder" aria-hidden="true"><Film size={17} /></span>}
                      <span className="min-w-0">
                        <span className="customer-search-title">{movie.title}</span>
                        <span className="customer-search-meta">{t(movie.status === 'COMING_SOON' ? 'comingSoon' : 'nowShowing')}</span>
                      </span>
                    </Link>
                  </li>)}
                </ul>
                <Link className="customer-search-all" to={`/movies${query}`}>{t('headerSearchAll')}</Link>
              </>}
      </div>}
    </form>
  </div>
}
