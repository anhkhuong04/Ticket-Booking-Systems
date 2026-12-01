import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import logo from '../../assets/logo-banners/logo.png'
import { editorialPath } from '../editorial/editorialApi'
import { siteInformation } from './siteInformation'

export function CustomerFooter() {
  const { t, i18n } = useTranslation()
  const language = i18n.resolvedLanguage === 'en' ? 'en' : 'vi'

  return <footer className="catalog-shell-footer">
    <div className="catalog-container catalog-footer-grid">
      <nav aria-labelledby="footer-introduction">
        <h2 id="footer-introduction">{t('footerIntroduction')}</h2>
        <ul>{Object.values(siteInformation).map((page) => <li key={page.path}>
          <Link to={page.path}>{page.copy[language].title}</Link>
        </li>)}</ul>
      </nav>
      <nav aria-labelledby="footer-editorial">
        <h2 id="footer-editorial">{t('editorial')}</h2>
        <ul>
          <li><Link to={editorialPath}>{t('editorialBlog')}</Link></li>
          <li><Link to="/movies?status=NOW_SHOWING">{t('nowShowing')}</Link></li>
          <li><Link to="/movies?status=COMING_SOON">{t('comingSoon')}</Link></li>
        </ul>
      </nav>
      <nav aria-labelledby="footer-support">
        <h2 id="footer-support">{t('support')}</h2>
        <ul>
          <li><Link to="/cinemas">{t('cinemaDirectory')}</Link></li>
          <li><Link to="/#dat-ve-nhanh">{t('quickBuy')}</Link></li>
        </ul>
      </nav>
      <div className="catalog-footer-brand">
        <Link to="/" aria-label={`LAK Cinema - ${t('home')}`}>
          <img src={logo} alt="LAK Cinema" className="h-12 w-auto object-contain" loading="lazy" />
        </Link>
        <p>{t('footerBrandDescription')}</p>
      </div>
    </div>
    <div className="catalog-container catalog-footer-base">© LAK Cinema</div>
  </footer>
}
