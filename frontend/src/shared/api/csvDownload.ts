import { isAxiosError } from 'axios'
import { apiClient } from './apiClient'

export class CsvDownloadError extends Error {
  readonly reason: 'limit' | 'rate' | 'timeout' | 'denied' | 'failed'
  constructor(reason: CsvDownloadError['reason']) { super(reason); this.reason = reason }
}
export type CsvFile = { blob: Blob; filename: string }
export async function requestCsv(path: string, params: Record<string, unknown>, signal: AbortSignal, fallback: string): Promise<CsvFile> {
  try {
    const response = await apiClient.get<Blob>(path, { params, signal, responseType: 'blob', timeout: 35_000, headers: { Accept: 'text/csv, application/json' } })
    const contentType = String(response.headers['content-type'] ?? '').split(';')[0].trim().toLowerCase()
    if (contentType !== 'text/csv' || !(response.data instanceof Blob)) throw await blobError(response.data)
    const name = /filename="([a-z0-9-]{1,80}\.csv)"/.exec(String(response.headers['content-disposition'] ?? ''))?.[1]
    return { blob: response.data, filename: name ?? fallback }
  } catch (failure) {
    if (signal.aborted) throw failure
    if (failure instanceof CsvDownloadError) throw failure
    if (isAxiosError(failure)) {
      if (failure.response?.data instanceof Blob) throw await blobError(failure.response.data, failure.response.status)
      if (failure.code === 'ECONNABORTED') throw new CsvDownloadError('timeout')
      if ([401, 403].includes(failure.response?.status ?? 0)) throw new CsvDownloadError('denied')
    }
    throw new CsvDownloadError('failed')
  }
}
async function blobError(blob: unknown, status?: number): Promise<CsvDownloadError> {
  if ([401, 403].includes(status ?? 0)) return new CsvDownloadError('denied')
  if (status === 429) return new CsvDownloadError('rate')
  if (blob instanceof Blob && blob.size <= 16_384) {
    try {
      const body: unknown = JSON.parse(await blob.text())
      const code = typeof body === 'object' && body !== null && 'code' in body ? body.code : null
      if (code === 'EXPORT_LIMIT_EXCEEDED') return new CsvDownloadError('limit')
      if (code === 'EXPORT_TIMED_OUT') return new CsvDownloadError('timeout')
    } catch { /* Invalid error bodies use a safe generic message. */ }
  }
  return new CsvDownloadError('failed')
}
export function saveCsv(file: CsvFile): void {
  const url = URL.createObjectURL(file.blob), anchor = document.createElement('a')
  try {
    anchor.href = url; anchor.download = file.filename
    document.body.append(anchor); anchor.click()
  } finally { anchor.remove(); URL.revokeObjectURL(url) }
}
