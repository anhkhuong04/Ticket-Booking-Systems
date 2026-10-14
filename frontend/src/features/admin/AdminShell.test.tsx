import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react'
import { MemoryRouter } from 'react-router-dom'
import i18n from '../../i18n'
import { AdminShell } from './AdminShell'
vi.mock('../auth/AuthProvider', () => ({ useAuth: () => ({ user: { fullName: 'Manager', roles: ['CINEMA_MANAGER'] }, logout: vi.fn() }) }))
beforeEach(async () => { await i18n.changeLanguage('en') })
afterEach(() => { cleanup(); vi.unstubAllGlobals() })
it('releases focus and body scroll when a mobile drawer becomes hidden at desktop width', async () => {
  let changed: (() => void) | undefined
  const media = { matches: false, addEventListener: (_: string, listener: () => void) => { changed = listener }, removeEventListener: vi.fn() }
  vi.stubGlobal('matchMedia', () => media)
  render(<MemoryRouter><AdminShell /></MemoryRouter>)
  const trigger = screen.getByRole('button', { name: i18n.t('adminOpenMenu') }); trigger.focus(); fireEvent.click(trigger)
  expect(await screen.findByRole('dialog')).toBeInTheDocument()
  expect(document.body.style.overflow).toBe('hidden')
  act(() => { media.matches = true; changed?.() })
  expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
  expect(document.body.style.overflow).not.toBe('hidden')
  expect(media.removeEventListener).toHaveBeenCalled()
})
