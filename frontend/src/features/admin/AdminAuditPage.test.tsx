import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import i18n from '../../i18n'
import { AdminAuditPage } from './AdminAuditPage'
import { exportAuditCsv, findAuditLog, searchAuditLogs } from './auditApi'
import { getAdminCinemas } from './adminApi'
vi.mock('./auditApi', () => ({ exportAuditCsv: vi.fn(), findAuditLog: vi.fn(), searchAuditLogs: vi.fn() }))
vi.mock('../../shared/api/csvDownload', async importOriginal => ({ ...await importOriginal<typeof import('../../shared/api/csvDownload')>(), saveCsv: vi.fn() }))
vi.mock('./adminApi', () => ({ getAdminCinemas: vi.fn() }))
vi.mock('../auth/AuthProvider', () => ({ useAuth: () => ({ user: { roles: ['CINEMA_MANAGER'] } }) }))
const row = { id: 'log-1', actorId: 'actor-1', action: 'SHOWTIME_CANCELLED', entityType: 'showtime', entityId: 'showtime-1', scopeType: 'CINEMA' as const, cinemaId: 'cinema-1', requestId: 'request-1', createdAt: '2026-10-13T00:00:00Z', metadata: { beforeStatus: 'SCHEDULED', afterStatus: 'CANCELLED' } }
beforeEach(async () => { await i18n.changeLanguage('en'); vi.mocked(searchAuditLogs).mockResolvedValue({ content: [row], page: 0, size: 20, totalElements: 21, totalPages: 2 }); vi.mocked(findAuditLog).mockResolvedValue(row); vi.mocked(getAdminCinemas).mockResolvedValue([{ id: 'cinema-1', name: 'Assigned cinema', address: '', city: '', timezone: 'Asia/Ho_Chi_Minh', status: 'ACTIVE', auditoriumCount: 1 }]) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('uses URL filters, scoped cinema options, pagination and a read-only detail drawer', async () => {
  render(<MemoryRouter initialEntries={['/admin/audit?requestId=request-1&from=2026-10-01T00:00:00Z&to=2026-10-14T00:00:00Z']}><AdminAuditPage /></MemoryRouter>)
  const trigger = await screen.findByRole('button', { name: 'View log-1' })
  expect(searchAuditLogs).toHaveBeenCalledWith(expect.objectContaining({ requestId: 'request-1', page: 0 }))
  expect(await screen.findByRole('option', { name: 'Assigned cinema' })).toBeInTheDocument()
  trigger.focus(); fireEvent.click(trigger)
  const detail = await screen.findByRole('dialog')
  expect(await within(detail).findByText('CANCELLED')).toBeInTheDocument()
  expect(within(detail).queryByRole('button', { name: 'Save' })).not.toBeInTheDocument()
  fireEvent.keyDown(document, { key: 'Escape' })
  expect(trigger).toHaveFocus()
  fireEvent.click(screen.getByRole('button', { name: 'Next' }))
  await waitFor(() => expect(searchAuditLogs).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1, requestId: 'request-1' })))
})
it('shows safe errors, retry and empty states', async () => {
  vi.mocked(searchAuditLogs).mockRejectedValueOnce(new Error('private SQL'))
  render(<MemoryRouter><AdminAuditPage /></MemoryRouter>)
  expect(await screen.findByRole('alert')).not.toHaveTextContent('private SQL')
  vi.mocked(searchAuditLogs).mockResolvedValue({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
  fireEvent.click(screen.getByRole('button', { name: 'Try again' }))
  expect(await screen.findByText('No matching audit events.')).toBeInTheDocument()
})

it('exports the complete applied audit predicate without page or size', async () => {
  vi.mocked(exportAuditCsv).mockResolvedValue({ blob: new Blob(['csv']), filename: 'audit-logs.csv' })
  render(<MemoryRouter initialEntries={['/admin/audit?from=2026-10-01T00:00:00Z&to=2026-10-14T00:00:00Z&cinemaId=cinema-1&action=SHOWTIME_CANCELLED&actorId=actor-1&entityType=showtime&entityId=showtime-1&requestId=request-1&page=2']}><AdminAuditPage /></MemoryRouter>)
  await waitFor(() => expect(screen.getByRole('button', { name: 'Export CSV' })).toBeEnabled())
  fireEvent.click(screen.getByRole('button', { name: 'Export CSV' }))
  await waitFor(() => expect(exportAuditCsv).toHaveBeenCalledWith({ from: '2026-10-01T00:00:00Z', to: '2026-10-14T00:00:00Z', cinemaId: 'cinema-1', action: 'SHOWTIME_CANCELLED', actorId: 'actor-1', entityType: 'showtime', entityId: 'showtime-1', requestId: 'request-1' }, expect.any(AbortSignal)))
})
