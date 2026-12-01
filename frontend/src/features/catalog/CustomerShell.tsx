import { useEffect, useId, useLayoutEffect, useRef, useState } from 'react'
import { Link, Outlet, useLocation } from 'react-router-dom'
import { ChevronDown, LayoutDashboard, LogOut, Ticket, UserRound, ReceiptText, Menu } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import '../../i18n'
import { useAuth } from '../auth/AuthProvider'
import { editorialPath } from '../editorial/editorialApi'
import logo from '../../assets/logo-banners/logo.png'
import { LanguageSwitcher } from '../../shared/i18n/LanguageSwitcher'
import { CustomerFooter } from './CustomerFooter'
import { HeaderMovieSearch } from './HeaderMovieSearch'

const siteSections = [
  { label: 'movies', path: '/movies', items: [
    { label: 'nowShowing', to: '/movies?status=NOW_SHOWING' },
    { label: 'comingSoon', to: '/movies?status=COMING_SOON' },
    { label: 'editorialGenres', to: '/movies#bo-loc-phim' },
  ] },
  { label: 'editorial', path: editorialPath, items: [
    { label: 'editorialBlog', to: editorialPath },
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
  const { pathname, hash, key } = useLocation()
  const lastPath = useRef<string | null>(null)
  useLayoutEffect(() => {
    if (hash) document.getElementById(hash.slice(1))?.scrollIntoView?.()
    else if (lastPath.current !== pathname && window.scrollY > 0) window.scrollTo(0, 0)
    lastPath.current = pathname
  }, [pathname, hash])
  return (
    <div className="min-h-screen bg-surface">
      <header className="sticky top-0 z-20 border-b border-border bg-surface/95 backdrop-blur">
        <nav className="catalog-container relative flex h-16 items-center gap-1.5 sm:h-[72px] sm:gap-4 xl:gap-6" aria-label={t('siteNavigation')}>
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
          <HeaderMovieSearch key={key} />
          <div className="flex items-center lg:hidden">
            <details className="group">
              <summary className="grid size-11 cursor-pointer list-none place-items-center rounded-lg focus-visible:outline-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden" aria-label={t('openSiteMenu')}><Menu size={22} /></summary>
              <div className="customer-mobile-menu">
                {siteSections.map((section) => <SiteSection key={section.path} section={section} />)}
                {!user && <Link className="rounded-lg px-3 py-3 text-sm font-semibold" to="/login">{t('signIn')}</Link>}
              </div>
            </details>
          </div>
          <LanguageSwitcher variant="compact" />
          {user ? (
              <details key={pathname} className="group relative shrink-0" onBlur={(event) => {
                if (!event.currentTarget.contains(event.relatedTarget)) event.currentTarget.open = false
              }} onKeyDown={(event) => {
                if (event.key !== 'Escape' || !event.currentTarget.open) return
                event.stopPropagation()
                event.currentTarget.open = false
                event.currentTarget.querySelector('summary')?.focus()
              }}>
                <summary aria-label={t('account')} className="flex min-h-11 min-w-11 cursor-pointer list-none items-center justify-center gap-2 rounded-lg bg-primary px-2 text-sm font-semibold text-white hover:bg-primary-hover focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden">
                  <UserRound size={20} aria-hidden="true" />
                  <span className="hidden lg:inline">{t('account')}</span>
                  <ChevronDown className="hidden transition-transform group-open:rotate-180 lg:block" size={17} aria-hidden="true" />
                </summary>
                <div className="absolute right-0 top-full z-20 mt-2 min-w-44 rounded-xl border border-border bg-surface p-1.5 shadow-lg shadow-slate-900/10">
                  <Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to={dashboardPath(user.roles)}><LayoutDashboard size={18} aria-hidden="true" />Dashboard</Link>
                  {user.roles.includes('CUSTOMER') && <>
                    <Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to="/me/tickets"><Ticket size={18} aria-hidden="true" />{t('myTickets')}</Link>
                    <Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to="/me/profile"><UserRound size={18} aria-hidden="true" />{t('profile')}</Link>
                    <Link className="flex min-h-11 items-center gap-2 rounded-lg px-3 text-sm font-medium text-text-primary hover:bg-primary-soft" to="/me/billing"><ReceiptText size={18} aria-hidden="true" />{t('billing')}</Link>
                  </>}
                  <button onClick={() => void logout()} className="flex min-h-11 w-full items-center gap-2 rounded-lg px-3 text-left text-sm font-medium text-text-primary hover:bg-primary-soft"><LogOut size={18} aria-hidden="true" />{t('signOut')}</button>
                </div>
              </details>
          ) : (
            <Link className="hidden min-h-11 shrink-0 items-center rounded-lg px-2 text-sm font-semibold text-text-primary hover:text-primary-text lg:inline-flex" to="/login">{t('signIn')}</Link>
          )}
        </nav>
      </header>
      <Outlet />
      <CustomerFooter />
    </div>
  )
}
