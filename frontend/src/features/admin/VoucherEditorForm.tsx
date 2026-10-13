import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import type { VoucherAdminView, VoucherWrite } from './voucherAdminApi'
import { vietnamInput, vietnamInstant, voucherButton, voucherControl } from './voucherUi'

export type VoucherOption = { id: string; label: string }
type Props = {
  voucher?: VoucherAdminView; movies: VoucherOption[]; cinemas: VoucherOption[]
  busy: boolean; blocked: boolean; onSave: (payload: VoucherWrite) => void; onCancel: () => void
}
function optionalInteger(value: FormDataEntryValue | null): number | null { return value === '' || value === null ? null : Number(value) }
function integer(value: number | null, minimum: number) { return value === null || Number.isSafeInteger(value) && value >= minimum }
function ScopeInput({ name, label, options, selected, disabled }: { name: string; label: string; options: VoucherOption[]; selected: string[]; disabled: boolean }) {
  // Preserve selected archived IDs even when the options lookup does not return them.
  const combined = [...options, ...selected.filter(id => !options.some(option => option.id === id)).map(id => ({ id, label: id }))]
  return <label className="grid gap-2 text-sm font-medium">{label}<select name={name} multiple size={5} defaultValue={selected} disabled={disabled} className={`${voucherControl} py-2`}>
    {combined.map(option => <option key={option.id} value={option.id}>{option.label}</option>)}
  </select></label>
}
export function VoucherEditorForm({ voucher, movies, cinemas, busy, blocked, onSave, onCancel }: Props) {
  const { t } = useTranslation()
  const [type, setType] = useState<VoucherWrite['discountType']>(voucher?.discountType ?? 'FIXED')
  const [validation, setValidation] = useState(false)
  const locked = voucher?.hasRedemptions ?? false
  const save = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (busy || blocked) return
    const form = new FormData(event.currentTarget)
    const payload: VoucherWrite = {
      code: voucher?.code ?? String(form.get('code')).trim().toUpperCase(),
      discountType: locked && voucher ? voucher.discountType : type,
      discountValue: locked && voucher ? voucher.discountValue : Number(form.get('discountValue')),
      minOrderAmount: locked && voucher ? voucher.minOrderAmount : Number(form.get('minOrderAmount')),
      maxDiscountAmount: locked && voucher ? voucher.maxDiscountAmount : type === 'PERCENT' ? optionalInteger(form.get('maxDiscountAmount')) : null,
      startsAt: voucher && (locked || String(form.get('startsAt') ?? '') === vietnamInput(voucher.startsAt)) ? voucher.startsAt : vietnamInstant(String(form.get('startsAt') ?? '')),
      endsAt: voucher && (locked || String(form.get('endsAt') ?? '') === vietnamInput(voucher.endsAt)) ? voucher.endsAt : vietnamInstant(String(form.get('endsAt') ?? '')),
      usageLimit: locked && voucher?.usageLimit === null ? null : optionalInteger(form.get('usageLimit')),
      perUserLimit: locked && voucher ? voucher.perUserLimit : optionalInteger(form.get('perUserLimit')),
      status: form.get('status') === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE',
      movieIds: locked && voucher ? voucher.movieIds : form.getAll('movieIds').map(String),
      cinemaIds: locked && voucher ? voucher.cinemaIds : form.getAll('cinemaIds').map(String),
      version: voucher?.version ?? 0,
    }
    const invalid = !payload.code || payload.code.length > 64 || !integer(payload.discountValue, 1)
      || payload.discountType === 'PERCENT' && payload.discountValue > 100 || !integer(payload.minOrderAmount, 0)
      || !integer(payload.maxDiscountAmount, 1) || !integer(payload.usageLimit, 1) || !integer(payload.perUserLimit, 1)
      || payload.startsAt !== null && payload.endsAt !== null && Date.parse(payload.endsAt) <= Date.parse(payload.startsAt)
      || payload.movieIds.length > 50 || payload.cinemaIds.length > 50
      || payload.usageLimit !== null && (payload.usageLimit < (voucher?.usageCount ?? 0) || locked && voucher?.usageLimit !== null && payload.usageLimit < (voucher?.usageLimit ?? 0))
    setValidation(invalid)
    if (!invalid) onSave(payload)
  }
  const field = (label: string, name: string, value: string | number, options: { type?: string; disabled?: boolean; min?: number; max?: number; required?: boolean } = {}) =>
    <label className="grid gap-2 text-sm font-medium">{t(label)}<input name={name} defaultValue={value} type={options.type ?? 'number'} disabled={busy || options.disabled} min={options.min} max={options.max} required={options.required} step={options.type === 'datetime-local' ? 60 : 1} className={voucherControl} aria-describedby={validation ? 'voucher-validation' : undefined} /></label>
  return <form onSubmit={save} className="space-y-5">
    {locked && <p className="rounded-xl bg-primary-soft p-3 text-sm text-text-secondary">{t('voucherLocked')}</p>}
    {voucher && <p className="text-sm text-text-secondary">{t('voucherUsage')}: {voucher.usageCount} / {voucher.usageLimit ?? t('voucherUnlimited')}</p>}
    {validation && <p id="voucher-validation" role="alert" className="text-sm text-primary">{t('voucherValidation')}</p>}
    <div className="grid gap-4 sm:grid-cols-2">
      {field('voucherCode', 'code', voucher?.code ?? '', { type: 'text', disabled: !!voucher, required: true })}
      <label className="grid gap-2 text-sm font-medium">{t('voucherType')}<select name="discountType" value={type} onChange={e => setType(e.target.value === 'PERCENT' ? 'PERCENT' : 'FIXED')} disabled={busy || locked} className={voucherControl}><option value="FIXED">{t('voucherFixed')}</option><option value="PERCENT">{t('voucherPercent')}</option></select></label>
      {field('voucherValue', 'discountValue', voucher?.discountValue ?? '', { min: 1, max: type === 'PERCENT' ? 100 : undefined, disabled: locked, required: true })}
      {field('voucherMinimum', 'minOrderAmount', voucher?.minOrderAmount ?? 0, { min: 0, disabled: locked, required: true })}
      {type === 'PERCENT' && field('voucherCap', 'maxDiscountAmount', voucher?.maxDiscountAmount ?? '', { min: 1, disabled: locked })}
      {field('voucherStarts', 'startsAt', vietnamInput(voucher?.startsAt ?? null), { type: 'datetime-local', disabled: locked })}
      {field('voucherEnds', 'endsAt', vietnamInput(voucher?.endsAt ?? null), { type: 'datetime-local', disabled: locked })}
      {field('voucherQuota', 'usageLimit', voucher?.usageLimit ?? '', { min: locked ? voucher?.usageLimit ?? 1 : Math.max(1, voucher?.usageCount ?? 0), disabled: locked && voucher?.usageLimit === null })}
      {field('voucherPerUser', 'perUserLimit', voucher?.perUserLimit ?? '', { min: 1, disabled: locked })}
      <label className="grid gap-2 text-sm font-medium">{t('voucherStatus')}<select name="status" defaultValue={voucher?.status ?? 'ACTIVE'} disabled={busy} className={voucherControl}><option value="ACTIVE">{t('voucherActive')}</option><option value="INACTIVE">{t('voucherInactive')}</option></select></label>
    </div>
    <p className="text-sm text-text-secondary">{t('voucherScopeHint')}</p>
    <div className="grid gap-4 sm:grid-cols-2"><ScopeInput name="movieIds" label={t('voucherMovies')} options={movies} selected={voucher?.movieIds ?? []} disabled={busy || locked} /><ScopeInput name="cinemaIds" label={t('voucherCinemas')} options={cinemas} selected={voucher?.cinemaIds ?? []} disabled={busy || locked} /></div>
    <footer className="flex flex-wrap justify-end gap-3"><button type="button" onClick={onCancel} disabled={busy} className={voucherButton}>{t('voucherCancel')}</button><button type="submit" disabled={busy || blocked} className={`${voucherButton} border-primary bg-primary text-white hover:bg-primary-hover`}>{t(busy ? 'processing' : 'voucherSave')}</button></footer>
  </form>
}
