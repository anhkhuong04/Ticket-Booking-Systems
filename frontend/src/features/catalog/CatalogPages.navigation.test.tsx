import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { Link, MemoryRouter, Route, Routes } from 'react-router-dom'
import { afterEach, expect, it, vi } from 'vitest'
import { MovieDetailPage, MoviesPage } from './CatalogPages'
import { getMovie, getMovies, type MovieDetail } from './catalogApi'

vi.mock('./catalogApi', () => ({ getMovie: vi.fn(), getMovies: vi.fn(), getGenres: vi.fn().mockResolvedValue([]) }))
vi.mock('../account/ageAdvisory', () => ({ ProfileAgeAdvisory: () => null }))
vi.mock('../showtime/MovieShowtimes', () => ({
  MovieShowtimes: () => <Link to="?q=bat&genre=animation&date=2030-01-02#lich-chieu">Giờ chiếu thử</Link>,
}))

const movie: MovieDetail = {
  id: 'movie-1', title: 'Bát Tiên', durationMinutes: 144, ageRating: 'K', releaseDate: '2026-09-11',
  posterUrl: null, status: 'NOW_SHOWING', genres: ['Animation'], description: null,
  trailerUrl: null, country: null, director: null, castMembers: [],
}

afterEach(cleanup)

it('keeps the catalog filters after visiting a film and interacting with its showtime links', async () => {
  vi.mocked(getMovies).mockResolvedValue({ content: [movie], page: 0, size: 20, totalElements: 1, totalPages: 1 })
  vi.mocked(getMovie).mockResolvedValue(movie)
  const user = userEvent.setup()
  render(<MemoryRouter initialEntries={['/movies?q=bat&genre=animation']}><Routes>
    <Route path="/movies" element={<MoviesPage />} />
    <Route path="/movies/:movieId" element={<MovieDetailPage />} />
  </Routes></MemoryRouter>)

  const result = await screen.findByRole('link', { name: /Bát Tiên/ })
  expect(result).toHaveAttribute('href', '/movies/movie-1?q=bat&genre=animation')
  await user.click(result)
  await user.click(await screen.findByRole('link', { name: 'Giờ chiếu thử' }))

  const back = screen.getByRole('link', { name: 'Tất cả phim' })
  expect(back).toHaveAttribute('href', '/movies?q=bat&genre=animation')
  await user.click(back)
  expect(await screen.findByRole('searchbox', { name: 'Tìm theo tên phim' })).toHaveValue('bat')
  expect(getMovies).toHaveBeenLastCalledWith({ status: 'NOW_SHOWING', q: 'bat', genre: 'animation', page: 0 })
})
