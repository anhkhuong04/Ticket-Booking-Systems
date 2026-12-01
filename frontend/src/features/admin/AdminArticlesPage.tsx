import { isAxiosError } from 'axios'
import { FilePlus, ImagePlus } from 'lucide-react'
import { useCallback, useRef, useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { articleCategories, editorialPath, getAdminArticle, listAdminArticles, saveArticle, type Article } from '../editorial/editorialApi'
import { AdminDialog } from './AdminDialog'
import { AdminPage, LoadingRows, Notice, Pagination } from './AdminUi'
import { MAX_MOVIE_MEDIA_BYTES, uploadMovieMedia } from './adminApi'
import { useAdminQuery } from './useAdminQuery'

export function AdminArticlesPage() {
  const { t } = useTranslation()
  const [page, setPage] = useState(0)
  const [editor, setEditor] = useState<{ id?: string }>()
  const [notice, setNotice] = useState('')
  const load = useCallback((signal: AbortSignal) => listAdminArticles(page, signal), [page])
  const query = useAdminQuery(`editorial:${page}`, load)
  const afterSave = (article: Article) => {
    setEditor(undefined)
    setNotice(t(article.publishedAt ? 'editorialSavedPublic' : 'editorialSavedDraft'))
    query.reload()
  }

  return <AdminPage title={t('editorial')} action={<button type="button" className="primary-button gap-2" onClick={() => { setNotice(''); setEditor({}) }}>
    <FilePlus size={18} aria-hidden="true" />{t('editorialNew')}
  </button>}>
    {notice && <p role="status" className="text-sm font-medium text-text-primary">{notice}</p>}
    {query.loading && <LoadingRows />}
    <Notice error={query.error} retry={query.reload} />
    {query.data && (query.data.content.length ? <section className="overflow-hidden rounded-xl border border-border bg-surface">
      <ul className="divide-y divide-border">
        {query.data.content.map((article) => <li key={article.id} className="flex flex-wrap items-center justify-between gap-3 px-4 py-4 sm:px-5">
          <div className="min-w-0">
            <h2 className="font-semibold [overflow-wrap:anywhere]">{article.title}</h2>
            <p className="mt-1 text-sm text-text-secondary">{t(articleCategories.find((item) => item.value === article.category)?.label ?? 'editorial')}</p>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <span className={`status-badge ${article.publishedAt ? 'status-success' : 'status-neutral'}`}>
              {t(article.publishedAt ? 'editorialPublished' : 'editorialDraft')}
            </span>
            {article.publishedAt && <Link className="secondary-button" to={`${editorialPath()}/${article.id}`}>{t('editorialRead')}</Link>}
            <button type="button" className="secondary-button" onClick={() => { setNotice(''); setEditor({ id: article.id }) }}>
              {t('editorialEdit')}
            </button>
          </div>
        </li>)}
      </ul>
      {query.data.totalPages > 1 && <Pagination {...query.data} onPage={setPage} />}
    </section> : <p className="admin-empty">{t('editorialAdminEmpty')}</p>)}
    {editor && (editor.id
      ? <EditArticleDialog key={editor.id} id={editor.id} onClose={() => setEditor(undefined)} onSave={afterSave} />
      : <ArticleForm onClose={() => setEditor(undefined)} onSave={afterSave} />)}
  </AdminPage>
}

function EditArticleDialog({ id, onClose, onSave }: { id: string; onClose: () => void; onSave: (article: Article) => void }) {
  const { t } = useTranslation()
  const load = useCallback((signal: AbortSignal) => getAdminArticle(id, signal), [id])
  const query = useAdminQuery(id, load)
  if (query.data) return <ArticleForm article={query.data} onClose={onClose} onSave={onSave} />
  return <AdminDialog onClose={onClose} title={t('editorialEdit')}>
    {query.loading ? <LoadingRows /> : <Notice error={query.error} retry={query.reload} />}
  </AdminDialog>
}

function ArticleForm({ article, onClose, onSave }: { article?: Article; onClose: () => void; onSave: (article: Article) => void }) {
  const { t } = useTranslation()
  const [error, setError] = useState('')
  const [saving, setSaving] = useState(false)
  const [uploading, setUploading] = useState(false)
  const [cover, setCover] = useState(article?.coverUrl ?? '')
  const pending = useRef(false)
  const busy = saving || uploading
  async function upload(file: File) {
    if (file.size > MAX_MOVIE_MEDIA_BYTES || !['image/jpeg', 'image/png', 'image/webp'].includes(file.type)) {
      setError(t('editorialImageLimit'))
      return
    }
    if (pending.current) return
    pending.current = true
    setUploading(true)
    setError('')
    try { setCover(await uploadMovieMedia(file)) }
    catch { setError(t('editorialImageError')) }
    finally { setUploading(false); pending.current = false }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (pending.current) return
    const form = new FormData(event.currentTarget)
    const category = articleCategories.find((item) => item.value === form.get('category'))
    const title = String(form.get('title') ?? '').trim()
    const summary = String(form.get('summary') ?? '').trim()
    const body = String(form.get('body') ?? '').trim()
    if (!category || !title || !summary || !body) {
      setError(t('editorialMissingFields'))
      return
    }
    const submitter = event.nativeEvent instanceof SubmitEvent ? event.nativeEvent.submitter : null
    const published = submitter instanceof HTMLButtonElement ? submitter.value === 'publish' : Boolean(article?.publishedAt)
    pending.current = true
    setError('')
    setSaving(true)
    try {
      onSave(await saveArticle({ title, summary, body, category: category.value, coverUrl: cover.trim() || null, published, version: article?.version ?? 0 }, article?.id))
    } catch (failure) {
      const status = isAxiosError(failure) ? failure.response?.status : undefined
      setError(t(status === 409 ? 'editorialConflict' : status === 422 ? 'editorialInvalidCover' : 'editorialSaveError'))
    } finally {
      setSaving(false)
      pending.current = false
    }
  }

  const draftButton = <button className="secondary-button" type="submit" value="draft" disabled={busy}>
    {t(article?.publishedAt ? 'editorialUnpublish' : 'editorialSaveDraft')}
  </button>
  const publishButton = <button className="primary-button" type="submit" value="publish" disabled={busy}>
    {t(saving ? 'editorialSaving' : article?.publishedAt ? 'editorialSave' : 'editorialPublish')}
  </button>

  return <AdminDialog size="large" title={t(article ? 'editorialEdit' : 'editorialNew')} onClose={() => { if (!pending.current) onClose() }}>
    <form className="grid gap-4" onSubmit={(event) => void submit(event)} aria-busy={busy}>
      <label className="grid gap-1.5 text-sm font-semibold">{t('editorialTitle')}
        <input className="control" name="title" maxLength={180} defaultValue={article?.title} required disabled={busy} />
      </label>
      <label className="grid gap-1.5 text-sm font-semibold">{t('editorialCategories')}
        <select className="control" name="category" defaultValue={article?.category ?? 'BLOG'} disabled={busy}>
          {articleCategories.map((category) => <option value={category.value} key={category.value}>{t(category.label)}</option>)}
        </select>
      </label>
      <label className="grid gap-1.5 text-sm font-semibold">{t('editorialSummary')}
        <textarea className="control" name="summary" rows={2} maxLength={320} required defaultValue={article?.summary} disabled={busy} />
      </label>
      <label className="grid gap-1.5 text-sm font-semibold">{t('editorialBody')}
        <textarea className="control" name="body" rows={8} maxLength={20000} required defaultValue={article?.body} disabled={busy} />
      </label>
      <div className="flex flex-wrap items-end gap-3">
        <label className="grid min-w-48 flex-1 gap-1.5 text-sm font-semibold">{t('editorialCover')}
          <input className="control" type="url" value={cover} onChange={(event) => setCover(event.target.value)} maxLength={2048}
            placeholder="https://" disabled={busy} />
        </label>
        <label className="secondary-button cursor-pointer gap-2 focus-within:outline-2 focus-within:outline-info">
          <input type="file" className="sr-only" accept="image/jpeg,image/png,image/webp" disabled={busy} onChange={(event) => {
            const file = event.target.files?.[0]
            event.target.value = ''
            if (file) void upload(file)
          }} />
          <ImagePlus size={18} aria-hidden="true" />{t(uploading ? 'editorialUploading' : 'editorialUpload')}
        </label>
      </div>
      <Notice error={error} />
      <div className="admin-form-actions">
        {article?.publishedAt ? <>{publishButton}{draftButton}</> : <>{draftButton}{publishButton}</>}
      </div>
    </form>
  </AdminDialog>
}
