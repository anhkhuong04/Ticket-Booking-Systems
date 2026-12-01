import { ArrowRight, CalendarDays, Clapperboard, Clock3, MapPin } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { displayLocale } from '../../i18n'
import { getMovies, type Movie } from '../catalog/catalogApi'
import { getOpenShowtimes, getShowtimeAvailability, type Showtime, type ShowtimeAvailability } from './showtimeApi'

type LoadState<T> = { kind: 'idle' } | { kind: 'loading' } | { kind: 'loaded'; data: T } | { kind: 'error' }

const vietnamZone = 'Asia/Ho_Chi_Minh'
export function QuickBooking() {
  const { t, i18n } = useTranslation()
  const navigate = useNavigate()
  const dateFormatter = useMemo(() => new Intl.DateTimeFormat(displayLocale(i18n.language), { weekday: 'short', day: '2-digit', month: '2-digit', timeZone: vietnamZone }), [i18n.language])
  const timeFormatter = useMemo(() => new Intl.DateTimeFormat(displayLocale(i18n.language), { hour: '2-digit', minute: '2-digit', hour12: false, timeZone: vietnamZone }), [i18n.language])
  const formatDate = (value: string) => dateFormatter.format(new Date(`${value}T12:00:00+07:00`))
  const formatShowtime = (showtime: Showtime) => `${timeFormatter.format(new Date(showtime.startAt))} · ${showtime.screenFormat}`
  const [movies, setMovies] = useState<LoadState<Movie[]>>({ kind: 'loading' })
  const [movieRetry, setMovieRetry] = useState(0)
  const [availabilityRetry, setAvailabilityRetry] = useState(0)
  const [showtimeRetry, setShowtimeRetry] = useState(0)
  const [movieId, setMovieId] = useState('')
  const [cinemaId, setCinemaId] = useState('')
  const [date, setDate] = useState('')
  const [showtimeId, setShowtimeId] = useState('')
  const [availability, setAvailability] = useState<LoadState<ShowtimeAvailability>>({ kind: 'idle' })
  const [showtimes, setShowtimes] = useState<LoadState<Showtime[]>>({ kind: 'idle' })

  useEffect(() => {
    let active = true
    void getMovies({ status: 'NOW_SHOWING', size: 100 }).then(
      (page) => { if (active) setMovies({ kind: 'loaded', data: page.content }) },
      () => { if (active) setMovies({ kind: 'error' }) },
    )
    return () => { active = false }
  }, [movieRetry])

  useEffect(() => {
    if (!movieId) return
    let active = true
    void getShowtimeAvailability(movieId).then(
      (data) => { if (active) setAvailability({ kind: 'loaded', data }) },
      () => { if (active) setAvailability({ kind: 'error' }) },
    )
    return () => { active = false }
  }, [availabilityRetry, movieId])

  useEffect(() => {
    if (!movieId || !cinemaId || !date) return
    let active = true
    void getOpenShowtimes(movieId, date, cinemaId).then(
      (data) => { if (active) setShowtimes({ kind: 'loaded', data }) },
      () => { if (active) setShowtimes({ kind: 'error' }) },
    )
    return () => { active = false }
  }, [cinemaId, date, movieId, showtimeRetry])

  const cinemas = availability.kind === 'loaded' ? availability.data.cinemas : []
  const selectedCinema = cinemas.find((cinema) => cinema.cinemaId === cinemaId)
  const dates = selectedCinema?.dates ?? []
  const availableShowtimes = showtimes.kind === 'loaded' ? showtimes.data : []
  const statusMessage = useMemo(() => {
    if (movies.kind === 'error') return t('moviesError')
    if (availability.kind === 'error') return t('availabilityError')
    if (availability.kind === 'loaded' && movieId && cinemas.length === 0) return t('noOpenSessions')
    if (showtimes.kind === 'error') return t('showtimesError')
    if (showtimes.kind === 'loaded' && date && availableShowtimes.length === 0) return t('noSessionsDate')
    return ''
  }, [availability.kind, availableShowtimes.length, cinemas.length, date, movieId, movies.kind, showtimes.kind, t])

  const changeMovie = (value: string) => {
    setMovieId(value)
    setAvailability(value ? { kind: 'loading' } : { kind: 'idle' })
    setCinemaId('')
    setDate('')
    setShowtimeId('')
    setShowtimes({ kind: 'idle' })
  }

  const changeCinema = (value: string) => {
    setCinemaId(value)
    setDate('')
    setShowtimeId('')
    setShowtimes({ kind: 'idle' })
  }

  const changeDate = (value: string) => {
    setDate(value)
    setShowtimeId('')
    setShowtimes(value ? { kind: 'loading' } : { kind: 'idle' })
  }

  return <section id="dat-ve-nhanh" className="catalog-quick scroll-mt-28" aria-labelledby="quick-booking-title">
    <h2 id="quick-booking-title" className="sr-only">{t('quickBooking')}</h2>
    <form className="catalog-quick-form" onSubmit={(event) => { event.preventDefault(); if (showtimeId) navigate(`/showtimes/${showtimeId}/seats`) }}>
      <label>
        <Clapperboard size={17} aria-hidden="true" />
        <select aria-label={t('chooseMovie')} className="control" value={movieId} disabled={movies.kind !== 'loaded'} onChange={(event) => changeMovie(event.target.value)}>
          <option value="">{t('chooseMovie')}</option>
          {movies.kind === 'loaded' && movies.data.map((movie) => <option key={movie.id} value={movie.id}>{movie.title}</option>)}
        </select>
      </label>
      <label>
        <MapPin size={17} aria-hidden="true" />
        <select aria-label={t('chooseCinema')} className="control" value={cinemaId} disabled={!movieId || availability.kind !== 'loaded' || !cinemas.length} onChange={(event) => changeCinema(event.target.value)}>
          <option value="">{availability.kind === 'loading' ? t('loadingCinemas') : t('chooseCinema')}</option>
          {cinemas.map((cinema) => <option key={cinema.cinemaId} value={cinema.cinemaId}>{cinema.cinemaName}</option>)}
        </select>
      </label>
      <label>
        <CalendarDays size={17} aria-hidden="true" />
        <select aria-label={t('chooseDate')} className="control" value={date} disabled={!cinemaId || !dates.length} onChange={(event) => changeDate(event.target.value)}>
          <option value="">{t('chooseDate')}</option>
          {dates.map((value) => <option key={value} value={value}>{formatDate(value)}</option>)}
        </select>
      </label>
      <label>
        <Clock3 size={17} aria-hidden="true" />
        <select aria-label={t('chooseSession')} className="control" value={showtimeId} disabled={!date || showtimes.kind !== 'loaded' || !availableShowtimes.length} onChange={(event) => setShowtimeId(event.target.value)}>
          <option value="">{showtimes.kind === 'loading' ? t('loadingSessions') : t('quickTimePlaceholder')}</option>
          {availableShowtimes.map((showtime) => <option key={showtime.id} value={showtime.id}>{formatShowtime(showtime)}</option>)}
        </select>
      </label>
      <button type="submit" disabled={!showtimeId} className="primary-button gap-2 whitespace-nowrap">
        {t('quickBuy')} <ArrowRight size={18} aria-hidden="true" />
      </button>
    </form>
    <div className="catalog-quick-status" aria-live="polite" aria-atomic="true">
      {statusMessage && <p>{statusMessage}</p>}
      {movies.kind === 'error' && <button type="button" className="catalog-text-action" onClick={() => { setMovies({ kind: 'loading' }); setMovieRetry((value) => value + 1) }}>{t('retry')}</button>}
      {availability.kind === 'error' && <button type="button" className="catalog-text-action" onClick={() => { setAvailability({ kind: 'loading' }); setAvailabilityRetry((value) => value + 1) }}>{t('retry')}</button>}
      {showtimes.kind === 'error' && <button type="button" className="catalog-text-action" onClick={() => { setShowtimes({ kind: 'loading' }); setShowtimeRetry((value) => value + 1) }}>{t('retry')}</button>}
    </div>
  </section>
}
