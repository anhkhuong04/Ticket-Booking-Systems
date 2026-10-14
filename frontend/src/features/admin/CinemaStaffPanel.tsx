import { useCallback, useRef, useState, type FormEvent } from 'react'
import { isAxiosError } from 'axios'
import { useSearchParams } from 'react-router-dom'
import { findStaff, saveStaff, type BranchStaff, type StaffCommand } from './branchApi'
import { AdminDialog } from './AdminDialog'
import { AdminFilters, LoadingRows, Notice, Pagination, StatusBadge } from './AdminUi'
import { useAdminQuery } from './useAdminQuery'
import { adminError } from './adminErrors'

const positions = { BOX_OFFICE: 'Bán vé', TICKET_ATTENDANT: 'Soát vé', PROJECTIONIST: 'Kỹ thuật chiếu', CUSTOMER_SERVICE: 'Chăm sóc khách hàng' }
const today = () => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())

export function CinemaStaffPanel({ cinemaId }: { cinemaId: string }) {
  const [params, setParams] = useSearchParams()
  const query = new URLSearchParams()
  for (const key of ['q', 'status', 'position', 'page']) if (params.get(key)) query.set(key, params.get(key) ?? '')
  query.set('size', '20')
  const search = query.toString()
  const load = useCallback((signal: AbortSignal) => findStaff(cinemaId, Object.fromEntries(new URLSearchParams(search)), signal), [cinemaId, search])
  const result = useAdminQuery(`${cinemaId}:${search}`, load)
  const [editor, setEditor] = useState<{ staff?: BranchStaff } | null>(null)
  const filter = (key: string, value: string) => setParams(current => { const next = new URLSearchParams(current); if (value) next.set(key, value); else next.delete(key); if (key !== 'page') next.delete('page'); return next })
  return <section className="space-y-4" aria-labelledby="staff-title"><div className="flex flex-wrap items-start justify-between gap-3"><div><h2 id="staff-title" className="text-xl font-semibold">Nhân viên chi nhánh</h2><p className="mt-2 text-sm text-text-secondary">Hồ sơ nghiệp vụ, không cấp tài khoản hoặc quyền đăng nhập.</p></div><button className="primary-button" onClick={() => setEditor({})}>Thêm nhân viên</button></div>
    <AdminFilters><div className="admin-filter-grid"><label>Tìm nhân viên<input maxLength={150} value={params.get('q') ?? ''} onChange={event => filter('q', event.target.value)} className="control mt-1" placeholder="Mã hoặc họ tên" /></label><label>Vị trí<select value={params.get('position') ?? ''} onChange={event => filter('position', event.target.value)} className="control mt-1"><option value="">Tất cả vị trí</option>{Object.entries(positions).map(([value, text]) => <option key={value} value={value}>{text}</option>)}</select></label><label>Trạng thái<select value={params.get('status') ?? ''} onChange={event => filter('status', event.target.value)} className="control mt-1"><option value="">Tất cả trạng thái</option><option value="ACTIVE">Đang làm việc</option><option value="INACTIVE">Đã nghỉ</option></select></label></div></AdminFilters>
    {result.loading ? <LoadingRows /> : result.error ? <Notice error={result.error} retry={result.reload} /> : result.data && <div className="admin-card p-0"><div className="admin-table-scroll" role="region" aria-label="Danh sách nhân viên" tabIndex={0}><table className="w-full text-left text-sm"><thead><tr><th>Mã nhân viên / họ tên</th><th>Vị trí</th><th>Ngày vào làm</th><th>Trạng thái</th><th>Thao tác</th></tr></thead><tbody>{result.data.content.map(staff => <tr key={staff.id}><td><span className="block font-semibold">{staff.fullName}</span><span className="text-xs text-text-secondary">{staff.employeeCode}</span></td><td>{positions[staff.position]}</td><td className="whitespace-nowrap">{new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date(`${staff.joinedOn}T00:00:00+07:00`))}</td><td><StatusBadge value={staff.status} /></td><td><button className="secondary-button" onClick={() => setEditor({ staff })} aria-label={`Sửa hồ sơ ${staff.fullName}`}>Sửa</button></td></tr>)}</tbody></table>{!result.data.content.length && <p className="admin-empty">Không có hồ sơ phù hợp với bộ lọc.</p>}</div><Pagination {...result.data} onPage={value => filter('page', String(value))} /></div>}
    {editor && <StaffEditor cinemaId={cinemaId} staff={editor.staff} onClose={() => setEditor(null)} onSaved={() => { setEditor(null); result.reload() }} />}
  </section>
}

function StaffEditor({ cinemaId, staff: original, onClose, onSaved }: { cinemaId: string; staff?: BranchStaff; onClose: () => void; onSaved: () => void }) {
  const [staff, setStaff] = useState(original), [busy, setBusy] = useState(false), saving = useRef(false)
  const [error, setError] = useState<string | null>(null), [conflict, setConflict] = useState(false), [review, setReview] = useState(false)
  const [draft, setDraft] = useState<StaffCommand | null>(null)
  async function persist(command: StaffCommand) {
    if (saving.current || conflict) return
    saving.current = true; setBusy(true); setError(null)
    try { await saveStaff(cinemaId, staff?.id, command); onSaved() }
    catch (reason) { setError(adminError(reason)); if (isAxiosError(reason) && reason.response?.status === 409) setConflict(true); setReview(false) }
    finally { saving.current = false; setBusy(false) }
  }
  async function reload() {
    if (!staff || saving.current) return
    saving.current = true; setBusy(true)
    try {
      const response = await findStaff(cinemaId, { q: staff.employeeCode, size: '100' })
      const current = response.content.find(item => item.id === staff.id)
      if (!current) { setError('Không tìm thấy hồ sơ. Đóng hộp thoại và tải lại danh sách.'); return }
      setStaff(current); setConflict(false); setDraft(null); setReview(false); setError(null)
    } catch (reason) { setError(adminError(reason)) } finally { saving.current = false; setBusy(false) }
  }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget), position = form.get('position')
    if (position !== 'BOX_OFFICE' && position !== 'TICKET_ATTENDANT' && position !== 'PROJECTIONIST' && position !== 'CUSTOMER_SERVICE') return
    const command: StaffCommand = { employeeCode: String(form.get('employeeCode')).trim(), fullName: String(form.get('fullName')).trim(), joinedOn: String(form.get('joinedOn')), position, status: form.get('status') === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE', version: staff?.version ?? 0 }
    setDraft(command)
    if (staff && command.status !== staff.status) setReview(true)
    else void persist(command)
  }
  return <AdminDialog title={staff ? `Hồ sơ ${staff.employeeCode}` : 'Thêm nhân viên'} onClose={() => { if (!busy) onClose() }}><Notice error={error} />{conflict && <div className="mt-3 rounded-lg bg-amber-50 p-4 text-sm text-amber-900"><p>Hồ sơ có thể đã thay đổi hoặc mã bị trùng. Dữ liệu đang nhập được giữ lại.</p>{staff ? <button type="button" className="secondary-button mt-3" disabled={busy} onClick={() => void reload()}>Bỏ bản nháp và tải hồ sơ mới nhất</button> : <button type="button" className="secondary-button mt-3" onClick={() => setConflict(false)}>Sửa mã nhân viên</button>}</div>}
    <form key={staff?.version ?? 'new'} onSubmit={submit} className="mt-4 space-y-4"><fieldset hidden={review} disabled={busy || conflict} className="space-y-4"><label className="block text-sm font-medium">Mã nhân viên<input required name="employeeCode" readOnly={Boolean(staff)} pattern="[A-Za-z0-9][A-Za-z0-9-]{2,79}" maxLength={80} defaultValue={staff?.employeeCode} className="control mt-1 read-only:bg-slate-50" /><span className="mt-1 block text-xs text-text-secondary">3–80 chữ Latin, số hoặc dấu gạch ngang. Mã không đổi sau khi tạo.</span></label><label className="block text-sm font-medium">Họ và tên<input required maxLength={150} name="fullName" defaultValue={staff?.fullName} className="control mt-1" /></label><label className="block text-sm font-medium">Vị trí<select name="position" defaultValue={staff?.position ?? 'BOX_OFFICE'} className="control mt-1">{Object.entries(positions).map(([value, text]) => <option key={value} value={value}>{text}</option>)}</select></label><label className="block text-sm font-medium">Ngày vào làm<input required type="date" name="joinedOn" defaultValue={staff?.joinedOn ?? today()} className="control mt-1" /></label><label className="block text-sm font-medium">Trạng thái<select name="status" defaultValue={staff?.status ?? 'ACTIVE'} className="control mt-1"><option value="ACTIVE">Đang làm việc</option><option value="INACTIVE">Đã nghỉ</option></select></label></fieldset>
      {review && draft && <p className="rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">Xác nhận chuyển {draft.fullName} sang trạng thái {draft.status === 'ACTIVE' ? 'đang làm việc' : 'đã nghỉ'}? Hồ sơ và lịch sử vẫn được giữ lại.</p>}
      <div className="admin-form-actions"><button type="button" className="secondary-button" disabled={busy} onClick={() => { if (review) setReview(false); else onClose() }}>{review ? 'Sửa tiếp' : 'Quay lại'}</button>{review && draft ? <button type="button" className="primary-button" disabled={busy || conflict} onClick={() => void persist(draft)}>{busy ? 'Đang lưu…' : 'Xác nhận thay đổi'}</button> : <button className="primary-button" disabled={busy || conflict}>{busy ? 'Đang lưu…' : 'Lưu hồ sơ'}</button>}</div>
    </form></AdminDialog>
}
