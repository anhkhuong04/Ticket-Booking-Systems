import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { StaffScanHistoryPage, StaffTicketLookupPage } from './StaffTicketPages'
import { listStaffScans, lookupStaffTicket, validateTicket } from './scannerApi'

vi.mock('./scannerApi', () => ({
  lookupStaffTicket: vi.fn(),
  listStaffScans: vi.fn(),
  validateTicket: vi.fn(),
}))

beforeEach(() => vi.resetAllMocks())
afterEach(cleanup)

const ticket = {
  ticketCode: 'TKT-ONE', bookingCode: 'LAK-ONE', movieTitle: 'Phim LAK', startAt: '2026-12-06T12:00:00Z',
  auditoriumName: 'Phòng 1', cinemaName: 'LAK Hà Nội', seatLabels: ['A1'],
  status: 'VALID' as const, scannable: true,
}

it('looks up booking codes without scanning until confirmation', async () => {
  const user = userEvent.setup()
  vi.mocked(lookupStaffTicket).mockResolvedValue(ticket)
  vi.mocked(validateTicket).mockResolvedValue({ ...ticket, result: 'VALID', firstScannedAt: ticket.startAt })

  render(<StaffTicketLookupPage />)
  await user.type(screen.getByLabelText('Mã vé hoặc mã đặt vé'), ' LAK-ONE ')
  await user.click(screen.getByRole('button', { name: 'Tra cứu' }))
  const scan = await screen.findByRole('button', { name: 'Xác thực vé' })
  expect(lookupStaffTicket).toHaveBeenCalledWith('LAK-ONE')
  expect(validateTicket).not.toHaveBeenCalled()
  await user.click(scan)
  expect(await screen.findByText('Đã xác thực vé.')).toBeVisible()
  expect(validateTicket).toHaveBeenCalledOnce()
  expect(validateTicket).toHaveBeenCalledWith('TKT-ONE')
  expect(screen.queryByRole('button', { name: 'Xác thực vé' })).toBeNull()
})

it('omits the scan action when the backend reports an inactive scan window', async () => {
  vi.mocked(lookupStaffTicket).mockResolvedValue({ ...ticket, scannable: false })
  render(<StaffTicketLookupPage />)
  fireEvent.change(screen.getByLabelText('Mã vé hoặc mã đặt vé'), { target: { value: 'TKT-ONE' } })
  fireEvent.click(screen.getByRole('button', { name: 'Tra cứu' }))
  expect(await screen.findByText('Chưa thể soát vé tại thời điểm này')).toBeVisible()
  expect(screen.queryByRole('button', { name: 'Xác thực vé' })).toBeNull()
})

it('filters scan history by Vietnam dates and resets pagination', async () => {
  vi.mocked(listStaffScans).mockResolvedValueOnce({
    content: [{ ticketCode: 'TKT-ONE', scannedAt: ticket.startAt, scannerName: 'Nhân viên QA', cinemaName: ticket.cinemaName, result: 'VALID' }],
    page: 1, size: 20, totalPages: 2, totalElements: 21,
  }).mockResolvedValueOnce({ content: [], page: 0, size: 20, totalPages: 0, totalElements: 0 })
  render(<MemoryRouter initialEntries={['/staff/scans?from=2026-12-06&to=2026-12-06&page=1']}><StaffScanHistoryPage /></MemoryRouter>)
  expect(await screen.findByText('TKT-ONE')).toBeVisible()
  expect(screen.getByText('LAK Hà Nội · Nhân viên QA')).toBeVisible()
  expect(screen.getByText('Trang 2')).toBeVisible()
  fireEvent.change(screen.getByLabelText('Từ ngày'), { target: { value: '2026-12-05' } })
  fireEvent.change(screen.getByLabelText('Đến ngày'), { target: { value: '2026-12-05' } })
  fireEvent.click(screen.getByRole('button', { name: 'Lọc' }))
  expect(await screen.findByText('Không có lượt quét trong khoảng ngày này.')).toBeVisible()
  expect(listStaffScans).toHaveBeenLastCalledWith({ from: '2026-12-05', to: '2026-12-05', page: 0 }, expect.any(AbortSignal))
})
