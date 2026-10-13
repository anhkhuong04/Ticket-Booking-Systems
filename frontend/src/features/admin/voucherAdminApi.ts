import { apiClient } from '../../shared/api/apiClient'
import { isAxiosError } from 'axios'

export type VoucherWrite = {
  code: string; discountType: 'FIXED' | 'PERCENT'; discountValue: number; minOrderAmount: number
  maxDiscountAmount: number | null; startsAt: string | null; endsAt: string | null
  usageLimit: number | null; perUserLimit: number | null; status: 'ACTIVE' | 'INACTIVE'
  movieIds: string[]; cinemaIds: string[]; version: number
}
export type VoucherAdminView = VoucherWrite & {
  id: string; usageCount: number; hasRedemptions: boolean; createdAt: string; updatedAt: string
}
export type VoucherPage = { content: VoucherAdminView[]; page: number; size: number; totalElements: number; totalPages: number }
export type VoucherSearch = { q?: string; status?: string; from?: string; to?: string; page: number; size: number; sort: string }
const path = '/api/admin/vouchers'
export async function searchVouchers(params: VoucherSearch) { return (await apiClient.get<VoucherPage>(path, { params })).data }
export async function findVoucher(id: string) { return (await apiClient.get<VoucherAdminView>(`${path}/${encodeURIComponent(id)}`)).data }
export async function createVoucher(payload: VoucherWrite) { return (await apiClient.post<VoucherAdminView>(path, payload)).data }
export async function updateVoucher(id: string, payload: VoucherWrite) { return (await apiClient.put<VoucherAdminView>(`${path}/${encodeURIComponent(id)}`, payload)).data }
export async function setVoucherStatus(id: string, version: number, status: VoucherWrite['status']) {
  return (await apiClient.put<VoucherAdminView>(`${path}/${encodeURIComponent(id)}/status`, { version, status })).data
}
export function voucherErrorCode(error: unknown): string | undefined {
  return isAxiosError<{ code?: string }>(error) ? error.response?.data?.code : undefined
}
