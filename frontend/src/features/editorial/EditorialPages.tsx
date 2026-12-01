import { ArrowLeft, ArrowRight, BookOpen } from 'lucide-react'
import { useCallback, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, NavLink, useParams, useSearchParams } from 'react-router-dom'
import { displayLocale } from '../../i18n'
import { useApiQuery, type ApiQueryState } from '../../shared/api/useApiQuery'
import { articleCategories, editorialPath, getArticle, listArticles, type ArticleCategory, type ArticleSummary } from './editorialApi'
import './editorial.css'

function ArticleDate({ value }: { value: string | null }) {
  const { i18n } = useTranslation()
  if (!value) return null
  const formatted = new Intl.DateTimeFormat(displayLocale(i18n.language), { dateStyle: 'medium', timeZone: 'Asia/Ho_Chi_Minh' })
  return <time dateTime={value}>{formatted.format(new Date(value))}</time>
}

function ArticleCards({ articles }: { articles: ArticleSummary[] }) {
  const { t } = useTranslation()
  return <div className="editorial-grid">
    {articles.map((article) => {
      const category = articleCategories.find((item) => item.value === article.category)
      return <article key={article.id} className="editorial-card">
        <Link to={`${editorialPath()}/${article.id}`}>
          {article.coverUrl && <img src={article.coverUrl} alt="" loading="lazy" className="editorial-cover" referrerPolicy="no-referrer" />}
          <div className="editorial-card-content">
            <p className="editorial-meta"><span>{category && t(category.label)}</span><ArticleDate value={article.publishedAt} /></p>
            <h3>{article.title}</h3>
            <p className="editorial-summary">{article.summary}</p>
            <ArrowRight className="editorial-card-arrow" size={20} aria-hidden="true" />
          </div>
        </Link>
      </article>
    })}
  </div>
}

function ArticleFeed({ state, retry }: { state: ApiQueryState<ArticleSummary[]>; retry: () => void }) {
  const { t } = useTranslation()
  if (state.kind === 'loading') return <p role="status" className="catalog-message">{t('editorialLoading')}</p>
  if (state.kind === 'error') return <div role="alert" className="catalog-message">
    <p>{t('editorialLoadError')}</p><button type="button" className="catalog-text-action" onClick={retry}>{t('retry')}</button>
  </div>
  return state.data.length ? <ArticleCards articles={state.data} /> : <p className="catalog-message">{t('editorialEmpty')}</p>
}

export function EditorialPreview() {
  const { t } = useTranslation()
  const [category, setCategory] = useState<ArticleCategory>()
  const load = useCallback((signal: AbortSignal) => listArticles(category?.value, 0, 3, signal).then((page) => page.content), [category])
  const { state, retry } = useApiQuery(load)
  return <section className="catalog-section editorial-preview" aria-labelledby="home-editorial-heading">
    <header className="catalog-section-heading">
      <h2 id="home-editorial-heading" className="catalog-section-title">{t('editorial')}</h2>
      <Link to={editorialPath(category)} className="catalog-text-action">{t('all')} <ArrowRight size={18} aria-hidden="true" /></Link>
    </header>
    <div className="catalog-status editorial-tabs" role="group" aria-label={t('editorialCategories')}>
      <button type="button" aria-pressed={!category} onClick={() => setCategory(undefined)}>{t('editorialAll')}</button>
      {articleCategories.map((item) => <button type="button" aria-pressed={item.value === category?.value} key={item.value}
        onClick={() => setCategory(item)}>{t(item.label)}</button>)}
    </div>
    <ArticleFeed state={state} retry={retry} />
  </section>
}

export function EditorialIndexPage() {
  const { t } = useTranslation()
  const { category: segment } = useParams()
  const category = articleCategories.find((item) => item.slug === segment)
  return <main className="catalog-page editorial-page">
    <header className="editorial-masthead"><div className="catalog-container">
      <BookOpen size={28} aria-hidden="true" />
      <h1 className="catalog-title">{t('editorial')}</h1>
    </div></header>
    <div className="catalog-container">
      <nav className="editorial-tabs" aria-label={t('editorialCategories')}>
        <NavLink to={editorialPath()} end>{t('editorialAll')}</NavLink>
        {articleCategories.map((item) => <NavLink key={item.value} to={editorialPath(item)}>{t(item.label)}</NavLink>)}
      </nav>
      {segment && !category ? <p className="catalog-message">{t('editorialCategoryMissing')}</p> : <ArticleListing category={category} />}
    </div>
  </main>
}

function ArticleListing({ category }: { category?: ArticleCategory }) {
  const { t } = useTranslation()
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number.parseInt(params.get('page') ?? '0', 10) || 0)
  const load = useCallback((signal: AbortSignal) => listArticles(category?.value, page, 12, signal), [category, page])
  const { state, retry } = useApiQuery(load)
  const setPage = (next: number) => setParams(next > 0 ? { page: String(next) } : {})
  return <section aria-labelledby="editorial-feed-heading" className="editorial-feed">
    <h2 className="catalog-section-title mb-5" id="editorial-feed-heading">{t(category?.label ?? 'editorialRecent')}</h2>
    <ArticleFeed state={state.kind === 'loaded' ? { kind: 'loaded', data: state.data.content } : state} retry={retry} />
    {state.kind === 'loaded' && (state.data.totalPages > 1 || page > 0) && <nav className="catalog-pagination" aria-label={t('editorialPages')}>
      <button type="button" className="secondary-button" disabled={page === 0} onClick={() => setPage(page - 1)}>{t('previous')}</button>
      <span className="text-sm">{t('pageOf', { page: page + 1, total: Math.max(1, state.data.totalPages) })}</span>
      <button type="button" className="secondary-button" disabled={page + 1 >= state.data.totalPages} onClick={() => setPage(page + 1)}>{t('next')}</button>
    </nav>}
  </section>
}

export function EditorialArticlePage() {
  const { t } = useTranslation()
  const { articleId = '' } = useParams()
  const load = useCallback((signal: AbortSignal) => getArticle(articleId, signal), [articleId])
  const { state, retry } = useApiQuery(load)
  const article = state.kind === 'loaded' ? state.data : null
  const category = articleCategories.find((item) => item.value === article?.category)
  return <main className="catalog-page catalog-container editorial-detail">
    <Link className="catalog-text-action" to={editorialPath(category)}><ArrowLeft size={18} aria-hidden="true" />{t(category?.label ?? 'editorial')}</Link>
    {state.kind === 'loading' && <p role="status" className="catalog-message">{t('editorialLoading')}</p>}
    {state.kind === 'error' && <div role="alert" className="catalog-message">
      <p>{t('editorialArticleUnavailable')}</p><button type="button" onClick={retry} className="catalog-text-action">{t('retry')}</button>
    </div>}
    {article && <article>
      <header className="editorial-detail-heading">
        <p className="editorial-meta"><span>{category && t(category.label)}</span><ArticleDate value={article.publishedAt} /></p>
        <h1 className="catalog-title">{article.title}</h1>
        <p className="editorial-dek">{article.summary}</p>
      </header>
      {article.coverUrl && <img className="editorial-cover editorial-detail-cover" src={article.coverUrl} alt="" referrerPolicy="no-referrer" />}
      <div className="editorial-body">
        {article.body.split(/\n\s*\n/).filter((part) => part.trim()).map((part, index) => <p key={index}>{part}</p>)}
      </div>
    </article>}
  </main>
}
