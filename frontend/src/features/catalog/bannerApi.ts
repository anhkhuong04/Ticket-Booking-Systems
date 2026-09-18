import { apiClient } from '../../shared/api/apiClient'

export type HomeBanner = {
  id: string
  movieId: string | null
  movieTitle: string | null
  ageRating: string | null
  durationMinutes: number | null
  imageUrl: string
  altText: string | null
  mediaType: 'IMAGE' | 'VIDEO'
  trailerUrl: string | null
  status: 'DRAFT' | 'PUBLISHED' | 'ARCHIVED'
  sortOrder: number
  startsAt: string | null
  endsAt: string | null
  version: number
}

export type BannerPayload = Pick<HomeBanner, 'movieId' | 'imageUrl' | 'altText' | 'mediaType' | 'status' | 'sortOrder' | 'startsAt' | 'endsAt' | 'version'>

export async function getHomeBanners() { return (await apiClient.get<HomeBanner[]>('/api/home/banners')).data }
export async function getAdminBanners() { return (await apiClient.get<HomeBanner[]>('/api/admin/banners')).data }
export async function createBanner(payload: BannerPayload) { return (await apiClient.post<HomeBanner>('/api/admin/banners', payload)).data }
export async function updateBanner(id: string, payload: BannerPayload) { return (await apiClient.put<HomeBanner>(`/api/admin/banners/${id}`, payload)).data }
export async function archiveBanner(id: string) { await apiClient.delete(`/api/admin/banners/${id}`) }
export async function reorderBanners(orderedIds: string[]) { return (await apiClient.put<HomeBanner[]>('/api/admin/banners/order', { orderedIds })).data }
