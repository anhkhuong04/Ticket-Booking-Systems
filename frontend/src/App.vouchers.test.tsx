import { cleanup, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import i18n from './i18n'
import './features/admin/voucherTranslations'
import App from './App'
import { AdminShell } from './features/admin/AdminShell'

const auth = vi.hoisted(() => ({ roles: ['SUPER_ADMIN'] }))
vi.mock('./features/auth/AuthProvider', () => ({
  AuthProvider: ({ children }: { children: React.ReactNode }) => children,
  useAuth: () => ({ user: { fullName: 'Admin', roles: auth.roles }, ready: true, logout: vi.fn() }),
}))
vi.mock('./features/admin/AdminVouchersPage', () => ({ AdminVouchersPage: () => <p>Voucher page content</p> }))
beforeEach(async () => { await i18n.changeLanguage('en') })
afterEach(cleanup)
it('renders the voucher page and enabled menu for SUPER_ADMIN', async () => {
  auth.roles = ['SUPER_ADMIN']
  render(<MemoryRouter initialEntries={['/admin/vouchers']}><App /></MemoryRouter>)
  expect(screen.getByText('Voucher page content')).toBeInTheDocument()
  const link = screen.getByRole('link', { name: 'Vouchers' })
  expect(link).toHaveAttribute('href', '/admin/vouchers')
})
it('rejects a manager opening the actual voucher route', () => {
  auth.roles = ['CINEMA_MANAGER']
  render(<MemoryRouter initialEntries={['/admin/vouchers']}><App /></MemoryRouter>)
  expect(screen.getByText('You do not have access')).toBeInTheDocument()
  expect(screen.queryByText('Voucher page content')).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Vouchers' })).not.toBeInTheDocument()
})
it('shows only branch operations and hides system administration from managers', () => {
  auth.roles = ['CINEMA_MANAGER']
  render(<MemoryRouter><AdminShell /></MemoryRouter>)
  expect(screen.getByRole('link', { name: 'Showtimes' })).toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Movies' })).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Users' })).not.toBeInTheDocument()
  expect(screen.queryByRole('link', { name: 'Vouchers' })).not.toBeInTheDocument()
})
