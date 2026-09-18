import { useCallback, useEffect, useState, type ReactNode } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { displayLocale } from '../../i18n'
import { getCinemas, getGenres, getMovie, getMovies, type Cinema, type Genre, type Movie, type MovieDetail, type MoviePage } from './catalogApi'
import { QuickBooking } from '../showtime/QuickBooking'
import { getHomeBanners, type HomeBanner } from './bannerApi'
import { ProfileAgeAdvisory } from '../account/ageAdvisory'
import { MovieShowtimes } from '../showtime/MovieShowtimes'

type LoadState<T> = { kind: 'loading' } | { kind: 'loaded'; data: T } | { kind: 'error' }

function MoviePoster({ movie, priority = false }: { movie: Movie; priority?: boolean }) {
  const { t } = useTranslation()
  if (!movie.posterUrl) {
    return <div className="grid aspect-[2/3] place-items-center bg-slate-200 p-4 text-center text-sm font-semibold text-text-secondary">{movie.title}</div>
  }
  return <img className="aspect-[2/3] w-full object-cover" src={movie.posterUrl} alt={`${t('movies')} ${movie.title}`} loading={priority ? 'eager' : 'lazy'} />
}

export function FeaturedHero({ movies }: { movies: HomeBanner[] }) {
  const { t } = useTranslation()
  const [activeIndex, setActiveIndex] = useState(0)
  const [playing, setPlaying] = useState(false)
  useEffect(() => {
    if (movies.length < 2 || playing || window.matchMedia?.('(prefers-reduced-motion: reduce)').matches) return
    const timer = window.setInterval(() => setActiveIndex((index) => (index + 1) % movies.length), 7000)
    return () => window.clearInterval(timer)
  }, [movies.length, playing])
  useEffect(() => { setPlaying(false) }, [activeIndex])
  useEffect(() => {
    document.querySelectorAll<HTMLVideoElement>('[data-home-banner-video]').forEach((video) => {
      if (Number(video.dataset.slideIndex) !== activeIndex) video.pause()
    })
  }, [activeIndex])
  return <section className="relative isolate min-h-[420px] overflow-hidden bg-slate-900 sm:min-h-[520px]" aria-label={t('featured')}>
    <div className="flex min-h-[420px] transition-transform duration-700 ease-out motion-reduce:transition-none sm:min-h-[520px]" style={{ transform: `translateX(-${activeIndex * 100}%)` }} aria-live="polite">
      {movies.map((movie, index) => <article className="relative min-w-full" key={movie.id} aria-hidden={index !== activeIndex} inert={index !== activeIndex}>
        {movie.movieId ? <>
        {movie.mediaType === 'VIDEO' && movie.trailerUrl ? <video data-home-banner-video data-slide-index={index} className="absolute inset-y-0 right-0 h-full w-[62%] object-contain object-right sm:w-[48%] lg:w-[40%]" src={movie.trailerUrl} poster={movie.imageUrl} controls playsInline preload="metadata" aria-label={`${t('trailer')}: ${movie.movieTitle}`} onPlay={() => setPlaying(true)} onPause={() => setPlaying(false)} onEnded={() => setPlaying(false)} /> : <img className="absolute inset-y-0 right-0 h-full w-[62%] object-contain object-right sm:w-[48%] lg:w-[40%]" src={movie.imageUrl} alt="" aria-hidden="true" loading={index === 0 ? 'eager' : 'lazy'} />}
          <div className="relative z-10 mx-auto flex min-h-[420px] max-w-7xl items-end px-4 pb-16 pt-12 sm:min-h-[520px] sm:items-center sm:px-6 sm:pb-24 lg:px-8">
          <div className="max-w-[min(90vw,540px)] drop-shadow-md"><p className="text-sm font-semibold uppercase tracking-[0.14em] text-primary">{t('featured')}</p><h1 className="mt-3 max-w-full overflow-hidden text-ellipsis whitespace-nowrap text-3xl font-bold leading-[1.08] text-white sm:text-5xl">{movie.movieTitle}</h1><p className="mt-4 text-sm font-medium text-white/85 sm:text-base">{movie.ageRating} · {t('minutes', { count: movie.durationMinutes })}</p><Link className="mt-7 inline-flex min-h-11 items-center rounded-lg bg-primary px-5 font-semibold text-white shadow-sm hover:bg-primary-hover" to={`/movies/${movie.movieId}`}>{t('bookNow')}</Link></div>
        </div>
        </> : <img className="absolute inset-0 h-full w-full object-contain" src={movie.imageUrl} alt={movie.altText ?? t('bannerPromotion')} loading={index === 0 ? 'eager' : 'lazy'} />}
      </article>)}
    </div>
    {movies.length > 1 && <><button type="button" className="absolute left-2 top-1/2 z-10 grid size-12 -translate-y-1/2 place-items-center bg-transparent text-white drop-shadow-md transition-colors hover:bg-white/10 focus-visible:outline-2 focus-visible:outline-white sm:left-5" aria-label={t('previousSlide')} onClick={() => setActiveIndex((index) => (index - 1 + movies.length) % movies.length)}><ChevronLeft size={30} strokeWidth={1.75} aria-hidden="true" /></button><button type="button" className="absolute right-2 top-1/2 z-10 grid size-12 -translate-y-1/2 place-items-center bg-transparent text-white drop-shadow-md transition-colors hover:bg-white/10 focus-visible:outline-2 focus-visible:outline-white sm:right-5" aria-label={t('nextSlide')} onClick={() => setActiveIndex((index) => (index + 1) % movies.length)}><ChevronRight size={30} strokeWidth={1.75} aria-hidden="true" /></button><div className="absolute inset-x-0 bottom-4 z-10 flex items-center justify-center gap-2">{movies.map((movie, index) => <button type="button" key={movie.id} className={`size-3 rounded-full border border-white ${index === activeIndex ? 'bg-primary' : 'bg-white/70'}`} aria-label={t('slideOf', { index: index + 1, total: movies.length })} aria-current={index === activeIndex ? 'true' : undefined} onClick={() => setActiveIndex(index)} />)}</div></>}
  </section>
}

function MovieCard({ movie }: { movie: Movie }) {
  const { t } = useTranslation()
  return <article className="overflow-hidden rounded-xl border border-border bg-surface transition-shadow hover:shadow-md">
    <Link to={`/movies/${movie.id}`} className="block focus-visible:outline-none">
      <MoviePoster movie={movie} />
      <div className="p-4">
        <div className="flex items-center justify-between gap-2"><span className="rounded-full bg-primary-soft px-2 py-1 text-xs font-semibold text-primary">{movie.ageRating}</span><span className="text-xs text-text-muted">{t('minutes', { count: movie.durationMinutes })}</span></div>
        <h3 className="mt-3 line-clamp-2 text-base font-semibold text-text-primary">{movie.title}</h3>
        <p className="mt-2 line-clamp-1 text-sm text-text-secondary">{movie.genres.join(' · ') || t('genresPending')}</p>
      </div>
    </Link>
  </article>
}

function MovieSkeletons({ count = 4 }: { count?: number }) {
  return <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">{Array.from({ length: count }, (_, index) => <div key={index} className="animate-pulse overflow-hidden rounded-xl border border-border bg-surface"><div className="aspect-[2/3] bg-slate-200" /><div className="space-y-3 p-4"><div className="h-4 w-2/5 rounded bg-slate-200" /><div className="h-5 rounded bg-slate-200" /><div className="h-4 w-3/4 rounded bg-slate-200" /></div></div>)}</div>
}

function ErrorBlock({ retry }: { retry: () => void }) {
  const { t } = useTranslation()
  return <div role="alert" className="rounded-xl border border-red-200 bg-red-50 p-5 text-center text-sm text-red-700">{t('loadError')} <button className="font-semibold underline" onClick={retry}>{t('retry')}</button></div>
}

function Section({ title, to, children }: { title: string; to: string; children: ReactNode }) {
  const { t } = useTranslation()
  return <section className="mt-12"><div className="mb-5 flex items-center justify-between gap-4"><h2 className="text-2xl font-semibold text-text-primary">{title}</h2><Link className="text-sm font-semibold text-primary hover:underline" to={to}>{t('all')}</Link></div>{children}</section>
}

export function HomePage() {
  const { t } = useTranslation()
  const [banners, setBanners] = useState<LoadState<HomeBanner[]>>({ kind: 'loading' })
  const [nowShowing, setNowShowing] = useState<LoadState<Movie[]>>({ kind: 'loading' })
  const [comingSoon, setComingSoon] = useState<LoadState<Movie[]>>({ kind: 'loading' })
  const [cinemas, setCinemas] = useState<LoadState<Cinema[]>>({ kind: 'loading' })
  const load = useCallback(() => {
    setNowShowing({ kind: 'loading' }); setComingSoon({ kind: 'loading' }); setCinemas({ kind: 'loading' }); setBanners({ kind: 'loading' })
    void getHomeBanners().then((data) => setBanners({ kind: 'loaded', data }), () => setBanners({ kind: 'error' }))
    void getMovies({ status: 'NOW_SHOWING', size: 4 }).then((page) => setNowShowing({ kind: 'loaded', data: page.content }), () => setNowShowing({ kind: 'error' }))
    void getMovies({ status: 'COMING_SOON', size: 4 }).then((page) => setComingSoon({ kind: 'loaded', data: page.content }), () => setComingSoon({ kind: 'error' }))
    void getCinemas().then((value) => setCinemas({ kind: 'loaded', data: value }), () => setCinemas({ kind: 'error' }))
  }, [])
  useEffect(load, [load])
  const featured = banners.kind === 'loaded' && banners.data.length > 0
  return <main className="bg-background pb-16">
    {featured && <FeaturedHero movies={banners.data} />}
    {banners.kind === 'loading' && <div className="h-[420px] animate-pulse bg-slate-200 sm:h-[520px]" />}
    {banners.kind === 'error' && <div className="mx-auto max-w-7xl px-4 pt-6 sm:px-6 lg:px-8"><ErrorBlock retry={load} /></div>}
    <QuickBooking overlapHero={Boolean(featured)} /><div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8">
    <Section title={t('nowShowing')} to="/movies?status=NOW_SHOWING">{nowShowing.kind === 'loading' ? <MovieSkeletons /> : nowShowing.kind === 'error' ? <ErrorBlock retry={load} /> : nowShowing.data.length ? <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">{nowShowing.data.map((movie) => <MovieCard key={movie.id} movie={movie} />)}</div> : <p className="rounded-xl border border-border bg-surface p-5 text-text-secondary">{t('noNowShowing')}</p>}</Section>
    <Section title={t('comingSoon')} to="/movies?status=COMING_SOON">{comingSoon.kind === 'loading' ? <MovieSkeletons /> : comingSoon.kind === 'error' ? <ErrorBlock retry={load} /> : comingSoon.data.length ? <div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">{comingSoon.data.map((movie) => <MovieCard key={movie.id} movie={movie} />)}</div> : <p className="rounded-xl border border-border bg-surface p-5 text-text-secondary">{t('noComingSoon')}</p>}</Section>
    <Section title={t('lakCinemas')} to="/cinemas">{cinemas.kind === 'loading' ? <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{[1, 2, 3].map((item) => <div className="h-36 animate-pulse rounded-xl bg-slate-200" key={item} />)}</div> : cinemas.kind === 'error' ? <ErrorBlock retry={load} /> : cinemas.data.length ? <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{cinemas.data.slice(0, 3).map((cinema) => <CinemaCard key={cinema.id} cinema={cinema} />)}</div> : <p className="rounded-xl border border-border bg-surface p-5 text-text-secondary">{t('noCinemas')}</p>}</Section>
  </div></main>
}

export function MoviesPage() {
  const { t } = useTranslation()
  const [searchParams, setSearchParams] = useSearchParams()
  const [movies, setMovies] = useState<LoadState<MoviePage>>({ kind: 'loading' })
  const [genres, setGenres] = useState<Genre[]>([])
  const status = searchParams.get('status') === 'COMING_SOON' ? 'COMING_SOON' : 'NOW_SHOWING'
  const query = searchParams.get('q') ?? ''
  const genre = searchParams.get('genre') ?? ''
  const page = Math.max(0, Number.parseInt(searchParams.get('page') ?? '0', 10) || 0)
  const load = useCallback(() => { let active = true; setMovies({ kind: 'loading' }); void getMovies({ status, q: query || undefined, genre: genre || undefined, page }).then((data) => { if (active) setMovies({ kind: 'loaded', data }) }, () => { if (active) setMovies({ kind: 'error' }) }); return () => { active = false } }, [status, query, genre, page])
  useEffect(load, [load]); useEffect(() => { void getGenres().then(setGenres, () => setGenres([])) }, [])
  const update = (values: Record<string, string>) => { const next = new URLSearchParams(searchParams); Object.entries(values).forEach(([key, value]) => value ? next.set(key, value) : next.delete(key)); setSearchParams(next) }
  return <main className="min-h-screen bg-background py-8 sm:py-12"><div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8"><h1 className="text-3xl font-bold text-text-primary">{t('movies')}</h1><div className="mt-6 flex gap-2 border-b border-border"><button onClick={() => update({ status: 'NOW_SHOWING', page: '' })} className={`min-h-11 border-b-2 px-4 text-sm font-semibold ${status === 'NOW_SHOWING' ? 'border-primary text-primary' : 'border-transparent text-text-secondary'}`}>{t('nowShowing')}</button><button onClick={() => update({ status: 'COMING_SOON', page: '' })} className={`min-h-11 border-b-2 px-4 text-sm font-semibold ${status === 'COMING_SOON' ? 'border-primary text-primary' : 'border-transparent text-text-secondary'}`}>{t('comingSoon')}</button></div><form key={`${query}-${genre}`} className="mt-6 grid gap-3 sm:grid-cols-[1fr_220px_auto]" onSubmit={(event) => { event.preventDefault(); const data = new FormData(event.currentTarget); update({ q: String(data.get('q') ?? '').trim(), genre: String(data.get('genre') ?? ''), page: '' }) }}><input name="q" defaultValue={query} className="min-h-11 rounded-lg border border-border bg-surface px-3" placeholder={t('searchMovie')} aria-label={t('searchMovie')} /><select name="genre" defaultValue={genre} className="min-h-11 rounded-lg border border-border bg-surface px-3" aria-label={t('genre')}><option value="">{t('allGenres')}</option>{genres.map((item) => <option key={item.id} value={item.slug}>{item.name}</option>)}</select><button className="min-h-11 rounded-lg bg-primary px-5 font-semibold text-white hover:bg-primary-hover">{t('apply')}</button></form><section className="mt-8" aria-live="polite" aria-busy={movies.kind === 'loading'}>{movies.kind === 'loading' ? <MovieSkeletons count={8} /> : movies.kind === 'error' ? <ErrorBlock retry={() => { load() }} /> : movies.data.content.length ? <><div className="grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-4">{movies.data.content.map((movie) => <MovieCard key={movie.id} movie={movie} />)}</div>{movies.data.totalPages > 1 && <nav aria-label={t('pages')} className="mt-8 flex items-center justify-center gap-3"><button type="button" disabled={page === 0} onClick={() => update({ page: String(page - 1) })} className="min-h-11 rounded-lg border border-border px-4 disabled:opacity-50">{t('previous')}</button><span className="text-sm" aria-live="polite">{t('pageOf', { page: page + 1, total: movies.data.totalPages })}</span><button type="button" disabled={page + 1 >= movies.data.totalPages} onClick={() => update({ page: String(page + 1) })} className="min-h-11 rounded-lg border border-border px-4 disabled:opacity-50">{t('next')}</button></nav>}</> : <div className="rounded-xl border border-border bg-surface p-8 text-center"><h2 className="font-semibold">{t('noMovies')}</h2><button className="mt-3 text-sm font-semibold text-primary underline" onClick={() => setSearchParams({ status })}>{t('clearFilters')}</button></div>}</section></div></main>
}

export function MovieDetailPage() {
  const { t, i18n } = useTranslation()
  const { movieId = '' } = useParams(); const [state, setState] = useState<LoadState<MovieDetail>>({ kind: 'loading' })
  const load = useCallback(() => { setState({ kind: 'loading' }); void getMovie(movieId).then((data) => setState({ kind: 'loaded', data }), () => setState({ kind: 'error' })) }, [movieId]); useEffect(load, [load])
  if (state.kind === 'loading') return <main className="min-h-screen bg-background py-8 sm:py-12"><div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8"><div className="h-96 animate-pulse rounded-2xl bg-slate-200" /></div></main>
  if (state.kind === 'error') return <main className="min-h-screen bg-background p-6"><div className="mx-auto max-w-md"><ErrorBlock retry={load} /></div></main>
  const movie = state.data
  return <main className="min-h-screen bg-background py-8 sm:py-12">
    <article className="mx-auto grid max-w-7xl gap-8 px-4 sm:grid-cols-[280px_1fr] sm:px-6 lg:px-8">
      <div className="overflow-hidden rounded-xl border border-border bg-surface"><MoviePoster movie={movie} priority /></div>
      <div>
        <Link to="/movies" className="text-sm font-semibold text-primary hover:underline">← {t('allMovies')}</Link>
        <div className="mt-4 flex flex-wrap gap-2"><span className="rounded-full bg-primary-soft px-3 py-1 text-sm font-semibold text-primary">{movie.ageRating}</span><span className="rounded-full bg-slate-100 px-3 py-1 text-sm text-text-secondary">{t(movie.status === 'NOW_SHOWING' ? 'nowShowing' : 'comingSoon')}</span></div>
        <h1 className="mt-4 text-3xl font-bold text-text-primary sm:text-4xl">{movie.title}</h1>
        <p className="mt-3 text-text-secondary">{movie.genres.join(' · ') || t('genresPending')} · {t('minutes', { count: movie.durationMinutes })} · {t('releaseDate', { date: new Intl.DateTimeFormat(displayLocale(i18n.language), { dateStyle: 'medium' }).format(new Date(`${movie.releaseDate}T00:00:00`)) })}</p>
        <div className="mt-5"><ProfileAgeAdvisory rating={movie.ageRating} /></div>
        {(movie.country || movie.director || movie.castMembers.length > 0) && <dl className="mt-6 grid gap-2 text-sm sm:grid-cols-[110px_1fr]">
          {movie.country && <><dt className="font-semibold">{t('country')}</dt><dd>{movie.country}</dd></>}
          {movie.director && <><dt className="font-semibold">{t('director')}</dt><dd>{movie.director}</dd></>}
          {movie.castMembers.length > 0 && <><dt className="font-semibold">{t('cast')}</dt><dd>{movie.castMembers.join(', ')}</dd></>}
        </dl>}
        <h2 className="mt-7 text-xl font-semibold">{t('synopsis')}</h2>
        <p className="mt-2 whitespace-pre-line leading-7 text-text-secondary">{movie.description || t('synopsisPending')}</p>
        {movie.trailerUrl && <div className="mt-8 flex flex-wrap gap-3"><a className="inline-flex min-h-11 items-center rounded-lg border border-primary px-5 font-semibold text-primary hover:bg-primary-soft" href={movie.trailerUrl} target="_blank" rel="noreferrer">{t('trailer')}</a></div>}
      </div>
    </article>
    <MovieShowtimes movieId={movie.id} />
  </main>
}

function CinemaCard({ cinema }: { cinema: Cinema }) { return <article className="rounded-xl border border-border bg-surface p-5"><p className="text-xs font-semibold uppercase tracking-wide text-primary">{cinema.city}</p><h3 className="mt-2 text-lg font-semibold text-text-primary">{cinema.name}</h3><p className="mt-2 text-sm leading-6 text-text-secondary">{cinema.address}</p><p className="mt-3 text-xs text-text-muted">{cinema.timezone}</p></article> }

export function CinemasPage() { const { t } = useTranslation(); const [state, setState] = useState<LoadState<Cinema[]>>({ kind: 'loading' }); const load = useCallback(() => { setState({ kind: 'loading' }); void getCinemas().then((data) => setState({ kind: 'loaded', data }), () => setState({ kind: 'error' })) }, []); useEffect(load, [load]); return <main className="min-h-screen bg-background py-8 sm:py-12"><div className="mx-auto max-w-7xl px-4 sm:px-6 lg:px-8"><h1 className="text-3xl font-bold text-text-primary">{t('lakCinemas')}</h1><p className="mt-2 text-text-secondary">{t('chooseCinemaHint')}</p><section className="mt-8">{state.kind === 'loading' ? <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{[1, 2, 3].map((item) => <div className="h-36 animate-pulse rounded-xl bg-slate-200" key={item} />)}</div> : state.kind === 'error' ? <ErrorBlock retry={load} /> : state.data.length ? <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{state.data.map((cinema) => <CinemaCard cinema={cinema} key={cinema.id} />)}</div> : <p className="rounded-xl border border-border bg-surface p-6 text-text-secondary">{t('noCinemas')}</p>}</section></div></main> }
