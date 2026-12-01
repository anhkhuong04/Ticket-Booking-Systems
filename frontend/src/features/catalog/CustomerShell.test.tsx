import { act, cleanup, fireEvent, render, screen, within } from '@testing-library/react'
import { MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { CustomerShell } from './CustomerShell'
import { useAuth } from '../auth/AuthProvider'
import i18n, { LANGUAGE_KEY } from '../../i18n'
import { getMovies, type MoviePage } from './catalogApi'

vi.mock('../auth/AuthProvider', () => ({ useAuth: vi.fn() }))
vi.mock('./catalogApi', () => ({ getMovies: vi.fn() }))

const mockedUseAuth = vi.mocked(useAuth)
const logout = vi.fn().mockResolvedValue(undefined)
const mockMovies = vi.mocked(getMovies)

function moviePage(id: string, title: string): MoviePage {
  return { content: [{ id, title, status: 'COMING_SOON', posterUrl: null, genres: [], ageRating: '', releaseDate: '', durationMinutes: 100 }], page: 0, size: 5, totalPages: 1, totalElements: 1 }
}

function renderShell() {
  return render(<MemoryRouter initialEntries={['/']}><Routes>
    <Route element={<CustomerShell />}>
      <Route path="/" element={<h1>Trang chủ</h1>} />
      <Route path="/me" element={<h1>Trang tài khoản</h1>} />
      <Route path="/admin" element={<h1>Trang quản trị</h1>} />
      <Route path="/movies" element={<h1>Danh sách phim</h1>} />
      <Route path="/movies/:movieId" element={<h1>Chi tiết phim</h1>} />
      <Route path="/goc-dien-anh" element={<h1>Blog điện ảnh</h1>} />
    </Route>
  </Routes></MemoryRouter>)
}

describe('CustomerShell', () => {
  afterEach(() => { cleanup(); vi.useRealTimers() })

  beforeEach(async () => {
    await i18n.changeLanguage('vi')
    logout.mockClear()
    mockMovies.mockReset()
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
    const language = screen.getByLabelText('Ngôn ngữ')
    expect(language).toHaveTextContent('VI')
    expect(language.querySelector('img')).toBeInTheDocument()
    expect(language.querySelector('.lucide-languages')).not.toBeInTheDocument()
    fireEvent.click(language)
    fireEvent.click(screen.getByRole('button', { name: 'English' }))

    expect(screen.getAllByRole('button', { name: 'Movies' })[0]).toBeInTheDocument()
    expect(document.documentElement.lang).toBe('en')
    expect(window.localStorage.getItem(LANGUAGE_KEY)).toBe('en')
    fireEvent.click(screen.getByText('Account', { exact: true }))
    expect(screen.getByRole('link', { name: 'Billing' })).toHaveAttribute('href', '/me/billing')
  })

  it('shows debounced results under the input and ignores an older response', async () => {
    vi.useFakeTimers()
    let resolveOldRequest: ((page: MoviePage) => void) | undefined
    const oldRequest = new Promise<MoviePage>((resolve) => { resolveOldRequest = resolve })
    mockMovies.mockReturnValueOnce(oldRequest).mockResolvedValueOnce(moviePage('conan', 'Thám tử Conan'))
    renderShell()
    const input = screen.getByRole('searchbox')
    fireEvent.change(input, { target: { value: 'Dune' } })
    expect(mockMovies).not.toHaveBeenCalled()
    await act(() => vi.advanceTimersByTimeAsync(250))
    fireEvent.change(input, { target: { value: 'Conan' } })
    expect(mockMovies.mock.calls[0][1]?.aborted).toBe(true)
    await act(() => vi.advanceTimersByTimeAsync(250))
    await act(async () => { resolveOldRequest?.(moviePage('dune', 'Dune')) })
    expect(screen.queryByRole('link', { name: /Dune/ })).not.toBeInTheDocument()
    const result = screen.getByRole('link', { name: /Thám tử Conan/ })
    expect(result).toHaveAttribute('href', '/movies/conan?q=Conan&status=ALL')
    expect(screen.getByRole('link', { name: 'Xem tất cả kết quả' })).toHaveAttribute('href', '/movies?q=Conan&status=ALL')
    fireEvent.keyDown(input, { key: 'ArrowDown' })
    expect(result).toHaveFocus()
    fireEvent.keyDown(result, { key: 'Escape' })
    expect(input).toHaveFocus()
    expect(result).not.toBeInTheDocument()
    fireEvent.click(input)
    fireEvent.click(screen.getByRole('link', { name: /Thám tử Conan/ }))
    expect(screen.getByRole('heading', { name: 'Chi tiết phim' })).toBeInTheDocument()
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
