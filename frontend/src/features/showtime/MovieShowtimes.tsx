import { useEffect, useMemo, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { getOpenShowtimes, getShowtimeAvailability, type Showtime, type ShowtimeAvailability } from './showtimeApi'

const zone = 'Asia/Ho_Chi_Minh'
const dateLabel = new Intl.DateTimeFormat('vi-VN', { weekday: 'short', day: '2-digit', month: '2-digit', timeZone: zone })
const timeLabel = new Intl.DateTimeFormat('vi-VN', { hour: '2-digit', minute: '2-digit', hour12: false, timeZone: zone })
const priceLabel = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND', maximumFractionDigits: 0 })

export function MovieShowtimes({ movieId }: { movieId: string }) {
  const [params, setParams] = useSearchParams()
  const cinemaId = params.get('cinemaId') ?? ''
  const requestedDate = params.get('date') ?? ''
  const [availability, setAvailability] = useState<ShowtimeAvailability | null>(null)
  const [availabilityError, setAvailabilityError] = useState(false)
  const [availabilityRetry, setAvailabilityRetry] = useState(0)
  const [showtimes, setShowtimes] = useState<Showtime[] | null>(null)
  const [showtimesError, setShowtimesError] = useState(false)
  const [showtimesRetry, setShowtimesRetry] = useState(0)

  useEffect(() => {
    let current = true
    getShowtimeAvailability(movieId).then((data) => {
      if (current) { setAvailability(data); setAvailabilityError(false) }
    }, () => { if (current) setAvailabilityError(true) })
    return () => { current = false }
  }, [movieId, availabilityRetry])

  const cinemas = availability?.cinemas ?? []
  const dates = [...new Set(cinemas.filter((cinema) => !cinemaId || cinema.cinemaId === cinemaId).flatMap((cinema) => cinema.dates))].sort()
  const date = dates.includes(requestedDate) ? requestedDate : dates[0] ?? ''

  useEffect(() => {
    if (!availability || !date) return
    let current = true
    getOpenShowtimes(movieId, date, cinemaId || undefined).then((data) => {
      if (current) { setShowtimes(data); setShowtimesError(false) }
    }, () => { if (current) setShowtimesError(true) })
    return () => { current = false }
  }, [availability, movieId, date, cinemaId, showtimesRetry])

  const update = (key: 'date' | 'cinemaId', value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    if (key === 'cinemaId') next.delete('date')
    setShowtimes(null)
    setParams(next, { replace: true })
  }

  const groups = useMemo(() => {
    const result = new Map<string, { name: string; address: string; formats: Map<string, Showtime[]> }>()
    for (const item of showtimes ?? []) {
      const group = result.get(item.cinemaId) ?? { name: item.cinemaName, address: item.cinemaAddress, formats: new Map<string, Showtime[]>() }
      group.formats.set(item.screenFormat, [...(group.formats.get(item.screenFormat) ?? []), item])
      result.set(item.cinemaId, group)
    }
    return [...result]
  }, [showtimes])

  return <section id="lich-chieu" aria-labelledby="showtime-heading" className="catalog-container catalog-showtimes scroll-mt-24">
    <h2 id="showtime-heading" className="catalog-section-title">Lịch chiếu</h2>
    <p className="mt-2 text-sm text-text-secondary">Giờ Việt Nam · Giá từ mức thấp nhất</p>
    {availabilityError ? <p role="alert" className="catalog-message mt-5">Không thể tải lịch chiếu. <button type="button" className="catalog-text-action" onClick={() => setAvailabilityRetry((value) => value + 1)}>Thử lại</button></p>
      : !availability ? <p className="mt-5 text-text-secondary" role="status">Đang tải lịch chiếu…</p>
        : <>
          <div className="mt-5 grid gap-3 sm:max-w-xl sm:grid-cols-[minmax(0,1fr)_minmax(10rem,.6fr)]">
            <label className="min-w-0 text-sm font-semibold">
              Rạp
              <select value={cinemaId} onChange={(event) => update('cinemaId', event.target.value)} className="control mt-2">
                <option value="">Tất cả rạp</option>
                {cinemas.map((cinema) => <option key={cinema.cinemaId} value={cinema.cinemaId}>{cinema.cinemaName}</option>)}
              </select>
            </label>
            <label className="min-w-0 text-sm font-semibold">
              Ngày xem
              <select value={date} onChange={(event) => update('date', event.target.value)} disabled={!dates.length} className="control mt-2">
                <option value="">{dates.length ? 'Chọn ngày' : 'Chưa có ngày'}</option>
                {dates.map((value) => <option key={value} value={value}>{dateLabel.format(new Date(`${value}T12:00:00+07:00`))}</option>)}
              </select>
            </label>
          </div>
          <div className="catalog-showtime-list" aria-live="polite">
            {!date ? <p className="catalog-message">Chưa có suất chiếu đang mở bán.</p>
              : showtimesError ? <p role="alert" className="catalog-message">Không thể tải suất chiếu. <button type="button" className="catalog-text-action" onClick={() => setShowtimesRetry((value) => value + 1)}>Thử lại</button></p>
                : !showtimes ? <p role="status" className="text-text-secondary">Đang tải suất chiếu…</p>
                  : !groups.length ? <p className="catalog-message">Không còn suất mở bán cho ngày và rạp đã chọn.</p>
                    : groups.map(([id, group]) => <article key={id}>
                      <header>
                        <h3 className="text-lg font-semibold">{group.name}</h3>
                        <p className="mt-1 text-sm text-text-secondary">{group.address}</p>
                      </header>
                      <div className="catalog-showtime-formats">
                        {[...group.formats].map(([format, items]) => <div key={format}>
                          <h4 className="text-sm font-semibold text-text-secondary">{format}</h4>
                          <div className="mt-2 flex flex-wrap gap-2">
                            {items.map((showtime) => {
                              const prices = Object.values(showtime.prices)
                              return <Link key={showtime.id} to={`/showtimes/${showtime.id}/seats`} className="catalog-showtime-chip">
                                <span className="font-bold tabular-nums">{timeLabel.format(new Date(showtime.startAt))}</span>
                                <span className="text-xs text-text-secondary">{prices.length ? `Từ ${priceLabel.format(Math.min(...prices))}` : 'Đang cập nhật giá'}</span>
                              </Link>
                            })}
                          </div>
                        </div>)}
                      </div>
                    </article>)}
          </div>
        </>}
  </section>
}
