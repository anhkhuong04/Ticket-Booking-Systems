import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useAuth } from '../auth/AuthProvider'
import { BookingDetailDrawer } from './BookingDetailDrawer'
import { AdminDialog } from './AdminDialog'
import { AdminPage, StatusBadge, Notice, LoadingRows, Pagination, ConfirmDialog } from './AdminUi'
import { adminError } from './adminErrors'
import { getAdminCinemas, searchOperations, retryRefund, setUserLocked, type AdminResult, type OperationRow, type OperationKind, type CinemaAdmin } from './adminApi'

const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 })
const date = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeStyle: 'short', timeZone: 'Asia/Ho_Chi_Minh' })
const titles = { bookings: 'Đơn đặt vé', payments: 'Thanh toán', refunds: 'Hoàn tiền', users: 'Tài khoản đăng nhập' }
const states = {
  bookings: ['PENDING_PAYMENT', 'PAID', 'PAYMENT_REVIEW', 'EXPIRED', 'REFUND_PENDING', 'REFUNDED', 'CANCELLED'],
  payments: ['INITIATED', 'SUCCESS', 'FAILED', 'EXPIRED'], refunds: ['REQUESTED', 'REFUND_FAILED', 'REFUNDED'], users: ['ACTIVE', 'LOCKED'],
}
const stateLabels: Record<string, string> = { PENDING_PAYMENT: 'Chờ thanh toán', PAID: 'Đã thanh toán', PAYMENT_REVIEW: 'Cần đối soát', EXPIRED: 'Hết hạn', REFUND_PENDING: 'Đang hoàn tiền', REFUNDED: 'Đã hoàn tiền', CANCELLED: 'Đã hủy', INITIATED: 'Đang xác minh', SUCCESS: 'Thành công', FAILED: 'Thất bại', REQUESTED: 'Chờ xử lý', REFUND_FAILED: 'Hoàn tiền lỗi', ACTIVE: 'Hoạt động', LOCKED: 'Đã khóa' }
type Action = { id: string; label: string; type: 'retry' | 'lock' | 'unlock' }

function useOperations(kind: OperationKind, query: string) {
  const [retry, setRetry] = useState(0)
  const [loaded, setLoaded] = useState<{ key: string; query: string; data?: AdminResult<OperationRow>; error?: string }>()
  const key = `${kind}|${query}|${retry}`
  useEffect(() => {
    const abort = new AbortController()
    void searchOperations(kind, Object.fromEntries(new URLSearchParams(query)), abort.signal).then(
      data => { if (!abort.signal.aborted) setLoaded({ key, query, data }) },
      error => { if (!abort.signal.aborted) setLoaded({ key, query, error: adminError(error) }) },
    )
    return () => abort.abort()
  }, [key, kind, query])
  return { data: loaded?.key === key ? loaded.data : undefined, error: loaded?.key === key ? loaded.error : undefined, loading: loaded?.key !== key, refresh: () => setRetry(value => value + 1) }
}

function OperationsPage({ kind }: { kind: OperationKind }) {
  const { user } = useAuth()
  const [params, setParams] = useSearchParams()
  const query = params.toString()
  const [cinemas, setCinemas] = useState<CinemaAdmin[]>([])
  const [cinemasError, setCinemasError] = useState<string>()
  const [filtersOpen, setFiltersOpen] = useState(false)
  const [detail, setDetail] = useState<string | null>(null)
  const [action, setAction] = useState<Action>()
  const [busy, setBusy] = useState(false)
  const saving = useRef(false)
  const [actionError, setActionError] = useState<string>()
  const { data, loading, error, refresh } = useOperations(kind, query)
  const closeFilters = useCallback(() => setFiltersOpen(false), [])
  useEffect(() => {
    let active = true
    if (kind !== 'users') void getAdminCinemas().then(rows => { if (active) setCinemas(rows) }, () => { if (active) setCinemasError('Không thể tải bộ lọc chi nhánh. Hãy tải lại trang.') })
    return () => { active = false }
  }, [kind])
  const apply = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const values = new FormData(event.currentTarget), next = new URLSearchParams()
    for (const key of ['q', 'status', 'cinemaId', 'date', 'role', 'overdue', 'exception']) {
      const value = String(values.get(key) ?? '').trim()
      if (value) next.set(key, value)
    }
    if (kind === 'bookings' && params.get('exception')) next.set('exception', params.get('exception') ?? '')
    next.set('page', '0'); next.set('size', '20')
    setParams(next); setFiltersOpen(false)
  }
  const confirm = async () => {
    if (!action || saving.current) return
    saving.current = true; setBusy(true); setActionError(undefined)
    try {
      if (action.type === 'retry') await retryRefund(action.id)
      else await setUserLocked(action.id, action.type === 'lock')
      setAction(undefined); refresh()
    } catch (reason) { setActionError(adminError(reason)); refresh() }
    finally { saving.current = false; setBusy(false) }
  }
  const choose = (value: Action) => { setActionError(undefined); setAction(value) }
  const filters = <form key={query} onSubmit={apply} className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
    {kind === 'bookings' && params.get('exception') && <input type="hidden" name="exception" value={params.get('exception') ?? ''} />}
    <label className="text-sm font-medium">Tìm kiếm<input name="q" maxLength={150} defaultValue={params.get('q') ?? ''} className="control mt-2" placeholder={kind === 'users' ? 'Tên, email hoặc số điện thoại' : kind === 'bookings' ? 'Mã đơn, email hoặc số điện thoại' : 'Mã đơn hoặc giao dịch'} /></label>
    <label className="text-sm font-medium">Trạng thái<select name="status" defaultValue={params.get('status') ?? ''} className="control mt-2"><option value="">Tất cả trạng thái</option>{states[kind].map(status => <option key={status} value={status}>{stateLabels[status]}</option>)}</select></label>
    {kind === 'users' ? <label className="text-sm font-medium">Vai trò<select name="role" defaultValue={params.get('role') ?? ''} className="control mt-2"><option value="">Tất cả vai trò</option><option value="SUPER_ADMIN">Quản trị hệ thống</option><option value="CINEMA_MANAGER">Quản lý chi nhánh</option><option value="CUSTOMER">Khách hàng</option><option value="TICKET_STAFF">Nhân viên đăng nhập cũ</option></select></label> : <>
      <label className="text-sm font-medium">Chi nhánh<select name="cinemaId" defaultValue={params.get('cinemaId') ?? ''} className="control mt-2"><option value="">Tất cả trong phạm vi của bạn</option>{cinemas.map(cinema => <option key={cinema.id} value={cinema.id}>{cinema.name}</option>)}</select></label>
      <label className="text-sm font-medium">{kind === 'bookings' ? 'Ngày chiếu' : kind === 'payments' ? 'Ngày tạo thanh toán' : 'Ngày yêu cầu hoàn'}<input name="date" type="date" defaultValue={params.get('date') ?? ''} className="control mt-2" /></label>
    </>}
    {kind === 'refunds' && <label className="flex min-h-11 items-center gap-2 text-sm"><input name="overdue" type="checkbox" value="true" defaultChecked={params.get('overdue') === 'true'} />Chỉ yêu cầu quá SLA</label>}
    <div className="flex flex-wrap gap-2 self-end"><button className="primary-button">Áp dụng</button><button type="button" className="secondary-button" onClick={() => { setParams({}); setFiltersOpen(false) }}>Xóa bộ lọc</button></div>
  </form>
  const headings = kind === 'bookings' ? ['Mã đơn', 'Khách hàng', 'Suất chiếu', 'Số tiền', 'Trạng thái'] : kind === 'payments' ? ['Mã đơn', 'Nhà cung cấp / giao dịch', 'Số tiền', 'Trạng thái', 'Thời gian'] : kind === 'refunds' ? ['Mã đơn', 'Chi nhánh', 'Số tiền', 'Trạng thái', 'Thao tác'] : ['Tài khoản', 'Vai trò / phạm vi', 'Trạng thái', 'Thao tác']
  return <AdminPage title={titles[kind]} description={kind === 'users' ? 'Quản lý quyền đăng nhập. Hồ sơ nhân viên không có tài khoản được quản lý trong từng chi nhánh.' : 'Dữ liệu theo phạm vi được cấp. Thời gian hiển thị theo giờ Việt Nam; mọi bộ lọc được giữ trên URL.'} action={<button className="secondary-button" disabled={loading || busy} onClick={refresh}>Tải lại</button>}>
    <section aria-label="Bộ lọc" className="mt-6 rounded-xl border border-border bg-surface p-4"><div className="hidden md:block">{filters}</div><button className="secondary-button md:hidden" onClick={() => setFiltersOpen(true)}>Bộ lọc</button>{params.get('exception') && <p className="mt-3 text-sm text-text-secondary">Đang lọc cảnh báo vận hành: {params.get('exception')}</p>}</section>
    <Notice error={cinemasError} /><Notice error={error} retry={refresh} />
    <section aria-label={titles[kind]} aria-busy={loading} className="mt-6 overflow-hidden rounded-xl border border-border bg-surface">
      {loading ? <div className="px-4"><LoadingRows /></div> : data && data.content.length ? <div className="max-h-[65vh] overflow-auto"><table className="w-full min-w-[760px] text-left text-sm"><thead><tr>{headings.map(heading => <th scope="col" key={heading} className={heading === 'Số tiền' ? 'text-right' : ''}>{heading}</th>)}</tr></thead><tbody className="divide-y divide-border">{data.content.map(row => <tr key={row.id}>{'roles' in row ? <>
        <th scope="row" className="text-left font-medium">{row.fullName}<small className="block font-normal text-text-secondary">{row.email}</small></th><td>{row.roles.map(role => ({ SUPER_ADMIN: 'Quản trị hệ thống', CINEMA_MANAGER: 'Quản lý chi nhánh', CUSTOMER: 'Khách hàng', TICKET_STAFF: 'Nhân viên đăng nhập cũ' })[role] ?? role).join(', ')}<small className="mt-1 block text-text-secondary">{row.cinemaNames.join(', ') || (row.roles.includes('SUPER_ADMIN') ? 'Toàn hệ thống' : row.roles.includes('CUSTOMER') ? 'Tài khoản khách hàng' : 'Chưa gán chi nhánh')}</small></td><td><StatusBadge value={row.status} /></td><td><button className="secondary-button" disabled={busy || row.id === user?.id} title={row.id === user?.id ? 'Bạn không thể khóa tài khoản đang dùng' : undefined} onClick={() => choose({ id: row.id, label: row.fullName, type: row.status === 'ACTIVE' ? 'lock' : 'unlock' })}>{row.status === 'ACTIVE' ? 'Khóa' : 'Mở khóa'}</button></td>
      </> : 'movieTitle' in row ? <><th scope="row" className="text-left font-medium"><button className="min-h-11 text-primary underline underline-offset-4" onClick={() => setDetail(row.bookingCode)}>{row.bookingCode}</button></th><td>{row.customerName}<small className="block text-text-secondary">{row.customerEmail}</small></td><td>{row.movieTitle}<small className="block text-text-secondary">{row.cinemaName} · {date.format(new Date(row.startAt))}</small></td><td className="text-right tabular-nums whitespace-nowrap">{money.format(row.totalAmount)}</td><td><StatusBadge value={row.status} /></td></> : 'transactionReference' in row ? <><th scope="row" className="text-left font-medium"><button className="min-h-11 text-primary underline underline-offset-4" onClick={() => setDetail(row.bookingCode)}>{row.bookingCode}</button></th><td>{row.provider}<small className="block max-w-64 break-all text-text-secondary">{row.transactionReference}</small></td><td className="text-right tabular-nums whitespace-nowrap">{money.format(row.amount)}</td><td><StatusBadge value={row.status} /></td><td>{date.format(new Date(row.paidAt ?? row.createdAt))}</td></> : <><th scope="row" className="text-left font-medium"><button className="min-h-11 text-primary underline underline-offset-4" onClick={() => setDetail(row.bookingCode)}>{row.bookingCode}</button></th><td>{row.cinemaName}</td><td className="text-right tabular-nums whitespace-nowrap">{money.format(row.amount)}</td><td><StatusBadge value={row.status} /></td><td>{row.status === 'REFUND_FAILED' ? <button disabled={busy} className="secondary-button" onClick={() => choose({ id: row.id, label: row.bookingCode, type: 'retry' })}>Gửi lại yêu cầu hoàn</button> : '—'}</td></>}</tr>)}</tbody></table></div> : !error && <p className="p-8 text-sm text-text-secondary">Không có dữ liệu phù hợp. Hãy đổi hoặc xóa bộ lọc.</p>}
      {data && <Pagination {...data} busy={loading} onPage={page => setParams(current => { const next = new URLSearchParams(current); next.set('page', String(page)); return next })} />}
    </section>
    {filtersOpen && <AdminDialog title="Bộ lọc" onClose={closeFilters} placement="drawer">{filters}</AdminDialog>}
    {detail && <BookingDetailDrawer key={detail} bookingCode={detail} onClose={() => setDetail(null)} />}
    {action && <ConfirmDialog title={action.type === 'retry' ? 'Gửi lại yêu cầu hoàn tiền?' : action.type === 'lock' ? 'Khóa tài khoản?' : 'Mở khóa tài khoản?'} busy={busy} error={actionError} onCancel={() => { setAction(undefined); setActionError(undefined) }} onConfirm={() => void confirm()} confirmLabel={action.type === 'retry' ? 'Gửi lại yêu cầu' : action.type === 'lock' ? 'Khóa tài khoản' : 'Mở khóa'}><p>{action.label}</p><p className="mt-2">{action.type === 'lock' ? 'Các phiên đăng nhập đang có sẽ bị thu hồi.' : action.type === 'retry' ? 'Hệ thống sẽ xử lý lại yêu cầu hoàn đã lỗi và ghi nhận thao tác.' : 'Tài khoản có thể đăng nhập trở lại.'}</p></ConfirmDialog>}
  </AdminPage>
}

export function AdminBookingsPage() { return <OperationsPage kind="bookings" /> }
export function AdminPaymentsPage() { return <OperationsPage kind="payments" /> }
export function AdminRefundsPage() { return <OperationsPage kind="refunds" /> }
export function AdminUsersPage() { return <OperationsPage kind="users" /> }
