import { cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { CustomerShell } from './CustomerShell'
import { useAuth } from '../auth/AuthProvider'
import i18n, { LANGUAGE_KEY } from '../../i18n'

vi.mock('../auth/AuthProvider', () => ({ useAuth: vi.fn() }))

const mockedUseAuth = vi.mocked(useAuth)
const logout = vi.fn().mockResolvedValue(undefined)

function renderShell() {
  return render(<MemoryRouter initialEntries={['/']}><Routes>
    <Route element={<CustomerShell />}>
      <Route path="/" element={<h1>Trang chủ</h1>} />
      <Route path="/me" element={<h1>Trang tài khoản</h1>} />
      <Route path="/admin" element={<h1>Trang quản trị</h1>} />
      <Route path="/movies" element={<h1>Danh sách phim</h1>} />
      <Route path="/goc-dien-anh" element={<h1>Blog điện ảnh</h1>} />
    </Route>
  </Routes></MemoryRouter>)
}

describe('CustomerShell', () => {
  afterEach(cleanup)

  beforeEach(async () => {
    await i18n.changeLanguage('vi')
    logout.mockClear()
    mockedUseAuth.mockReturnValue({ user: { id: 'user-1', email: 'customer@lak.vn', fullName: 'Khách hàng', roles: ['CUSTOMER'] }, ready: true, login: vi.fn(), register: vi.fn(), logout, updateDisplayName: vi.fn() })
  })

  it('replaces the login call to action with an account menu for a signed-in customer', () => {
    renderShell()

    expect(screen.queryByRole('link', { name: 'Đăng nhập' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Đặt vé ngay' })).not.toBeInTheDocument()
    const trigger = screen.getByText('Tài khoản')
    const disclosure = trigger.closest('details')
    expect(disclosure).not.toHaveAttribute('open')
    const ticketLinks = screen.getAllByRole('link', { name: 'Vé của tôi' })
    expect(ticketLinks).toHaveLength(1)
    expect(disclosure).toContainElement(ticketLinks[0])
    fireEvent.click(trigger)
    expect(screen.getAllByRole('link', { name: 'Dashboard' })[0]).toHaveAttribute('href', '/me')
    expect(screen.getByRole('link', { name: 'Vé của tôi' })).toHaveAttribute('href', '/me/tickets')
    expect(screen.getByRole('link', { name: 'Hóa đơn' })).toHaveAttribute('href', '/me/billing')
    fireEvent.click(screen.getAllByRole('button', { name: 'Đăng xuất' })[0])
    expect(logout).toHaveBeenCalledOnce()
  })

  it('links an administrator dashboard menu item to the admin dashboard', () => {
    mockedUseAuth.mockReturnValue({ user: { id: 'admin-1', email: 'admin@lak.vn', fullName: 'Quản trị viên', roles: ['SUPER_ADMIN'] }, ready: true, login: vi.fn(), register: vi.fn(), logout, updateDisplayName: vi.fn() })
    renderShell()

    fireEvent.click(screen.getAllByText('Tài khoản')[0])
    expect(screen.getAllByRole('link', { name: 'Dashboard' })[0]).toHaveAttribute('href', '/admin')
  })

  it('changes the customer navigation to English and remembers the choice', async () => {
    renderShell()
    const language = screen.getByRole('combobox', { name: 'Ngôn ngữ' })
    expect(within(language).getAllByRole('option').map((option) => option.textContent)).toEqual(['vi', 'en'])
    fireEvent.change(language, { target: { value: 'en' } })

    expect(screen.getAllByRole('button', { name: 'Movies' })[0]).toBeInTheDocument()
    expect(document.documentElement.lang).toBe('en')
    expect(window.localStorage.getItem(LANGUAGE_KEY)).toBe('en')
    fireEvent.click(screen.getByText('Account', { exact: true }))
    expect(screen.getByRole('link', { name: 'Billing' })).toHaveAttribute('href', '/me/billing')
  })

  it('offers the four local LAK information pages in the footer', () => {
    renderShell()
    const footer = within(screen.getByRole('contentinfo'))
    expect(footer.getByRole('link', { name: 'Về chúng tôi' })).toHaveAttribute('href', '/ve-chung-toi')
    expect(footer.getByRole('link', { name: 'Thỏa thuận sử dụng' })).toHaveAttribute('href', '/thoa-thuan-su-dung')
    expect(footer.getByRole('link', { name: 'Quy chế hoạt động' })).toHaveAttribute('href', '/quy-che-hoat-dong')
    expect(footer.getByRole('link', { name: 'Chính sách bảo mật' })).toHaveAttribute('href', '/chinh-sach-bao-mat')
  })

  it('uses the header search to open the movie catalog', () => {
    renderShell()
    const search = screen.getAllByRole('searchbox')[0]
    fireEvent.change(search, { target: { value: 'Dune' } })
    fireEvent.submit(search.closest('form')!)
    expect(screen.getByRole('heading', { name: 'Danh sách phim' })).toBeInTheDocument()
  })

  it('offers only the blog in the editorial disclosure and returns focus on Escape', () => {
    renderShell()
    const editorial = screen.getAllByRole('button', { name: 'Góc điện ảnh' })[0]
    fireEvent.click(editorial)
    const options = document.getElementById(editorial.getAttribute('aria-controls')!)!
    expect(Array.from(options.querySelectorAll('a'), (link) => link.textContent)).toEqual(['Blog điện ảnh'])
    const blog = options.querySelector('a')!
    blog.focus()
    fireEvent.keyDown(blog, { key: 'Escape' })
    expect(editorial).toHaveFocus()
    expect(editorial).toHaveAttribute('aria-expanded', 'false')
    expect(options).toHaveAttribute('hidden')

    fireEvent.click(editorial)
    fireEvent.click(blog)
    expect(screen.getByRole('heading', { name: 'Blog điện ảnh' })).toBeInTheDocument()
    expect(editorial).toHaveAttribute('aria-expanded', 'false')
  })
})
