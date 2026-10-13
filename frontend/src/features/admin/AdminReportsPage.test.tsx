import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import i18n from '../../i18n'
import { AdminReportsPage } from './AdminReportsPage'
import { getReportBreakdown, getVoucherReport, getReportMovies } from './reportingApi'
import { getAdminCinemas } from './adminApi'
vi.mock('./reportingApi', () => ({ getReportBreakdown: vi.fn(), getVoucherReport: vi.fn(), getReportMovies: vi.fn() }))
vi.mock('./adminApi', () => ({ getAdminCinemas: vi.fn() }))
vi.mock('../auth/AuthProvider', () => ({ useAuth: () => ({ user: { roles: ['CINEMA_MANAGER'] } }) }))
const totals = { grossRevenue: 100, refundedAmount: 200, netRevenue: -100, bookings: 4, seatsSold: 9, soldSeats: 0, capacity: 0, occupancyPercent: null }
const response = { groupBy: 'DAY', totals, asOf: '2026-10-14T01:00:00Z', content: [{ ...totals, key: '2026-10-14', label: '2026-10-14', startAt: null, movieId: null, cinemaId: null, showtimeId: null, grossRevenue: 10, refundedAmount: 0, netRevenue: 10 }], page: 0, size: 20, totalElements: 21, totalPages: 2 }
function mount() { return render(<MemoryRouter initialEntries={['/admin/reports?from=2026-10-14&to=2026-10-14']}><AdminReportsPage /></MemoryRouter>) }
beforeEach(async () => {
  await i18n.changeLanguage('en')
  vi.mocked(getReportBreakdown).mockResolvedValue(response)
  vi.mocked(getReportMovies).mockResolvedValue({ content: [{ id: 'movie-1', title: 'Historical movie' }], page: 0, size: 100, totalElements: 1, totalPages: 1 })
  vi.mocked(getAdminCinemas).mockResolvedValue([{ id: 'cinema-1', name: 'Assigned cinema', address: '', city: '', timezone: 'Asia/Ho_Chi_Minh', status: 'ACTIVE', auditoriumCount: 1 }])
  vi.mocked(getVoucherReport).mockResolvedValue({ totals: { paidBookings: 2, paidSeats: 3, discountGranted: 10000, grossRevenue: 90000, refundedAmount: 0, netRevenue: 90000, redemptions: 7, restorations: 3 }, asOf: response.asOf, content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
})
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('shows server totals including negative net and undefined occupancy independently of the page', async () => {
  mount()
  const kpi = await screen.findByRole('region', { name: 'Period totals' })
  expect(within(kpi).getByText(/-.*100/)).toBeInTheDocument()
  expect(within(kpi).getByText('—')).toBeInTheDocument()
  vi.mocked(getReportBreakdown).mockResolvedValue({ ...response, page: 1 })
  fireEvent.click(screen.getByRole('button', { name: 'Next' }))
  await waitFor(() => expect(getReportBreakdown).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1, from: '2026-10-14', to: '2026-10-14' })))
  expect(within(await screen.findByRole('region', { name: 'Period totals' })).getByText(/-.*100/)).toBeInTheDocument()
  expect(screen.queryByText(/does not match/)).not.toBeInTheDocument()
})
it('uses scoped options and persists date/cinema/movie/group filters in requests', async () => {
  mount()
  await screen.findByRole('option', { name: 'Historical movie' })
  expect(screen.getAllByRole('option', { name: 'Assigned cinema' })).toHaveLength(1)
  fireEvent.change(screen.getByLabelText('From date'), { target: { value: '2026-10-13' } })
  fireEvent.change(screen.getByLabelText('Cinema'), { target: { value: 'cinema-1' } })
  await screen.findByRole('option', { name: 'Historical movie' })
  fireEvent.change(screen.getByLabelText('Movie'), { target: { value: 'movie-1' } })
  fireEvent.change(screen.getByLabelText('Group by'), { target: { value: 'MOVIE' } })
  fireEvent.click(screen.getByRole('button', { name: 'Apply filters' }))
  await waitFor(() => expect(getReportBreakdown).toHaveBeenLastCalledWith(expect.objectContaining({ from: '2026-10-13', cinemaId: 'cinema-1', movieId: 'movie-1', groupBy: 'MOVIE', page: 0 })))
})
it('labels payment and quota lifecycle separately and omits occupancy on the voucher tab', async () => {
  mount(); await screen.findByRole('region', { name: 'Period totals' })
  fireEvent.click(screen.getByRole('tab', { name: 'Voucher report' }))
  const kpi = await screen.findByRole('region', { name: 'Period totals' })
  expect(within(kpi).getByText('Redemptions (redeemedAt)')).toBeInTheDocument()
  expect(within(kpi).getByText('Restorations (restoredAt)')).toBeInTheDocument()
  expect(within(kpi).queryByText(/Occupancy/)).not.toBeInTheDocument()
  expect(getVoucherReport).toHaveBeenCalledWith(expect.objectContaining({ from: '2026-10-14', page: 0 }))
})
it('rejects invalid date ranges and handles safe errors, retry and empty results', async () => {
  vi.mocked(getReportBreakdown).mockRejectedValueOnce(new Error('private SQL'))
  mount(); expect(await screen.findByText('Unable to load report.')).toBeInTheDocument()
  expect(screen.queryByText('private SQL')).not.toBeInTheDocument()
  vi.mocked(getReportBreakdown).mockResolvedValue({ ...response, content: [], totalElements: 0, totalPages: 0 })
  fireEvent.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByText('No rows for these filters.')).toBeInTheDocument()
  const calls=vi.mocked(getReportBreakdown).mock.calls.length
  fireEvent.change(screen.getByLabelText('From date'), { target: { value: '2025-01-01' } })
  fireEvent.click(screen.getByRole('button', { name: 'Apply filters' }))
  expect(await screen.findByText('Choose a valid range of at most 366 days.')).toBeInTheDocument()
  expect(getReportBreakdown).toHaveBeenCalledTimes(calls)
})
it('ignores late responses from older filters', async () => {
  let resolve: ((value: typeof response) => void) | undefined
  vi.mocked(getReportBreakdown).mockImplementationOnce(() => new Promise(done => { resolve=done }))
  mount(); await screen.findByRole('option', { name: 'Historical movie' })
  vi.mocked(getReportBreakdown).mockResolvedValue({ ...response, totals: { ...totals, grossRevenue: 1000, refundedAmount: 223, netRevenue: 777 } })
  fireEvent.change(screen.getByLabelText('From date'), { target: { value: '2026-10-15' } })
  fireEvent.change(screen.getByLabelText('Through date'), { target: { value: '2026-10-15' } })
  fireEvent.click(screen.getByRole('button', { name: 'Apply filters' }))
  const kpi = await screen.findByRole('region', { name: 'Period totals' })
  expect(within(kpi).getByText(/777/)).toBeInTheDocument()
  resolve?.(response)
  await waitFor(() => expect(within(screen.getByRole('region', { name: 'Period totals' })).getByText(/777/)).toBeInTheDocument())
})
it('supports keyboard tabs and a mobile filter drawer with focus return', async () => {
  mount(); await screen.findByRole('region', { name: 'Period totals' })
  const tab = screen.getByRole('tab', { name: 'Revenue breakdown' })
  tab.focus(); fireEvent.keyDown(tab, { key: 'ArrowRight' })
  expect(screen.getByRole('tab', { name: 'Voucher report' })).toHaveFocus()
  await waitFor(() => expect(getVoucherReport).toHaveBeenCalled())
  const trigger = screen.getByRole('button', { name: 'Filters' })
  trigger.focus(); fireEvent.click(trigger)
  expect(within(screen.getByRole('dialog')).getByLabelText('From date')).toBeInTheDocument()
  fireEvent.keyDown(document, { key: 'Escape' })
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(trigger).toHaveFocus()
})
it('keeps a marked snapshot on network errors and removes it when scope is denied', async () => {
  mount(); await screen.findByRole('region', { name: 'Period totals' })
  vi.mocked(getReportBreakdown).mockRejectedValueOnce(new Error('offline'))
  fireEvent.click(screen.getByRole('button', { name: 'Refresh' }))
  expect(await screen.findByText(/Showing the last successful snapshot/)).toBeInTheDocument()
  expect(screen.getByRole('region', { name: 'Period totals' })).toBeInTheDocument()
  vi.mocked(getReportBreakdown).mockRejectedValueOnce({ isAxiosError: true, response: { status: 403 } })
  fireEvent.click(screen.getByRole('button', { name: 'Try again' }))
  await waitFor(() => expect(screen.queryByRole('region', { name: 'Period totals' })).not.toBeInTheDocument())
})
