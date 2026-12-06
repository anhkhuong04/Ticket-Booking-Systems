import { apiClient } from '../../shared/api/apiClient'

export type TicketScanResult = {
  result: 'VALID' | 'USED'
  ticketCode: string
  movieTitle: string
  cinemaName: string
  auditoriumName: string
  startAt: string
  seatLabels: string[]
  firstScannedAt: string
}

export async function validateTicket(code: string): Promise<TicketScanResult> {
  const response = await apiClient.post<TicketScanResult>('/api/tickets/validate', { code })
  return response.data
}

export type StaffTicket = {
  ticketCode: string
  bookingCode: string
  movieTitle: string
  startAt: string
  auditoriumName: string
  cinemaName: string
  seatLabels: string[]
  status: 'VALID' | 'USED' | 'CANCELLED'
  scannable: boolean
}

export type StaffScanPage = {
  content: { ticketCode: string; scannedAt: string; scannerName: string; cinemaName: string; result: 'VALID' }[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export async function lookupStaffTicket(code: string): Promise<StaffTicket> {
  return (await apiClient.post<StaffTicket>('/api/staff/tickets/lookup', { code })).data
}

export async function listStaffScans(params: { from: string; to: string; page: number }, signal: AbortSignal): Promise<StaffScanPage> {
  return (await apiClient.get<StaffScanPage>('/api/staff/scans', { params, signal })).data
}
