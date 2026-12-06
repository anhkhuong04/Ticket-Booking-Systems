import { isAxiosError } from 'axios'
import { useEffect, useRef, useState, type FormEvent } from 'react'
import { useSearchParams } from 'react-router-dom'
import { lookupStaffTicket, listStaffScans, validateTicket, type StaffScanPage, type StaffTicket } from './scannerApi'

const dateTime = new Intl.DateTimeFormat('vi-VN', {
  dateStyle: 'short', timeStyle: 'short', timeZone: 'Asia/Ho_Chi_Minh',
})
const vietnamDate = new Intl.DateTimeFormat('sv-SE', {
  year: 'numeric', month: '2-digit', day: '2-digit', timeZone: 'Asia/Ho_Chi_Minh',
})

function errorMessage(error: unknown, fallback: string) {
  if (!isAxiosError(error)) return fallback
  switch (error.response?.status) {
    case 403: return 'Bạn không có quyền hoặc không được phân công tại rạp này.'
    case 404: return 'Không tìm thấy vé theo mã đã nhập.'
    case 422: return 'Yêu cầu không hợp lệ hoặc vé đã hết thời gian soát.'
    case 429: return 'Thao tác quá nhiều lần. Vui lòng thử lại sau.'
    default: return fallback
  }
}

export function StaffTicketLookupPage() {
  const [code, setCode] = useState('')
  const [ticket, setTicket] = useState<StaffTicket>()
  const [pending, setPending] = useState(false)
  const [notice, setNotice] = useState('')
  const [error, setError] = useState('')
  const inFlight = useRef(false)

  async function lookup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (inFlight.current || !code.trim()) return
    inFlight.current = true
    setPending(true)
    setError('')
    setNotice('')
    setTicket(undefined)
    try {
      setTicket(await lookupStaffTicket(code.trim()))
    } catch (failure) {
      setError(errorMessage(failure, 'Không thể tra cứu vé. Vui lòng thử lại.'))
    } finally {
      inFlight.current = false
      setPending(false)
    }
  }

  async function scan() {
    if (!ticket?.scannable || inFlight.current) return
    inFlight.current = true
    setPending(true)
    setError('')
    try {
      const result = await validateTicket(ticket.ticketCode)
      setTicket({ ...ticket, status: 'USED', scannable: false })
      setNotice(result.result === 'VALID' ? 'Đã xác thực vé.' : 'Vé đã được sử dụng.')
    } catch (failure) {
      setError(errorMessage(failure, 'Chưa xác nhận được kết quả. Hãy tra cứu lại vé.'))
      setTicket(undefined)
    } finally {
      inFlight.current = false
      setPending(false)
    }
  }

  return (
    <main className="mx-auto max-w-xl space-y-5 px-4 py-6 sm:px-6">
      <h1 className="text-3xl font-bold">Tra cứu vé</h1>
      <form onSubmit={(event) => void lookup(event)} className="flex flex-col gap-3 rounded-xl border border-border bg-surface p-4">
        <label htmlFor="lookup-code" className="font-medium">Mã vé hoặc mã đặt vé</label>
        <input id="lookup-code" className="control" value={code} disabled={pending} required maxLength={80}
          autoComplete="off" onChange={(event) => {
            setCode(event.target.value)
            setTicket(undefined)
            setNotice('')
            setError('')
          }} />
        <button className="primary-button self-start" disabled={pending || !code.trim()}>Tra cứu</button>
      </form>
      {pending && <p role="status">Đang xử lý vé…</p>}
      {notice && <p role="status">{notice}</p>}
      {error && <p role="alert" className="text-error">{error}</p>}
      {ticket && (
        <section aria-labelledby="ticket-title" className="space-y-2 rounded-xl border border-border bg-surface p-4">
          <h2 id="ticket-title" className="text-xl font-semibold">{ticket.movieTitle}</h2>
          <p>{dateTime.format(new Date(ticket.startAt))} · {ticket.cinemaName} · {ticket.auditoriumName}</p>
          <p>Ghế {ticket.seatLabels.join(', ')}</p>
          <p className="break-all text-sm text-text-secondary">Mã vé {ticket.ticketCode}</p>
          <p>{ticket.status === 'USED' ? 'Đã sử dụng' : ticket.status === 'CANCELLED' ? 'Đã hủy' : ticket.scannable ? 'Hợp lệ' : 'Chưa thể soát vé tại thời điểm này'}</p>
          {ticket.scannable && <button className="primary-button" disabled={pending} onClick={() => void scan()}>Xác thực vé</button>}
        </section>
      )}
    </main>
  )
}

export function StaffScanHistoryPage() {
  const [params, setParams] = useSearchParams()
  const today = vietnamDate.format(new Date())
  const from = params.get('from') ?? today
  const to = params.get('to') ?? from
  const rawPage = Number(params.get('page'))
  const page = Number.isInteger(rawPage) && rawPage >= 0 && rawPage <= 1_000_000 ? rawPage : 0
  const [retry, setRetry] = useState(0)
  const key = JSON.stringify([from, to, page, retry])
  const [state, setState] = useState<{ key: string; data?: StaffScanPage; error?: string }>()
  const current = state?.key === key ? state : undefined

  useEffect(() => {
    const controller = new AbortController()
    void listStaffScans({ from, to, page }, controller.signal).then(
      (data) => { if (!controller.signal.aborted) setState({ key, data }) },
      (failure: unknown) => {
        if (!controller.signal.aborted) setState({ key, error: errorMessage(failure, 'Không thể tải lịch sử quét.') })
      },
    )
    return () => controller.abort()
  }, [from, to, page, key])

  function filter(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const values = new FormData(event.currentTarget)
    const next = new URLSearchParams({ from: String(values.get('from')), to: String(values.get('to')) })
    setParams(next)
  }

  const goTo = (nextPage: number) => setParams({ from, to, page: String(nextPage) })
  const data = current?.data
  return (
    <main className="mx-auto max-w-5xl space-y-5 px-4 py-6 sm:px-6">
      <h1 className="text-3xl font-bold">Lịch sử quét</h1>
      <form key={from + ':' + to} onSubmit={filter} className="flex flex-wrap items-end gap-3 rounded-xl border border-border bg-surface p-4">
        <label className="font-medium">Từ ngày<input name="from" type="date" className="control mt-1" defaultValue={from} required /></label>
        <label className="font-medium">Đến ngày<input name="to" type="date" className="control mt-1" defaultValue={to} required /></label>
        <button className="secondary-button">Lọc</button>
      </form>
      {!current && <p role="status">Đang tải lịch sử quét…</p>}
      {current?.error && <div><p role="alert" className="mb-2 text-error">{current.error}</p><button className="secondary-button" onClick={() => setRetry((value) => value + 1)}>Thử lại</button></div>}
      {data && (
        <>
          {data.content.length === 0 ? <p>Không có lượt quét trong khoảng ngày này.</p> : (
            <ul className="divide-y divide-border rounded-xl border border-border bg-surface">
              {data.content.map((row) => (
                <li key={row.ticketCode} className="grid gap-1 p-4 sm:grid-cols-[minmax(0,1fr)_auto] sm:gap-x-4">
                  <span className="break-all font-medium">{row.ticketCode}</span>
                  <time dateTime={row.scannedAt}>{dateTime.format(new Date(row.scannedAt))}</time>
                  <span>{row.cinemaName} · {row.scannerName}</span>
                  <span className="text-sm font-semibold text-success">Hợp lệ</span>
                </li>
              ))}
            </ul>
          )}
          {(page > 0 || data.totalPages > 1) && (
            <nav aria-label="Trang lịch sử quét" className="flex flex-wrap items-center justify-between gap-3">
              <button className="secondary-button" disabled={page === 0} onClick={() => goTo(page - 1)}>Trang trước</button>
              <span>Trang {page + 1}</span>
              <button className="secondary-button" disabled={page + 1 >= data.totalPages} onClick={() => goTo(page + 1)}>Trang sau</button>
            </nav>
          )}
        </>
      )}
    </main>
  )
}
