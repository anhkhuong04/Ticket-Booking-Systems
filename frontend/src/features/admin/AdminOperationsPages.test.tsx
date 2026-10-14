import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { AdminRefundsPage, AdminUsersPage } from './AdminOperationsPages'
import { getAdminCinemas, searchOperations, retryRefund } from './adminApi'
vi.mock('./adminApi', () => ({ getAdminCinemas: vi.fn(), searchOperations: vi.fn(), retryRefund: vi.fn(), setUserLocked: vi.fn() }))
vi.mock('../auth/AuthProvider', () => ({ useAuth: () => ({ user: { id: 'self' } }) }))
beforeEach(() => { vi.mocked(getAdminCinemas).mockResolvedValue([]) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('distinguishes loading from empty and provides retry after a failed search', async () => {
  vi.mocked(searchOperations).mockRejectedValueOnce(new Error('internal')).mockResolvedValue({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 })
  render(<MemoryRouter><AdminUsersPage /></MemoryRouter>)
  expect(screen.getByRole('status')).toHaveTextContent('Đang tải')
  const alert = await screen.findByRole('alert')
  expect(alert).not.toHaveTextContent('internal')
  fireEvent.click(within(alert).getByRole('button', { name: 'Thử lại' }))
  expect(await screen.findByText(/Không có dữ liệu phù hợp/)).toBeInTheDocument()
})
it('requires explicit refund confirmation and renders mutation errors inside it', async () => {
  vi.mocked(searchOperations).mockResolvedValue({ content: [{ id: 'refund', bookingCode: 'ORDER-1', cinemaId: 'cinema', cinemaName: 'Cinema', amount: 90000, status: 'REFUND_FAILED', reason: 'CUSTOMER_REQUEST', attemptCount: 1, requestedAt: '2026-10-14T00:00:00Z', refundedAt: null }], page: 0, size: 20, totalElements: 1, totalPages: 1 })
  vi.mocked(retryRefund).mockRejectedValue(new Error('private failure'))
  render(<MemoryRouter><AdminRefundsPage /></MemoryRouter>)
  fireEvent.click(await screen.findByRole('button', { name: 'Gửi lại yêu cầu hoàn' }))
  expect(retryRefund).not.toHaveBeenCalled()
  const dialog = screen.getByRole('dialog')
  fireEvent.click(within(dialog).getByRole('button', { name: 'Gửi lại yêu cầu' }))
  expect(await within(dialog).findByRole('alert')).toHaveTextContent('Không thể hoàn tất')
  expect(retryRefund).toHaveBeenCalledOnce()
})
it('uses server pagination past 200 rows and keeps URL filters', async () => {
  vi.mocked(searchOperations).mockResolvedValue({ content: [], page: 11, size: 20, totalElements: 221, totalPages: 12 })
  render(<MemoryRouter initialEntries={['/admin/users?page=11&size=20&q=test']}><AdminUsersPage /></MemoryRouter>)
  await screen.findByText(/Trang 12\/12/)
  expect(searchOperations).toHaveBeenCalledWith('users', expect.objectContaining({ page: '11', q: 'test' }), expect.any(AbortSignal))
})
