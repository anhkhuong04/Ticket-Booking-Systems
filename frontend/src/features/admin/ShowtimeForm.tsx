import { useRef, useState, type FormEvent } from 'react'
import { createShowtime, previewShowtime, type Auditorium, type SchedulingMovie, type ShowtimePricePreview } from './adminApi'
import { Notice } from './AdminUi'
import { adminError } from './adminErrors'

const seatTypes = { STANDARD: 'Ghế thường', VIP: 'Ghế VIP', COUPLE: 'Ghế đôi (mỗi ghế)' }
const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' })
const time = new Intl.DateTimeFormat('vi-VN', { timeZone: 'Asia/Ho_Chi_Minh', dateStyle: 'short', timeStyle: 'short' })

export function ShowtimeForm({ rooms, movies, date, onCreated, onBusy }: { rooms: Auditorium[]; movies: SchedulingMovie[]; date: string; onCreated?: () => void; onBusy?: (busy: boolean) => void }) {
  const [busy, setBusy] = useState(false), saving = useRef(false), generation = useRef(0)
  const [error, setError] = useState<string | null>(null), [preview, setPreview] = useState<ShowtimePricePreview | null>(null)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (saving.current) return
    const data = new FormData(event.currentTarget), native = event.nativeEvent
    const create = native instanceof SubmitEvent && native.submitter?.getAttribute('value') === 'create'
    const overrides: Record<string, number> = {}
    for (const type of Object.keys(seatTypes)) if (data.get(type)) overrides[type] = Number(data.get(type))
    const payload = { movieId: String(data.get('movieId')), auditoriumId: String(data.get('auditoriumId')), startAt: new Date(`${String(data.get('date'))}T${String(data.get('time'))}:00+07:00`).toISOString(), priceOverrides: overrides }
    saving.current = true; setBusy(true); onBusy?.(true); setError(null); setPreview(null)
    const current = ++generation.current
    try {
      if (create && onCreated) { await createShowtime(payload); onCreated() }
      else { const result = await previewShowtime(payload); if (generation.current === current) setPreview(result) }
    } catch (reason) { if (generation.current === current) setError(adminError(reason)) }
    finally { saving.current = false; setBusy(false); onBusy?.(false) }
  }
  return <form onSubmit={event => void submit(event)} onChange={() => { generation.current++; setPreview(null); setError(null) }} className="space-y-4"><Notice error={error} /><fieldset disabled={busy} className="space-y-4"><label className="block text-sm font-medium">Phim<select required name="movieId" defaultValue="" className="control mt-1"><option value="" disabled>Chọn phim</option>{movies.map(movie => <option key={movie.id} value={movie.id}>{movie.title} · {movie.durationMinutes} phút</option>)}</select></label><label className="block text-sm font-medium">Phòng chiếu<select required name="auditoriumId" defaultValue="" className="control mt-1"><option value="" disabled>Chọn phòng</option>{rooms.filter(room => room.status === 'ACTIVE').map(room => <option key={room.id} value={room.id}>{room.name} · {room.screenFormat}</option>)}</select></label><div className="grid grid-cols-2 gap-3"><label className="text-sm font-medium">Ngày chiếu<input required name="date" type="date" defaultValue={date} className="control mt-1" /></label><label className="text-sm font-medium">Giờ Việt Nam<input required name="time" type="time" className="control mt-1" /></label></div><fieldset className="space-y-3 rounded-xl border border-border p-4"><legend className="px-1 text-sm font-semibold">Ghi đè giá (tùy chọn)</legend><p className="text-xs leading-5 text-text-secondary">Để trống để áp dụng bảng giá. Ghế đôi được tính theo từng ghế; một cặp gồm hai ghế.</p>{Object.entries(seatTypes).map(([value, name]) => <label key={value} className="block text-sm font-medium">{name} · VND<input name={value} type="number" min={1} max={2147483647} step={1} className="control mt-1" /></label>)}</fieldset></fieldset>
    {preview && <section aria-label="Kết quả xem trước giá" className="rounded-xl border border-border bg-slate-50 p-4"><h3 className="font-semibold">Giá do máy chủ tính</h3><dl className="mt-3 space-y-3">{preview.prices.map(price => <div key={price.seatType} className="flex flex-wrap justify-between gap-2 text-sm"><dt>{Object.entries(seatTypes).find(([key]) => key === price.seatType)?.[1] ?? price.seatType}<small className="block text-text-secondary">{({ SYSTEM_PROFILE: 'Bảng giá hệ thống', CINEMA_PROFILE: 'Bảng giá chi nhánh', SHOWTIME_OVERRIDE: 'Giá ghi đè của suất' })[price.source] ?? price.source}</small></dt><dd className="font-semibold tabular-nums">{money.format(price.amount)}</dd></div>)}</dl><p className="mt-4 text-xs leading-5 text-text-secondary">Kết thúc (gồm dọn phòng): {time.format(new Date(preview.endAt))}<br />Đóng bán: {time.format(new Date(preview.salesCloseAt))}<br />Xem trước không tạo suất hoặc giữ giá. Máy chủ kiểm tra lại khi tạo suất.</p></section>}
    <div className="admin-form-actions"><button name="intent" value="preview" className={onCreated ? 'secondary-button' : 'primary-button'} disabled={busy}>{busy ? 'Đang xử lý…' : 'Xem trước giá'}</button>{onCreated && <button name="intent" value="create" className="primary-button" disabled={busy}>Tạo suất chiếu</button>}</div>
  </form>
}
