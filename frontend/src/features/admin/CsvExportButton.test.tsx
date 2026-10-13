import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import i18n from '../../i18n'
import { CsvDownloadError, saveCsv, type CsvFile } from '../../shared/api/csvDownload'
import { CsvExportButton } from './CsvExportButton'
vi.mock('../../shared/api/csvDownload', async importOriginal => ({ ...await importOriginal<typeof import('../../shared/api/csvDownload')>(), saveCsv: vi.fn() }))
const file = { blob: new Blob(['csv']), filename: 'reports-breakdown.csv' }
beforeEach(async () => { await i18n.changeLanguage('en') })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('prevents duplicate exports, cancels, retries and ignores a late cancelled response', async () => {
  let resolve: ((file: CsvFile) => void) | undefined
  const load = vi.fn<(signal: AbortSignal) => Promise<CsvFile>>().mockImplementationOnce(() => new Promise(done => { resolve = done })).mockResolvedValue(file)
  render(<CsvExportButton load={load} disabled={false} />)
  const trigger = screen.getByRole('button', { name: 'Export CSV' }); trigger.focus(); fireEvent.click(trigger); fireEvent.click(trigger)
  expect(load).toHaveBeenCalledTimes(1); expect(trigger).toBeDisabled()
  fireEvent.click(screen.getByRole('button', { name: 'Cancel export' }))
  expect(load.mock.calls[0][0].aborted).toBe(true)
  resolve?.(file); await waitFor(() => expect(screen.getByRole('status')).toHaveTextContent('Export cancelled.'))
  expect(saveCsv).not.toHaveBeenCalled()
  fireEvent.click(trigger)
  await waitFor(() => expect(saveCsv).toHaveBeenCalledOnce())
})
it('shows safe limit/error feedback with retry and downloads only a successful response', async () => {
  const load = vi.fn().mockRejectedValueOnce(new CsvDownloadError('limit')).mockRejectedValueOnce(new Error('private SQL')).mockResolvedValue(file)
  render(<CsvExportButton load={load} disabled={false} />)
  fireEvent.click(screen.getByRole('button', { name: 'Export CSV' }))
  expect(await screen.findByRole('alert')).toHaveTextContent('More than 10,000 rows.')
  expect(saveCsv).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: 'Retry CSV export' }))
  await waitFor(() => expect(screen.getByRole('alert')).toHaveTextContent('Unable to export CSV.'))
  expect(screen.queryByText('private SQL')).not.toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'Retry CSV export' }))
  await waitFor(() => expect(saveCsv).toHaveBeenCalledOnce())
})
it('aborts on unmount or filter replacement and never downloads the obsolete artifact', async () => {
  let resolve: ((file: CsvFile) => void) | undefined
  const load = vi.fn<(signal: AbortSignal) => Promise<CsvFile>>().mockImplementation(() => new Promise(done => { resolve = done }))
  const view = render(<CsvExportButton key="filter-1" load={load} disabled={false} />)
  fireEvent.click(screen.getByRole('button', { name: 'Export CSV' }))
  view.rerender(<CsvExportButton key="filter-2" load={load} disabled={false} />)
  expect(load.mock.calls[0][0].aborted).toBe(true)
  resolve?.(file); await Promise.resolve()
  expect(saveCsv).not.toHaveBeenCalled()
  fireEvent.click(screen.getByRole('button', { name: 'Export CSV' })); view.unmount()
  expect(load.mock.calls[1][0].aborted).toBe(true)
})
