import { useEffect, useId, useLayoutEffect, useRef, useState } from 'react'
import { Link, NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { ChevronDown, LayoutDashboard, LogOut, Search, Ticket, UserRound, ReceiptText, Menu } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import '../../i18n'
import { useAuth } from '../auth/AuthProvider'
import { articleCategories, editorialPath } from '../editorial/editorialApi'
import logo from '../../assets/logo-banners/logo.png'
import { LanguageSwitcher } from '../../shared/i18n/LanguageSwitcher'

const quickBookingPath = '/#dat-ve-nhanh'
const siteSections = [
  { label: 'movies', path: '/movies', items: [
    { label: 'nowShowing', to: '/movies?status=NOW_SHOWING' },
    { label: 'comingSoon', to: '/movies?status=COMING_SOON' },
    { label: 'editorialGenres', to: '/movies#bo-loc-phim' },
  ] },
  { label: 'editorial', path: editorialPath(), items: [
    { label: 'editorialAll', to: editorialPath() },
    ...articleCategories.map((category) => ({ label: category.label, to: editorialPath(category) })),
  ] },
  { label: 'cinemas', path: '/cinemas', items: [
    { label: 'lakCinemas', to: '/cinemas' },
    { label: 'quickBooking', to: quickBookingPath },
  ] },
]

function SiteSection({ section }: { section: typeof siteSections[number] }) {
  const { t } = useTranslation()
  const { pathname } = useLocation()
  const [open, setOpen] = useState(false)
  const container = useRef<HTMLDivElement>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const listId = useId()
  useEffect(() => {
    if (!open) return
    const outside = (event: PointerEvent) => {
      if (event.target instanceof Node && !container.current?.contains(event.target)) setOpen(false)
    }
    document.addEventListener('pointerdown', outside)
    return () => document.removeEventListener('pointerdown', outside)
  }, [open])
  const selected = pathname === section.path || pathname.startsWith(section.path + '/')
  return <div ref={container} className="customer-nav-section"
    onBlur={(event) => { if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false) }}
    onKeyDown={(event) => {
      if (event.key === 'Escape' && open) {
        event.stopPropagation()
        setOpen(false)
        trigger.current?.focus()
      }
    }}>
    <button ref={trigger} type="button" className="customer-nav-trigger" aria-expanded={open}
      aria-controls={listId} data-active={selected || undefined} onClick={() => setOpen(!open)}>
      {t(section.label)} <ChevronDown size={15} aria-hidden="true" />
    </button>
    <ul id={listId} hidden={!open} className="customer-nav-options">
      {section.items.map((item) => <li key={item.to}><Link to={item.to} onClick={(event) => {
        setOpen(false)
        event.currentTarget.closest('details')?.removeAttribute('open')
      }}>{t(item.label)}</Link></li>)}
    </ul>
  </div>
}

function dashboardPath(roles: string[]): string {
  if (roles.includes('SUPER_ADMIN') || roles.includes('CINEMA_MANAGER')) return '/admin'
  if (roles.includes('TICKET_STAFF')) return '/staff'
  return '/me'
}

export function CustomerShell() {
  const { user, logout } = useAuth()
  const { t } = useTranslation()
  const navigate = useNavigate()
  const { pathname, hash } = useLocation()
  const lastPath = useRef<string | null>(null)
  useLayoutEffect(() => {
    if (hash) document.getElementById(hash.slice(1))?.scrollIntoView?.()
    else if (lastPath.current !== pathname && window.scrollY > 0) window.scrollTo(0, 0)
    lastPath.current = pathname
  }, [pathname, hash])
  const searchMovies = (form: HTMLFormElement) => {
    const query = String(new FormData(form).get('q') ?? '').trim()
    navigate(`/movies${query ? `?q=${encodeURIComponent(query)}` : ''}`)
    form.reset()
    form.closest('details')?.removeAttribute('open')
  }

  return (
    <div className="min-h-screen bg-surface">
      <header className="sticky top-0 z-20 border-b border-border bg-surface/95 backdrop-blur">
        <nav className="catalog-container flex h-16 items-center gap-4 sm:h-[72px] xl:gap-6" aria-label={t('siteNavigation')}>
          <Link to="/" className="inline-flex shrink-0 items-center" aria-label={`LAK Cinema - ${t('home')}`}>
            <img
              src={logo}
              alt="LAK Cinema"
              className="h-12 w-auto object-contain sm:h-14"
            />
          </Link>
          <div className="hidden shrink-0 items-center gap-1 lg:flex xl:gap-2">
            {siteSections.map((section) => <SiteSection key={section.path} section={section} />)}
          </div>
          <form className="relative ml-auto hidden min-w-0 flex-1 lg:block xl:max-w-xs" role="search" onSubmit={(event) => { event.preventDefault(); searchMovies(event.currentTarget) }}>
            <Search className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-text-muted" size={18} aria-hidden="true" />
            <input name="q" type="search" aria-label={t('searchMovie')} placeholder={t('searchMovie')} className="min-h-11 w-full rounded-full border border-border bg-background py-2 pl-10 pr-4 text-sm text-text-primary outline-none transition-colors placeholder:text-text-muted focus:border-primary focus:ring-2 focus:ring-primary/15" />
          </form>
          <div className="hidden lg:block"><LanguageSwitcher /></div>
          <div className="relative ml-auto flex items-center gap-1 lg:hidden">
            <details className="group">
              <summary className="grid size-11 cursor-pointer list-none place-items-center rounded-lg focus-visible:outline-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden" aria-label={t('searchLabel')}><Search size={21} /></summary>
              <form role="search" onSubmit={(event) => { event.preventDefault(); searchMovies(event.currentTarget) }} className="absolute right-0 top-full z-30 mt-2 flex w-[min(90vw,22rem)] gap-2 rounded-xl border border-border bg-surface p-3 shadow-lg">
                <input name="q" type="search" aria-label={t('searchMovie')} placeholder={t('searchMovie')} className="min-w-0 flex-1 rounded-lg border border-border px-3" />
                <button className="min-h-11 rounded-lg bg-primary px-3 font-semibold text-white">{t('apply')}</button>
              </form>
            </details>
            {user && <Link to="/me/tickets" aria-label={t('myTickets')} className="grid size-11 place-items-center rounded-lg text-text-primary focus-visible:outline-2 focus-visible:outline-primary"><ReceiptText size={21} /></Link>}
            <details className="group relative">
              <summary className="grid size-11 cursor-pointer list-none place-items-center rounded-lg focus-visible:outline-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden" aria-label={t('openSiteMenu')}><Menu size={22} /></summary>
              <div className="customer-mobile-menu">
                <Link className="primary-button mb-2 gap-2" to={quickBookingPath} onClick={(event) => event.currentTarget.closest('details')?.removeAttribute('open')}>
                  <Ticket size={18} aria-hidden="true" />{t('bookNow')}
                </Link>
                {siteSections.map((section) => <SiteSection key={section.path} section={section} />)}
                {user ? <><Link className="rounded-lg px-3 py-3 text-sm font-semibold" to={dashboardPath(user.roles)}>Dashboard</Link><button className="px-3 py-3 text-left text-sm font-semibold" onClick={() => void logout()}>{t('signOut')}</button></> : <Link className="rounded-lg px-3 py-3 text-sm font-semibold" to="/login">{t('signIn')}</Link>}
                <LanguageSwitcher />
              </div>
            </details>
          </div>
          {user ? (
            <>
              <NavLink className="hidden min-h-11 shrink-0 items-center text-sm font-semibold text-text-secondary hover:text-text-primary xl:inline-flex" to="/me/tickets">{t('myTickets')}</NavLink>
              <details className="group relative hidden lg:block">
                <summary className="flex min-h-11 cursor-pointer list-none items-center gap-2 rounded-lg px-2 text-sm font-semibold text-text-primary hover:bg-primary-soft focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden">
                  <span className="grid size-7 place-items-center rounded-full bg-primary text-white" aria-hidden="true"><UserRound size={17} /></span>
                  <span>{t('account')}</span>
                  <ChevronDown className="transition-transform group-open:rotate-180" size={17} aria-hidden="true" />
                </summary>
                <div className="absolute right-0 top-full z-20 mt-2 min-w-44 rounded-xl border border-border bg-surface p-1.5 shadow-lg shadow-slate-900/10">
                  <Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to={dashboardPath(user.roles)}><LayoutDashboard size={18} aria-hidden="true" />Dashboard</Link>
                  <Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft xl:hidden" to="/me/tickets"><ReceiptText size={18} aria-hidden="true" />{t('myTickets')}</Link>
                  {user.roles.includes('CUSTOMER') && <><Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to="/me/profile"><UserRound size={18} aria-hidden="true" />{t('profile')}</Link><Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to="/me/billing"><ReceiptText size={18} aria-hidden="true" />{t('billing')}</Link></>}
                  <button onClick={() => void logout()} className="flex min-h-11 w-full items-center gap-2 rounded-lg px-3 text-left text-sm font-medium text-text-primary hover:bg-primary-soft"><LogOut size={18} aria-hidden="true" />{t('signOut')}</button>
                </div>
              </details>
            </>
          ) : (
            <Link className="hidden min-h-11 shrink-0 items-center rounded-lg px-2 text-sm font-semibold text-text-primary hover:text-primary-text lg:inline-flex" to="/login">{t('signIn')}</Link>
          )}
          <Link className="primary-button customer-book-now shrink-0 gap-2" to={quickBookingPath}><Ticket size={18} aria-hidden="true" />{t('bookNow')}</Link>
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
              <Link className="catalog-text-action" to={editorialPath()}>{t('editorial')}</Link>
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
