import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../auth/AuthProvider'
import { CsvExportButton } from './CsvExportButton'
import { AdminIdentifier } from './AdminIdentifier'
import { AdminDialog } from './AdminDialog'
import { getAdminCinemas, type CinemaAdmin } from './adminApi'
import { exportAuditCsv, findAuditLog, searchAuditLogs, type AuditLog, type AuditPage, type AuditSearch } from './auditApi'
import { vietnamInput, vietnamInstant, voucherButton, voucherControl } from './voucherUi'
import './auditCopy'

const filterKeys = ['cinemaId', 'action', 'actorId', 'entityType', 'entityId', 'requestId'] as const
function Filters({ params, defaults, cinemas, apply }: { params: URLSearchParams; defaults: { from: string; to: string }; cinemas: CinemaAdmin[]; apply: (params: URLSearchParams) => void }) {
  const { t } = useTranslation()
  const [invalid, setInvalid] = useState(false)
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    const from = vietnamInstant(String(data.get('from') ?? '')), to = vietnamInstant(String(data.get('to') ?? ''))
    if (!from || !to || Date.parse(to) <= Date.parse(from) || Date.parse(to) - Date.parse(from) > 31 * 86400000) { setInvalid(true); return }
    const next = new URLSearchParams({ from, to })
    for (const key of filterKeys) { const value = String(data.get(key) ?? '').trim(); if (value) next.set(key, value) }
    setInvalid(false); apply(next)
  }
  return <form onSubmit={submit} className="grid gap-3 sm:grid-cols-2 xl:grid-cols-4">
    {(['from', 'to'] as const).map(key => <label key={key} className="grid gap-1 text-sm">{t(key === 'from' ? 'auditFrom' : 'auditTo')}<input type="datetime-local" name={key} required defaultValue={vietnamInput(params.get(key) || defaults[key])} className={voucherControl} /></label>)}
    <label className="grid gap-1 text-sm">{t('auditCinema')}<select name="cinemaId" defaultValue={params.get('cinemaId') ?? ''} className={voucherControl}><option value="">{t('auditAllCinemas')}</option>{cinemas.map(cinema => <option key={cinema.id} value={cinema.id}>{cinema.name}</option>)}</select></label>
    {filterKeys.filter(key => key !== 'cinemaId').map(key => <label key={key} className="grid gap-1 text-sm">{t({ action: 'auditAction', actorId: 'auditActor', entityType: 'auditEntityType', entityId: 'auditEntityId', requestId: 'auditRequest' }[key])}<input name={key} defaultValue={params.get(key) ?? ''} maxLength={key === 'requestId' ? 64 : 120} className={voucherControl} /></label>)}
    <button className={`${voucherButton} self-end`}>{t('auditApply')}</button>
    {invalid && <p role="alert" className="text-sm text-primary sm:col-span-2">{t('auditDateError')}</p>}
  </form>
}
function entityLink(log: AuditLog, superAdmin: boolean): string | null {
  if (superAdmin && log.entityType === 'voucher') return '/admin/vouchers'
  if (superAdmin && log.entityType === 'movie') return '/admin/movies'
  if (log.scopeType !== 'CINEMA' || !log.cinemaId) return null
  if (log.entityType === 'cinema' || log.entityType === 'auditorium') return `/admin/cinemas/${encodeURIComponent(log.cinemaId)}/auditoriums`
  if (log.entityType === 'showtime') return `/admin/showtimes?cinemaId=${encodeURIComponent(log.cinemaId)}`
  if (log.metadata.bookingCode) return `/admin/bookings?q=${encodeURIComponent(log.metadata.bookingCode)}&cinemaId=${encodeURIComponent(log.cinemaId)}`
  return null
}
export function AdminAuditPage() {
  const { t, i18n } = useTranslation(), { user } = useAuth()
  const [params, setParams] = useSearchParams(), query = params.toString()
  const [defaults] = useState(() => ({ from: new Date(Date.now() - 7 * 86400000).toISOString(), to: new Date().toISOString() }))
  const [loaded, setLoaded] = useState<{ key: string; data?: AuditPage; failed?: boolean } | null>(null)
  const [retry, setRetry] = useState(0), [optionsRetry, setOptionsRetry] = useState(0)
  const [cinemas, setCinemas] = useState<CinemaAdmin[]>([]), [optionsError, setOptionsError] = useState(false)
  const [filterOpen, setFilterOpen] = useState(false)
  const [detail, setDetail] = useState<{ id: string; log?: AuditLog; failed?: boolean } | null>(null)
  const detailRequest = useRef(0), key = `${query}|${retry}`
  const loading = loaded?.key !== key, data = loading ? undefined : loaded?.data
  useEffect(() => {
    let active = true; const url = new URLSearchParams(query)
    const criteria: AuditSearch = { from: url.get('from') || defaults.from, to: url.get('to') || defaults.to, page: Math.max(0, Number(url.get('page')) || 0), size: 20 }
    for (const filter of filterKeys) criteria[filter] = url.get(filter) || undefined
    void searchAuditLogs(criteria).then(data => { if (active) setLoaded({ key, data }) }).catch(() => { if (active) setLoaded({ key, failed: true }) })
    return () => { active = false }
  }, [query, key, defaults])
  useEffect(() => { let active = true; void getAdminCinemas().then(rows => { if (active) { setCinemas(rows); setOptionsError(false) } }).catch(() => { if (active) setOptionsError(true) }); return () => { active = false } }, [optionsRetry])
  useEffect(() => () => { detailRequest.current++ }, [])
  const close = useCallback(() => { detailRequest.current++; setDetail(null) }, [])
  const closeFilters = useCallback(() => setFilterOpen(false), [])
  const open = async (id: string) => { const token = ++detailRequest.current; setDetail({ id }); try { const log = await findAuditLog(id); if (token === detailRequest.current) setDetail({ id, log }) } catch { if (token === detailRequest.current) setDetail({ id, failed: true }) } }
  const apply = (next: URLSearchParams) => { setParams(next); setFilterOpen(false) }
  const page = (value: number) => { const next = new URLSearchParams(params); next.set('page', String(value)); setParams(next) }
  const date = (value: string) => new Intl.DateTimeFormat(i18n.language === 'en' ? 'en-GB' : 'vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short', timeStyle: 'short' }).format(new Date(value))
  const href = detail?.log ? entityLink(detail.log, user?.roles.includes('SUPER_ADMIN') ?? false) : null
  return <main className="admin-page space-y-5">
    <header><h1 className="admin-page-title">{t('adminAudit')}</h1><p className="mt-2 text-sm text-text-secondary">{t('auditHint')}</p></header>
    {optionsError && <div role="alert"><p>{t('auditOptionsError')}</p><button className={voucherButton} onClick={() => setOptionsRetry(value => value + 1)}>{t('retry')}</button></div>}
    <div className="rounded-xl border border-border bg-surface p-4"><div className="hidden md:block"><Filters key={query} params={params} defaults={defaults} cinemas={cinemas} apply={apply} /></div><button className={`${voucherButton} md:hidden`} onClick={() => setFilterOpen(true)}>{t('auditFilters')}</button><CsvExportButton key={query} disabled={loading || !data} load={signal => {
      const filters: Omit<AuditSearch, 'page' | 'size'> = { from: params.get('from') || defaults.from, to: params.get('to') || defaults.to }
      for (const field of filterKeys) filters[field] = params.get(field) || undefined
      return exportAuditCsv(filters, signal)
    }} /></div>
    <section aria-busy={loading} className="rounded-xl border border-border bg-surface">
      {loading ? <p role="status" className="p-5">{t('loading')}</p> : loaded?.failed ? <div className="p-5"><p role="alert">{t('auditError')}</p><button className={voucherButton} onClick={() => setRetry(value => value + 1)}>{t('retry')}</button></div> : !data?.content.length ? <p className="p-5">{t('auditEmpty')}</p> : <div className="admin-table-scroll" role="region" aria-label={t('adminAudit')} tabIndex={0}><table className="w-full min-w-[900px] text-left text-sm"><thead><tr>{['auditTime', 'auditActor', 'auditAction', 'auditEntityType', 'auditCinema', 'auditRequest', 'auditActions'].map(label => <th key={label} scope="col" className="p-3">{t(label)}</th>)}</tr></thead><tbody>{data.content.map(log => <tr key={log.id} className="border-t border-border"><td className="p-3">{date(log.createdAt)}</td><td className="p-3 break-all"><AdminIdentifier value={log.actorId} /></td><th scope="row" className="p-3">{log.action}</th><td className="p-3">{log.entityType}<span className="block break-all text-text-secondary"><AdminIdentifier value={log.entityId} /></span></td><td className="p-3">{log.scopeType}<span className="block break-all">{cinemas.find(cinema => cinema.id === log.cinemaId)?.name ?? (log.cinemaId ? <AdminIdentifier value={log.cinemaId} /> : '—')}</span></td><td className="p-3 break-all"><AdminIdentifier value={log.requestId} /></td><td className="p-3"><button className={voucherButton} onClick={() => void open(log.id)}>{t('auditView', { id: log.id })}</button></td></tr>)}</tbody></table></div>}
      {data && data.totalPages > 0 && <nav aria-label={t('adminAudit')} className="flex items-center justify-end gap-3 p-4"><span>{t('pageOf', { page: data.page + 1, total: data.totalPages })}</span><button disabled={data.page === 0} className={voucherButton} onClick={() => page(data.page - 1)}>{t('previous')}</button><button disabled={data.page + 1 >= data.totalPages} className={voucherButton} onClick={() => page(data.page + 1)}>{t('next')}</button></nav>}
    </section>
    {filterOpen && <AdminDialog title={t('auditFilters')} onClose={closeFilters} placement="drawer"><Filters params={params} defaults={defaults} cinemas={cinemas} apply={apply} /></AdminDialog>}
    {detail && <AdminDialog title={t('auditDetail')} onClose={close} placement="drawer">{detail.failed ? <div><p role="alert">{t('auditDetailError')}</p><button className={voucherButton} onClick={() => void open(detail.id)}>{t('retry')}</button></div> : !detail.log ? <p role="status">{t('loading')}</p> : <div className="space-y-4"><p>{detail.log.action} · {date(detail.log.createdAt)}</p><p className="break-all">{detail.log.entityType} · {detail.log.entityId ?? '—'}</p><dl className="space-y-3 text-sm"><div><dt>{t('auditActor')}</dt><dd className="break-all font-mono text-xs">{detail.log.actorId ?? '—'}</dd></div><div><dt>{t('auditCinema')}</dt><dd className="break-all">{cinemas.find(cinema => cinema.id === detail.log?.cinemaId)?.name ?? detail.log.cinemaId ?? '—'}</dd></div><div><dt>{t('auditRequest')}</dt><dd className="break-all font-mono text-xs">{detail.log.requestId ?? '—'}</dd></div></dl><h3 className="font-semibold">{t('auditMetadata')}</h3><dl className="grid gap-3 sm:grid-cols-2">{Object.entries(detail.log.metadata).map(([field, value]) => <div key={field}><dt className="font-medium">{field}</dt><dd className="break-all text-sm">{value}</dd></div>)}</dl>{href && <Link className="text-primary underline" to={href}>{t('auditEntityLink')}</Link>}</div>}</AdminDialog>}
  </main>
}
