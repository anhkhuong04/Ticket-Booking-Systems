import { apiClient } from '../../shared/api/apiClient'
import type { AdminBookingRow, AdminPaymentRow, AdminRefundRow } from './adminApi'

export type AdminBookingDetail = {
  booking: AdminBookingRow; subtotal: number; discountAmount: number; serviceFee: number
  seats: { label: string; type: string; unitPrice: number }[]
  payments: AdminPaymentRow[]; refunds: AdminRefundRow[]; morePayments: boolean; moreRefunds: boolean; ticketStatuses: string[]
}
export async function getBookingDetail(bookingCode: string, signal: AbortSignal) {
  return (await apiClient.get<AdminBookingDetail>('/api/admin/booking-details', { params: { bookingCode }, signal })).data
}
