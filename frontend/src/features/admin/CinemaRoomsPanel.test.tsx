import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { CinemaRoomsPanel } from './CinemaRoomsPanel'
import { getAuditoriums, saveSeats } from './adminApi'
import { getRoomLayout, type RoomLayout } from './branchApi'

vi.mock('./adminApi', () => ({ getAuditoriums: vi.fn(), saveSeats: vi.fn(), createAuditorium: vi.fn() }))
vi.mock('./branchApi', () => ({ getRoomLayout: vi.fn(), updateRoom: vi.fn() }))
const rooms = ['one', 'two'].map(id => ({ id, cinemaId: 'cinema', name: `Phòng ${id}`, status: 'ACTIVE' as const, cleanupMinutes: 15, screenFormat: '2D' }))
const layout: RoomLayout = { room: rooms[1], seats: [{ rowLabel: 'B', seatNumber: 1, seatType: 'VIP', pairKey: null, status: 'ACTIVE' }], mutable: false }
beforeEach(() => { vi.mocked(getAuditoriums).mockResolvedValue(rooms) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('ignores a stale room response and explains the read only restriction before editing', async () => {
  let resolveFirst: (value: RoomLayout) => void = () => {}
  vi.mocked(getRoomLayout).mockImplementationOnce(() => new Promise(resolve => { resolveFirst = resolve })).mockResolvedValue(layout)
  render(<MemoryRouter><CinemaRoomsPanel cinemaId="cinema" /></MemoryRouter>)
  fireEvent.click(await screen.findByRole('button', { name: /Phòng two/ }))
  expect(await screen.findByText(/Chỉ xem: phòng đã có suất chiếu/)).toBeInTheDocument()
  await act(async () => resolveFirst({ ...layout, room: rooms[0], mutable: true }))
  expect(screen.getByRole('region', { name: 'Sơ đồ Phòng two' })).toBeInTheDocument()
  expect(screen.queryByRole('button', { name: 'Lưu sơ đồ' })).not.toBeInTheDocument()
  expect(getRoomLayout).toHaveBeenCalledWith('two', expect.any(AbortSignal))
  expect(saveSeats).not.toHaveBeenCalled()
})
it('adds couple seats atomically and confirms switching away from unsaved work', async () => {
  vi.mocked(getRoomLayout).mockResolvedValue({ ...layout, room: rooms[0], seats: [], mutable: true })
  render(<MemoryRouter><CinemaRoomsPanel cinemaId="cinema" /></MemoryRouter>)
  fireEvent.click(await screen.findByRole('button', { name: 'Thêm hàng / ghế' }))
  const form = within(screen.getByRole('dialog'))
  fireEvent.change(form.getByLabelText('Hàng ghế'), { target: { value: 'A' } })
  fireEvent.change(form.getByLabelText('Số ghế / số cặp'), { target: { value: '1' } })
  fireEvent.change(form.getByLabelText('Loại ghế'), { target: { value: 'COUPLE' } })
  fireEvent.click(form.getByRole('button', { name: 'Thêm vào bản nháp' }))
  expect(screen.getAllByRole('button', { name: /Ghế A[12], Đôi/ })).toHaveLength(2)
  fireEvent.click(screen.getByRole('button', { name: /Phòng two/ }))
  expect(screen.getByRole('dialog', { name: 'Bỏ thay đổi sơ đồ chưa lưu?' })).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'Quay lại' }))
  expect(screen.getByRole('button', { name: 'Lưu sơ đồ' })).toBeEnabled()
})
