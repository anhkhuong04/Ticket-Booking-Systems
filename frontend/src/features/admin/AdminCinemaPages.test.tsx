import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { AdminCinemasPage } from './AdminCinemaPages'
import { createCinema, getAdminCinemas } from './adminApi'
import { useAuth } from '../auth/AuthProvider'
vi.mock('./adminApi', () => ({ createCinema: vi.fn(), getAdminCinemas: vi.fn() }))
vi.mock('../auth/AuthProvider', () => ({ useAuth: vi.fn() }))
beforeEach(() => { vi.mocked(getAdminCinemas).mockResolvedValue([]); vi.mocked(useAuth).mockReturnValue({ user: { roles: ['SUPER_ADMIN'] } } as ReturnType<typeof useAuth>) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('submits cinema and manager together and keeps failures inside the form', async () => {
  vi.mocked(createCinema).mockRejectedValue(new Error('private stack'))
  render(<MemoryRouter><AdminCinemasPage /></MemoryRouter>)
  fireEvent.click(screen.getByRole('button', { name: 'Thêm chi nhánh' }))
  const dialog = within(screen.getByRole('dialog'))
  for (const [label, value] of [['Tên rạp', 'Chi nhánh mẫu'], ['Địa chỉ', '1 Đường Mẫu'], ['Tỉnh / thành phố', 'Hà Nội'], ['Họ và tên manager', 'Manager Mẫu'], ['Email manager', 'manager@example.test'], ['Mật khẩu ban đầu', 'test-password-2026']]) fireEvent.change(dialog.getByLabelText(new RegExp(`^${label}`)), { target: { value } })
  fireEvent.click(dialog.getByRole('button', { name: 'Tạo chi nhánh' }))
  expect(await dialog.findByRole('alert')).not.toHaveTextContent('private stack')
  expect(createCinema).toHaveBeenCalledWith(expect.objectContaining({ name: 'Chi nhánh mẫu', manager: { fullName: 'Manager Mẫu', email: 'manager@example.test', password: 'test-password-2026' } }))
  expect(dialog.getByLabelText('Tên rạp')).toHaveValue('Chi nhánh mẫu')
})
it('does not offer manager provisioning to a cinema manager', async () => {
  vi.mocked(useAuth).mockReturnValue({ user: { roles: ['CINEMA_MANAGER'] } } as ReturnType<typeof useAuth>)
  render(<MemoryRouter><AdminCinemasPage /></MemoryRouter>)
  await screen.findByText(/Không có chi nhánh phù hợp/)
  expect(screen.queryByRole('button', { name: 'Thêm chi nhánh' })).not.toBeInTheDocument()
})
