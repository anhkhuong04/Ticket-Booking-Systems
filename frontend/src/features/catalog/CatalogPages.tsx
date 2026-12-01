import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { ArrowLeft, ArrowRight, ChevronLeft, ChevronRight, Clock3, MapPin, Pause, Play, Search, SlidersHorizontal, X } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { displayLocale } from '../../i18n'
import { useApiQuery as useCatalogQuery, type ApiQueryState } from '../../shared/api/useApiQuery'
import { ProfileAgeAdvisory } from '../account/ageAdvisory'
import { EditorialPreview } from '../editorial/EditorialPages'
import { MovieShowtimes } from '../showtime/MovieShowtimes'
import { QuickBooking } from '../showtime/QuickBooking'
import { getHomeBanners, type HomeBanner } from './bannerApi'
import { getCinemas, getGenres, getMovie, getMovies, type Cinema, type Genre, type Movie } from './catalogApi'
import './catalog.css'

const loadNowShowing = () => getMovies({ status: 'NOW_SHOWING', size: 4 }).then((page) => page.content)
const loadComingSoon = () => getMovies({ status: 'COMING_SOON', size: 4 }).then((page) => page.content)

function MoviePoster({ movie, priority = false }: { movie: Movie; priority?: boolean }) {
  return movie.posterUrl
    ? <img className="catalog-poster" src={movie.posterUrl} alt={priority ? movie.title : ''} width={400} height={600} loading={priority ? 'eager' : 'lazy'} fetchPriority={priority ? 'high' : undefined} />
    : <span className="catalog-poster catalog-poster-empty" aria-hidden="true">{movie.title}</span>
}

export function FeaturedHero({ movies }: { movies: HomeBanner[] }) {
  const { t } = useTranslation()
  const [activeIndex, setActiveIndex] = useState(0)
  const [paused, setPaused] = useState(false)
  const [hovered, setHovered] = useState(false)
  const [focused, setFocused] = useState(false)
  const [playing, setPlaying] = useState(false)
  const [reduceMotion, setReduceMotion] = useState(() => window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ?? false)
  const banner = movies[activeIndex] ?? movies[0]
  const rotating = movies.length > 1 && !paused && !hovered && !focused && !playing && !reduceMotion

  useEffect(() => {
    const preference = window.matchMedia?.('(prefers-reduced-motion: reduce)')
    const update = (event: MediaQueryListEvent) => setReduceMotion(event.matches)
    preference?.addEventListener?.('change', update)
    return () => preference?.removeEventListener?.('change', update)
  }, [])

  useEffect(() => {
    if (!rotating) return
    const timer = window.setTimeout(() => setActiveIndex((current) => (current + 1) % movies.length), 7000)
    return () => window.clearTimeout(timer)
  }, [activeIndex, movies.length, rotating])

  if (!banner) return null
  const active = movies.indexOf(banner)
  const multiple = movies.length > 1
  const previous = (active - 1 + movies.length) % movies.length
  const next = (active + 1) % movies.length
  const selectSlide = (index: number) => { setPlaying(false); setActiveIndex(index) }
  const trailer = banner.movieId && banner.mediaType === 'VIDEO' && banner.trailerUrl

  return <section className="catalog-feature" aria-label={t('featured')}
    onMouseEnter={() => setHovered(true)} onMouseLeave={() => setHovered(false)}
    onFocusCapture={() => setFocused(true)} onBlurCapture={(event) => {
      if (!event.currentTarget.contains(event.relatedTarget)) setFocused(false)
    }}>
    <div className="catalog-feature-viewport">
      <div className="catalog-feature-stage">
        {multiple && <>
          <img className="catalog-feature-peek catalog-feature-peek-left" src={movies[previous].imageUrl} alt="" aria-hidden="true" loading="lazy" />
          <img className="catalog-feature-peek catalog-feature-peek-right" src={movies[next].imageUrl} alt="" aria-hidden="true" loading="lazy" />
        </>}
        <article className="catalog-feature-slide" key={banner.id} aria-live={rotating ? 'off' : 'polite'}>
          {trailer
            ? <video className="catalog-feature-media" src={trailer} poster={banner.imageUrl} controls playsInline preload="metadata" aria-label={`${t('trailer')} – ${banner.movieTitle}`}
              onPlay={() => setPlaying(true)} onPause={() => setPlaying(false)} onEnded={() => setPlaying(false)} />
            : <img className="catalog-feature-media" src={banner.imageUrl} alt={banner.movieId ? '' : banner.altText?.trim() && /[\p{L}\p{N}]/u.test(banner.altText) ? banner.altText : t('bannerPromotion')} fetchPriority={active === 0 ? 'high' : undefined} />}
          {banner.movieId && <div className="catalog-feature-copy">
            <div className="min-w-0">
              <h2>{banner.movieTitle}</h2>
              {(banner.ageRating || banner.durationMinutes) && <p>{[banner.ageRating, banner.durationMinutes ? t('minutes', { count: banner.durationMinutes }) : null].filter(Boolean).join(' · ')}</p>}
            </div>
            <Link className="primary-button gap-2" to={`/movies/${banner.movieId}`}>{t('bookNow')} <ArrowRight size={18} aria-hidden="true" /></Link>
          </div>}
        </article>
        {multiple && <>
          <button type="button" className="catalog-slide-arrow catalog-slide-previous" aria-label={t('previousSlide')} onClick={() => selectSlide(previous)}><ChevronLeft size={22} aria-hidden="true" /></button>
          <button type="button" className="catalog-slide-arrow catalog-slide-next" aria-label={t('nextSlide')} onClick={() => selectSlide(next)}><ChevronRight size={22} aria-hidden="true" /></button>
        </>}
      </div>
    </div>
    {multiple && <div className="catalog-slide-controls">
      <div className="catalog-slide-dots">
        {movies.map((movie, index) => <button type="button" key={movie.id} className="catalog-slide-dot" aria-label={t('slideOf', { index: index + 1, total: movies.length })} aria-current={index === active ? 'true' : undefined} onClick={() => selectSlide(index)} />)}
      </div>
      {!reduceMotion && <button type="button" className="catalog-slide-toggle" aria-label={t(paused ? 'resumeBanners' : 'pauseBanners')} onClick={() => setPaused(!paused)}>
        {paused ? <Play size={16} aria-hidden="true" /> : <Pause size={16} aria-hidden="true" />}
      </button>}
    </div>}
  </section>
}

function MovieCard({ movie, heading: Heading = 'h3', catalogSearch }: { movie: Movie; heading?: 'h2' | 'h3'; catalogSearch?: string }) {
  const { t } = useTranslation()
  return <article className="min-w-0">
    <Link to={{ pathname: `/movies/${movie.id}`, search: catalogSearch }} className="catalog-film-link">
      <span className="catalog-film-art">
        <MoviePoster movie={movie} />
        {movie.ageRating && <span className="catalog-rating">{movie.ageRating}</span>}
      </span>
      <Heading className="catalog-film-title">{movie.title}</Heading>
      <p className="catalog-film-meta">{[t('minutes', { count: movie.durationMinutes }), ...movie.genres].join(' · ')}</p>
    </Link>
  </article>
}

function MovieGrid({ movies, heading, catalogSearch }: { movies: Movie[]; heading?: 'h2'; catalogSearch?: string }) {
  return <div className="catalog-film-grid">
    {movies.map((movie) => <MovieCard key={movie.id} movie={movie} heading={heading} catalogSearch={catalogSearch} />)}
  </div>
}

function MovieSkeletons({ count = 4 }: { count?: number }) {
  return <div className="catalog-film-grid animate-pulse" aria-hidden="true">
    {Array.from({ length: count }, (_, index) => <div key={index}>
      <div className="catalog-poster bg-slate-200" />
      <div className="mt-4 h-4 w-4/5 rounded bg-slate-200" />
      <div className="mt-3 h-3 w-3/5 rounded bg-slate-200" />
    </div>)}
  </div>
}

function ErrorBlock({ retry }: { retry: () => void }) {
  const { t } = useTranslation()
  return <div role="alert" className="catalog-message">
    <p className="text-text-secondary">{t('loadError')}</p>
    <button className="catalog-text-action" onClick={retry}>{t('retry')}</button>
  </div>
}

export function HomePage() {
  const { t } = useTranslation()
  const [season, setSeason] = useState<'NOW_SHOWING' | 'COMING_SOON'>('NOW_SHOWING')
  const banners = useCatalogQuery(getHomeBanners)
  const nowShowing = useCatalogQuery(loadNowShowing)
  const comingSoon = useCatalogQuery(loadComingSoon)
  const selected = season === 'NOW_SHOWING' ? nowShowing : comingSoon
  const featured = banners.state.kind === 'loaded' && banners.state.data.length > 0

  return <main className="catalog-page">
    <h1 className="sr-only">LAK Cinema</h1>
    <div className="home-spotlight" data-featured={featured || undefined}>
      {banners.state.kind === 'loaded' && featured && <FeaturedHero movies={banners.state.data} />}
      {banners.state.kind === 'loading' && <div className="catalog-feature catalog-feature-skeleton animate-pulse" aria-hidden="true" />}
      {banners.state.kind === 'error' && <div className="catalog-container"><ErrorBlock retry={banners.retry} /></div>}
      <div className="catalog-container home-quick-wrap"><QuickBooking /></div>
    </div>
    <div className="catalog-container">
      <section className="catalog-section" aria-labelledby="home-films-heading">
        <header className="catalog-section-heading home-films-header">
          <h2 id="home-films-heading" className="catalog-section-title">{t('movies')}</h2>
          <div className="catalog-status" role="group" aria-label={t('movies')}>
            <button type="button" aria-pressed={season === 'NOW_SHOWING'} onClick={() => setSeason('NOW_SHOWING')}>{t('nowShowing')}</button>
            <button type="button" aria-pressed={season === 'COMING_SOON'} onClick={() => setSeason('COMING_SOON')}>{t('comingSoon')}</button>
          </div>
          <Link className="catalog-text-action" to={`/movies?status=${season}`}>{t('all')} <ArrowRight size={18} aria-hidden="true" /></Link>
        </header>
        {selected.state.kind === 'loading' ? <MovieSkeletons /> : selected.state.kind === 'error'
          ? <ErrorBlock retry={selected.retry} /> : selected.state.data.length
            ? <MovieGrid movies={selected.state.data} /> : <p className="catalog-message">{t(season === 'NOW_SHOWING' ? 'noNowShowing' : 'noComingSoon')}</p>}
      </section>
      <EditorialPreview />
    </div>
  </main>
}

function MovieFilters({ query, genre, genres, onFilter }: {
  query: string
  genre: string
  genres: Genre[]
  onFilter: (query: string, genre: string) => void
}) {
  const { t } = useTranslation()
  const drawer = useRef<HTMLDialogElement>(null)
  const search = useRef<HTMLInputElement>(null)
  const activeGenre = genres.find((item) => item.slug === genre)?.name ?? genre
  const genreOptions = () => <><option value="">{t('allGenres')}</option>{genres.map((item) => <option key={item.id} value={item.slug}>{item.name}</option>)}</>

  function submit(event: FormEvent<HTMLFormElement>, inDrawer: boolean) {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const isDesktop = window.matchMedia?.('(min-width: 48rem)').matches ?? true
    const selectedGenre = inDrawer || isDesktop ? String(data.get('genre') ?? '') : genre
    onFilter(search.current?.value.trim() ?? '', selectedGenre)
    if (inDrawer) drawer.current?.close()
  }

  return <>
    <form className="catalog-filter" role="search" onSubmit={(event) => submit(event, false)}>
      <label className="catalog-search">
        <span className="sr-only">{t('searchMovie')}</span>
        <Search size={19} aria-hidden="true" />
        <input className="control" name="q" key={query} ref={search} type="search" defaultValue={query} placeholder={t('searchMovie')} />
      </label>
      <select key={genre} name="genre" defaultValue={genre} className="control hidden md:block" aria-label={t('genre')}>{genreOptions()}</select>
      <button type="submit" className="primary-button">
        <Search className="md:hidden" size={19} aria-hidden="true" />
        <span className="sr-only md:not-sr-only">{t('apply')}</span>
      </button>
      <button type="button" className={`secondary-button catalog-filter-toggle ${genre ? 'catalog-filter-active' : ''}`}
        aria-label={genre ? `${t('catalogFilters')} – ${activeGenre}` : t('catalogFilters')} onClick={() => drawer.current?.showModal()}>
        <SlidersHorizontal size={19} aria-hidden="true" />
        {genre && <span className="ml-1 text-xs" aria-hidden="true">1</span>}
      </button>
    </form>
    <dialog ref={drawer} className="catalog-filter-drawer" aria-labelledby="catalog-filter-title">
      <form onSubmit={(event) => submit(event, true)}>
        <header className="catalog-section-heading">
          <h2 id="catalog-filter-title" className="catalog-section-title">{t('catalogFilters')}</h2>
          <button type="button" className="grid size-11 place-items-center rounded-lg" onClick={() => drawer.current?.close()} aria-label={t('closeCatalogFilters')}><X size={22} aria-hidden="true" /></button>
        </header>
        <label className="mt-5 block text-sm font-semibold">
          {t('genre')}
          <select key={genre} name="genre" defaultValue={genre} className="control mt-2">{genreOptions()}</select>
        </label>
        <button type="submit" className="primary-button mt-6 w-full">{t('apply')}</button>
      </form>
    </dialog>
  </>
}

export function MoviesPage() {
  const { t } = useTranslation()
  const [searchParams, setSearchParams] = useSearchParams()
  const status = searchParams.get('status') === 'COMING_SOON' ? 'COMING_SOON' : 'NOW_SHOWING'
  const query = searchParams.get('q') ?? ''
  const genre = searchParams.get('genre') ?? ''
  const page = Math.max(0, Number.parseInt(searchParams.get('page') ?? '0', 10) || 0)
  const loadMovies = useCallback(() => getMovies({ status, q: query || undefined, genre: genre || undefined, page }), [status, query, genre, page])
  const movies = useCatalogQuery(loadMovies)
  const genres = useCatalogQuery(getGenres)
  const options = genres.state.kind === 'loaded' ? genres.state.data : []

  const update = (values: Record<string, string>) => {
    const next = new URLSearchParams(searchParams)
    Object.entries(values).forEach(([key, value]) => value ? next.set(key, value) : next.delete(key))
    setSearchParams(next)
  }

  return <main className="catalog-page catalog-container catalog-index">
    <h1 className="catalog-title">{t('movies')}</h1>
    <div id="bo-loc-phim" className="catalog-index-toolbar scroll-mt-28">
      <div className="catalog-status" aria-label={t('movies')}>
        <button type="button" aria-pressed={status === 'NOW_SHOWING'} onClick={() => update({ status: 'NOW_SHOWING', page: '' })}>
          {t('nowShowing')}
        </button>
        <button type="button" aria-pressed={status === 'COMING_SOON'} onClick={() => update({ status: 'COMING_SOON', page: '' })}>
          {t('comingSoon')}
        </button>
      </div>
      <MovieFilters query={query} genre={genre} genres={options} onFilter={(q, nextGenre) => update({ q, genre: nextGenre, page: '' })} />
    </div>
    <section className="catalog-results" aria-busy={movies.state.kind === 'loading'}>
      {movies.state.kind === 'loading' ? <MovieSkeletons count={8} /> : movies.state.kind === 'error'
        ? <ErrorBlock retry={movies.retry} /> : movies.state.data.content.length ? <>
          <p className="catalog-result-count" role="status">{t('filmCount', { count: movies.state.data.totalElements })}</p>
          <MovieGrid movies={movies.state.data.content} heading="h2" catalogSearch={searchParams.toString()} />
          {movies.state.data.totalPages > 1 && <nav aria-label={t('pages')} className="catalog-pagination">
            <button type="button" disabled={page === 0} onClick={() => update({ page: String(page - 1) })} className="secondary-button">{t('previous')}</button>
            <span className="text-sm text-text-secondary" aria-live="polite">{t('pageOf', { page: page + 1, total: movies.state.data.totalPages })}</span>
            <button type="button" disabled={page + 1 >= movies.state.data.totalPages} onClick={() => update({ page: String(page + 1) })} className="secondary-button">{t('next')}</button>
          </nav>}
        </> : <div className="catalog-message">
          <h2 className="font-semibold">{t('noMovies')}</h2>
          {(query || genre) && <button className="catalog-text-action" onClick={() => setSearchParams({ status })}>{t('clearFilters')}</button>}
        </div>}
    </section>
  </main>
}

export function MovieDetailPage() {
  const { t, i18n } = useTranslation()
  const { movieId = '' } = useParams()
  const [params] = useSearchParams()
  const catalogSearch = new URLSearchParams()
  for (const key of ['status', 'q', 'genre', 'page']) {
    const value = params.get(key)
    if (value) catalogSearch.set(key, value)
  }
  const query = useCallback(() => getMovie(movieId), [movieId])
  const { state, retry } = useCatalogQuery(query)

  if (state.kind === 'loading') return <main className="catalog-page catalog-container catalog-index" aria-busy="true"><div className="h-96 animate-pulse rounded-xl bg-slate-200" /></main>
  if (state.kind === 'error') return <main className="catalog-page catalog-container catalog-index"><ErrorBlock retry={retry} /></main>
  const movie = state.data
  const release = new Intl.DateTimeFormat(displayLocale(i18n.language), { dateStyle: 'medium' }).format(new Date(`${movie.releaseDate}T00:00:00`))

  return <main className="catalog-page">
    <div className="catalog-container">
      <nav aria-label={t('allMovies')} className="catalog-back">
        <Link className="catalog-text-action" to={{ pathname: '/movies', search: catalogSearch.toString() }}><ArrowLeft size={17} aria-hidden="true" />{t('allMovies')}</Link>
      </nav>
      <article className="catalog-movie-hero">
        <MoviePoster movie={movie} priority />
        <div className="catalog-movie-heading">
          <div className="catalog-movie-status">
            <span className="catalog-rating">{movie.ageRating}</span>
            <span>{t(movie.status === 'NOW_SHOWING' ? 'nowShowing' : 'comingSoon')}</span>
          </div>
          <h1 className="catalog-title">{movie.title}</h1>
          <p className="catalog-movie-meta">
            <span><Clock3 size={17} aria-hidden="true" />{t('minutes', { count: movie.durationMinutes })}</span>
            <span>{t('releaseDate', { date: release })}</span>
          </p>
          {movie.genres.length > 0 && <p className="catalog-movie-genres">{movie.genres.join(' · ')}</p>}
        </div>
        <div className="catalog-movie-actions">
          {movie.status === 'NOW_SHOWING' && <a href="#lich-chieu" className="primary-button gap-2">
            {t('chooseMovieShowtime')} <ArrowRight size={18} aria-hidden="true" />
          </a>}
          {movie.trailerUrl && <a className="catalog-trailer" href={movie.trailerUrl} target="_blank" rel="noreferrer"><Play size={17} aria-hidden="true" />{t('trailer')}</a>}
        </div>
      </article>
      <ProfileAgeAdvisory rating={movie.ageRating} />
      <section className="catalog-movie-story">
        <div>
          <h2 className="catalog-section-title">{t('synopsis')}</h2>
          <p>{movie.description || t('synopsisPending')}</p>
        </div>
        {(movie.country || movie.director || movie.castMembers.length > 0) && <dl className="catalog-credits">
          {movie.country && <div><dt>{t('country')}</dt><dd>{movie.country}</dd></div>}
          {movie.director && <div><dt>{t('director')}</dt><dd>{movie.director}</dd></div>}
          {movie.castMembers.length > 0 && <div><dt>{t('cast')}</dt><dd>{movie.castMembers.join(', ')}</dd></div>}
        </dl>}
      </section>
    </div>
    <MovieShowtimes movieId={movie.id} />
  </main>
}

function CinemaList({ state, retry }: {
  state: ApiQueryState<Cinema[]>
  retry: () => void
}) {
  const { t } = useTranslation()
  if (state.kind === 'loading') return <div className="catalog-cinema-grid" aria-hidden="true">
    {[1, 2, 3].map((item) => <div className="h-24 animate-pulse rounded-lg bg-slate-200" key={item} />)}
  </div>
  if (state.kind === 'error') return <ErrorBlock retry={retry} />
  if (!state.data.length) return <p className="catalog-message">{t('noCinemas')}</p>

  return <ul className="catalog-cinema-grid">
    {state.data.map((cinema) => <li key={cinema.id}>
      <MapPin size={21} aria-hidden="true" />
      <h2>{cinema.name}</h2>
      <p>{cinema.address}</p>
    </li>)}
  </ul>
}

export function CinemasPage() {
  const { t } = useTranslation()
  const { state, retry } = useCatalogQuery(getCinemas)

  return <main className="catalog-page catalog-container catalog-index">
    <header className="catalog-directory-heading">
      <h1 className="catalog-title">{t('cinemaDirectory')}</h1>
      {state.kind === 'loaded' && state.data.length > 0 && <p className="catalog-result-count">
        {t('cinemaCount', { count: state.data.length })}
      </p>}
    </header>
    <CinemaList state={state} retry={retry} />
  </main>
}
