import { afterEach, expect, it, vi } from 'vitest'
import { apiClient } from '../../shared/api/apiClient'
import { createVoucher, findVoucher, searchVouchers, setVoucherStatus, updateVoucher, type VoucherWrite } from './voucherAdminApi'
import { vietnamInput, vietnamInstant } from './voucherUi'

vi.mock('../../shared/api/apiClient', () => ({ apiClient: { get: vi.fn(), post: vi.fn(), put: vi.fn() } }))
afterEach(() => vi.resetAllMocks())
it('uses the documented pagination, detail, write and versioned status endpoints', async () => {
  vi.mocked(apiClient.get).mockResolvedValue({ data: {} })
  vi.mocked(apiClient.post).mockResolvedValue({ data: {} })
  vi.mocked(apiClient.put).mockResolvedValue({ data: {} })
  const query = { q: 'SALE', from: '2026-10-13', to: '2026-10-14', status: 'ACTIVE', page: 2, size: 20, sort: 'code,asc' }
  const payload: VoucherWrite = { code: 'SALE', discountType: 'FIXED', discountValue: 10000, minOrderAmount: 0, maxDiscountAmount: null, startsAt: null, endsAt: null, usageLimit: 10, perUserLimit: null, status: 'ACTIVE', movieIds: [], cinemaIds: [], version: 3 }
  await searchVouchers(query); await findVoucher('id/1'); await createVoucher(payload); await updateVoucher('id/1', payload); await setVoucherStatus('id/1', 3, 'INACTIVE')
  expect(apiClient.get).toHaveBeenCalledWith('/api/admin/vouchers', { params: query })
  expect(apiClient.get).toHaveBeenCalledWith('/api/admin/vouchers/id%2F1')
  expect(apiClient.post).toHaveBeenCalledWith('/api/admin/vouchers', payload)
  expect(apiClient.put).toHaveBeenCalledWith('/api/admin/vouchers/id%2F1', payload)
  expect(apiClient.put).toHaveBeenCalledWith('/api/admin/vouchers/id%2F1/status', { version: 3, status: 'INACTIVE' })
})
it('converts Vietnam time independently of the browser timezone', () => {
  expect(vietnamInput('2026-10-13T18:30:55.000Z')).toBe('2026-10-14T01:30')
  expect(vietnamInstant('2026-10-14T01:30')).toBe('2026-10-13T18:30:00.000Z')
  expect(vietnamInstant('')).toBeNull()
})
