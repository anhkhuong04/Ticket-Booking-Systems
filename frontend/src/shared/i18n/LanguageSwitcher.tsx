import { ChevronDown, Languages } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import vietnamFlag from '../../assets/logo-banners/vietnam.png'
import englandFlag from '../../assets/logo-banners/england.png'

const languages = [
  { code: 'vi', label: 'Tiếng Việt', flag: vietnamFlag },
  { code: 'en', label: 'English', flag: englandFlag },
] as const

export function LanguageSwitcher({ variant = 'default' }: { variant?: 'default' | 'compact' }) {
  const { t, i18n } = useTranslation()
  const language = i18n.resolvedLanguage === 'en' ? 'en' : 'vi'
  const current = languages.find((item) => item.code === language) ?? languages[0]
  const compact = variant === 'compact'
  const flagClass = `${compact ? 'size-4' : 'size-5'} rounded-full object-cover`

  return <details className="group relative z-30 shrink-0">
    <summary className={`flex min-h-11 cursor-pointer list-none items-center rounded-lg font-semibold text-text-secondary hover:bg-primary-soft hover:text-text-primary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-primary [&::-webkit-details-marker]:hidden ${compact ? 'gap-1 px-1.5 text-xs' : 'gap-1.5 px-2 text-sm'}`} aria-label={t('language')}>
      {!compact && <Languages size={18} aria-hidden="true" />}
      <img src={current.flag} alt="" aria-hidden="true" className={flagClass} />
      <span className={compact ? undefined : 'hidden sm:inline'}>{current.code.toUpperCase()}</span>
      <ChevronDown className="transition-transform group-open:rotate-180" size={compact ? 14 : 16} aria-hidden="true" />
    </summary>
    <div className="absolute right-0 top-full z-30 mt-2 min-w-44 rounded-xl border border-border bg-surface p-1.5 shadow-lg shadow-slate-900/10">
      <p className="px-3 py-2 text-xs font-semibold uppercase tracking-wide text-text-muted">{t('language')}</p>
      {languages.map((item) => <button key={item.code} type="button" aria-pressed={language === item.code} onClick={(event) => {
        void i18n.changeLanguage(item.code)
        const disclosure = event.currentTarget.closest('details')
        disclosure?.removeAttribute('open')
        if (compact) disclosure?.querySelector('summary')?.focus()
      }} className={`flex min-h-11 w-full items-center gap-2 rounded-lg px-3 text-left font-medium transition-colors ${compact ? 'text-xs' : 'text-sm'} ${language === item.code ? 'bg-primary-soft text-primary' : 'text-text-primary hover:bg-primary-soft'}`}><img src={item.flag} alt="" aria-hidden="true" className={flagClass} /><span>{item.label}</span></button>)}
    </div>
  </details>
}
