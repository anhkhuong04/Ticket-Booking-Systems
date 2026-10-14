import { afterEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { ShowtimeForm } from './ShowtimeForm'
import { createShowtime, previewShowtime } from './adminApi'
vi.mock('./adminApi', () => ({ previewShowtime: vi.fn(), createShowtime: vi.fn() }))
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('displays server prices with sources and invalidates the preview when inputs change', async () => {
  vi.mocked(previewShowtime).mockResolvedValue({ endAt: '2026-11-01T05:00:00Z', salesCloseAt: '2026-11-01T02:55:00Z', prices: [{ seatType: 'STANDARD', amount: 91234, source: 'SYSTEM_PROFILE' }] })
  render(<ShowtimeForm rooms={[{ id: 'room', cinemaId: 'cinema', name: 'Phòng 1', status: 'ACTIVE', screenFormat: '2D', cleanupMinutes: 15 }]} movies={[{ id: 'movie', title: 'Phim mẫu', durationMinutes: 90, status: 'NOW_SHOWING' }]} date="2026-11-01" />)
  fireEvent.change(screen.getByLabelText('Phim'), { target: { value: 'movie' } })
  fireEvent.change(screen.getByLabelText('Phòng chiếu'), { target: { value: 'room' } })
  fireEvent.change(screen.getByLabelText('Giờ Việt Nam'), { target: { value: '10:00' } })
  fireEvent.click(screen.getByRole('button', { name: 'Xem trước giá' }))
  expect(await screen.findByText('Bảng giá hệ thống')).toBeInTheDocument()
  expect(previewShowtime).toHaveBeenCalledWith(expect.objectContaining({ startAt: '2026-11-01T03:00:00.000Z', priceOverrides: {} }))
  expect(createShowtime).not.toHaveBeenCalled()
  fireEvent.change(screen.getByLabelText('Ghế VIP · VND'), { target: { value: '200000' } })
  await waitFor(() => expect(screen.queryByLabelText('Kết quả xem trước giá')).not.toBeInTheDocument())
})
