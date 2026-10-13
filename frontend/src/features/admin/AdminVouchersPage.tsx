import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import './voucherTranslations'
import { AdminDialog } from './AdminDialog'
import { VoucherEditorForm, type VoucherOption } from './VoucherEditorForm'
import { getAdminCinemas, getAdminMovies } from './adminApi'
import { createVoucher, findVoucher, searchVouchers, setVoucherStatus, updateVoucher, voucherErrorCode, type VoucherAdminView, type VoucherPage, type VoucherWrite } from './voucherAdminApi'
import { voucherButton, voucherControl } from './voucherUi'

type Editor = { id?: string; voucher?: VoucherAdminView; mode: 'edit' | 'status' }
const errorKeys: Record<string, string> = { VOUCHER_CODE_EXISTS: 'voucherCodeExists', VOUCHER_RULES_IMMUTABLE: 'voucherRulesError', VOUCHER_QUOTA_INVALID: 'voucherQuotaError', INVALID_VOUCHER_SCOPE: 'voucherScopeError', INVALID_VOUCHER: 'voucherValidation' }
function pageNumber(value: string | null) { const number = Number(value ?? 0); return Number.isSafeInteger(number) && number >= 0 && number <= 2147483647 ? number : 0 }

function Filters({ params, onApply }: { params: URLSearchParams; onApply: (next: URLSearchParams) => void }) {
  const { t } = useTranslation()
  const [error, setError] = useState(false)
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const data = new FormData(event.currentTarget), from = String(data.get('from') ?? ''), to = String(data.get('to') ?? '')
    if (from && to && from > to) { setError(true); return }
    setError(false)
    const next = new URLSearchParams(params)
    for (const key of ['q', 'status', 'from', 'to', 'sort']) { const value = String(data.get(key) ?? '').trim(); if (value) next.set(key, value); else next.delete(key) }
    next.delete('page'); onApply(next)
  }
  return <form onSubmit={submit} className="grid gap-4 sm:grid-cols-2 xl:grid-cols-6">
    <label className="grid gap-2 text-sm font-medium">{t('voucherSearch')}<input name="q" defaultValue={params.get('q') ?? ''} maxLength={64} className={voucherControl} /></label>
    <label className="grid gap-2 text-sm font-medium">{t('voucherStatus')}<select name="status" defaultValue={params.get('status') ?? ''} className={voucherControl}><option value="">{t('voucherAllStatus')}</option><option value="ACTIVE">{t('voucherActive')}</option><option value="INACTIVE">{t('voucherInactive')}</option></select></label>
    <label className="grid gap-2 text-sm font-medium">{t('voucherFrom')}<input type="date" name="from" defaultValue={params.get('from') ?? ''} className={voucherControl} /></label>
    <label className="grid gap-2 text-sm font-medium">{t('voucherTo')}<input type="date" name="to" defaultValue={params.get('to') ?? ''} className={voucherControl} /></label>
    <label className="grid gap-2 text-sm font-medium">{t('voucherSort')}<select name="sort" defaultValue={params.get('sort') ?? 'createdAt,desc'} className={voucherControl}><option value="createdAt,desc">{t('voucherNewest')}</option><option value="code,asc">{t('voucherCodeSort')}</option></select></label>
    <button type="submit" className={`${voucherButton} self-end`}>{t('voucherApplyFilters')}</button>
    {error && <p role="alert" className="text-sm text-primary sm:col-span-2 xl:col-span-6">{t('voucherDateValidation')}</p>}
  </form>
}
export function AdminVouchersPage() {
  const { t, i18n } = useTranslation()
  const [params, setParams] = useSearchParams()
  const query = params.toString()
  const [loaded, setLoaded] = useState<{ key: string; result: VoucherPage | null; failed: boolean } | null>(null)
  const [refresh, setRefresh] = useState(0), [filterOpen, setFilterOpen] = useState(false)
  const [editor, setEditor] = useState<Editor | null>(null)
  const [movies, setMovies] = useState<VoucherOption[]>([]), [cinemas, setCinemas] = useState<VoucherOption[]>([])
  const [detailLoading, setDetailLoading] = useState(false), [detailError, setDetailError] = useState(false)
  const [optionsError, setOptionsError] = useState(false), [busy, setBusy] = useState(false)
  const [conflict, setConflict] = useState(false), [saveError, setSaveError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null), [now, setNow] = useState(Date.now)
  const requestKey = `${query}|${refresh}`
  const loading = loaded?.key !== requestKey
  const result = loading ? null : loaded?.result
  const loadError = !loading && loaded?.failed
  const editorRequest = useRef(0), saving = useRef(false)
  useEffect(() => { const timer = window.setInterval(() => setNow(Date.now()), 60_000); return () => clearInterval(timer) }, [])
  useEffect(() => () => { editorRequest.current++ }, [])
  useEffect(() => {
    let active = true
    const url = new URLSearchParams(query)
    void searchVouchers({ q: url.get('q') || undefined, status: url.get('status') || undefined, from: url.get('from') || undefined, to: url.get('to') || undefined, page: pageNumber(url.get('page')), size: 20, sort: url.get('sort') || 'createdAt,desc' })
      .then(data => { if (active) setLoaded({ key: requestKey, result: data, failed: false }) }).catch(() => { if (active) setLoaded({ key: requestKey, result: null, failed: true }) })
    return () => { active = false }
  }, [query, requestKey])
  const closeEditor = useCallback(() => { if (saving.current) return; editorRequest.current++; setEditor(null); setSaveError(null); setConflict(false) }, [])
  const closeFilters = useCallback(() => setFilterOpen(false), [])
  const loadEditor = async (id?: string, mode: Editor['mode'] = 'edit') => {
    const request = ++editorRequest.current
    setEditor({ id, mode }); setDetailLoading(true); setDetailError(false); setOptionsError(false); setSaveError(null)
    // A conflict remains blocked until the latest detail has actually loaded.
    try {
      const voucher = id ? await findVoucher(id) : undefined
      if (request !== editorRequest.current) return
      if (mode === 'edit') {
        try {
          const [movieRows, cinemaRows] = await Promise.all([getAdminMovies(), getAdminCinemas()])
          if (request !== editorRequest.current) return
          setMovies(movieRows.map(movie => ({ id: movie.id, label: movie.title })))
          setCinemas(cinemaRows.map(cinema => ({ id: cinema.id, label: cinema.name })))
        } catch { if (request === editorRequest.current) setOptionsError(true) }
      }
      if (request !== editorRequest.current) return
      setEditor({ id, mode, voucher }); setConflict(false)
    } catch { if (request === editorRequest.current) setDetailError(true) }
    finally { if (request === editorRequest.current) setDetailLoading(false) }
  }
  const open = (id?: string, mode: Editor['mode'] = 'edit') => { setConflict(false); setNotice(null); void loadEditor(id, mode) }
  const persist = async (payload?: VoucherWrite) => {
    if (saving.current || !editor || conflict || detailLoading || detailError || optionsError) return
    const current = editor
    saving.current = true; setBusy(true); setSaveError(null)
    try {
      if (current.mode === 'status' && current.voucher) await setVoucherStatus(current.voucher.id, current.voucher.version, current.voucher.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE')
      else if (payload) { if (current.id) await updateVoucher(current.id, payload); else await createVoucher(payload) }
      editorRequest.current++; setEditor(null); setRefresh(count => count + 1); setNotice(current.mode === 'status' ? 'voucherStatusSaved' : 'voucherSaved')
    } catch (error) {
      const code = voucherErrorCode(error)
      if (code === 'VOUCHER_VERSION_CONFLICT') setConflict(true)
      else setSaveError(errorKeys[code ?? ''] ?? 'voucherSaveError')
    } finally { saving.current = false; setBusy(false) }
  }
  const date = (instant: string | null) => instant ? new Intl.DateTimeFormat(i18n.language === 'vi' ? 'vi-VN' : 'en-GB', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short', timeStyle: 'short' }).format(new Date(instant)) : '—'
  const applyFilters = (next: URLSearchParams) => { setParams(next); setFilterOpen(false) }
  const pagination = (page: number) => { const next = new URLSearchParams(params); next.set('page', String(page)); setParams(next) }
  return <main className="space-y-6 p-4 sm:p-6 lg:p-8">
    <header className="flex flex-wrap items-center justify-between gap-4"><div><h2 className="text-xl font-bold text-text-primary">{t('adminVouchers')}</h2><p className="mt-1 text-sm text-text-secondary">{t('voucherHint')}</p></div><button onClick={() => open()} className={`${voucherButton} border-primary bg-primary text-white hover:bg-primary-hover`}>{t('voucherCreate')}</button></header>
    <div className="rounded-xl border border-border bg-surface p-4"><div className="hidden md:block"><Filters key={query} params={params} onApply={applyFilters} /></div><button onClick={() => setFilterOpen(true)} className={`${voucherButton} md:hidden`}>{t('voucherFilters')}</button></div>
    {notice && <p role="status" className="text-sm text-text-secondary">{t(notice)}</p>}
    <section aria-label={t('adminVouchers')} aria-busy={loading} className="rounded-xl border border-border bg-surface">
      {loading ? <p role="status" className="p-6 text-text-secondary">{t('voucherLoading')}</p> : loadError ? <div className="space-y-3 p-6"><p role="alert">{t('voucherLoadError')}</p><button onClick={() => setRefresh(count => count + 1)} className={voucherButton}>{t('retry')}</button></div> : !result?.content.length ? <p className="p-6 text-text-secondary">{t('voucherEmpty')}</p> : <div className="overflow-x-auto"><table className="w-full min-w-[850px] text-left text-sm"><thead className="bg-background text-text-secondary"><tr>{['voucherCode', 'voucherDiscount', 'voucherUsage', 'voucherPerUser', 'voucherWindow', 'voucherStatus', 'voucherActions'].map(key => <th key={key} scope="col" className="px-4 py-3 font-semibold">{t(key)}</th>)}</tr></thead><tbody className="divide-y divide-border">{result.content.map(row => <tr key={row.id}>
        <th scope="row" className="px-4 py-4 font-semibold">{row.code}</th><td className="px-4 py-4">{row.discountType === 'PERCENT' ? `${row.discountValue}%` : `${new Intl.NumberFormat(i18n.language).format(row.discountValue)} VND`}</td><td className="px-4 py-4">{row.usageCount} / {row.usageLimit ?? t('voucherUnlimited')}</td><td className="px-4 py-4">{row.perUserLimit ?? t('voucherUnlimited')}</td><td className="px-4 py-4">{date(row.startsAt)}<br />{date(row.endsAt)}</td><td className="px-4 py-4"><span className="font-medium">{t(row.status === 'ACTIVE' ? 'voucherActive' : 'voucherInactive')}</span>{row.endsAt && Date.parse(row.endsAt) <= now ? <span className="block text-text-muted">{t('voucherExpired')}</span> : row.startsAt && Date.parse(row.startsAt) > now ? <span className="block text-text-muted">{t('voucherScheduled')}</span> : null}</td><td className="px-4 py-4"><div className="flex gap-2"><button onClick={() => open(row.id)} className={voucherButton}>{t('voucherEdit', { code: row.code })}</button><button onClick={() => { setConflict(false); setSaveError(null); setDetailError(false); setOptionsError(false); setDetailLoading(false); setEditor({ id: row.id, voucher: row, mode: 'status' }) }} className={voucherButton}>{t(row.status === 'ACTIVE' ? 'voucherDeactivate' : 'voucherActivate', { code: row.code })}</button></div></td>
      </tr>)}</tbody></table></div>}
      {result && result.totalPages > 0 && !loading && <nav aria-label={t('adminVouchers')} className="flex flex-wrap items-center justify-end gap-3 border-t border-border p-4"><span className="text-sm">{t('pageOf', { page: result.page + 1, total: result.totalPages })}</span><button className={voucherButton} disabled={result.page <= 0} onClick={() => pagination(result.page - 1)}>{t('previous')}</button><button className={voucherButton} disabled={result.page + 1 >= result.totalPages} onClick={() => pagination(result.page + 1)}>{t('next')}</button></nav>}
    </section>
    {filterOpen && <AdminDialog title={t('voucherFilters')} onClose={closeFilters}><Filters params={params} onApply={applyFilters} /></AdminDialog>}
    {editor && <AdminDialog title={editor.mode === 'status' ? t('voucherStatusConfirm', { code: editor.voucher?.code ?? '' }) : editor.id ? t('voucherEdit', { code: editor.voucher?.code ?? '…' }) : t('voucherCreate')} onClose={closeEditor} size="large">
      {detailLoading ? <p role="status">{t('voucherLoading')}</p> : detailError ? <div className="space-y-3"><p role="alert">{t('voucherDetailError')}</p><button onClick={() => void loadEditor(editor.id, editor.mode)} className={voucherButton}>{t('retry')}</button></div> : <>
        {conflict && <div className="mb-4 space-y-2"><p role="alert">{t('voucherConflict')}</p><p className="text-sm text-text-secondary">{t('voucherReloadHint')}</p><button className={voucherButton} onClick={() => void loadEditor(editor.id, editor.mode)}>{t('voucherReload')}</button></div>}
        {saveError && <p role="alert" className="mb-4 text-sm text-primary">{t(saveError)}</p>}
        {optionsError && <div className="mb-4 space-y-2"><p role="alert">{t('voucherOptionsError')}</p><button className={voucherButton} onClick={() => void loadEditor(editor.id, editor.mode)}>{t('retry')}</button></div>}
        {editor.mode === 'status' ? <div className="flex justify-end gap-3"><button className={voucherButton} disabled={busy} onClick={closeEditor}>{t('voucherCancel')}</button><button className={voucherButton} disabled={busy || conflict} onClick={() => void persist()}>{t(busy ? 'processing' : 'voucherConfirm')}</button></div> : <VoucherEditorForm key={`${editor.id ?? 'new'}:${editor.voucher?.version ?? 0}`} voucher={editor.voucher} movies={movies} cinemas={cinemas} busy={busy} blocked={conflict || optionsError} onSave={payload => void persist(payload)} onCancel={closeEditor} />}
      </>}
    </AdminDialog>}
  </main>
}
