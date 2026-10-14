import { useCallback, useRef, useState, type FormEvent } from 'react'
import { Link, useParams, useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthProvider'
import { createCinema, getAdminCinemas, type CinemaAdmin } from './adminApi'
import { getBranch, provisionManager, saveCinema, type Branch, type ManagerCommand } from './branchApi'
import { AdminDialog } from './AdminDialog'
import { AdminPage, ConfirmDialog, AdminFilters, LoadingRows, Notice, Pagination, StatusBadge } from './AdminUi'
import { adminError } from './adminErrors'
import { useAdminQuery } from './useAdminQuery'
import { CinemaStaffPanel } from './CinemaStaffPanel'
import { CinemaRoomsPanel } from './CinemaRoomsPanel'

function ManagerFields() {
  return <fieldset className="space-y-3 rounded-xl border border-border p-4"><legend className="px-1 font-semibold">Cinema Manager của chi nhánh</legend><p className="text-sm text-text-secondary">Tạo một tài khoản mới, chỉ được quản lý chi nhánh này.</p><label className="block text-sm font-medium">Họ và tên manager<input required maxLength={150} name="managerName" autoComplete="off" className="control mt-1" /></label><label className="block text-sm font-medium">Email manager<input required maxLength={320} type="email" name="managerEmail" autoComplete="off" className="control mt-1" /></label><label className="block text-sm font-medium">Mật khẩu ban đầu<input required minLength={12} maxLength={72} type="password" name="managerPassword" autoComplete="new-password" className="control mt-1" /><span className="mt-1 block text-xs text-text-secondary">Ít nhất 12 ký tự, tối đa 72 byte UTF-8.</span></label></fieldset>
}
function managerCommand(data: FormData): ManagerCommand {
  return { fullName: String(data.get('managerName')).trim(), email: String(data.get('managerEmail')).trim(), password: String(data.get('managerPassword')) }
}
function CinemaFields({ cinema }: { cinema?: Branch['cinema'] }) {
  return <><label className="block text-sm font-medium">Tên rạp<input required maxLength={150} name="name" defaultValue={cinema?.name} className="control mt-1" /></label><label className="block text-sm font-medium">Địa chỉ<input required maxLength={500} name="address" defaultValue={cinema?.address} className="control mt-1" /></label><label className="block text-sm font-medium">Tỉnh / thành phố<input required maxLength={100} name="city" defaultValue={cinema?.city} className="control mt-1" /></label><input type="hidden" name="timezone" value="Asia/Ho_Chi_Minh" /><p className="text-sm text-text-secondary">Múi giờ: Việt Nam (UTC+7)</p></>
}
function cinemaCommand(data: FormData) {
  return { name: String(data.get('name')).trim(), address: String(data.get('address')).trim(), city: String(data.get('city')).trim(), timezone: 'Asia/Ho_Chi_Minh' }
}

export function AdminCinemasPage() {
  const { user } = useAuth()
  const [params, setParams] = useSearchParams()
  const load = useCallback(() => getAdminCinemas(), [])
  const result = useAdminQuery('cinemas', load)
  const [open, setOpen] = useState(false), [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false), saving = useRef(false)
  const q = params.get('q') ?? '', status = params.get('status') ?? '', city = params.get('city') ?? ''
  const page = Math.max(0, Number(params.get('page')) || 0), size = 12
  const filtered = (result.data ?? []).filter(c => (!q || `${c.name} ${c.city} ${c.address}`.toLocaleLowerCase('vi').includes(q.toLocaleLowerCase('vi'))) && (!status || c.status === status) && (!city || c.city === city))
  const filter = (key: string, value: string) => setParams(current => { const next = new URLSearchParams(current); if (value) next.set(key, value); else next.delete(key); if (key !== 'page') next.delete('page'); return next })
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (saving.current) return
    const data = new FormData(event.currentTarget), manager = managerCommand(data)
    if (new TextEncoder().encode(manager.password).length > 72) { setError('Mật khẩu vượt quá 72 byte UTF-8.'); return }
    saving.current = true; setBusy(true); setError(null)
    try { await createCinema({ ...cinemaCommand(data), status: 'ACTIVE', manager }); setOpen(false); result.reload() }
    catch (reason) { setError(adminError(reason)) } finally { saving.current = false; setBusy(false) }
  }
  return <AdminPage title="Chi nhánh rạp" description="Xem thông tin chi nhánh, phòng chiếu và hồ sơ nhân viên trong phạm vi quản lý." action={user?.roles.includes('SUPER_ADMIN') && <button className="primary-button" onClick={() => { setError(null); setOpen(true) }}>Thêm chi nhánh</button>}>
    <AdminFilters><form className="admin-filter-grid" onSubmit={event => event.preventDefault()}><label>Tìm chi nhánh<input value={q} onChange={event => filter('q', event.target.value)} className="control mt-1" placeholder="Tên rạp hoặc địa chỉ" /></label><label>Tỉnh / thành phố<select value={city} onChange={event => filter('city', event.target.value)} className="control mt-1"><option value="">Tất cả</option>{[...new Set(result.data?.map(c => c.city))].toSorted((a, b) => a.localeCompare(b, 'vi')).map(value => <option key={value}>{value}</option>)}</select></label><label>Trạng thái<select value={status} onChange={event => filter('status', event.target.value)} className="control mt-1"><option value="">Tất cả</option><option value="ACTIVE">Hoạt động</option><option value="INACTIVE">Ngừng hoạt động</option></select></label></form></AdminFilters>
    {result.loading ? <LoadingRows /> : result.error ? <Notice error={result.error} retry={result.reload} /> : <><section className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">{filtered.slice(page * size, (page + 1) * size).map(cinema => <CinemaCard key={cinema.id} cinema={cinema} />)}</section>{!filtered.length && <p className="admin-empty">Không có chi nhánh phù hợp. Thử đổi bộ lọc.</p>}<Pagination page={page} size={size} totalElements={filtered.length} totalPages={Math.ceil(filtered.length / size)} onPage={value => filter('page', String(value))} /></>}
    {open && <AdminDialog title="Thêm chi nhánh và manager" onClose={() => { if (!busy) setOpen(false) }}><Notice error={error} /><form onSubmit={event => void submit(event)} className="space-y-4"><CinemaFields /><ManagerFields /><div className="admin-form-actions"><button type="button" className="secondary-button" disabled={busy} onClick={() => setOpen(false)}>Quay lại</button><button className="primary-button" disabled={busy}>{busy ? 'Đang tạo…' : 'Tạo chi nhánh'}</button></div></form></AdminDialog>}
  </AdminPage>
}
function CinemaCard({ cinema }: { cinema: CinemaAdmin }) {
  return <article className="flex flex-col rounded-xl border border-border bg-surface p-5"><div className="flex flex-wrap items-center justify-between gap-2"><p className="text-xs font-semibold text-text-secondary">{cinema.city}</p><StatusBadge value={cinema.status} /></div><h2 className="mt-3 text-lg font-semibold">{cinema.name}</h2><p className="mt-2 flex-1 text-sm leading-6 text-text-secondary">{cinema.address}</p><div className="mt-5 flex flex-wrap items-center justify-between gap-3"><span className="text-sm text-text-secondary">{cinema.auditoriumCount} phòng chiếu</span><Link className="secondary-button" to={`/admin/cinemas/${cinema.id}`}>Xem chi nhánh<span className="sr-only"> {cinema.name}</span></Link></div></article>
}

export function AdminCinemaDetailPage() {
  const { cinemaId = '' } = useParams(), { user } = useAuth()
  const [params, setParams] = useSearchParams()
  const load = useCallback((signal: AbortSignal) => getBranch(cinemaId, signal), [cinemaId])
  const result = useAdminQuery(cinemaId, load)
  const tab = params.get('tab') === 'staff' ? 'staff' : params.get('tab') === 'rooms' ? 'rooms' : 'overview'
  const [editor, setEditor] = useState<'cinema' | 'manager' | null>(null), [pending, setPending] = useState<Branch['cinema'] | null>(null)
  const [busy, setBusy] = useState(false), saving = useRef(false), [error, setError] = useState<string | null>(null)
  const branch = result.data
  const close = () => { if (!busy) { setEditor(null); setPending(null); setError(null) } }
  async function persist(command: Branch['cinema'] | ManagerCommand) {
    if (saving.current) return
    saving.current = true; setBusy(true); setError(null)
    try { if ('password' in command) await provisionManager(cinemaId, command); else await saveCinema(cinemaId, command); setEditor(null); setPending(null); result.reload() }
    catch (reason) { setError(adminError(reason)) } finally { saving.current = false; setBusy(false) }
  }
  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (!branch) return
    const data = new FormData(event.currentTarget)
    if (editor === 'manager') {
      const command = managerCommand(data)
      if (new TextEncoder().encode(command.password).length > 72) { setError('Mật khẩu vượt quá 72 byte UTF-8.'); return }
      void persist(command)
    } else {
      const status = data.get('status') === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE'
      const command: Branch['cinema'] = { ...branch.cinema, ...cinemaCommand(data), status }
      if (status !== branch.cinema.status) { setPending(command); setEditor(null) } else void persist(command)
    }
  }
  return <AdminPage title={branch?.cinema.name ?? 'Chi tiết chi nhánh'} description={branch?.cinema.address} action={<Link className="secondary-button" to="/admin/cinemas">← Danh sách rạp</Link>}>
    {result.loading ? <LoadingRows /> : result.error ? <Notice error={result.error} retry={result.reload} /> : branch && <>
      <nav aria-label="Danh mục chi nhánh" className="admin-tabs">{[['overview', 'Tổng quan'], ['rooms', 'Phòng & ghế'], ['staff', 'Nhân viên']].map(([value, label]) => <Link key={value} aria-current={tab === value ? 'page' : undefined} className={tab === value ? 'admin-tab-active' : ''} to={`?${new URLSearchParams({ tab: value })}`} onClick={event => { event.preventDefault(); setParams({ tab: value }); if (value === 'overview') result.reload() }}>{label}</Link>)}</nav>
      {tab === 'overview' && <><div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">{[[branch.auditoriums.length, 'Phòng chiếu'], [branch.seatCount, 'Ghế'], [branch.activeStaff, 'Nhân viên đang làm'], [branch.inactiveStaff, 'Nhân viên đã nghỉ']].map(([value, label]) => <article key={label} className="admin-card"><p className="text-sm text-text-secondary">{label}</p><p className="mt-2 text-3xl font-bold tabular-nums">{value}</p></article>)}</div><div className="grid gap-4 lg:grid-cols-2"><section className="admin-card space-y-4"><div className="flex flex-wrap justify-between gap-3"><h2 className="text-lg font-semibold">Thông tin chi nhánh</h2><StatusBadge value={branch.cinema.status} /></div><dl className="space-y-3 text-sm"><div><dt className="text-text-secondary">Địa chỉ</dt><dd className="mt-1">{branch.cinema.address}</dd></div><div><dt className="text-text-secondary">Tỉnh / thành phố</dt><dd className="mt-1">{branch.cinema.city}</dd></div><div><dt className="text-text-secondary">Múi giờ</dt><dd className="mt-1">Việt Nam (UTC+7)</dd></div></dl><button className="secondary-button" onClick={() => { setError(null); setEditor('cinema') }}>Chỉnh sửa chi nhánh</button></section><section className="admin-card space-y-4"><h2 className="text-lg font-semibold">Cinema Manager</h2>{branch.manager ? <><p className="font-medium">{branch.manager.fullName}</p><p className="break-all text-sm text-text-secondary">{branch.manager.email}</p><StatusBadge value={branch.manager.status} /><p className="text-sm text-text-secondary">Tài khoản chỉ quản lý chi nhánh này. Nhân viên được quản lý trong hồ sơ riêng, không có tài khoản đăng nhập.</p></> : <><p className="text-sm text-text-secondary">Chi nhánh lưu trữ chưa có manager. Cần cấp manager trước khi kích hoạt lại.</p>{user?.roles.includes('SUPER_ADMIN') && <button className="secondary-button" onClick={() => { setError(null); setEditor('manager') }}>Cấp tài khoản manager</button>}</>}</section></div></>}
      {tab === 'rooms' && <CinemaRoomsPanel key={cinemaId} cinemaId={cinemaId} />}
      {tab === 'staff' && <CinemaStaffPanel key={cinemaId} cinemaId={cinemaId} />}
    </>}
    {editor && branch && <AdminDialog title={editor === 'manager' ? 'Cấp tài khoản manager' : 'Chỉnh sửa chi nhánh'} onClose={close}><Notice error={error} /><form className="space-y-4" onSubmit={submit}>{editor === 'manager' ? <ManagerFields /> : <><CinemaFields cinema={branch.cinema} /><label className="block text-sm font-medium">Trạng thái<select name="status" defaultValue={branch.cinema.status} className="control mt-1"><option value="ACTIVE" disabled={!branch.manager}>Hoạt động</option><option value="INACTIVE">Ngừng hoạt động</option></select></label></>}<div className="admin-form-actions"><button type="button" disabled={busy} className="secondary-button" onClick={close}>Quay lại</button><button disabled={busy} className="primary-button">{busy ? 'Đang lưu…' : 'Lưu thay đổi'}</button></div></form></AdminDialog>}
    {pending && <ConfirmDialog title="Thay đổi trạng thái chi nhánh?" busy={busy} error={error} onCancel={close} onConfirm={() => void persist(pending)}><p>Trạng thái mới: <StatusBadge value={pending.status} />. Giao dịch, vé và lịch sử được giữ nguyên.</p></ConfirmDialog>}
  </AdminPage>
}
