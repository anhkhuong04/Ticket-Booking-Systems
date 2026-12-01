import { useTranslation } from 'react-i18next'
import { siteInformation } from './siteInformation'

export function SiteInformationPage({ page }: { page: keyof typeof siteInformation }) {
  const { i18n } = useTranslation()
  const language = i18n.resolvedLanguage === 'en' ? 'en' : 'vi'
  const content = siteInformation[page].copy[language]

  return <main className="catalog-container catalog-page catalog-index">
    <article className="mx-auto max-w-3xl">
      <header className="border-b border-border pb-6 sm:pb-8">
        <h1 className="catalog-title">{content.title}</h1>
        <p className="mt-4 max-w-2xl text-base leading-7 text-text-secondary sm:text-lg">{content.summary}</p>
      </header>
      <div className="mt-7 space-y-7 sm:mt-9 sm:space-y-9">
        {content.sections.map(([title, paragraph]) => <section key={title}>
          <h2 className="text-lg font-bold text-text-primary sm:text-xl">{title}</h2>
          <p className="mt-2 leading-7 text-text-secondary">{paragraph}</p>
        </section>)}
      </div>
    </article>
  </main>
}
