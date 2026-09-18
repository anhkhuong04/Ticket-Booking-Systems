import { Link, NavLink, Outlet, useNavigate } from 'react-router-dom'
import { ChevronDown, LayoutDashboard, LogOut, Search, UserRound, ReceiptText, Menu } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import '../../i18n'
import { useAuth } from '../auth/AuthProvider'
import footerBanner from '../../assets/logo-banners/footbanner.png'
import logo from '../../assets/logo-banners/logo.png'
import { LanguageSwitcher } from '../../shared/i18n/LanguageSwitcher'

const linkClass = ({ isActive }: { isActive: boolean }) =>
  `text-sm font-semibold ${isActive ? 'text-primary' : 'text-text-secondary hover:text-text-primary'}`

function dashboardPath(roles: string[]): string {
  if (roles.includes('SUPER_ADMIN') || roles.includes('CINEMA_MANAGER')) return '/admin'
  if (roles.includes('TICKET_STAFF')) return '/staff'
  return '/me'
}

type FooterItemProps = { label: string; to?: string }

function FooterItem({ label, to }: FooterItemProps) {
  const className = 'text-left text-xs leading-5 text-text-secondary'
  return to ? <Link className={`${className} transition-colors hover:text-primary`} to={to}>{label}</Link> : <span className={className}>{label}</span>
}

export function CustomerShell() {
  const { user, logout } = useAuth()
  const { t } = useTranslation()
  const navigate = useNavigate()
  const searchMovies = (form: HTMLFormElement) => {
    const query = String(new FormData(form).get('q') ?? '').trim()
    navigate(`/movies${query ? `?q=${encodeURIComponent(query)}` : ''}`)
    form.reset()
    form.closest('details')?.removeAttribute('open')
  }
  const footerGroups: Array<{ title: string; items: FooterItemProps[] }> = [
    { title: t('explore'), items: [{ label: t('nowShowing'), to: '/movies?status=NOW_SHOWING' }, { label: t('comingSoon'), to: '/movies?status=COMING_SOON' }, { label: t('cinemas'), to: '/cinemas' }, { label: t('offers') }] },
    { title: t('support'), items: [{ label: t('faq') }, { label: t('terms') }, { label: t('privacy') }, { label: t('contact') }] },
  ]

  return (
    <div className="min-h-screen bg-background">
      <header className="sticky top-0 z-10 border-b border-border bg-surface/95 backdrop-blur">
        <nav className="mx-auto flex h-16 max-w-7xl items-center gap-5 px-4 sm:h-[72px] sm:px-6 lg:px-8">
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
          <div className="ml-auto flex items-center gap-1 md:hidden">
            <details className="group relative">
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
              <NavLink className={`${linkClass({ isActive: false })} hidden md:block`} to="/me/tickets">{t('myTickets')}</NavLink>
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
      <div className="border-t border-border bg-surface">
        <img
          src={footerBanner}
          alt={`LAK Cinema - ${t('tagline')}`}
          className="block h-auto w-full"
        />
      </div>
      <footer className="border-t border-border bg-surface">
        <div className="mx-auto grid max-w-7xl gap-8 px-4 py-10 sm:px-6 md:grid-cols-2 lg:grid-cols-[1.5fr_1fr_1fr_1.4fr] lg:gap-10 lg:px-8">
          <div>
            <Link to="/" className="inline-flex items-center" aria-label={`LAK Cinema - ${t('home')}`}>
              <img src={logo} alt="LAK Cinema" className="h-16 w-auto object-contain sm:h-20" />
            </Link>
            <p className="mt-3 max-w-[220px] text-xs leading-5 text-text-muted">{t('tagline')}</p>
            <p className="mt-5 text-xs text-text-muted">© 2025 LAK Cinema. {t('allRights')}</p>
          </div>

          {footerGroups.map((group) => (
            <div key={group.title}>
              <h2 className="text-sm font-semibold text-text-primary">{group.title}</h2>
              <nav className="mt-3 flex flex-col items-start gap-2" aria-label={group.title}>
                {group.items.map((item) => <FooterItem key={item.label} {...item} />)}
              </nav>
            </div>
          ))}

          <div>
            <h2 className="text-sm font-semibold text-text-primary">{t('connect')}</h2>
            <p className="mt-4 text-xs font-semibold text-text-primary">Hotline: <a className="font-normal text-text-secondary hover:text-primary" href="tel:1900636548">1900 636 548</a></p>
            <p className="mt-1 text-xs font-semibold text-text-primary">Email: <a className="font-normal text-text-secondary hover:text-primary" href="mailto:hotro@lak.com">hotro@lak.com</a></p>
          </div>
        </div>
      </footer>
    </div>
  )
}
