import { apiClient } from '../../shared/api/apiClient'
export type VoucherPreview = {
  voucherCode: string; subtotal: number; discountAmount: number; serviceFee: number; totalAmount: number; serverNow: string
}
export async function previewVoucher(holdId: string, voucherCode: string): Promise<VoucherPreview> {
  return (await apiClient.post<VoucherPreview>('/api/bookings/voucher-preview', { holdId, voucherCode })).data
}
