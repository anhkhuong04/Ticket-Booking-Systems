import { afterEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { BookingDetailDrawer } from './BookingDetailDrawer'
import { getBookingDetail } from './operationsApi'
vi.mock('./operationsApi', () => ({ getBookingDetail: vi.fn() }))
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('retries a scoped detail request and displays only safe read-only fields', async () => {
  vi.mocked(getBookingDetail).mockRejectedValueOnce(new Error('private payload')).mockResolvedValue({ booking: { id: 'booking', bookingCode: 'ORDER-1', customerName: 'Khách mẫu', customerEmail: 'customer@example.test', cinemaId: 'cinema', cinemaName: 'Chi nhánh mẫu', movieTitle: 'Phim mẫu', startAt: '2026-11-01T03:00:00Z', totalAmount: 90000, status: 'PAID', createdAt: '2026-10-14T00:00:00Z' }, subtotal: 100000, discountAmount: 10000, serviceFee: 0, seats: [{ label: 'A1', type: 'STANDARD', unitPrice: 100000 }], payments: [], refunds: [], morePayments: false, moreRefunds: false, ticketStatuses: ['VALID'] })
  render(<MemoryRouter><BookingDetailDrawer bookingCode="ORDER-1" onClose={vi.fn()} /></MemoryRouter>)
  const alert = await screen.findByRole('alert')
  expect(alert).not.toHaveTextContent('private payload')
  fireEvent.click(within(alert).getByRole('button', { name: 'Thử lại' }))
  expect(await screen.findByText('Phim mẫu')).toBeInTheDocument()
  expect(getBookingDetail).toHaveBeenCalledWith('ORDER-1', expect.any(AbortSignal))
  expect(screen.getByText('Vé hợp lệ')).toBeInTheDocument()
  expect(screen.queryByRole('textbox')).not.toBeInTheDocument()
  expect(screen.queryByText(/QR|signature|token/i)).not.toBeInTheDocument()
})
