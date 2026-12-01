import { isAxiosError } from 'axios'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { localizeApiError } from '../../shared/i18n/apiError'
import { confirmSandboxPayment, getSandboxPayment, type Payment } from './paymentApi'

const copy = {
  vi: {
    title: 'Thanh toán sandbox', hint: 'Giao dịch mô phỏng, không thu tiền thật.',
    loading: 'Đang tải giao dịch…', booking: 'Mã đặt vé', amount: 'Số tiền mô phỏng',
    deadline: 'Hạn xác nhận', confirm: 'Xác nhận thanh toán mô phỏng', sending: 'Đang gửi xác nhận…',
    missing: 'Thiếu mã giao dịch.', unavailable: 'Giao dịch sandbox không khả dụng.',
    check: 'Kiểm tra kết quả', retry: 'Tải lại giao dịch', home: 'Về trang chủ',
    closed: 'Giao dịch đã kết thúc hoặc hết hạn xác nhận.',
    uncertain: 'Hãy kiểm tra kết quả để xem trạng thái mới nhất.',
  },
  en: {
    title: 'Sandbox payment', hint: 'This simulation does not charge real money.',
    loading: 'Loading transaction…', booking: 'Booking code', amount: 'Simulated amount',
    deadline: 'Confirmation deadline', confirm: 'Confirm simulated payment', sending: 'Sending confirmation…',
    missing: 'Payment ID is missing.', unavailable: 'This sandbox transaction is unavailable.',
    check: 'Check payment status', retry: 'Reload transaction', home: 'Back to home',
    closed: 'This transaction has closed or its confirmation deadline has passed.',
    uncertain: 'Check the payment status for the latest result.',
  },
}

type LoadState =
  | { kind: 'loading' }
  | { kind: 'loaded'; payment: Payment }
  | { kind: 'error'; unavailable: boolean; message: string }

export function SandboxPaymentPage() {
  const [params] = useSearchParams()
  const id = params.get('paymentId') ?? ''
  return <SandboxPayment key={id} paymentId={id} />
}

function SandboxPayment({ paymentId }: { paymentId: string }) {
  const { i18n } = useTranslation()
  const navigate = useNavigate()
  const english = i18n.language === 'en'
  const c = copy[english ? 'en' : 'vi']
  const locale = english ? 'en-US' : 'vi-VN'
  const resultUrl = `/payments/${encodeURIComponent(paymentId)}/result`
  const [state, setState] = useState<LoadState>({ kind: 'loading' })
  const [attempt, setAttempt] = useState(0)
  const [expired, setExpired] = useState(false)
  const [sending, setSending] = useState(false)
  const [submitError, setSubmitError] = useState<string | null>(null)
  const activeRequest = useRef<AbortController | null>(null)

  useEffect(() => {
    if (!paymentId) return
    const controller = new AbortController()
    activeRequest.current = controller
    let deadlineTimer: number | undefined
    void getSandboxPayment(paymentId, controller.signal).then((payment) => {
      if (controller.signal.aborted) return
      const remainingMs = Date.parse(payment.expiresAt) - Date.parse(payment.serverNow)
      setState({ kind: 'loaded', payment })
      setExpired(remainingMs <= 0)
      if (remainingMs > 0) deadlineTimer = window.setTimeout(() => setExpired(true), remainingMs)
    }, (error: unknown) => {
      if (controller.signal.aborted) return
      setState({ kind: 'error', unavailable: isAxiosError(error) && error.response?.status === 404, message: localizeApiError(error) })
    })
    return () => {
      controller.abort()
      window.clearTimeout(deadlineTimer)
    }
  }, [paymentId, attempt])

  const payment = state.kind === 'loaded' && state.payment.provider === 'sandbox' ? state.payment : null
  const payable = payment?.status === 'INITIATED' && payment.bookingStatus === 'PENDING_PAYMENT' && !expired

  async function confirm() {
    if (!payable || sending) return
    const signal = activeRequest.current?.signal
    setSending(true)
    setSubmitError(null)
    try {
      await confirmSandboxPayment(paymentId)
      if (!signal?.aborted) navigate(resultUrl, { replace: true })
    } catch (error) {
      if (signal?.aborted) return
      setSubmitError(localizeApiError(error))
      setSending(false)
    }
  }

  return <main className="grid min-h-screen place-items-center bg-background px-4 py-8">
    <section className="w-full max-w-md rounded-xl border border-border bg-surface p-5 sm:p-8">
      <h1 className="text-2xl font-bold">{c.title}</h1>
      <p className="mt-2 text-sm text-text-secondary">{c.hint}</p>
      {!paymentId && <p role="alert" className="mt-5 text-error">{c.missing}</p>}
      {paymentId && state.kind === 'loading' && <p role="status" className="mt-5 text-text-secondary">{c.loading}</p>}
      {state.kind === 'error' && <p role="alert" className="mt-5 text-error">{state.unavailable ? c.unavailable : state.message}</p>}
      {state.kind === 'loaded' && !payment && <p role="alert" className="mt-5 text-error">{c.unavailable}</p>}
      {payment && <>
        <dl className="mt-6 space-y-3 text-sm">
          <div className="flex flex-wrap justify-between gap-2"><dt>{c.booking}</dt><dd className="font-semibold">{payment.bookingCode}</dd></div>
          <div className="flex flex-wrap justify-between gap-2"><dt>{c.deadline}</dt><dd><time dateTime={payment.expiresAt}>{new Intl.DateTimeFormat(locale, { dateStyle: 'short', timeStyle: 'medium', timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date(payment.expiresAt))}</time></dd></div>
          <div className="flex flex-wrap justify-between gap-2 border-t border-border pt-3 font-bold"><dt>{c.amount}</dt><dd>{new Intl.NumberFormat(locale, { style: 'currency', currency: payment.currency, maximumFractionDigits: 0 }).format(payment.amount)}</dd></div>
        </dl>
        {!payable && <p role="status" className="mt-5 text-sm text-text-secondary">{c.closed}</p>}
        {submitError && <p role="alert" className="mt-5 text-sm text-error">{submitError} {c.uncertain}</p>}
        {payable && <button type="button" disabled={sending} onClick={() => void confirm()} className="mt-6 min-h-11 w-full rounded-lg bg-primary px-4 py-2 font-semibold text-white disabled:opacity-60">{sending ? c.sending : c.confirm}</button>}
      </>}
      {state.kind === 'error' && !state.unavailable && <button type="button" className="mt-4 min-h-11 font-semibold text-primary" onClick={() => { setState({ kind: 'loading' }); setAttempt((value) => value + 1) }}>{c.retry}</button>}
      <Link to={paymentId ? resultUrl : '/'} className="mt-3 flex min-h-11 items-center justify-center rounded-lg border border-control-border px-4 text-center font-semibold">
        {paymentId ? c.check : c.home}
      </Link>
    </section>
  </main>
}
