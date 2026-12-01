import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, expect, it, vi } from 'vitest'
import { FeaturedHero } from './CatalogPages'
import type { HomeBanner } from './bannerApi'

const banner: HomeBanner = {
    id: 'banner-1', movieId: null, movieTitle: null, ageRating: null, durationMinutes: null,
    imageUrl: 'https://res.cloudinary.com/demo/image/upload/offer.webp', altText: 'Weekend ticket offer',
    mediaType: 'IMAGE', trailerUrl: null, status: 'PUBLISHED', sortOrder: 0,
    startsAt: null, endsAt: null, version: 0,
}

afterEach(() => {
  cleanup()
  vi.useRealTimers()
})

it('shows a standalone promotion as an image without movie title or booking link', () => {
  render(<MemoryRouter><FeaturedHero movies={[banner]} /></MemoryRouter>)
  expect(screen.getByRole('img', { name: 'Weekend ticket offer' })).toBeInTheDocument()
  expect(screen.queryByRole('link')).not.toBeInTheDocument()
})

it('keeps the active promotion until the viewer uses an arrow', () => {
  vi.useFakeTimers()
  render(<MemoryRouter><FeaturedHero movies={[banner, { ...banner, id: 'banner-2', altText: 'Matinee offer' }]} /></MemoryRouter>)

  act(() => vi.advanceTimersByTime(8000))
  expect(screen.getByRole('img', { name: 'Weekend ticket offer' })).toBeInTheDocument()
  expect(screen.getAllByRole('button')).toHaveLength(2)

  fireEvent.click(screen.getByRole('button', { name: 'Banner tiếp theo' }))
  expect(screen.getByRole('img', { name: 'Matinee offer' })).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'Banner trước' }))
  expect(screen.getByRole('img', { name: 'Weekend ticket offer' })).toBeInTheDocument()
})
