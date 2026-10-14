import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Link, MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { apiClient } from '../../shared/api/apiClient'
import i18n from '../../i18n'
import { AdminReportsPage } from './AdminReportsPage'
import { AdminAuditPage } from './AdminAuditPage'

// The real page, API and CSV boundary are composed here. Only HTTP and browser download are replaced.
vi.mock('../../shared/api/apiClient', () => ({ apiClient: { get: vi.fn() } }))
vi.mock('../auth/AuthProvider', () => ({ useAuth: () => ({ user: { roles: ['CINEMA_MANAGER'] } }) }))
const totals = { paidBookings: 0, paidSeats: 0, discountGranted: 0, grossRevenue: 0, refundedAmount: 70000, netRevenue: -70000, redemptions: 0, restorations: 1 }
const log = { id: 'log-1', actorId: 'actor-1', action: 'VOUCHER_QUOTA_RESTORED', entityType: 'voucher', entityId: 'voucher-1', scopeType: 'CINEMA', cinemaId: 'cinema-1', requestId: 'journey-request', createdAt: '2026-10-13T17:30:00Z', metadata: { restorationReason: 'REFUND_REQUESTED', bookingId: 'booking-1' } }
const download = vi.fn<(blob: Blob | MediaSource) => string>()
const revoke = vi.fn<(url: string) => void>()
beforeEach(async () => {
  await i18n.changeLanguage('en')
  download.mockReturnValue('blob:journey')
  vi.stubGlobal('URL', class extends URL { static createObjectURL = download; static revokeObjectURL = revoke })
  vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {})
  vi.mocked(apiClient.get).mockImplementation(async path => {
    switch (path) {
      case '/api/admin/cinemas': return { data: [{ id: 'cinema-1', name: 'Assigned cinema', status: 'ACTIVE' }] }
      case '/api/admin/reports/movies': return { data: { content: [{ id: 'movie-1', title: 'Historical movie' }], page: 0, totalPages: 1 } }
      case '/api/admin/reports/vouchers': return { data: { content: [{ voucherId: 'voucher-1', code: 'JOURNEY20', ...totals }], totals, asOf: log.createdAt, page: 0, totalElements: 1, totalPages: 1 } }
      case '/api/admin/audit-logs': return { data: { content: [log], page: 0, totalElements: 1, totalPages: 1 } }
      case '/api/admin/audit-logs/log-1': return { data: log }
      case '/api/admin/reports/export': case '/api/admin/audit-logs/export':
        return { data: new Blob(['\ufeff"code","netRevenue"\r\n"JOURNEY20",-70000\r\n'], { type: 'text/csv' }), headers: { 'content-type': 'text/csv;charset=UTF-8' } }
      default: throw new Error(`Unexpected HTTP path ${path}`)
    }
  })
})
afterEach(() => { cleanup(); vi.restoreAllMocks(); vi.resetAllMocks(); vi.unstubAllGlobals() })
function mount() {
  return render(<MemoryRouter initialEntries={['/admin/reports?report=VOUCHERS&from=2026-10-14&to=2026-10-14&cinemaId=cinema-1&movieId=movie-1&voucherId=voucher-1&page=2']}>
    <Link to="/admin/audit?from=2026-10-13T17:00:00Z&to=2026-10-14T17:00:00Z&cinemaId=cinema-1&entityId=voucher-1&requestId=journey-request">Trace audit</Link>
    <Routes><Route path="/admin/reports" element={<AdminReportsPage />} /><Route path="/admin/audit" element={<AdminAuditPage />} /></Routes>
  </MemoryRouter>)
}
it('follows a refund-period report through scoped CSV, audit detail and audit CSV using real API adapters', async () => {
  const user = userEvent.setup(); mount()
  const kpi = await screen.findByRole('region', { name: 'Period totals' })
  expect(within(kpi).getByText(/-.*70,000/)).toBeInTheDocument()
  await user.click(screen.getByRole('button', { name: 'Export CSV' }))
  await waitFor(() => expect(download).toHaveBeenCalledOnce())
  expect(apiClient.get).toHaveBeenCalledWith('/api/admin/reports/export', expect.objectContaining({ params: { report: 'VOUCHERS', from: '2026-10-14', to: '2026-10-14', cinemaId: 'cinema-1', movieId: 'movie-1', voucherId: 'voucher-1', groupBy: 'DAY', sort: 'key,asc' }, responseType: 'blob', signal: expect.any(AbortSignal) }))
  expect(revoke).toHaveBeenCalledWith('blob:journey')
  await user.click(screen.getByRole('link', { name: 'Trace audit' }))
  const detail = await screen.findByRole('button', { name: 'View log-1' })
  expect(screen.getByText(/14\/10\/2026.*00:30/)).toBeInTheDocument()
  detail.focus(); await user.keyboard('{Enter}')
  const drawer = await screen.findByRole('dialog')
  expect(await within(drawer).findByText('REFUND_REQUESTED')).toBeInTheDocument()
  await user.keyboard('{Escape}'); expect(detail).toHaveFocus()
  await user.click(screen.getByRole('button', { name: 'Export CSV' }))
  await waitFor(() => expect(download).toHaveBeenCalledTimes(2))
  expect(apiClient.get).toHaveBeenCalledWith('/api/admin/audit-logs/export', expect.objectContaining({ params: expect.objectContaining({ cinemaId: 'cinema-1', entityId: 'voucher-1', requestId: 'journey-request', from: '2026-10-13T17:00:00Z', to: '2026-10-14T17:00:00Z' }) }))
  expect(revoke).toHaveBeenCalledTimes(2)
})
it('never downloads a JSON error and retries the same complete report predicate', async () => {
  const transport = vi.mocked(apiClient.get).getMockImplementation()
  let once = true
  vi.mocked(apiClient.get).mockImplementation(async (path, options) => {
    if (path === '/api/admin/reports/export' && once) {
      once = false
      const body = '{"code":"EXPORT_LIMIT_EXCEEDED","message":"private database details"}'
      const blob = new Blob([body], { type: 'application/json' })
      Object.defineProperty(blob, 'text', { value: async () => body })
      throw { isAxiosError: true, response: { status: 422, data: blob } }
    }
    if (!transport) throw new Error('Missing test transport')
    return transport(path, options)
  })
  mount(); await screen.findByRole('region', { name: 'Period totals' })
  fireEvent.click(screen.getByRole('button', { name: 'Export CSV' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('More than 10,000 rows.')
  expect(download).not.toHaveBeenCalled(); expect(screen.queryByText('private database details')).not.toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'Retry CSV export' }))
  await waitFor(() => expect(download).toHaveBeenCalledOnce())
  const exports = vi.mocked(apiClient.get).mock.calls.filter(([path]) => path === '/api/admin/reports/export')
  expect(exports).toHaveLength(2); expect(exports[1][1]?.params).toEqual(exports[0][1]?.params)
  expect(exports[1][1]?.params).not.toHaveProperty('page'); expect(exports[1][1]?.params).not.toHaveProperty('size')
})
