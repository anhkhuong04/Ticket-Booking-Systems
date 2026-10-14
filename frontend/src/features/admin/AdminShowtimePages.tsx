import { useCallback, useRef, useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { cancelShowtime, getAdminCinemas, getAdminShowtimes, getAuditoriums, getSchedulingMovies, type AdminShowtime } from './adminApi'
import { AdminDialog } from './AdminDialog'
import { AdminPage, ConfirmDialog, AdminFilters, LoadingRows, Notice, StatusBadge } from './AdminUi'
import { useAdminQuery } from './useAdminQuery'
import { adminError } from './adminErrors'
import { ShowtimeForm } from './ShowtimeForm'
export { AdminPricingPage } from './AdminPricingPage'

const today = () => new Intl.DateTimeFormat('sv-SE', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date())
const time = new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', hour: '2-digit', minute: '2-digit', hour12: false })

export function AdminShowtimesPage() {
  const [params, setParams] = useSearchParams()
  const loadOptions = useCallback(async (signal: AbortSignal) => { const [cinemas, movies] = await Promise.all([getAdminCinemas(), getSchedulingMovies(signal)]); return { cinemas, movies } }, [])
  const options = useAdminQuery('showtime-options', loadOptions)
  const cinemaId = params.get('cinemaId') || options.data?.cinemas[0]?.id || '', date = params.get('date') || today()
  const load = useCallback(async (signal: AbortSignal) => {
    if (!cinemaId) return { rooms: [], items: [] }
    const [rooms, items] = await Promise.all([getAuditoriums(cinemaId), getAdminShowtimes(cinemaId, date, signal)])
    return { rooms, items }
  }, [cinemaId, date])
  const result = useAdminQuery(`${cinemaId}:${date}`, load)
  const [open, setOpen] = useState(false), [busy, setBusy] = useState(false), saving = useRef(false)
  const [cancelling, setCancelling] = useState<AdminShowtime | null>(null), [error, setError] = useState<string | null>(null)
  const filter = (key: string, value: string) => setParams(current => { const next = new URLSearchParams(current); if (value) next.set(key, value); else next.delete(key); return next })
  const items = (result.data?.items ?? []).filter(item => (!params.get('room') || item.auditoriumId === params.get('room')) && (!params.get('movie') || item.movieId === params.get('movie')))
  async function cancel() {
    if (!cancelling || saving.current) return
    saving.current = true; setBusy(true); setError(null)
    try { await cancelShowtime(cancelling.id); setCancelling(null); result.reload() } catch (reason) { setError(adminError(reason)); result.reload() } finally { saving.current = false; setBusy(false) }
  }
  return <AdminPage title="Suất chiếu" description="Lịch theo giờ Việt Nam (UTC+7). Thời gian kết thúc gồm thời gian dọn phòng." action={<button className="primary-button" disabled={!cinemaId || result.loading || !result.data?.rooms.some(room => room.status === 'ACTIVE') || !options.data?.movies.length} onClick={() => setOpen(true)}>Tạo suất chiếu</button>}>
    <Notice error={options.error} retry={options.reload} />
    {options.loading ? <LoadingRows /> : <><AdminFilters><div className="admin-filter-grid"><label>Chi nhánh<select value={cinemaId} className="control mt-1" onChange={event => setParams({ cinemaId: event.target.value, date })}><option value="" disabled>Chọn chi nhánh</option>{options.data?.cinemas.map(cinema => <option key={cinema.id} value={cinema.id}>{cinema.name}</option>)}</select></label><label>Ngày chiếu<input type="date" value={date} onChange={event => filter('date', event.target.value)} className="control mt-1" /></label><label>Phòng<select value={params.get('room') ?? ''} onChange={event => filter('room', event.target.value)} className="control mt-1"><option value="">Tất cả phòng</option>{result.data?.rooms.map(room => <option key={room.id} value={room.id}>{room.name}</option>)}</select></label><label>Phim<select value={params.get('movie') ?? ''} onChange={event => filter('movie', event.target.value)} className="control mt-1"><option value="">Tất cả phim</option>{options.data?.movies.map(movie => <option key={movie.id} value={movie.id}>{movie.title}</option>)}</select></label><label>Kiểu hiển thị<select value={params.get('view') ?? 'table'} onChange={event => filter('view', event.target.value)} className="control mt-1"><option value="table">Bảng chi tiết</option><option value="schedule">Lịch theo phòng</option></select></label><button className="secondary-button self-end" onClick={result.reload} disabled={result.loading}>Tải lại</button></div></AdminFilters>
      {result.loading ? <LoadingRows /> : result.error ? <Notice error={result.error} retry={result.reload} /> : !items.length ? <p className="admin-empty">Không có suất chiếu phù hợp. Thử đổi ngày hoặc bộ lọc.</p> : params.get('view') === 'schedule' ? <div className="space-y-4">{result.data?.rooms.filter(room => items.some(item => item.auditoriumId === room.id)).map(room => <section key={room.id} className="admin-card"><h2 className="font-semibold">{room.name}</h2><ol className="mt-4 grid gap-3 md:grid-cols-2 xl:grid-cols-3">{items.filter(item => item.auditoriumId === room.id).map(item => <li key={item.id} className="rounded-lg border border-border border-l-4 border-l-primary p-4"><p className="font-semibold">{item.movieTitle}</p><p className="my-2 text-sm tabular-nums">{time.format(new Date(item.startAt))}–{time.format(new Date(item.endAt))}</p><StatusBadge value={item.status} /><p className="my-2 text-xs text-text-secondary">Đóng bán {time.format(new Date(item.salesCloseAt))}</p><CancelButton item={item} busy={busy} onClick={() => { setError(null); setCancelling(item) }} /></li>)}</ol></section>)}</div> : <div className="admin-card p-0"><div className="admin-table-scroll" role="region" aria-label="Danh sách suất chiếu" tabIndex={0}><table className="w-full min-w-[760px] text-left text-sm"><thead><tr><th>Phim / phòng</th><th>Bắt đầu</th><th>Kết thúc</th><th>Đóng bán</th><th>Trạng thái</th><th>Thao tác</th></tr></thead><tbody>{items.map(item => <tr key={item.id}><td><strong>{item.movieTitle}</strong><small className="block text-text-secondary">{item.auditoriumName}</small></td><td className="tabular-nums">{time.format(new Date(item.startAt))}</td><td className="tabular-nums">{time.format(new Date(item.endAt))}</td><td className="tabular-nums">{time.format(new Date(item.salesCloseAt))}</td><td><StatusBadge value={item.status} /></td><td><CancelButton item={item} busy={busy} onClick={() => { setError(null); setCancelling(item) }} /></td></tr>)}</tbody></table></div></div>}
    </>}
    {open && options.data && result.data && <AdminDialog title="Tạo suất chiếu" description="Giá và xung đột phòng được kiểm tra tại máy chủ khi lưu." onClose={() => { if (!busy) setOpen(false) }}><ShowtimeForm key={cinemaId} rooms={result.data.rooms} movies={options.data.movies} date={date} onBusy={setBusy} onCreated={() => { setOpen(false); result.reload() }} /></AdminDialog>}
    {cancelling && <ConfirmDialog title="Hủy suất chiếu?" busy={busy} error={error} onCancel={() => setCancelling(null)} onConfirm={() => void cancel()} confirmLabel="Hủy suất"><p>{cancelling.movieTitle} · {cancelling.auditoriumName} · {time.format(new Date(cancelling.startAt))}</p><p className="mt-3">Suất sẽ ngừng bán. Hệ thống ghi nhận yêu cầu và xử lý hoàn tiền theo quy trình. Không thể khôi phục suất đã hủy.</p></ConfirmDialog>}
  </AdminPage>
}
function CancelButton({ item, busy, onClick }: { item: AdminShowtime; busy: boolean; onClick: () => void }) {
  return <div><button className="secondary-button" disabled={busy || item.status !== 'SCHEDULED' || item.cancellationBlocked} onClick={onClick}>Hủy suất</button>{item.cancellationBlocked && <p className="mt-2 max-w-52 text-xs text-text-secondary">Có ghế đang giữ, chờ thanh toán hoặc đã bán. Cần xử lý giao dịch trước.</p>}</div>
}
