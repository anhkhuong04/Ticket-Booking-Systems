import { cleanup, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import { afterEach, expect, it } from 'vitest'
import { FeaturedHero } from './CatalogPages'
import type { HomeBanner } from './bannerApi'

afterEach(cleanup)

it('shows a standalone promotion as an image without movie title or booking link', () => {
  const banner: HomeBanner = {
    id: 'banner-1', movieId: null, movieTitle: null, ageRating: null, durationMinutes: null,
    imageUrl: 'https://res.cloudinary.com/demo/image/upload/offer.webp', altText: 'Weekend ticket offer',
    mediaType: 'IMAGE', trailerUrl: null, status: 'PUBLISHED', sortOrder: 0,
    startsAt: null, endsAt: null, version: 0,
  }
  render(<MemoryRouter><FeaturedHero movies={[banner]} /></MemoryRouter>)
  expect(screen.getByRole('img', { name: 'Weekend ticket offer' })).toBeInTheDocument()
  expect(screen.queryByRole('link')).not.toBeInTheDocument()
})
