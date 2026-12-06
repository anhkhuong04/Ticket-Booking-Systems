import { Link, NavLink, Outlet } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../auth/AuthProvider'
import { LanguageSwitcher } from '../../shared/i18n/LanguageSwitcher'

export function StaffShell() {
  const { t } = useTranslation()
  const { logout } = useAuth()
  return (
    <div className="min-h-screen bg-background">
      <header className="border-b border-border bg-surface px-4 pt-2">
        <div className="mx-auto max-w-5xl">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <Link to="/" className="flex min-h-11 items-center font-bold text-primary">LAK</Link>
            <div className="flex items-center gap-3">
              <LanguageSwitcher />
              <button onClick={() => void logout()} className="min-h-11 text-sm font-semibold">{t('signOut')}</button>
            </div>
          </div>
          <nav aria-label="Soát vé" className="flex flex-wrap gap-x-5 text-sm font-medium">
            <NavLink className="flex min-h-11 items-center aria-[current=page]:text-primary aria-[current=page]:underline" to="/staff/scanner">Quét QR</NavLink>
            <NavLink className="flex min-h-11 items-center aria-[current=page]:text-primary aria-[current=page]:underline" to="/staff/tickets">Tra cứu vé</NavLink>
            <NavLink className="flex min-h-11 items-center aria-[current=page]:text-primary aria-[current=page]:underline" to="/staff/scans">Lịch sử quét</NavLink>
          </nav>
        </div>
      </header>
      <Outlet />
    </div>
  )
}
