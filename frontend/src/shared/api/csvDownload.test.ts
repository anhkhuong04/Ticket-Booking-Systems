import { afterEach, expect, it, vi } from 'vitest'
import { apiClient } from './apiClient'
import { CsvDownloadError, requestCsv, saveCsv } from './csvDownload'
vi.mock('./apiClient', () => ({ apiClient: { get: vi.fn() } }))
afterEach(() => { vi.restoreAllMocks(); vi.resetAllMocks(); vi.unstubAllGlobals() })
function jsonBlob(body: string) {
  const blob = new Blob([body], { type: 'application/json' })
  Object.defineProperty(blob, 'text', { value: () => Promise.resolve(body) })
  return blob
}
it('requests a cancellable Axios blob and accepts only CSV with a safe filename', async () => {
  const blob = new Blob(['\ufeff"Phim Việt",-100000\r\n'], { type: 'text/csv' }), controller = new AbortController()
  vi.mocked(apiClient.get).mockResolvedValue({ data: blob, headers: { 'content-type': 'text/csv;charset=UTF-8', 'content-disposition': 'attachment; filename="reports-breakdown.csv"' } })
  const file = await requestCsv('/export', { from: '2026-10-01', cinemaId: 'assigned' }, controller.signal, 'fallback.csv')
  expect(file).toEqual({ blob, filename: 'reports-breakdown.csv' })
  expect(apiClient.get).toHaveBeenCalledWith('/export', expect.objectContaining({ responseType: 'blob', signal: controller.signal, timeout: 35_000, headers: { Accept: 'text/csv, application/json' } }))
  vi.mocked(apiClient.get).mockResolvedValue({ data: blob, headers: { 'content-type': 'text/csv', 'content-disposition': 'attachment; filename="../../secret.csv"' } })
  expect((await requestCsv('/export', {}, controller.signal, 'fallback.csv')).filename).toBe('fallback.csv')
})
it('rejects successful JSON and 422 JSON blobs with safe limit feedback', async () => {
  const blob = jsonBlob('{"code":"EXPORT_LIMIT_EXCEEDED","message":"private SQL"}'), signal = new AbortController().signal
  vi.mocked(apiClient.get).mockResolvedValue({ data: blob, headers: { 'content-type': 'application/json' } })
  await expect(requestCsv('/export', {}, signal, 'fallback.csv')).rejects.toMatchObject({ reason: 'limit' })
  vi.mocked(apiClient.get).mockRejectedValue({ isAxiosError: true, response: { data: blob, status: 422 } })
  await expect(requestCsv('/export', {}, signal, 'fallback.csv')).rejects.toMatchObject({ reason: 'limit' })
})
it('handles malformed error bodies, denied scope, rate limits and timeouts without using server messages', async () => {
  const signal = new AbortController().signal
  for (const [status, body, reason] of [[403, '{}', 'denied'], [429, '{}', 'rate'], [503, '{"code":"EXPORT_TIMED_OUT"}', 'timeout'], [500, 'private internal html', 'failed']] as const) {
    vi.mocked(apiClient.get).mockRejectedValue({ isAxiosError: true, response: { status, data: jsonBlob(body) } })
    await expect(requestCsv('/export', {}, signal, 'fallback.csv')).rejects.toMatchObject({ reason })
  }
  vi.mocked(apiClient.get).mockRejectedValue({ isAxiosError: true, code: 'ECONNABORTED' })
  await expect(requestCsv('/export', {}, signal, 'fallback.csv')).rejects.toBeInstanceOf(CsvDownloadError)
})
it('removes anchors and revokes object URLs even when the download click fails', () => {
  const create = vi.fn().mockReturnValue('blob:csv'), revoke = vi.fn()
  vi.stubGlobal('URL', class extends URL { static createObjectURL = create; static revokeObjectURL = revoke })
  const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {})
  const file = { blob: new Blob(['csv']), filename: 'audit-logs.csv' }
  saveCsv(file)
  expect(click).toHaveBeenCalledOnce(); expect(revoke).toHaveBeenCalledWith('blob:csv'); expect(document.querySelector('a[download]')).toBeNull()
  click.mockImplementation(() => { throw new Error('blocked') })
  expect(() => saveCsv(file)).toThrow('blocked')
  expect(revoke).toHaveBeenCalledTimes(2); expect(document.querySelector('a[download]')).toBeNull()
})
