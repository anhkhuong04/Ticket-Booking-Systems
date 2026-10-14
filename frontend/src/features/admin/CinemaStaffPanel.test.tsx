import { afterEach, expect, it, vi } from 'vitest'
import { AxiosError } from 'axios'
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { CinemaStaffPanel } from './CinemaStaffPanel'
import { findStaff, saveStaff, type BranchStaff } from './branchApi'
vi.mock('./branchApi', () => ({ findStaff: vi.fn(), saveStaff: vi.fn() }))
afterEach(() => { cleanup(); vi.resetAllMocks() })
const staff: BranchStaff = { id: 'staff', cinemaId: 'cinema', employeeCode: 'STAFF-001', fullName: 'Nhân viên mẫu', position: 'BOX_OFFICE', joinedOn: '2026-01-01', status: 'ACTIVE', version: 0 }
it('confirms status changes, preserves a conflicted draft, and reloads the latest version explicitly', async () => {
  vi.mocked(findStaff).mockResolvedValue({ content: [staff], page: 0, size: 20, totalElements: 1, totalPages: 1 })
  const conflict = new AxiosError('private error'); conflict.status = 409
  Object.assign(conflict, { response: { status: 409, data: { code: 'STAFF_VERSION_CONFLICT' } } })
  vi.mocked(saveStaff).mockRejectedValue(conflict)
  render(<MemoryRouter initialEntries={['/?tab=staff']}><CinemaStaffPanel cinemaId="cinema" /></MemoryRouter>)
  fireEvent.click(await screen.findByRole('button', { name: 'Sửa hồ sơ Nhân viên mẫu' }))
  const dialog = within(screen.getByRole('dialog'))
  expect(dialog.queryByLabelText(/Email/)).not.toBeInTheDocument()
  expect(dialog.getByLabelText(/Mã nhân viên/)).toHaveAttribute('readonly')
  fireEvent.change(dialog.getByLabelText('Trạng thái'), { target: { value: 'INACTIVE' } })
  fireEvent.click(dialog.getByRole('button', { name: 'Lưu hồ sơ' }))
  expect(saveStaff).not.toHaveBeenCalled()
  fireEvent.click(dialog.getByRole('button', { name: 'Xác nhận thay đổi' }))
  expect(await dialog.findByRole('alert')).not.toHaveTextContent('private error')
  expect(dialog.getByRole('button', { name: 'Lưu hồ sơ' })).toBeDisabled()
  expect(dialog.getByLabelText('Trạng thái')).toHaveValue('INACTIVE')
  vi.mocked(findStaff).mockResolvedValue({ content: [{ ...staff, version: 1 }], page: 0, size: 20, totalElements: 1, totalPages: 1 })
  fireEvent.click(dialog.getByRole('button', { name: 'Bỏ bản nháp và tải hồ sơ mới nhất' }))
  expect(await dialog.findByRole('button', { name: 'Lưu hồ sơ' })).toBeEnabled()
})
