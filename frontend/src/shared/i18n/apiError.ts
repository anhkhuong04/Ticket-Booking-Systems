import { isAxiosError } from 'axios'
import i18n from '../../i18n'

const codeKeys: Record<string, string> = {
  INVALID_CREDENTIALS: 'apiInvalidCredentials',
  ACCOUNT_LOCKED: 'apiAccountLocked',
  EMAIL_ALREADY_REGISTERED: 'apiEmailRegistered',
  PASSWORD_RESET_TOKEN_INVALID: 'apiPasswordResetInvalid',
  VALIDATION_FAILED: 'apiValidationFailed',
  BOOKING_NOT_FOUND: 'apiBookingNotFound',
  BOOKING_FORBIDDEN: 'apiBookingForbidden',
  SEAT_HOLD_NOT_ACTIVE: 'apiSeatHoldInactive',
  PAYMENT_REVIEW: 'apiPaymentReview',
  VOUCHER_NOT_APPLICABLE: 'voucherInvalid',
  VOUCHER_DISCOUNT_INVALID: 'voucherInvalid',
  VOUCHER_ZERO_TOTAL_UNSUPPORTED: 'voucherInvalid',
  VOUCHER_USAGE_LIMIT_REACHED: 'voucherQuotaLost',
  VOUCHER_PER_USER_LIMIT_REACHED: 'voucherQuotaLost',
}

type ApiErrorBody = { code?: string; message?: string }

export function localizeApiError(error: unknown, fallbackKey = 'apiGenericError', allowServerMessage = true): string {
  if (!isAxiosError<ApiErrorBody>(error)) return i18n.t('apiConnectionError')
  const code = error.response?.data?.code
  if (code && codeKeys[code]) return i18n.t(codeKeys[code])
  if (allowServerMessage && i18n.language === 'vi' && error.response?.data?.message) return error.response.data.message
  return i18n.t(fallbackKey)
}
