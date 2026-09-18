import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import i18n from '../../i18n'
import { AdminBannersPage } from './AdminBannersPage'
import { getAdminMovies, uploadMovieMedia } from './adminApi'
import { createBanner, getAdminBanners } from '../catalog/bannerApi'

vi.mock('./adminApi', () => ({ getAdminMovies: vi.fn(), uploadMovieMedia: vi.fn(), MAX_MOVIE_MEDIA_BYTES: 3 * 1024 * 1024 }))
vi.mock('../catalog/bannerApi', () => ({ getAdminBanners: vi.fn(), createBanner: vi.fn() }))

beforeEach(async () => {
  await i18n.changeLanguage('en')
  vi.mocked(getAdminMovies).mockResolvedValue([])
  vi.mocked(getAdminBanners).mockResolvedValue([])
  vi.mocked(uploadMovieMedia).mockResolvedValue('https://res.cloudinary.com/demo/image/upload/banner.webp')
  vi.mocked(createBanner).mockResolvedValue({} as Awaited<ReturnType<typeof createBanner>>)
})
afterEach(() => { cleanup(); vi.clearAllMocks() })

it('creates an image promotion without a movie or destination link', async () => {
  render(<AdminBannersPage />)
  fireEvent.click(await screen.findByRole('button', { name: 'Add banner' }))
  fireEvent.change(screen.getByLabelText('Image description for screen readers'), { target: { value: 'Weekend ticket offer' } })
  fireEvent.change(screen.getByLabelText('Image'), { target: { files: [new File(['image'], 'offer.webp', { type: 'image/webp' })] } })
  expect(await screen.findByAltText('Banner preview')).toBeInTheDocument()
  fireEvent.change(screen.getByLabelText('Status'), { target: { value: 'PUBLISHED' } })
  fireEvent.click(screen.getByRole('button', { name: 'Apply' }))
  await waitFor(() => expect(createBanner).toHaveBeenCalledWith(expect.objectContaining({
    movieId: null, altText: 'Weekend ticket offer', mediaType: 'IMAGE', status: 'PUBLISHED',
  })))
})
