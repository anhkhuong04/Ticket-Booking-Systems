import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { isAxiosError } from 'axios'
import { useSearchParams } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { CsvExportButton } from './CsvExportButton'
import { AdminDialog } from './AdminDialog'
import { getAdminCinemas, type CinemaAdmin } from './adminApi'
import { exportReportCsv, getReportBreakdown, getReportMovies, getVoucherReport, type BreakdownReport, type BreakdownRow, type ReportMoviePage, type ReportSearch, type VoucherReport } from './reportingApi'
import { ReportBreakdownTable, VoucherReportTable, ReportPageChart } from './ReportBreakdownTable'
import { isMoney, revenueMetrics, voucherMetrics } from './reportingCopy'
import { voucherButton, voucherControl } from './voucherUi'

type Mode = 'BREAKDOWN' | 'VOUCHERS'
type Result = { kind: 'BREAKDOWN'; data: BreakdownReport } | { kind: 'VOUCHERS'; data: VoucherReport }
type Movie = ReportMoviePage['content'][number]
function pageNumber(value: string | null) { const number = Number(value ?? 0); return Number.isSafeInteger(number) && number >= 0 && number <= 2147483647 ? number : 0 }
function group(value: string | null) { return value && ['DAY', 'MOVIE', 'CINEMA', 'SHOWTIME'].includes(value) ? value : 'DAY' }
function Filters({ params, today, mode, cinemas, movies, loadingMovies, moreMovies, onMore, onCinema, apply }: { params: URLSearchParams; today: string; mode: Mode; cinemas: CinemaAdmin[]; movies: Movie[]; loadingMovies: boolean; moreMovies: boolean; onMore: () => void; onCinema: (id: string) => void; apply: (params: URLSearchParams) => void }) {
  const { t } = useTranslation()
  const [cinema, setCinema] = useState(params.get('cinemaId') ?? ''), [movie, setMovie] = useState(params.get('movieId') ?? '')
  const [invalid, setInvalid] = useState(false)
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const data = new FormData(event.currentTarget), from = String(data.get('from') ?? ''), to = String(data.get('to') ?? '')
    const start = Date.parse(`${from}T00:00:00Z`), end = Date.parse(`${to}T00:00:00Z`)
    if (!Number.isFinite(start) || !Number.isFinite(end) || end < start || end - start > 365 * 86400000) { setInvalid(true); return }
    const next = new URLSearchParams(params); next.delete('page'); next.set('from', from); next.set('to', to)
    for (const field of ['cinemaId', 'movieId', 'groupBy', 'sort']) { const value = String(data.get(field) ?? ''); if (value) next.set(field, value); else if (field !== 'groupBy') next.delete(field) }
    setInvalid(false); apply(next)
  }
  return <form onSubmit={submit} className="grid gap-3 sm:grid-cols-2 xl:grid-cols-6">
    {(['from', 'to'] as const).map(field => <label key={field} className="grid gap-1 text-sm">{t(field === 'from' ? 'reportFrom' : 'reportTo')}<input type="date" name={field} required defaultValue={params.get(field) ?? today} className={voucherControl} /></label>)}
    <label className="grid gap-1 text-sm">{t('reportCinema')}<select name="cinemaId" value={cinema} onChange={event => { setCinema(event.target.value); setMovie(''); onCinema(event.target.value) }} className={voucherControl}><option value="">{t('reportAllCinemas')}</option>{cinemas.map(row => <option key={row.id} value={row.id}>{row.name}</option>)}</select></label>
    <label className="grid gap-1 text-sm">{t('reportMovie')}<select name="movieId" value={movie} onChange={event => setMovie(event.target.value)} className={voucherControl} disabled={loadingMovies}><option value="">{t('reportAllMovies')}</option>{movie && !movies.some(row => row.id === movie) && <option value={movie}>{t('reportSelectedMovie')}</option>}{movies.map(row => <option key={row.id} value={row.id}>{row.title}</option>)}</select></label>
    {mode === 'BREAKDOWN' && <label className="grid gap-1 text-sm">{t('reportGroup')}<select name="groupBy" defaultValue={group(params.get('groupBy'))} className={voucherControl}>{['DAY', 'MOVIE', 'CINEMA', 'SHOWTIME'].map(value => <option key={value} value={value}>{t(`report${value}`)}</option>)}</select></label>}
    <input type="hidden" name="sort" value={params.get('sort') ?? 'key,asc'} />
    <button className={`${voucherButton} self-end`} disabled={loadingMovies}>{t('reportApply')}</button>
    {moreMovies && <button type="button" className={voucherButton} disabled={loadingMovies} onClick={onMore}>{t('reportMoreMovies')}</button>}
    {invalid && <p role="alert" className="text-sm text-primary sm:col-span-2">{t('reportDateError')}</p>}
  </form>
}
function Totals({ result }: { result: Result }) {
  const { t, i18n } = useTranslation(), locale = i18n.language === 'en' ? 'en-GB' : 'vi-VN'
  const money = new Intl.NumberFormat(locale, { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }), number = new Intl.NumberFormat(locale)
  const entries = result.kind === 'BREAKDOWN' ? (Object.keys(revenueMetrics) as (keyof typeof revenueMetrics)[]).map(field => ({ field, label: revenueMetrics[field], value: result.data.totals[field] })) : (Object.keys(voucherMetrics) as (keyof typeof voucherMetrics)[]).map(field => ({ field, label: voucherMetrics[field], value: result.data.totals[field] }))
  return <section role="region" aria-label={t('reportPeriodTotals')} className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">{entries.map(({ field, label, value }) => <article key={field} className="rounded-xl border border-border bg-surface p-4"><h3 className="text-sm text-text-secondary">{t(label)}</h3><p className="mt-2 text-xl font-bold tabular-nums">{value == null ? '—' : field === 'occupancyPercent' ? `${value}%` : isMoney(field) ? money.format(value) : number.format(value)}</p></article>)}</section>
}
export function AdminReportsPage() {
  const { t, i18n } = useTranslation(), [params, setParams] = useSearchParams(), query = params.toString()
  const today = new Date().toLocaleDateString('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' })
  const mode: Mode = params.get('report') === 'VOUCHERS' ? 'VOUCHERS' : 'BREAKDOWN'
  const [loaded, setLoaded] = useState<{ key: string; query: string; result?: Result; failed?: boolean } | null>(null), [retry, setRetry] = useState(0)
  const [cinemas, setCinemas] = useState<CinemaAdmin[]>([]), [cinemasError, setCinemasError] = useState(false), [optionsRetry, setOptionsRetry] = useState(0)
  const [draftCinema, setDraftCinema] = useState<{ query: string; id: string } | null>(null)
  const movieScope = draftCinema?.query === query ? draftCinema.id : params.get('cinemaId') ?? ''
  const [movieOptions, setMovieOptions] = useState<{ scope: string; rows: Movie[]; page: number; totalPages: number; failed?: boolean } | null>(null)
  const [moviesBusy, setMoviesBusy] = useState(false), movieRequest = useRef(0)
  const cancelMovieRequests = useCallback(() => { movieRequest.current++ }, [])
  const [filterOpen, setFilterOpen] = useState(false)
  const key = `${query}|${retry}`, loading = loaded?.key !== key, result = loaded?.query === query ? loaded?.result : undefined
  const loadError = !loading && loaded?.failed
  const options = movieOptions?.scope === movieScope ? movieOptions : null
  useEffect(() => {
    let active = true; const url = new URLSearchParams(query)
    const criteria: ReportSearch = { from: url.get('from') ?? today, to: url.get('to') ?? today, cinemaId: url.get('cinemaId') || undefined, movieId: url.get('movieId') || undefined, voucherId: url.get('voucherId') || undefined, page: pageNumber(url.get('page')), size: 20, sort: url.get('sort') ?? 'key,asc' }
    void (async () => {
      try {
        const result: Result = mode === 'VOUCHERS' ? { kind: 'VOUCHERS', data: await getVoucherReport(criteria) } : { kind: 'BREAKDOWN', data: await getReportBreakdown({ ...criteria, groupBy: group(url.get('groupBy')) }) }
        if (active) setLoaded({ key, query, result })
      } catch (failure) {
        const denied = isAxiosError(failure) && [401, 403].includes(failure.response?.status ?? 0)
        if (active) setLoaded(previous => ({ key, query, failed: true, result: !denied && previous?.query === query ? previous.result : undefined }))
      }
    })()
    return () => { active = false }
  }, [query, key, mode, today])
  useEffect(() => { let active = true; void getAdminCinemas().then(rows => { if (active) { setCinemas(rows); setCinemasError(false) } }).catch(() => { if (active) setCinemasError(true) }); return () => { active = false } }, [optionsRetry])
  useEffect(() => {
    const request = ++movieRequest.current
    void getReportMovies({ cinemaId: movieScope || undefined, page: 0, size: 100 }).then(data => { if (request === movieRequest.current) { setMovieOptions({ scope: movieScope, rows: data.content, page: data.page, totalPages: data.totalPages }); setMoviesBusy(false) } }).catch(() => { if (request === movieRequest.current) { setMovieOptions({ scope: movieScope, rows: [], page: 0, totalPages: 0, failed: true }); setMoviesBusy(false) } })
    return cancelMovieRequests
  }, [movieScope, optionsRetry, cancelMovieRequests])
  const more = async () => {
    if (!options || moviesBusy || options.page + 1 >= options.totalPages) return
    const request = ++movieRequest.current; setMoviesBusy(true)
    try { const data = await getReportMovies({ cinemaId: movieScope || undefined, page: options.page + 1, size: 100 }); if (request === movieRequest.current) setMovieOptions({ scope: movieScope, rows: [...new Map([...options.rows, ...data.content].map(row => [row.id, row])).values()], page: data.page, totalPages: data.totalPages }) }
    catch { if (request === movieRequest.current) setMovieOptions({ ...options, failed: true }) }
    finally { if (request === movieRequest.current) setMoviesBusy(false) }
  }
  const closeFilters = useCallback(() => { setFilterOpen(false); setDraftCinema(null) }, [])
  const apply = (next: URLSearchParams) => { setParams(next); setFilterOpen(false); setDraftCinema(null) }
  const page = (value: number) => { const next = new URLSearchParams(params); next.set('page', String(value)); setParams(next) }
  const tab = (value: Mode) => { const next = new URLSearchParams(params); next.set('report', value); next.delete('page'); setParams(next) }
  const href = (row: BreakdownRow) => {
    if (!row.movieId && !row.cinemaId || row.showtimeId) return null
    const next = new URLSearchParams(params); next.set('report', 'BREAKDOWN'); next.set('groupBy', 'SHOWTIME'); next.delete('page')
    if (row.movieId) next.set('movieId', row.movieId); if (row.cinemaId) next.set('cinemaId', row.cinemaId)
    return `/admin/reports?${next}`
  }
  const filters = <Filters key={query} params={params} today={today} mode={mode} cinemas={cinemas} movies={options?.rows ?? []} loadingMovies={!options || moviesBusy} moreMovies={!!options && options.page + 1 < options.totalPages} onMore={() => void more()} onCinema={id => setDraftCinema({ query, id })} apply={apply} />
  const date = (instant: string) => new Intl.DateTimeFormat(i18n.language === 'en' ? 'en-GB' : 'vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short', timeStyle: 'short' }).format(new Date(instant))
  return <main className="space-y-5 p-4 sm:p-6 lg:p-8">
    <header className="flex items-start justify-between gap-4"><div><h2 className="text-xl font-bold">{t('reportsTitle')}</h2><p className="mt-2 text-sm text-text-secondary">{t('reportHint')}</p></div><button className={voucherButton} disabled={loading} onClick={() => setRetry(value => value + 1)}>{t('reportRefresh')}</button></header>
    {(cinemasError || options?.failed) && <div role="alert"><p>{t('reportOptionsError')}</p><button className={voucherButton} onClick={() => setOptionsRetry(value => value + 1)}>{t('retry')}</button></div>}
    <div className="rounded-xl border border-border bg-surface p-4"><div className="hidden md:block">{filters}</div><button className={`${voucherButton} md:hidden`} onClick={() => setFilterOpen(true)}>{t('reportFilters')}</button><CsvExportButton key={query} disabled={loading || !result} load={signal => exportReportCsv({ report: mode, from: params.get('from') ?? today, to: params.get('to') ?? today, cinemaId: params.get('cinemaId') || undefined, movieId: params.get('movieId') || undefined, voucherId: mode === 'VOUCHERS' ? params.get('voucherId') || undefined : undefined, groupBy: group(params.get('groupBy')), sort: params.get('sort') ?? 'key,asc' }, signal)} /></div>
    <div role="tablist" aria-label={t('reportsTitle')} className="flex flex-wrap gap-2">{(['BREAKDOWN', 'VOUCHERS'] as const).map(value => <button key={value} id={`report-tab-${value}`} role="tab" tabIndex={mode === value ? 0 : -1} aria-selected={mode === value} aria-controls="report-panel" className={`${voucherButton} ${mode === value ? 'border-primary bg-primary-soft' : ''}`} onClick={() => tab(value)} onKeyDown={event => { if (['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) { event.preventDefault(); const next = event.key === 'Home' ? 'BREAKDOWN' : event.key === 'End' ? 'VOUCHERS' : value === 'BREAKDOWN' ? 'VOUCHERS' : 'BREAKDOWN'; tab(next); document.getElementById(`report-tab-${next}`)?.focus() } }}>{t(value === 'BREAKDOWN' ? 'reportRevenueTab' : 'reportVoucherTab')}</button>)}</div>
    <section id="report-panel" role="tabpanel" aria-labelledby={`report-tab-${mode}`} aria-busy={loading} className="space-y-4">
      {loading && !result ? <div role="status" className="space-y-4"><p>{t('reportLoading')}</p><div aria-hidden="true" className="grid animate-pulse gap-3 sm:grid-cols-2 xl:grid-cols-4">{Array.from({ length: 8 }, (_, index) => <div key={index} className="h-24 rounded-xl bg-surface border border-border" />)}</div><div aria-hidden="true" className="h-64 animate-pulse rounded-xl border border-border bg-surface" /></div> : loadError && !result ? <div><p role="alert">{t('reportError')}</p><button className={voucherButton} onClick={() => setRetry(value => value + 1)}>{t('retry')}</button></div> : result && <>
        {loading && <p role="status">{t('reportRefreshing')}</p>}
        {loadError && <div role="alert"><p>{t('reportError')} {t('reportStale')}</p><button className={voucherButton} onClick={() => setRetry(value => value + 1)}>{t('retry')}</button></div>}
        <p className="text-xs text-text-secondary">{t('reportUpdated')} {date(result.data.asOf)} · {params.get('from') ?? today} → {params.get('to') ?? today}</p>
        <Totals result={result} />
        {result.kind === 'BREAKDOWN' && result.data.content.length > 0 && <ReportPageChart rows={result.data.content} />}
        {result.kind === 'VOUCHERS' && <p className="text-sm text-text-secondary">{t('reportQuotaHint')}</p>}
        <div className="rounded-xl border border-border bg-surface">{!result.data.content.length ? <p className="p-5">{t('reportEmpty')}</p> : result.kind === 'BREAKDOWN' ? <ReportBreakdownTable rows={result.data.content} href={href} /> : <VoucherReportTable rows={result.data.content} />}
          {result.data.totalPages > 0 && <nav aria-label={t('reportsTitle')} className="flex flex-wrap items-center justify-end gap-3 border-t border-border p-4"><span>{t('pageOf', { page: result.data.page + 1, total: result.data.totalPages })}</span><button className={voucherButton} disabled={loading || result.data.page === 0} onClick={() => page(result.data.page - 1)}>{t('previous')}</button><button className={voucherButton} disabled={loading || result.data.page + 1 >= result.data.totalPages} onClick={() => page(result.data.page + 1)}>{t('next')}</button></nav>}
        </div>
      </>}
    </section>
    {filterOpen && <AdminDialog title={t('reportFilters')} onClose={closeFilters} placement="drawer">{filters}</AdminDialog>}
  </main>
}
