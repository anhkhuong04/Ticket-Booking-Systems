import { useCallback, useMemo, useState, type FormEvent, type ReactNode } from 'react'
import { useSearchParams } from 'react-router-dom'
import { Plus } from 'lucide-react'
import { getGenres } from '../catalog/catalogApi'
import {
  archiveMovie,
  createGenre,
  getAdminMovies,
  type AdminMovie,
} from './adminApi'
import { AdminDialog } from './AdminDialog'
import { MovieEditorForm } from './MovieEditorForm'
import { ConfirmDialog, LoadingRows, StatusBadge } from './AdminUi'
import { adminError } from './adminErrors'
import { useAdminQuery } from './useAdminQuery'
export { AdminCinemasPage } from './AdminCinemaPages'
export { AdminAuditoriumsPage } from './CinemaRoomsPanel'

const message = adminError
const emptyMovies: AdminMovie[] = []

function Notice({ error }: { error: string | null }) {
  return error ? <p role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">{error}</p> : null
}

function Page({ title, action, children }: { title: string; action?: ReactNode; children: ReactNode }) {
  return <main className="admin-page space-y-5">
    <header className="flex flex-wrap items-start justify-between gap-4">
      <h1 className="admin-page-title">{title}</h1>
      {action}
    </header>
    {children}
  </main>
}

function AddButton({ children, onClick, disabled = false }: { children?: string; onClick: () => void; disabled?: boolean }) {
  return <button type="button" onClick={onClick} disabled={disabled} className="primary-button gap-2 disabled:cursor-not-allowed">
    <Plus size={18} aria-hidden="true" />
    {children ?? 'Thêm mới'}
  </button>
}

export function AdminMoviesPage() {
  const [searchParams, setSearchParams] = useSearchParams()
  const [selected, setSelected] = useState<AdminMovie | null>(null)
  const [editorOpen, setEditorOpen] = useState(false)
  const [genreOpen, setGenreOpen] = useState(false)
  const [actionError, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)
  const [archiving, setArchiving] = useState<AdminMovie | null>(null)
  const fetch = useCallback(async () => { const [movies, genres] = await Promise.all([getAdminMovies(), getGenres()]); return { movies, genres } }, [])
  const resource = useAdminQuery('movie-catalog', fetch)
  const movies = resource.data?.movies ?? emptyMovies, genres = resource.data?.genres ?? []
  const loading = resource.loading, error = actionError ?? resource.error ?? null
  const load = () => { setError(null); resource.reload() }

  const movieQuery = searchParams.get('q') ?? ''
  const movieStatus = searchParams.get('status') ?? ''
  const movieGenre = searchParams.get('genre') ?? ''
  const filteredMovies = useMemo(() => movies.filter((movie) => {
    const query = movieQuery.trim().toLocaleLowerCase('vi-VN')
    return (!query || movie.title.toLocaleLowerCase('vi-VN').includes(query))
      && (!movieStatus || movie.status === movieStatus)
      && (!movieGenre || movie.genres.includes(movieGenre))
  }), [movieGenre, movieQuery, movieStatus, movies])
  const setMovieFilter = (key: 'q' | 'status' | 'genre', value: string) => setSearchParams((current) => {
    const next = new URLSearchParams(current)
    if (value) next.set(key, value)
    else next.delete(key)
    return next
  })

  const closeEditor = () => { if (!busy) { setEditorOpen(false); setSelected(null) } }
  const submitGenre = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const data = new FormData(event.currentTarget)
    setBusy(true); setError(null)
    try {
      await createGenre({ name: String(data.get('name')), slug: String(data.get('slug')) })
      setGenreOpen(false); load()
    } catch (reason) { setError(message(reason)) } finally { setBusy(false) }
  }
  const archive = async (movie: AdminMovie) => {
    setBusy(true); setError(null)
    try { await archiveMovie(movie.id); setArchiving(null); load() } catch (reason) { setError(message(reason)) } finally { setBusy(false) }
  }

  return <Page title="Phim" action={<div className="flex flex-wrap gap-2"><button type="button" onClick={() => setGenreOpen(true)} className="secondary-button">Thêm thể loại</button><AddButton onClick={() => { setSelected(null); setEditorOpen(true) }} /></div>}>
    <p className="mt-2 text-sm text-text-secondary">Quản lý thông tin và hiển thị phim. Chỉ Super Admin có quyền thay đổi catalog.</p>
    <Notice error={error} />
    {error && !editorOpen && !genreOpen && !archiving && <button className="secondary-button" onClick={load}>Thử lại</button>}
    {loading && <LoadingRows />}
    <div className="mt-5 grid gap-3 rounded-xl border border-border bg-surface p-4 sm:grid-cols-3">
      <label className="text-sm font-medium text-text-primary">Tìm phim<input value={movieQuery} onChange={(event) => setMovieFilter('q', event.target.value)} placeholder="Tên phim" className="control mt-1" /></label>
      <label className="text-sm font-medium text-text-primary">Trạng thái<select value={movieStatus} onChange={(event) => setMovieFilter('status', event.target.value)} className="control mt-1"><option value="">Tất cả trạng thái</option><option value="NOW_SHOWING">Đang chiếu</option><option value="COMING_SOON">Sắp chiếu</option><option value="ARCHIVED">Đã lưu trữ</option></select></label>
      <label className="text-sm font-medium text-text-primary">Thể loại<select value={movieGenre} onChange={(event) => setMovieFilter('genre', event.target.value)} className="control mt-1"><option value="">Tất cả thể loại</option>{genres.map((genre) => <option key={genre.id} value={genre.name}>{genre.name}</option>)}</select></label>
    </div>
    <section className="mt-6 overflow-x-auto rounded-xl border border-border bg-surface">
      <table className="min-w-full text-left text-sm">
        <thead className="border-b border-border bg-slate-50 text-text-secondary"><tr><th className="p-3">Tên phim</th><th className="p-3">Ngày chiếu</th><th className="p-3">Phân loại</th><th className="p-3">Trạng thái</th><th className="p-3">Thao tác</th></tr></thead>
        <tbody>{filteredMovies.map((movie) => <tr key={movie.id} className="border-b border-border">
          <td className="p-3"><div className="flex min-w-52 items-center justify-between gap-3"><div className="min-w-0 font-medium"><span className="block truncate">{movie.title}</span><span className="block text-xs font-normal text-text-muted">{movie.durationMinutes} phút · {movie.genres.join(', ')}</span></div>{movie.posterUrl ? <img src={movie.posterUrl} alt={`Poster phim ${movie.title}`} className="h-16 w-11 shrink-0 rounded-md object-cover" loading="lazy" /> : <span className="grid h-16 w-11 shrink-0 place-items-center rounded-md bg-slate-100 px-1 text-center text-[10px] font-medium text-text-muted">Chưa có poster</span>}</div></td>
          <td className="p-3">{movie.releaseDate}</td><td className="p-3">{movie.ageRating}</td><td className="p-3"><StatusBadge value={movie.status} /></td>
          <td className="p-3"><div className="flex gap-3"><button type="button" disabled={movie.status === 'ARCHIVED'} onClick={() => { setSelected(movie); setError(null); setEditorOpen(true) }} className="min-h-11 min-w-11 px-2 font-semibold text-primary disabled:opacity-50">Sửa</button><button type="button" disabled={busy || movie.status === 'ARCHIVED'} onClick={() => { setError(null); setArchiving(movie) }} className="min-h-11 min-w-11 px-2 font-semibold text-primary disabled:opacity-50">Lưu trữ</button></div></td>
        </tr>)}</tbody>
      </table>
      {!loading && !error && movies.length === 0 && <p className="p-6 text-text-secondary">Chưa có phim.</p>}
      {movies.length > 0 && filteredMovies.length === 0 && <p className="p-6 text-text-secondary">Không có dữ liệu khớp với điều kiện tìm kiếm.</p>}
    </section>
    {archiving && <ConfirmDialog title={`Lưu trữ phim ${archiving.title}?`} busy={busy} error={error} onCancel={() => setArchiving(null)} onConfirm={() => void archive(archiving)}><p>Phim sẽ ngừng hiển thị trong catalog. Suất chiếu và lịch sử giao dịch được giữ lại.</p></ConfirmDialog>}
    {editorOpen && <AdminDialog title={selected ? `Chỉnh sửa ${selected.title}` : 'Thêm phim'} description="Các trường có dấu bắt buộc sẽ được backend kiểm tra lại khi lưu." onClose={closeEditor} size="large"><Notice error={error} /><MovieEditorForm key={selected?.id ?? 'new'} movie={selected} genres={genres} onBusy={setBusy} onSaved={() => { setEditorOpen(false); setSelected(null); setError(null); load() }} onCancel={closeEditor} onError={(reason) => setError(message(reason))} /></AdminDialog>}
    {genreOpen && <AdminDialog title="Thêm thể loại" onClose={() => !busy && setGenreOpen(false)}><Notice error={error} /><form onSubmit={submitGenre} className="grid gap-3"><label className="text-sm font-medium">Tên thể loại<input required name="name" className="control mt-1" /></label><label className="text-sm font-medium">Slug<input required name="slug" pattern="[a-z0-9]+(-[a-z0-9]+)*" className="control mt-1" /></label><button disabled={busy} className="primary-button justify-center">{busy ? 'Đang lưu…' : 'Thêm thể loại'}</button></form></AdminDialog>}
  </Page>
}
