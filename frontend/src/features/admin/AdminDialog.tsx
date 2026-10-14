import { useId, useRef, type ReactNode } from 'react'
import { useDialogFocus } from './useDialogFocus'
import { X } from 'lucide-react'
import { useTranslation } from 'react-i18next'

type Props = {
  title: string
  description?: string
  children: ReactNode
  onClose: () => void
  size?: 'default' | 'large'
  placement?: 'center' | 'drawer'
}

export function AdminDialog({ title, description, children, onClose, size = 'default', placement = 'center' }: Props) {
  const { t } = useTranslation()
  const dialogRef = useRef<HTMLElement>(null)
  const titleId = useId()
  const descriptionId = useId()
  useDialogFocus(dialogRef, onClose)

  return (
    <div className={`fixed inset-0 z-50 bg-slate-950/40 p-4 ${placement === 'drawer' ? 'flex justify-end' : 'grid place-items-center'}`} role="presentation">
      <button type="button" aria-label={t('adminCloseDialog', { defaultValue: 'Đóng hộp thoại' })} onClick={onClose} className="absolute inset-0 cursor-default" />
      <section ref={dialogRef} tabIndex={-1} role="dialog" aria-modal="true" aria-labelledby={titleId} aria-describedby={description ? descriptionId : undefined} className={`relative z-10 max-h-[calc(100dvh-2rem)] w-full overflow-y-auto rounded-2xl border border-border bg-surface shadow-xl ${placement === 'drawer' ? 'h-full max-w-xl' : size === 'large' ? 'max-w-4xl' : 'max-w-xl'}`}>
        <header className="sticky top-0 z-10 flex items-start justify-between gap-4 border-b border-border bg-surface px-5 py-4">
          <div>
            <h2 id={titleId} className="text-lg font-bold text-text-primary">{title}</h2>
            {description && <p id={descriptionId} className="mt-1 text-sm text-text-secondary">{description}</p>}
          </div>
          <button type="button" onClick={onClose} className="grid size-11 shrink-0 place-items-center rounded-xl text-text-secondary hover:bg-primary-soft hover:text-primary focus-visible:outline-2 focus-visible:outline-primary" aria-label={t('adminCloseDialog', { defaultValue: 'Đóng hộp thoại' })}><X size={20} aria-hidden="true" /></button>
        </header>
        <div className="p-5">{children}</div>
      </section>
    </div>
  )
}
