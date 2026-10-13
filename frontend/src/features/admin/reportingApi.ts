import { requestCsv } from '../../shared/api/csvDownload'
import { apiClient } from '../../shared/api/apiClient'
export type ReportTotals = { grossRevenue: number; refundedAmount: number; netRevenue: number; bookings: number; seatsSold: number; soldSeats: number; capacity: number; occupancyPercent: number | null }
export type BreakdownRow = ReportTotals & { key: string; label: string; movieId: string | null; cinemaId: string | null; showtimeId: string | null; startAt: string | null }
export type VoucherTotals = { paidBookings: number; paidSeats: number; discountGranted: number; grossRevenue: number; refundedAmount: number; netRevenue: number; redemptions: number; restorations: number }
export type VoucherReportRow = VoucherTotals & { voucherId: string; code: string }
type Page<T> = { content: T[]; page: number; size: number; totalElements: number; totalPages: number }
export type BreakdownReport = Page<BreakdownRow> & { groupBy: string; totals: ReportTotals; asOf: string }
export type VoucherReport = Page<VoucherReportRow> & { totals: VoucherTotals; asOf: string }
export type ReportMoviePage = Page<{ id: string; title: string }>
export type ReportSearch = { from: string; to: string; cinemaId?: string; movieId?: string; voucherId?: string; groupBy?: string; page: number; size: number; sort: string }
export async function getReportBreakdown(params: ReportSearch) { return (await apiClient.get<BreakdownReport>('/api/admin/reports/breakdown', { params })).data }
export async function getVoucherReport(params: ReportSearch) { return (await apiClient.get<VoucherReport>('/api/admin/reports/vouchers', { params })).data }
export async function getReportMovies(params: { cinemaId?: string; q?: string; page: number; size: number }) { return (await apiClient.get<ReportMoviePage>('/api/admin/reports/movies', { params })).data }

export async function exportReportCsv(params: Omit<ReportSearch, 'page' | 'size'> & { report: 'BREAKDOWN' | 'VOUCHERS' }, signal: AbortSignal) {
  return requestCsv('/api/admin/reports/export', params, signal, params.report === 'BREAKDOWN' ? 'reports-breakdown.csv' : 'reports-vouchers.csv')
}
