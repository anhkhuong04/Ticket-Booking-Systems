import { isAxiosError } from 'axios'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { localizeApiError } from '../../shared/i18n/apiError'
import { previewVoucher, type VoucherPreview } from './voucherApi'
import './voucherCopy'

type Props = { holdId: string; value: string; disabled: boolean; error?: string | null; onChange: (value: string) => void; onPreview: (value: VoucherPreview | null) => void; onExpired: () => void }
export function VoucherEntry({ holdId, value, disabled, error, onChange, onPreview, onExpired }: Props) {
  const { t, i18n } = useTranslation()
  const key = `${holdId}|${value.trim().toUpperCase()}`
  const [pendingKey, setPendingKey] = useState<string | null>(null)
  const [state, setState] = useState<{ key: string; result?: VoucherPreview; error?: string } | null>(null)
  const request = useRef(0)
  useEffect(() => () => { request.current++ }, [holdId, value])
  const current = state?.key === key ? state : null
  const busy = pendingKey === key
  const money = new Intl.NumberFormat(i18n.language === 'en' ? 'en-GB' : 'vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 })
  const apply = async () => {
    if (disabled || busy || !value.trim()) return
    const token = ++request.current
    setPendingKey(key); setState(null); onPreview(null)
    try {
      const result = await previewVoucher(holdId, value.trim().toUpperCase())
      if (token !== request.current) return
      setState({ key, result }); onPreview(result)
    } catch (failure) {
      if (token !== request.current) return
      if (isAxiosError(failure) && failure.response?.status === 410) onExpired()
      else setState({ key, error: localizeApiError(failure, 'voucherInvalid', false) })
    } finally { if (token === request.current) setPendingKey(null) }
  }
  const change = (next: string) => { request.current++; setPendingKey(null); setState(null); onPreview(null); onChange(next) }
  const message = error || current?.error
  const preview = current?.result
  return <section className="mb-4 rounded-xl border border-border bg-surface p-4">
    <label htmlFor="voucher-code" className="text-sm font-semibold text-text-primary">{t('voucherInput')}</label>
    <div className="mt-2 flex flex-wrap gap-2">
      <input id="voucher-code" value={value} disabled={disabled} maxLength={64} onChange={event => change(event.target.value)} aria-invalid={!!message} aria-describedby={message ? 'voucher-error' : 'voucher-help'} className="min-h-11 min-w-0 flex-1 rounded-lg border border-border px-3 uppercase focus-visible:outline-2 focus-visible:outline-primary disabled:bg-background" />
      <button onClick={() => void apply()} disabled={disabled || busy || !value.trim()} className="min-h-11 rounded-lg border border-primary px-3 text-sm font-semibold text-primary disabled:opacity-50">{t(busy ? 'voucherPreviewBusy' : 'voucherApply')}</button>
      <button onClick={() => change('')} disabled={disabled || !value} className="min-h-11 rounded-lg border border-border px-3 text-sm font-semibold disabled:opacity-50">{t('voucherRemove')}</button>
    </div>
    {message && <p id="voucher-error" role="alert" className="mt-2 text-sm text-primary">{message}</p>}
    <p id="voucher-help" className="mt-2 text-xs text-text-secondary">{t('voucherPreviewHint')}</p>
    {preview && <dl aria-live="polite" className="mt-3 grid grid-cols-2 gap-2 text-sm sm:grid-cols-4">{(['subtotal', 'discountAmount', 'serviceFee', 'totalAmount'] as const).map((field, index) => <div key={field}><dt>{t(['voucherSubtotal', 'voucherDiscount', 'voucherFee', 'voucherTotal'][index])}</dt><dd className="font-semibold">{money.format(preview[field])}</dd></div>)}</dl>}
  </section>
}
