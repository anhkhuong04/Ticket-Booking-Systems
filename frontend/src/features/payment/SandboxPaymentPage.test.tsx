import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StrictMode } from 'react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, expect, it, vi } from 'vitest'
import { apiClient, setAccessToken } from '../../shared/api/apiClient'
import { AuthProvider } from '../auth/AuthProvider'
import { ProtectedRoute } from '../auth/ProtectedRoute'
import { MyTicketsPage, TicketDetailPage } from '../ticketing/TicketPages'
import { PaymentResultPage } from './PaymentResultPage'
import { SandboxPaymentPage } from './SandboxPaymentPage'
import type { Payment } from './paymentApi'

vi.mock('qrcode', () => ({ toDataURL: vi.fn().mockResolvedValue('data:image/png;base64,qr') }))

const pendingPayment: Payment = {
  id: 'payment-1', bookingCode: 'LAK-ABC123', bookingStatus: 'PENDING_PAYMENT', provider: 'sandbox',
  amount: 90_000, currency: 'VND', status: 'INITIATED', paymentUrl: null, paidAt: null,
  expiresAt: '2026-01-01T10:05:00Z', serverNow: '2026-01-01T10:00:00Z',
}
const ticket = {
  id: 'ticket-1', bookingId: 'booking-1', ticketCode: 'TKT-123', ticketStatus: 'VALID', status: 'VALID',
  bookingCode: pendingPayment.bookingCode, bookingStatus: 'PAID', movieTitle: 'Phim thử nghiệm',
  posterUrl: null, cinemaName: 'LAK', auditoriumName: 'Phòng 1', startAt: '2099-01-01T10:00:00Z',
  seatLabels: ['A1'], qrPayload: 'test-owner-qr', canResumePayment: false, showtimeStatus: 'SCHEDULED',
}
const simulationPath = '/api/payments/sandbox/payment-1/simulation'
const statusPath = '/api/payments/payment-1/status'

function renderFlow(path = '/payments/sandbox?paymentId=payment-1&amount=1&status=success') {
  render(<MemoryRouter initialEntries={[path]}><Routes>
    <Route path="/payments/sandbox" element={<SandboxPaymentPage />} />
    <Route path="/payments/:paymentId/result" element={<PaymentResultPage />} />
    <Route path="/me/tickets" element={<MyTicketsPage />} />
    <Route path="/tickets/:ticketCode" element={<TicketDetailPage />} />
  </Routes></MemoryRouter>)
}

afterEach(() => {
  cleanup()
  setAccessToken()
  vi.restoreAllMocks()
})

it('restores the customer session once when the checkout redirect reloads in development', async () => {
  vi.spyOn(apiClient, 'get').mockImplementation(async (path) => {
    if (path === '/api/auth/csrf') return {}
    if (path === simulationPath) return { data: pendingPayment }
    throw new Error(`Unexpected API request ${path}`)
  })
  const post = vi.spyOn(apiClient, 'post').mockResolvedValue({
    data: { accessToken: 'test-token', user: { id: 'customer-1', roles: ['CUSTOMER'] } },
  })
  render(<StrictMode><MemoryRouter initialEntries={['/payments/sandbox?paymentId=payment-1']}>
    <AuthProvider><Routes>
      <Route element={<ProtectedRoute roles={['CUSTOMER']} />}>
        <Route path="/payments/sandbox" element={<SandboxPaymentPage />} />
      </Route>
    </Routes></AuthProvider>
  </MemoryRouter></StrictMode>)

  expect(await screen.findByRole('button', { name: 'Xác nhận thanh toán mô phỏng' })).toBeInTheDocument()
  expect(post).toHaveBeenCalledExactlyOnceWith('/api/auth/refresh')
})

it('reads server data, submits only the payment ID and follows verified status to the owner QR', async () => {
  const user = userEvent.setup()
  const get = vi.spyOn(apiClient, 'get').mockImplementation(async (path) => {
    if (path === simulationPath) return { data: pendingPayment }
    if (path === statusPath) return { data: { ...pendingPayment, status: 'SUCCESS', bookingStatus: 'PAID' } }
    if (path === '/api/me/bookings') return { data: [ticket] }
    if (path === '/api/tickets/TKT-123') return { data: ticket }
    throw new Error(`Unexpected API request ${path}`)
  })
  const post = vi.spyOn(apiClient, 'post').mockResolvedValue({ status: 204 })
  renderFlow()

  const confirm = await screen.findByRole('button', { name: 'Xác nhận thanh toán mô phỏng' })
  expect(screen.getByText(/90\.000/)).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Xem vé' })).not.toBeInTheDocument()
  await user.click(confirm)
  expect(post).toHaveBeenCalledExactlyOnceWith(simulationPath)

  await user.click(await screen.findByRole('link', { name: 'Xem vé' }))
  expect(get).toHaveBeenCalledWith(statusPath)
  await user.click(await screen.findByRole('link', { name: 'Xem vé' }))
  expect(await screen.findByRole('img', { name: 'Mã QR vé TKT-123' })).toBeInTheDocument()
  expect(get).toHaveBeenCalledWith('/api/tickets/TKT-123')
})

it('keeps ticket access hidden if the result API still reports pending after simulation', async () => {
  const user = userEvent.setup()
  vi.spyOn(apiClient, 'get').mockResolvedValue({ data: pendingPayment })
  vi.spyOn(apiClient, 'post').mockResolvedValue({ status: 204 })
  renderFlow()

  await user.click(await screen.findByRole('button', { name: 'Xác nhận thanh toán mô phỏng' }))
  expect(await screen.findByRole('heading', { name: 'Đang xác nhận thanh toán' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Xem vé' })).not.toBeInTheDocument()
  expect(screen.queryByRole('img', { name: /mã qr/i })).not.toBeInTheDocument()
})

it('does not offer simulation after the deadline reported by the backend', async () => {
  vi.spyOn(apiClient, 'get').mockResolvedValue({ data: { ...pendingPayment, serverNow: pendingPayment.expiresAt } })
  const post = vi.spyOn(apiClient, 'post')
  renderFlow()

  expect(await screen.findByText(/giao dịch đã kết thúc hoặc hết hạn/i)).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Xác nhận thanh toán mô phỏng' })).not.toBeInTheDocument()
  expect(post).not.toHaveBeenCalled()
})
