import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { isAxiosError } from 'axios'
import { useTranslation } from 'react-i18next'
import { AdminDialog } from './AdminDialog'
import { ConfirmDialog, LoadingRows } from './AdminUi'
import { adminError } from './adminErrors'
import { getAdminMovies, uploadMovieMedia, type AdminMovie, MAX_MOVIE_MEDIA_BYTES } from './adminApi'
import { archiveBanner, createBanner, getAdminBanners, reorderBanners, updateBanner, type BannerPayload, type HomeBanner } from '../catalog/bannerApi'

type Editor = { banner?: HomeBanner }

function errorMessage(error: unknown, fallback: string) {
  return isAxiosError(error) ? adminError(error) : fallback
}

function localInput(value: string | null) {
  if (!value) return ''
  return new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hour12: false }).format(new Date(value)).replace(' ', 'T')
}

function toInstant(value: string) { return value ? new Date(`${value}:00+07:00`).toISOString() : null }

export function AdminBannersPage() {
  const { t } = useTranslation()
  const [banners, setBanners] = useState<HomeBanner[]>([])
  const [movies, setMovies] = useState<AdminMovie[]>([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [editor, setEditor] = useState<Editor | null>(null)
  const [archiving, setArchiving] = useState<HomeBanner | null>(null)
  const [imageUrl, setImageUrl] = useState('')
  const [movieId, setMovieId] = useState('')
  const [mediaType, setMediaType] = useState<'IMAGE' | 'VIDEO'>('IMAGE')

  const load = useCallback(async () => {
    setLoading(true); setError(null)
    try {
      const [rows, movieRows] = await Promise.all([getAdminBanners(), getAdminMovies()])
      setBanners(rows); setMovies(movieRows.filter((movie) => movie.status !== 'ARCHIVED'))
    } catch (cause) { setError(errorMessage(cause, t('bannerLoadError'))) }
    finally { setLoading(false) }
  }, [t])
  useEffect(() => { void load() }, [load])

  const openEditor = (banner?: HomeBanner) => { setImageUrl(banner?.imageUrl ?? ''); setMovieId(banner?.movieId ?? ''); setMediaType(banner?.mediaType ?? 'IMAGE'); setError(null); setEditor({ banner }) }
  const save = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const payload: BannerPayload = {
      movieId: movieId || null,
      imageUrl,
      altText: movieId ? null : String(form.get('altText') ?? '').trim(),
      mediaType,
      status: String(form.get('status')) as BannerPayload['status'],
      sortOrder: Number(form.get('sortOrder')),
      startsAt: toInstant(String(form.get('startsAt') ?? '')),
      endsAt: toInstant(String(form.get('endsAt') ?? '')),
      version: editor?.banner?.version ?? 0,
    }
    if (!payload.imageUrl || (!movieId && (mediaType === 'VIDEO' || !payload.altText))
      || (payload.startsAt && payload.endsAt && payload.startsAt >= payload.endsAt)) {
      setError(t('bannerValidation')); return
    }
    setBusy(true); setError(null)
    try {
      if (editor?.banner) await updateBanner(editor.banner.id, payload)
      else await createBanner(payload)
      setEditor(null); await load()
    } catch (cause) { setError(errorMessage(cause, t('bannerSaveError'))) }
    finally { setBusy(false) }
  }
  const upload = async (file: File) => {
    if (!['image/jpeg', 'image/png', 'image/webp'].includes(file.type) || file.size > MAX_MOVIE_MEDIA_BYTES) {
      setError(t('bannerImageLimit')); return
    }
    setBusy(true); setError(null)
    try { setImageUrl(await uploadMovieMedia(file)) }
    catch (cause) { setError(errorMessage(cause, t('bannerSaveError'))) }
    finally { setBusy(false) }
  }
  const remove = async (banner: HomeBanner) => {
    setBusy(true); setError(null)
    try { await archiveBanner(banner.id); setArchiving(null); await load() }
    catch (cause) { setError(errorMessage(cause, t('bannerSaveError'))) }
    finally { setBusy(false) }
  }
  const move = async (index: number, direction: number) => {
    const next = [...banners]
    const target = index + direction
    if (target < 0 || target >= next.length) return
    ;[next[index], next[target]] = [next[target], next[index]]
    setBusy(true); setError(null)
    try { setBanners(await reorderBanners(next.map((banner) => banner.id))) }
    catch (cause) { setError(errorMessage(cause, t('bannerSaveError'))) }
    finally { setBusy(false) }
  }

  return <main className="admin-page space-y-5">
    <header className="flex flex-wrap items-center justify-between gap-4"><div><h1 className="admin-page-title">{t('adminBanners')}</h1><p className="mt-1 text-sm text-text-secondary">{t('bannerHint')}</p></div><button type="button" className="primary-button" onClick={() => openEditor()}>{t('bannerAdd')}</button></header>
    {error && <p role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">{error}</p>}
    {loading ? <LoadingRows label={t('processing')} /> : banners.length === 0 ? <p className="mt-6 rounded-xl border border-border bg-surface p-6 text-text-secondary">{t('bannerEmpty')}</p> : <ul className="mt-6 space-y-3">{banners.map((banner, index) => <li key={banner.id} className="flex flex-wrap items-center gap-4 rounded-xl border border-border bg-surface p-4"><img src={banner.imageUrl} alt="" className="h-20 w-36 rounded-lg bg-slate-100 object-cover" /><div className="min-w-0 flex-1"><p className="font-semibold">{banner.movieTitle ?? banner.altText ?? t('bannerPromotion')}</p><p className="text-sm text-text-secondary">{banner.mediaType === 'VIDEO' ? t('bannerVideo') : t('bannerImage')} · {banner.status === 'PUBLISHED' ? t('bannerPublished') : t('bannerDraft')}</p><p className="text-xs text-text-muted">{banner.startsAt ? new Date(banner.startsAt).toLocaleString(undefined, { timeZone: 'Asia/Ho_Chi_Minh' }) : '∞'} – {banner.endsAt ? new Date(banner.endsAt).toLocaleString(undefined, { timeZone: 'Asia/Ho_Chi_Minh' }) : '∞'}</p></div><div className="flex flex-wrap gap-2"><button type="button" className="min-h-11 rounded-lg border border-border px-3 disabled:opacity-50" disabled={busy || index === 0} onClick={() => void move(index, -1)} aria-label={t('bannerMoveUp')}>↑</button><button type="button" className="min-h-11 rounded-lg border border-border px-3 disabled:opacity-50" disabled={busy || index === banners.length - 1} onClick={() => void move(index, 1)} aria-label={t('bannerMoveDown')}>↓</button><button type="button" className="min-h-11 rounded-lg border border-border px-3" onClick={() => openEditor(banner)}>{t('bannerEdit')}</button><button type="button" className="min-h-11 rounded-lg border border-red-200 px-3 text-red-700" disabled={busy} onClick={() => { setError(null); setArchiving(banner) }}>{t('bannerArchive')}</button></div></li>)}</ul>}
    {error && !editor && !archiving && <button className="secondary-button" onClick={() => void load()}>{t('retry', { defaultValue: 'Thử lại' })}</button>}
    {archiving && <ConfirmDialog title={t('bannerArchiveConfirm', { title: archiving.movieTitle ?? archiving.altText ?? t('bannerPromotion') })} busy={busy} error={error} onCancel={() => setArchiving(null)} onConfirm={() => void remove(archiving)}><p>{t('bannerHint')}</p></ConfirmDialog>}
    {editor && <AdminDialog title={editor.banner ? t('bannerEdit') : t('bannerAdd')} onClose={() => { if (!busy) setEditor(null) }}><form onSubmit={(event) => void save(event)} className="space-y-4">
      <label className="block text-sm font-semibold">{t('movies')}<select name="movieId" required={mediaType === 'VIDEO'} value={movieId} onChange={(event) => setMovieId(event.target.value)} className="mt-1 min-h-11 w-full rounded-lg border border-border bg-surface px-3"><option value="">{t('bannerNoMovie')}</option>{movies.map((movie) => <option key={movie.id} value={movie.id}>{movie.title}</option>)}</select></label>
      {!movieId && mediaType === 'IMAGE' && <label className="block text-sm font-semibold">{t('bannerAltText')}<input name="altText" required maxLength={255} defaultValue={editor.banner?.altText ?? ''} className="mt-1 min-h-11 w-full rounded-lg border border-border bg-surface px-3" /></label>}
      <label className="block text-sm font-semibold">{t('bannerImage')}<input type="file" accept="image/jpeg,image/png,image/webp" className="mt-1 block w-full text-sm" onChange={(event) => { const file = event.target.files?.[0]; if (file) void upload(file) }} /></label>
      {imageUrl && <img src={imageUrl} alt={t('bannerPreview')} className="max-h-40 w-full rounded-lg bg-slate-100 object-contain" />}
      <div className="grid gap-4 sm:grid-cols-2"><label className="text-sm font-semibold">{t('bannerType')}<select name="mediaType" value={mediaType} onChange={(event) => setMediaType(event.target.value as 'IMAGE' | 'VIDEO')} className="mt-1 min-h-11 w-full rounded-lg border border-border bg-surface px-3"><option value="IMAGE">{t('bannerImage')}</option><option value="VIDEO">{t('bannerVideo')}</option></select></label><label className="text-sm font-semibold">{t('bannerStatus')}<select name="status" defaultValue={editor.banner?.status ?? 'DRAFT'} className="mt-1 min-h-11 w-full rounded-lg border border-border bg-surface px-3"><option value="DRAFT">{t('bannerDraft')}</option><option value="PUBLISHED">{t('bannerPublished')}</option></select></label></div>
      <p className="text-xs text-text-secondary">{t('bannerVideoHint')}</p>
      <label className="block text-sm font-semibold">{t('bannerOrder')}<input name="sortOrder" type="number" min="0" max="1000" required defaultValue={editor.banner?.sortOrder ?? banners.length} className="mt-1 min-h-11 w-full rounded-lg border border-border bg-surface px-3" /></label>
      <div className="grid gap-4 sm:grid-cols-2"><label className="text-sm font-semibold">{t('bannerStarts')}<input name="startsAt" type="datetime-local" defaultValue={localInput(editor.banner?.startsAt ?? null)} className="mt-1 min-h-11 w-full rounded-lg border border-border bg-surface px-3" /></label><label className="text-sm font-semibold">{t('bannerEnds')}<input name="endsAt" type="datetime-local" defaultValue={localInput(editor.banner?.endsAt ?? null)} className="mt-1 min-h-11 w-full rounded-lg border border-border bg-surface px-3" /></label></div>
      {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
      <div className="flex justify-end gap-2"><button type="button" className="min-h-11 rounded-lg border border-border px-4" onClick={() => setEditor(null)} disabled={busy}>{t('back')}</button><button type="submit" className="primary-button" disabled={busy}>{busy ? t('processing') : t('apply')}</button></div>
    </form></AdminDialog>}
  </main>
}
