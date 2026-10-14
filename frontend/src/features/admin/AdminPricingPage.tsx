import { useCallback, useRef, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthProvider'
import { createPriceProfile, createPriceRule, deactivatePriceProfile, deletePriceRule, getAdminCinemas, getAuditoriums, getPricingCatalog, getSchedulingMovies, updatePriceProfile, updatePriceRule, type PriceProfile, type PriceProfileDetail, type PriceRule } from './adminApi'
import { AdminDialog } from './AdminDialog'
import { AdminPage, ConfirmDialog, LoadingRows, Notice, StatusBadge } from './AdminUi'
import { adminError } from './adminErrors'
import { useAdminQuery } from './useAdminQuery'
import { ShowtimeForm } from './ShowtimeForm'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const dayNames = { ANY: 'Mọi ngày', WEEKDAY: 'Ngày thường', WEEKEND: 'Cuối tuần' }
const seatNames: Record<string, string> = { STANDARD: 'Thường', VIP: 'VIP', COUPLE: 'Đôi (mỗi ghế)' }
type Editor = { kind: 'profile'; value?: PriceProfile } | { kind: 'rule'; profileId: string; value?: PriceRule }
type Deletion = { kind: 'profile' | 'rule'; id: string; label: string }

export function AdminPricingPage() {
  const { user } = useAuth(), [params, setParams] = useSearchParams()
  const superAdmin = user?.roles.includes('SUPER_ADMIN') ?? false
  const loadCinemas = useCallback(() => getAdminCinemas(), [])
  const cinemas = useAdminQuery('pricing-cinemas', loadCinemas)
  const cinemaId = params.get('cinemaId') || cinemas.data?.[0]?.id || ''
  const load = useCallback((signal: AbortSignal) => cinemaId ? getPricingCatalog(cinemaId, signal) : Promise.resolve([]), [cinemaId])
  const result = useAdminQuery(cinemaId, load)
  const [editor, setEditor] = useState<Editor | null>(null), [deletion, setDeletion] = useState<Deletion | null>(null)
  const [busy, setBusy] = useState(false), saving = useRef(false), [error, setError] = useState<string | null>(null)
  const [previewOpen, setPreviewOpen] = useState(false)
  async function remove() {
    if (!deletion || saving.current) return
    saving.current = true; setBusy(true); setError(null)
    try { if (deletion.kind === 'profile') await deactivatePriceProfile(deletion.id); else await deletePriceRule(deletion.id); setDeletion(null); result.reload() }
    catch (reason) { setError(adminError(reason)); result.reload() } finally { saving.current = false; setBusy(false) }
  }
  const canEdit = (detail: PriceProfileDetail) => superAdmin || detail.profile.cinemaId === cinemaId
  return <AdminPage title="Bảng giá" description="Bảng giá chỉ áp dụng khi tạo suất mới. Giá của các suất và đơn đã tạo được giữ nguyên theo snapshot." action={<button className="primary-button" disabled={!cinemaId || result.loading} onClick={() => setEditor({ kind: 'profile' })}>Thêm bảng giá</button>}>
    {cinemas.loading ? <LoadingRows /> : cinemas.error ? <Notice error={cinemas.error} retry={cinemas.reload} /> : <div className="admin-card flex flex-wrap items-end justify-between gap-4"><label className="min-w-0 flex-1 text-sm font-medium">Chi nhánh<select value={cinemaId} className="control mt-1" onChange={event => setParams({ cinemaId: event.target.value })}><option value="" disabled>Chọn chi nhánh</option>{cinemas.data?.map(cinema => <option key={cinema.id} value={cinema.id}>{cinema.name}</option>)}</select></label><button className="secondary-button" disabled={!cinemaId} onClick={() => setPreviewOpen(true)}>Xem trước giá theo suất</button><button className="secondary-button" disabled={result.loading} onClick={result.reload}>Tải lại</button></div>}
    {result.loading ? <LoadingRows /> : result.error ? <Notice error={result.error} retry={result.reload} /> : <section className="space-y-4">{result.data?.map(detail => <article key={detail.profile.id} className="admin-card"><header className="flex flex-wrap items-start justify-between gap-4"><div><p className="mb-1 text-xs font-semibold text-text-secondary">{detail.profile.cinemaId ? 'CHI NHÁNH' : 'HỆ THỐNG · DÙNG CHUNG'}</p><h2 className="text-lg font-semibold">{detail.profile.name}</h2><p className="my-2 text-sm text-text-secondary">Hiệu lực: {detail.profile.effectiveFrom} → {detail.profile.effectiveTo || 'Không giới hạn'}</p><StatusBadge value={detail.profile.status} /></div>{canEdit(detail) ? <div className="flex flex-wrap gap-2"><button className="secondary-button" onClick={() => setEditor({ kind: 'profile', value: detail.profile })}>Sửa bảng giá</button><button className="secondary-button" disabled={detail.profile.status !== 'ACTIVE'} onClick={() => setEditor({ kind: 'rule', profileId: detail.profile.id })}>Thêm quy tắc</button><button className="secondary-button" disabled={detail.profile.status === 'INACTIVE'} onClick={() => { setError(null); setDeletion({ kind: 'profile', id: detail.profile.id, label: detail.profile.name }) }}>Ngừng hiệu lực</button></div> : <p className="text-xs text-text-secondary">Chỉ Super Admin được sửa bảng giá hệ thống.</p>}</header><div className="admin-table-scroll mt-4" role="region" aria-label={`Quy tắc ${detail.profile.name}`} tabIndex={0}><table className="w-full min-w-[640px] text-left text-sm"><thead><tr><th>Ngày / giờ</th><th>Định dạng</th><th>Loại ghế</th><th className="text-right">Giá VND</th><th className="text-right">Ưu tiên</th><th>Thao tác</th></tr></thead><tbody>{detail.rules.map(rule => <tr key={rule.id}><td>{dayNames[rule.dayType]}<small className="block text-text-secondary">{rule.timeFrom ? `${rule.timeFrom}–${rule.timeTo}` : 'Cả ngày'}</small></td><td>{rule.screenFormat || 'Mọi định dạng'}</td><td>{seatNames[rule.seatType ?? ''] || 'Mọi loại ghế'}</td><td className="text-right font-semibold tabular-nums">{money.format(rule.amount)}</td><td className="text-right tabular-nums">{rule.priority}</td><td>{canEdit(detail) ? <div className="flex gap-2"><button className="secondary-button" onClick={() => setEditor({ kind: 'rule', profileId: detail.profile.id, value: rule })}>Sửa</button><button className="secondary-button" onClick={() => { setError(null); setDeletion({ kind: 'rule', id: rule.id, label: `${dayNames[rule.dayType]} · ${money.format(rule.amount)}` }) }}>Xóa</button></div> : 'Chỉ xem'}</td></tr>)}</tbody></table>{!detail.rules.length && <p className="admin-empty">Chưa có quy tắc. Thêm quy tắc trước khi dùng bảng giá cho suất mới.</p>}</div></article>)}{!result.data?.length && <p className="admin-empty">Chưa có bảng giá chi nhánh hoặc bảng giá hệ thống.</p>}</section>}
    {editor && <PricingEditor key={`${cinemaId}:${editor.kind}:${editor.value?.id ?? 'new'}`} editor={editor} cinemaId={cinemaId} superAdmin={superAdmin} onClose={() => setEditor(null)} onSaved={() => { setEditor(null); result.reload() }} />}
    {deletion && <ConfirmDialog title={deletion.kind === 'profile' ? 'Ngừng hiệu lực bảng giá?' : 'Xóa quy tắc giá?'} busy={busy} error={error} onCancel={() => setDeletion(null)} onConfirm={() => void remove()}><p>{deletion.label}</p><p className="mt-3">Giá đã lưu của các suất chiếu và đơn hiện có được giữ nguyên.</p></ConfirmDialog>}
    {previewOpen && <AdminDialog title="Xem trước giá theo suất" onClose={() => { if (!busy) setPreviewOpen(false) }}><PricingPreview key={cinemaId} cinemaId={cinemaId} onBusy={setBusy} /></AdminDialog>}
  </AdminPage>
}

function PricingEditor({ editor, cinemaId, superAdmin, onClose, onSaved }: { editor: Editor; cinemaId: string; superAdmin: boolean; onClose: () => void; onSaved: () => void }) {
  const [busy, setBusy] = useState(false), saving = useRef(false), [error, setError] = useState<string | null>(null)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (saving.current) return
    const data = new FormData(event.currentTarget)
    saving.current = true; setBusy(true); setError(null)
    try {
      if (editor.kind === 'profile') {
        const command = { cinemaId: editor.value ? editor.value.cinemaId : data.get('scope') === 'system' ? null : cinemaId, name: String(data.get('name')).trim(), effectiveFrom: String(data.get('effectiveFrom')), effectiveTo: String(data.get('effectiveTo')) || null, status: editor.value?.status ?? 'ACTIVE' as const }
        if (editor.value) await updatePriceProfile(editor.value.id, command); else await createPriceProfile(command)
      } else {
        const dayType = data.get('dayType'); if (dayType !== 'ANY' && dayType !== 'WEEKDAY' && dayType !== 'WEEKEND') return
        const command: Omit<PriceRule, 'id' | 'profileId'> = { dayType, timeFrom: String(data.get('timeFrom')) || null, timeTo: String(data.get('timeTo')) || null, screenFormat: String(data.get('screenFormat')).trim() || null, seatType: String(data.get('seatType')) || null, amount: Number(data.get('amount')), priority: Number(data.get('priority')) }
        if (Boolean(command.timeFrom) !== Boolean(command.timeTo) || (command.timeFrom && command.timeTo && command.timeFrom >= command.timeTo)) { setError('Nhập đủ giờ bắt đầu và kết thúc; giờ kết thúc phải sau giờ bắt đầu.'); return }
        if (editor.value) await updatePriceRule(editor.value.id, command); else await createPriceRule(editor.profileId, command)
      }
      onSaved()
    } catch (reason) { setError(adminError(reason)) } finally { saving.current = false; setBusy(false) }
  }
  return <AdminDialog title={`${editor.value ? 'Sửa' : 'Thêm'} ${editor.kind === 'profile' ? 'bảng giá' : 'quy tắc giá'}`} onClose={() => { if (!busy) onClose() }}><Notice error={error} /><form onSubmit={event => void submit(event)} className="space-y-4"><fieldset disabled={busy} className="space-y-4">{editor.kind === 'profile' ? <>{!editor.value && superAdmin && <label className="block text-sm font-medium">Phạm vi<select name="scope" className="control mt-1"><option value="cinema">Chi nhánh đang chọn</option><option value="system">Toàn hệ thống</option></select></label>}<label className="block text-sm font-medium">Tên bảng giá<input required maxLength={150} name="name" defaultValue={editor.value?.name} className="control mt-1" /></label><label className="block text-sm font-medium">Hiệu lực từ<input required name="effectiveFrom" type="date" defaultValue={editor.value?.effectiveFrom} className="control mt-1" /></label><label className="block text-sm font-medium">Hiệu lực đến (tùy chọn)<input name="effectiveTo" type="date" defaultValue={editor.value?.effectiveTo ?? ''} className="control mt-1" /></label></> : <><label className="block text-sm font-medium">Loại ngày<select name="dayType" defaultValue={editor.value?.dayType ?? 'ANY'} className="control mt-1">{Object.entries(dayNames).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label><div className="grid grid-cols-2 gap-3"><label className="text-sm font-medium">Từ giờ<input name="timeFrom" type="time" defaultValue={editor.value?.timeFrom ?? ''} className="control mt-1" /></label><label className="text-sm font-medium">Đến giờ<input name="timeTo" type="time" defaultValue={editor.value?.timeTo ?? ''} className="control mt-1" /></label></div><label className="block text-sm font-medium">Định dạng<select name="screenFormat" defaultValue={editor.value?.screenFormat ?? ''} className="control mt-1"><option value="">Mọi định dạng</option>{['2D', '3D', 'IMAX', '4DX'].map(value => <option key={value}>{value}</option>)}</select></label><label className="block text-sm font-medium">Loại ghế<select name="seatType" defaultValue={editor.value?.seatType ?? ''} className="control mt-1"><option value="">Mọi loại ghế</option>{Object.entries(seatNames).map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label><label className="block text-sm font-medium">Giá mỗi ghế (VND)<input required name="amount" type="number" min={1} max={2147483647} step={1} defaultValue={editor.value?.amount} className="control mt-1" /></label><label className="block text-sm font-medium">Độ ưu tiên<input required name="priority" type="number" min={0} max={2147483647} step={1} defaultValue={editor.value?.priority ?? 0} className="control mt-1" /><span className="mt-1 block text-xs text-text-secondary">Số lớn hơn được ưu tiên. Không tạo hai quy tắc cùng mức ưu tiên cho cùng điều kiện.</span></label></>}</fieldset><div className="admin-form-actions"><button type="button" className="secondary-button" disabled={busy} onClick={onClose}>Quay lại</button><button className="primary-button" disabled={busy}>{busy ? 'Đang lưu…' : 'Lưu thay đổi'}</button></div></form></AdminDialog>
}
function PricingPreview({ cinemaId, onBusy }: { cinemaId: string; onBusy: (busy: boolean) => void }) {
  const load = useCallback(async (signal: AbortSignal) => { const [rooms, movies] = await Promise.all([getAuditoriums(cinemaId), getSchedulingMovies(signal)]); return { rooms, movies } }, [cinemaId])
  const result = useAdminQuery(cinemaId, load)
  return result.loading ? <LoadingRows /> : result.error ? <Notice error={result.error} retry={result.reload} /> : result.data ? <ShowtimeForm {...result.data} date={new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())} onBusy={onBusy} /> : null
}
