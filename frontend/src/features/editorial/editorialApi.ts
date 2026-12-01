import { apiClient } from '../../shared/api/apiClient'

export type ArticleSummary = {
  id: string
  category: 'BLOG'
  title: string
  summary: string
  coverUrl: string | null
  publishedAt: string | null
}
export type Article = ArticleSummary & { body: string; sourceUrl: string | null; version: number }
export type ArticleWrite = Omit<Article, 'id' | 'publishedAt'> & { published: boolean }
type ArticlePage = { content: ArticleSummary[]; page: number; size: number; totalElements: number; totalPages: number }

const publicPath = '/api/editorial/articles'
const adminPath = '/api/admin/editorial/articles'

export const editorialPath = '/goc-dien-anh'

export async function listArticles(page: number, size: number, signal: AbortSignal) {
  return (await apiClient.get<ArticlePage>(publicPath, { params: { page, size }, signal })).data
}

export async function getArticle(id: string, signal: AbortSignal) {
  return (await apiClient.get<Article>(`${publicPath}/${encodeURIComponent(id)}`, { signal })).data
}

export async function listAdminArticles(page: number, signal: AbortSignal) {
  return (await apiClient.get<ArticlePage>(adminPath, { params: { page }, signal })).data
}

export async function getAdminArticle(id: string, signal: AbortSignal) {
  return (await apiClient.get<Article>(`${adminPath}/${encodeURIComponent(id)}`, { signal })).data
}

export async function saveArticle(input: ArticleWrite, id?: string) {
  return id
    ? (await apiClient.put<Article>(`${adminPath}/${encodeURIComponent(id)}`, input)).data
    : (await apiClient.post<Article>(adminPath, input)).data
}
