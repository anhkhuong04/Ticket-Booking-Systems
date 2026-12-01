import { useLayoutEffect } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { ChevronDown, LayoutDashboard, LogOut, Search, UserRound, ReceiptText, Menu } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import '../../i18n'
import { useAuth } from '../auth/AuthProvider'
import logo from '../../assets/logo-banners/logo.png'
import { LanguageSwitcher } from '../../shared/i18n/LanguageSwitcher'

const linkClass = ({ isActive }: { isActive: boolean }) =>
  `catalog-nav-link text-sm font-semibold ${isActive ? 'text-primary-text' : 'text-text-secondary hover:text-text-primary'}`

function dashboardPath(roles: string[]): string {
  if (roles.includes('SUPER_ADMIN') || roles.includes('CINEMA_MANAGER')) return '/admin'
  if (roles.includes('TICKET_STAFF')) return '/staff'
  return '/me'
}

export function CustomerShell() {
  const { user, logout } = useAuth()
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { pathname } = useLocation()
  useLayoutEffect(() => {
    if (!window.location.hash && window.scrollY > 0) window.scrollTo(0, 0)
  }, [pathname])
  const searchMovies = (form: HTMLFormElement) => {
    const query = String(new FormData(form).get('q') ?? '').trim()
    navigate(`/movies${query ? `?q=${encodeURIComponent(query)}` : ''}`)
    form.reset()
    form.closest('details')?.removeAttribute('open')
  }

  return (
    <div className="min-h-screen bg-surface">
      <header className="sticky top-0 z-20 border-b border-border bg-surface/95 backdrop-blur">
        <nav className="catalog-container flex h-16 items-center gap-5 sm:h-[72px]">
          <Link to="/" className="inline-flex shrink-0 items-center" aria-label={`LAK Cinema - ${t('home')}`}>
            <img
              src={logo}
              alt="LAK Cinema"
              className="h-12 w-auto object-contain sm:h-14"
            />
          </Link>
          <div className="hidden flex-1 items-center gap-4 md:flex">
            <NavLink className={linkClass} to="/movies">{t('movies')}</NavLink>
            <NavLink className={linkClass} to="/cinemas">{t('cinemas')}</NavLink>
          </div>
          <form className="relative hidden min-w-0 flex-1 md:block md:max-w-md" role="search" onSubmit={(event) => { event.preventDefault(); searchMovies(event.currentTarget) }}>
            <Search className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-text-muted" size={18} aria-hidden="true" />
            <input name="q" type="search" aria-label={t('searchMovie')} placeholder={t('searchMovie')} className="min-h-11 w-full rounded-full border border-border bg-background py-2 pl-10 pr-4 text-sm text-text-primary outline-none transition-colors placeholder:text-text-muted focus:border-primary focus:ring-2 focus:ring-primary/15" />
          </form>
          <div className="hidden md:block"><LanguageSwitcher /></div>
          <div className="relative ml-auto flex items-center gap-1 md:hidden">
            <details className="group">
              <summary className="grid size-11 cursor-pointer list-none place-items-center rounded-lg focus-visible:outline-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden" aria-label={t('searchLabel')}><Search size={21} /></summary>
              <form role="search" onSubmit={(event) => { event.preventDefault(); searchMovies(event.currentTarget) }} className="absolute right-0 top-full z-30 mt-2 flex w-[min(90vw,22rem)] gap-2 rounded-xl border border-border bg-surface p-3 shadow-lg">
                <input name="q" type="search" aria-label={t('searchMovie')} placeholder={t('searchMovie')} className="min-w-0 flex-1 rounded-lg border border-border px-3" />
                <button className="min-h-11 rounded-lg bg-primary px-3 font-semibold text-white">{t('apply')}</button>
              </form>
            </details>
            {user && <Link to="/me/tickets" aria-label={t('myTickets')} className="grid size-11 place-items-center rounded-lg text-text-primary focus-visible:outline-2 focus-visible:outline-primary"><ReceiptText size={21} /></Link>}
            <details className="group relative">
              <summary className="grid size-11 cursor-pointer list-none place-items-center rounded-lg focus-visible:outline-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden" aria-label={t('account')}><Menu size={22} /></summary>
              <div className="absolute right-0 top-full z-30 mt-2 flex w-52 flex-col rounded-xl border border-border bg-surface p-2 shadow-lg">
                <Link className="rounded-lg px-3 py-3 text-sm font-semibold" to="/movies">{t('movies')}</Link>
                <Link className="rounded-lg px-3 py-3 text-sm font-semibold" to="/cinemas">{t('cinemas')}</Link>
                {user ? <><Link className="rounded-lg px-3 py-3 text-sm font-semibold" to={dashboardPath(user.roles)}>Dashboard</Link><button className="px-3 py-3 text-left text-sm font-semibold" onClick={() => void logout()}>{t('signOut')}</button></> : <Link className="rounded-lg px-3 py-3 text-sm font-semibold" to="/login">{t('signIn')}</Link>}
                <LanguageSwitcher />
              </div>
            </details>
          </div>
          {user ? (
            <>
              <NavLink className="hidden min-h-11 items-center text-sm font-semibold text-text-secondary hover:text-text-primary md:inline-flex" to="/me/tickets">{t('myTickets')}</NavLink>
              <details className="group relative hidden md:block">
                <summary className="flex min-h-11 cursor-pointer list-none items-center gap-2 rounded-lg px-2 text-sm font-semibold text-text-primary hover:bg-primary-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden">
                  <span className="grid size-7 place-items-center rounded-full bg-primary text-white" aria-hidden="true"><UserRound size={17} /></span>
                  <span>{t('account')}</span>
                  <ChevronDown className="transition-transform group-open:rotate-180" size={17} aria-hidden="true" />
                </summary>
                <div className="absolute right-0 top-full z-20 mt-2 min-w-44 rounded-xl border border-border bg-surface p-1.5 shadow-lg shadow-slate-900/10">
                  <Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to={dashboardPath(user.roles)}><LayoutDashboard size={18} aria-hidden="true" />Dashboard</Link>
                  {user.roles.includes('CUSTOMER') && <><Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to="/me/profile"><UserRound size={18} aria-hidden="true" />{t('profile')}</Link><Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to="/me/billing"><ReceiptText size={18} aria-hidden="true" />{t('billing')}</Link></>}
                  <button onClick={() => void logout()} className="flex min-h-11 w-full items-center gap-2 rounded-lg px-3 text-left text-sm font-medium text-text-primary hover:bg-primary-soft"><LogOut size={18} aria-hidden="true" />{t('signOut')}</button>
                </div>
              </details>
            </>
          ) : (
            <Link className="hidden min-h-11 items-center rounded-lg bg-primary px-4 text-sm font-semibold text-white hover:bg-primary-hover md:inline-flex" to="/login">{t('signIn')}</Link>
          )}
        </nav>
      </header>
      <Outlet />
      <footer className="catalog-shell-footer">
        <div className="catalog-container grid gap-6 py-8 sm:grid-cols-[minmax(0,1fr)_auto_auto] sm:gap-10 lg:py-10">
          <div>
            <Link to="/" className="inline-flex min-h-11 items-center" aria-label={`LAK Cinema - ${t('home')}`}>
              <img src={logo} alt="LAK Cinema" className="h-12 w-auto object-contain" loading="lazy" />
            </Link>
            <p className="mt-2 text-xs text-text-secondary">© LAK Cinema</p>
          </div>
          <div>
            <h2 className="text-sm font-semibold text-text-primary">{t('explore')}</h2>
            <nav className="mt-1 flex flex-col items-start" aria-label={t('explore')}>
              <Link className="catalog-text-action" to="/movies?status=NOW_SHOWING">{t('nowShowing')}</Link>
              <Link className="catalog-text-action" to="/movies?status=COMING_SOON">{t('comingSoon')}</Link>
              <Link className="catalog-text-action" to="/cinemas">{t('cinemas')}</Link>
            </nav>
          </div>
          <div>
            <h2 className="text-sm font-semibold text-text-primary">{t('contact')}</h2>
            <address className="mt-1 flex flex-col items-start text-sm not-italic">
              <a className="catalog-text-action" href="tel:1900636548">1900 636 548</a>
              <a className="catalog-text-action" href="mailto:hotro@lak.com">hotro@lak.com</a>
            </address>
          </div>
        </div>
      </footer>
    </div>
  )
}
