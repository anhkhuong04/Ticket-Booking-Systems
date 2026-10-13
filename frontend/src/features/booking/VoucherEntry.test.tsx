import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, beforeEach, expect, it, vi } from 'vitest'
import i18n from '../../i18n'
import { VoucherEntry } from './VoucherEntry'
import { previewVoucher } from './voucherApi'

vi.mock('./voucherApi', () => ({ previewVoucher: vi.fn() }))
const result = { voucherCode: 'SAVE', subtotal: 90000, discountAmount: 10000, serviceFee: 0, totalAmount: 80000, serverNow: '2026-10-13T01:00:00Z' }
beforeEach(async () => { await i18n.changeLanguage('en'); vi.mocked(previewVoucher).mockResolvedValue(result) })
afterEach(() => { cleanup(); vi.resetAllMocks() })
it('previews server totals without checkout and invalidates a late result after editing', async () => {
  let resolve: ((value: typeof result) => void) | undefined
  vi.mocked(previewVoucher).mockImplementationOnce(() => new Promise(done => { resolve = done }))
  const changed = vi.fn(), expired = vi.fn()
  const view = render(<VoucherEntry holdId="hold-1" value="SAVE" disabled={false} onChange={changed} onPreview={changed} onExpired={expired} />)
  fireEvent.click(screen.getByRole('button', { name: 'Apply' }))
  expect(previewVoucher).toHaveBeenCalledWith('hold-1', 'SAVE')
  view.rerender(<VoucherEntry holdId="hold-1" value="OTHER" disabled={false} onChange={changed} onPreview={changed} onExpired={expired} />)
  resolve?.(result)
  await waitFor(() => expect(screen.queryByText(/80,000/)).not.toBeInTheDocument())
  expect(changed).not.toHaveBeenCalledWith(result)
})
it('shows safe errors and reports an expired hold', async () => {
  vi.mocked(previewVoucher).mockRejectedValueOnce({ isAxiosError: true, response: { status: 422, data: { code: 'VOUCHER_USAGE_LIMIT_REACHED', message: 'private SQL' } } })
  const expired = vi.fn()
  render(<VoucherEntry holdId="hold-1" value="SAVE" disabled={false} onChange={vi.fn()} onPreview={vi.fn()} onExpired={expired} />)
  fireEvent.click(screen.getByRole('button', { name: 'Apply' }))
  expect(await screen.findByRole('alert')).not.toHaveTextContent('private SQL')
  vi.mocked(previewVoucher).mockRejectedValueOnce({ isAxiosError: true, response: { status: 410 } })
  fireEvent.click(screen.getByRole('button', { name: 'Apply' }))
  await waitFor(() => expect(expired).toHaveBeenCalledOnce())
})
it('displays authoritative money and clears the applied voucher', async () => {
  const changed = vi.fn(), preview = vi.fn()
  render(<VoucherEntry holdId="hold-1" value="SAVE" disabled={false} onChange={changed} onPreview={preview} onExpired={vi.fn()} />)
  fireEvent.click(screen.getByRole('button', { name: 'Apply' }))
  expect(await screen.findByText(/80,000/)).toBeInTheDocument()
  expect(preview).toHaveBeenCalledWith(result)
  expect(screen.getByText(/does not reserve quota/)).toBeInTheDocument()
  fireEvent.click(screen.getByRole('button', { name: 'Remove' }))
  expect(changed).toHaveBeenCalledWith('')
  expect(preview).toHaveBeenLastCalledWith(null)
})
