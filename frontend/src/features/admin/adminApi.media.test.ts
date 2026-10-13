import { afterEach, expect, it, vi } from 'vitest'
import { apiClient } from '../../shared/api/apiClient'
import { uploadMovieMedia } from './adminApi'

vi.mock('../../shared/api/apiClient', () => ({ apiClient: { post: vi.fn() } }))

afterEach(() => { vi.restoreAllMocks(); vi.mocked(apiClient.post).mockReset(); vi.unstubAllGlobals() })

it('uploads bytes through the authenticated backend rather than granting a direct provider signature', async () => {
  vi.mocked(apiClient.post).mockResolvedValue({ data: { secureUrl: 'https://res.cloudinary.com/example/image/upload/poster.png' } })
  vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new Error('Unexpected direct provider upload')))
  const file = new File(['poster'], 'poster.png', { type: 'image/png' })
  await expect(uploadMovieMedia(file)).resolves.toBe('https://res.cloudinary.com/example/image/upload/poster.png')
  const [path,body,config]=vi.mocked(apiClient.post).mock.calls[0] ?? []
  expect(path).toBe('/api/admin/media/uploads')
  expect(body).toBeInstanceOf(FormData)
  expect((body as FormData).get('file')).toBe(file)
  expect(config?.timeout).toBe(60_000)
  expect(fetch).not.toHaveBeenCalled()
})
