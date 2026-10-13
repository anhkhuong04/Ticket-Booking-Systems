import { Link } from 'react-router-dom'
import { useTranslation } from 'react-i18next'
import type { BreakdownRow, VoucherReportRow } from './reportingApi'
import { isMoney, revenueMetrics, voucherMetrics } from './reportingCopy'
export function ReportBreakdownTable({ rows, href }: { rows: BreakdownRow[]; href: (row: BreakdownRow) => string | null }) {
  const { t, i18n } = useTranslation()
  const locale = i18n.language === 'en' ? 'en-GB' : 'vi-VN'
  const money = new Intl.NumberFormat(locale, { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }), number = new Intl.NumberFormat(locale)
  const date = new Intl.DateTimeFormat(locale, { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short', timeStyle: 'short' })
  return <div className="overflow-x-auto"><table className="w-full min-w-[1150px] text-left text-sm"><thead><tr><th scope="col" className="p-3">{t('reportDimension')}</th>{Object.values(revenueMetrics).map(label => <th key={label} scope="col" className="p-3">{t(label)}</th>)}</tr></thead><tbody>{rows.map(row => {
    const link = href(row)
    return <tr key={row.key} className="border-t border-border"><th scope="row" className="p-3">{link ? <Link className="text-primary underline" to={link}>{row.label}</Link> : row.label}{row.startAt && <span className="block font-normal">{date.format(new Date(row.startAt))}</span>}</th>{(Object.keys(revenueMetrics) as (keyof typeof revenueMetrics)[]).map(field => <td key={field} className="p-3 tabular-nums">{row[field] == null ? '—' : field === 'occupancyPercent' ? `${row[field]}%` : isMoney(field) ? money.format(row[field]) : number.format(row[field])}</td>)}</tr>
  })}</tbody></table></div>
}
export function VoucherReportTable({ rows }: { rows: VoucherReportRow[] }) {
  const { t, i18n } = useTranslation(), locale = i18n.language === 'en' ? 'en-GB' : 'vi-VN'
  const money = new Intl.NumberFormat(locale, { style: 'currency', currency: 'VND', maximumFractionDigits: 0 }), number = new Intl.NumberFormat(locale)
  return <div className="overflow-x-auto"><table className="w-full min-w-[1100px] text-left text-sm"><thead><tr><th scope="col" className="p-3">{t('reportVoucher')}</th>{Object.values(voucherMetrics).map(label => <th key={label} scope="col" className="p-3">{t(label)}</th>)}</tr></thead><tbody>{rows.map(row => <tr key={row.voucherId} className="border-t border-border"><th scope="row" className="p-3">{row.code}</th>{(Object.keys(voucherMetrics) as (keyof typeof voucherMetrics)[]).map(field => <td key={field} className="p-3 tabular-nums">{isMoney(field) ? money.format(row[field]) : number.format(row[field])}</td>)}</tr>)}</tbody></table></div>
}
export function ReportPageChart({ rows }: { rows: BreakdownRow[] }) {
  const { t, i18n } = useTranslation()
  const money = new Intl.NumberFormat(i18n.language === 'en' ? 'en-GB' : 'vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 })
  const scale = Math.max(1, ...rows.map(row => Math.abs(row.netRevenue)))
  return <figure aria-labelledby="report-chart-title" className="rounded-xl border border-border bg-surface p-5">
    <figcaption><h3 id="report-chart-title" className="font-semibold">{t('reportChartTitle')}</h3><p className="mt-1 text-xs text-text-secondary">{t('reportChartHint')}</p></figcaption>
    <ul className="mt-4 max-h-72 space-y-3 overflow-y-auto">{rows.map(row => <li key={row.key} className="grid grid-cols-[minmax(6rem,1fr)_minmax(3rem,2fr)_7rem] items-center gap-3 text-xs"><span className="break-words">{row.label}</span><div aria-hidden="true" className="h-4 rounded bg-background"><div className={`h-4 rounded ${row.netRevenue < 0 ? 'bg-amber-500' : 'bg-primary'}`} style={{ width: `${Math.abs(row.netRevenue) / scale * 100}%` }} /></div><span className="text-right font-semibold">{money.format(row.netRevenue)}</span></li>)}</ul>
  </figure>
}
