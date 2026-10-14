import { useCallback, useRef, useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { createAuditorium, getAuditoriums, saveSeats, type Auditorium, type Seat } from './adminApi'
import { getRoomLayout, updateRoom, type RoomLayout } from './branchApi'
import { AdminPage, ConfirmDialog, LoadingRows, Notice, StatusBadge } from './AdminUi'
import { AdminDialog } from './AdminDialog'
import { adminError } from './adminErrors'
import { useAdminQuery } from './useAdminQuery'
import { UnsavedChangesGuard } from './UnsavedChangesGuard'

const seatNames = { STANDARD: 'Thường', VIP: 'VIP', COUPLE: 'Đôi' }
const position = (seat: Seat) => `${seat.rowLabel}${seat.seatNumber}`

export function AdminAuditoriumsPage() {
  const { cinemaId = '' } = useParams()
  return <AdminPage title="Phòng chiếu & sơ đồ ghế" action={<Link to={`/admin/cinemas/${cinemaId}`} className="secondary-button">← Chi nhánh</Link>}><CinemaRoomsPanel key={cinemaId} cinemaId={cinemaId} /></AdminPage>
}

export function CinemaRoomsPanel({ cinemaId }: { cinemaId: string }) {
  const load = useCallback(() => getAuditoriums(cinemaId), [cinemaId])
  const result = useAdminQuery(cinemaId, load)
  const [selected, setSelected] = useState(''), [dirty, setDirty] = useState(false), [pending, setPending] = useState<string | null>(null)
  const [createOpen, setCreateOpen] = useState(false)
  const roomId = selected || result.data?.[0]?.id || ''
  const select = (id: string) => { if (id === roomId) return; if (dirty) setPending(id); else setSelected(id) }
  const clean = useCallback((value: boolean) => setDirty(value), [])
  return <section className="space-y-4"><div className="flex flex-wrap items-start justify-between gap-3"><div><h2 className="text-xl font-semibold">Phòng chiếu</h2><p className="mt-2 text-sm text-text-secondary">Chọn phòng để xem sơ đồ. Phòng đã có suất chiếu sẽ chỉ được xem.</p></div><button className="primary-button" onClick={() => setCreateOpen(true)}>Thêm phòng</button></div>
    {result.loading ? <LoadingRows /> : result.error ? <Notice error={result.error} retry={result.reload} /> : <div className="grid items-start gap-4 xl:grid-cols-[240px_minmax(0,1fr)]"><nav aria-label="Chọn phòng chiếu" className="admin-card flex gap-2 overflow-x-auto p-3 xl:block">{result.data?.map(room => <button key={room.id} className={`min-h-14 shrink-0 rounded-lg border px-3 py-2 text-left text-sm xl:mb-2 xl:w-full ${roomId === room.id ? 'border-primary bg-primary-soft font-semibold text-primary' : 'border-transparent hover:bg-slate-50'}`} aria-pressed={roomId === room.id} onClick={() => select(room.id)}>{room.name}<span className="mt-1 block text-xs text-text-secondary">{room.screenFormat} · {room.status === 'ACTIVE' ? 'Hoạt động' : 'Ngừng hoạt động'}</span></button>)}{!result.data?.length && <p className="p-3 text-sm text-text-secondary">Chưa có phòng chiếu.</p>}</nav>{roomId ? <RoomLoader key={roomId} id={roomId} onDirty={clean} onRoomSaved={result.reload} /> : <p className="admin-empty">Thêm phòng đầu tiên để thiết lập sơ đồ ghế.</p>}</div>}
    {pending && <ConfirmDialog title="Bỏ thay đổi sơ đồ chưa lưu?" busy={false} onCancel={() => setPending(null)} onConfirm={() => { setSelected(pending); setPending(null); setDirty(false) }}><p>Bản nháp hiện tại sẽ bị bỏ khi chuyển phòng.</p></ConfirmDialog>}
    {createOpen && <RoomForm cinemaId={cinemaId} onClose={() => setCreateOpen(false)} onSaved={room => { setCreateOpen(false); result.reload(); if (!dirty) setSelected(room.id) }} />}
  </section>
}

function RoomLoader({ id, onDirty, onRoomSaved }: { id: string; onDirty: (dirty: boolean) => void; onRoomSaved: () => void }) {
  const load = useCallback((signal: AbortSignal) => getRoomLayout(id, signal), [id])
  const result = useAdminQuery(id, load)
  return result.loading ? <LoadingRows label="Đang tải sơ đồ phòng…" /> : result.error ? <Notice error={result.error} retry={result.reload} /> : result.data ? <SeatEditor initial={result.data} onDirty={onDirty} onReload={result.reload} onRoomSaved={onRoomSaved} /> : null
}

function SeatEditor({ initial, onDirty, onReload, onRoomSaved }: { initial: RoomLayout; onDirty: (dirty: boolean) => void; onReload: () => void; onRoomSaved: () => void }) {
  const [seats, setSeats] = useState(initial.seats), [dirty, setDirty] = useState(false)
  const [baseline, setBaseline] = useState(initial.seats)
  const [selected, setSelected] = useState<string | null>(null), [adding, setAdding] = useState(false), [editingRoom, setEditingRoom] = useState(false)
  const [busy, setBusy] = useState(false), saving = useRef(false), [error, setError] = useState<string | null>(null), [uncertain, setUncertain] = useState(false)
  const editable = initial.mutable && !busy && !uncertain
  const change = (next: Seat[]) => { setSeats(next); setDirty(true); onDirty(true) }
  const seat = seats.find(item => position(item) === selected)
  const group = seat?.pairKey ? seats.filter(item => item.pairKey === seat.pairKey) : seat ? [seat] : []
  const rows = [...new Set(seats.map(item => item.rowLabel))].toSorted((a, b) => a.localeCompare(b, 'en', { numeric: true }))
  const columns = Math.max(1, ...seats.map(item => item.seatNumber))
  async function save() {
    if (!editable || !dirty || saving.current) return
    saving.current = true; setBusy(true); setError(null)
    try { const saved = await saveSeats(initial.room.id, seats); setSeats(saved); setBaseline(saved); setDirty(false); onDirty(false) }
    catch (reason) { setError(adminError(reason)); setUncertain(true) }
    finally { saving.current = false; setBusy(false) }
  }
  function add(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (!editable) return
    const data = new FormData(event.currentTarget), row = String(data.get('row')).trim().toUpperCase(), first = Number(data.get('first')), count = Number(data.get('count'))
    const type = data.get('type')
    if (type !== 'STANDARD' && type !== 'VIP' && type !== 'COUPLE') return
    const length = count * (type === 'COUPLE' ? 2 : 1)
    if (!Number.isSafeInteger(first) || !Number.isSafeInteger(count) || count < 1 || count > 50 || first < 1 || first + length > 1000) return
    const newSeats: Seat[] = Array.from({ length }, (_, index) => ({ rowLabel: row, seatNumber: first + index, seatType: type, pairKey: type === 'COUPLE' ? `${row}-${first + Math.floor(index / 2) * 2}` : null, status: 'ACTIVE' }))
    if (newSeats.some(item => seats.some(current => position(item) === position(current)))) { setError('Vị trí ghế bị trùng. Chọn số bắt đầu khác.'); return }
    setError(null); change([...seats, ...newSeats]); setAdding(false)
  }
  return <section className="admin-card min-w-0 space-y-4" aria-label={`Sơ đồ ${initial.room.name}`}><UnsavedChangesGuard dirty={dirty || busy} /><header className="flex flex-wrap items-start justify-between gap-3"><div><h3 className="text-lg font-semibold">{initial.room.name}</h3><p className="mt-1 text-sm text-text-secondary">{initial.room.screenFormat} · Dọn phòng {initial.room.cleanupMinutes} phút · {seats.length} ghế</p><StatusBadge value={initial.room.status} /></div>{initial.mutable && <button className="secondary-button" disabled={!editable || dirty} onClick={() => setEditingRoom(true)}>Sửa thông tin phòng</button>}</header>
    {!initial.mutable && <p className="rounded-lg border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">Chỉ xem: phòng đã có suất chiếu. Thông tin phòng và sơ đồ ghế được khóa để bảo toàn vé và booking.</p>}
    <Notice error={error} />{uncertain && <div className="rounded-lg bg-amber-50 p-4 text-sm text-amber-900"><p>Chưa xác định được kết quả lưu. Tải lại trạng thái từ máy chủ trước khi chỉnh sửa tiếp.</p><button className="secondary-button mt-3" onClick={() => { onDirty(false); onReload() }}>Bỏ bản nháp và tải lại sơ đồ</button></div>}
    <div className="flex flex-wrap gap-x-5 gap-y-2 text-xs text-text-secondary"><span>□ Thường</span><span>V · VIP</span><span>Đ · Ghế đôi (2 ghế)</span><span>× · Đã khóa</span></div>
    <div className="max-h-[520px] overflow-auto rounded-xl border border-border bg-slate-50 p-4" role="region" tabIndex={0} aria-label="Bản đồ ghế, có thể cuộn ngang"><div className="mb-8 rounded-b-[50%] border-b-4 border-slate-300 bg-white px-10 py-3 text-center text-xs font-semibold tracking-widest text-text-secondary">MÀN HÌNH</div><div className="mx-auto w-max min-w-full space-y-2">{rows.map(row => <div key={row} className="grid items-center gap-2" style={{ gridTemplateColumns: `44px repeat(${columns}, 44px)` }}><span className="sticky left-0 z-10 grid size-11 shrink-0 place-items-center bg-slate-50 text-sm font-semibold">{row}</span>{seats.filter(item => item.rowLabel === row).toSorted((a, b) => a.seatNumber - b.seatNumber).map(item => <button key={position(item)} type="button" style={{ gridColumn: item.seatNumber + 1 }} onClick={() => setSelected(position(item))} aria-pressed={group.some(member => position(member) === position(item))} aria-label={`Ghế ${position(item)}, ${seatNames[item.seatType]}, ${item.status === 'LOCKED' ? 'đã khóa' : 'hoạt động'}`} className={`grid size-11 shrink-0 place-items-center rounded-lg border text-xs font-semibold ${group.some(member => position(member) === position(item)) ? 'ring-2 ring-primary ring-offset-2' : ''} ${item.status === 'LOCKED' ? 'border-slate-500 bg-slate-200 text-slate-700' : item.seatType === 'VIP' ? 'border-amber-600 bg-amber-50 text-amber-900' : item.seatType === 'COUPLE' ? 'border-primary bg-primary-soft text-primary' : 'border-slate-500 bg-white text-slate-700'}`}><span>{position(item)}</span><span className="text-[10px]">{item.status === 'LOCKED' ? '×' : item.seatType === 'VIP' ? 'V' : item.seatType === 'COUPLE' ? 'Đ' : '□'}</span></button>)}</div>)}{!seats.length && <p className="admin-empty">Chưa có ghế. Thêm hàng ghế để bắt đầu.</p>}</div></div>
    {seat && <div className="flex flex-wrap items-center gap-3 rounded-lg border border-border p-3 text-sm"><p className="flex-1">Đã chọn <strong>{group.map(position).join(' + ')}</strong> · {seatNames[seat.seatType]} · {seat.status === 'LOCKED' ? 'Đã khóa' : 'Hoạt động'}</p>{initial.mutable && <><button className="secondary-button" disabled={!editable} onClick={() => change(seats.map(item => group.includes(item) ? { ...item, status: seat.status === 'LOCKED' ? 'ACTIVE' : 'LOCKED' } : item))}>{seat.status === 'LOCKED' ? 'Mở khóa' : 'Khóa ghế'}</button><button className="secondary-button" disabled={!editable} onClick={() => { change(seats.filter(item => !group.includes(item))); setSelected(null) }}>Bỏ {group.length > 1 ? 'cặp ghế' : 'ghế'} khỏi bản nháp</button></>}</div>}
    {initial.mutable && <div className="flex flex-wrap items-center justify-between gap-3"><button className="secondary-button" disabled={!editable} onClick={() => { setError(null); setAdding(true) }}>Thêm hàng / ghế</button><div className="flex flex-wrap items-center gap-3"><span role="status" className="text-sm text-text-secondary">{dirty ? 'Có thay đổi chưa lưu' : 'Đã đồng bộ'}</span><button className="secondary-button" disabled={!dirty || busy || uncertain} onClick={() => { setSeats(baseline); setDirty(false); onDirty(false); setSelected(null) }}>Hoàn tác bản nháp</button><button className="primary-button" disabled={!editable || !dirty} onClick={() => void save()}>{busy ? 'Đang lưu…' : 'Lưu sơ đồ'}</button></div></div>}
    {adding && <AdminDialog title="Thêm hàng / ghế" onClose={() => setAdding(false)}><Notice error={error} /><form onSubmit={add} className="space-y-4"><label className="block text-sm font-medium">Hàng ghế<input required name="row" maxLength={10} pattern="[A-Za-z0-9]{1,10}" placeholder="Ví dụ: A" className="control mt-1" /></label><div className="grid grid-cols-2 gap-3"><label className="text-sm font-medium">Số đầu tiên<input required name="first" type="number" min={1} max={999} defaultValue={1} className="control mt-1" /></label><label className="text-sm font-medium">Số ghế / số cặp<input required name="count" type="number" min={1} max={50} defaultValue={10} className="control mt-1" /></label></div><label className="block text-sm font-medium">Loại ghế<select name="type" className="control mt-1">{Object.entries(seatNames).map(([value, name]) => <option key={value} value={value}>{name}</option>)}</select></label><p className="text-sm text-text-secondary">Ghế đôi được thêm và xóa theo cặp hai ghế. Kiểm tra bản nháp trước khi lưu.</p><button className="primary-button">Thêm vào bản nháp</button></form></AdminDialog>}
    {editingRoom && <RoomForm cinemaId={initial.room.cinemaId} room={initial.room} onClose={() => setEditingRoom(false)} onSaved={() => { setEditingRoom(false); onReload(); onRoomSaved() }} />}
  </section>
}

function RoomForm({ cinemaId, room, onClose, onSaved }: { cinemaId: string; room?: Auditorium; onClose: () => void; onSaved: (room: Auditorium) => void }) {
  const [busy, setBusy] = useState(false), saving = useRef(false), [error, setError] = useState<string | null>(null)
  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (saving.current) return
    const data = new FormData(event.currentTarget), command = { name: String(data.get('name')).trim(), screenFormat: String(data.get('screenFormat')).trim(), cleanupMinutes: Number(data.get('cleanupMinutes')), status: room?.status ?? 'ACTIVE' as const }
    saving.current = true; setBusy(true); setError(null)
    try { onSaved(room ? await updateRoom({ ...room, ...command }) : await createAuditorium(cinemaId, command)) } catch (reason) { setError(adminError(reason)) } finally { saving.current = false; setBusy(false) }
  }
  return <AdminDialog title={room ? 'Sửa thông tin phòng' : 'Thêm phòng chiếu'} onClose={() => { if (!busy) onClose() }}><Notice error={error} /><form onSubmit={event => void submit(event)} className="space-y-4"><label className="block text-sm font-medium">Tên phòng<input required maxLength={100} name="name" defaultValue={room?.name} className="control mt-1" /></label><label className="block text-sm font-medium">Định dạng<select name="screenFormat" defaultValue={room?.screenFormat ?? '2D'} className="control mt-1">{['2D', '3D', 'IMAX', '4DX'].map(value => <option key={value}>{value}</option>)}</select></label><label className="block text-sm font-medium">Thời gian dọn phòng (phút)<input required name="cleanupMinutes" type="number" min={0} max={240} defaultValue={room?.cleanupMinutes ?? 15} className="control mt-1" /></label><div className="admin-form-actions"><button type="button" className="secondary-button" disabled={busy} onClick={onClose}>Quay lại</button><button className="primary-button" disabled={busy}>{busy ? 'Đang lưu…' : 'Lưu phòng'}</button></div></form></AdminDialog>
}
