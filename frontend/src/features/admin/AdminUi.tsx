import type { ReactNode } from 'react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AdminDialog } from './AdminDialog'

export function AdminPage({ title, description, action, children }: { title: string; description?: string; action?: ReactNode; children: ReactNode }) {
  return <main className="admin-page space-y-5"><header className="admin-page-header"><div><h1 className="admin-page-title">{title}</h1>{description && <p className="mt-2 max-w-3xl text-sm text-text-secondary">{description}</p>}</div>{action}</header>{children}</main>
}

export function AdminFilters({ children }: { children: ReactNode }) {
  const [open, setOpen] = useState(false)
  const { i18n } = useTranslation()
  const title = i18n.language === 'en' ? 'Filters' : 'Bộ lọc'
  return <><div className="hidden md:block">{children}</div><button type="button" className="secondary-button md:hidden" onClick={() => setOpen(true)}>{title}</button>{open && <AdminDialog title={title} placement="drawer" onClose={() => setOpen(false)}>{children}<button className="primary-button mt-5 w-full" onClick={() => setOpen(false)}>{i18n.language === 'en' ? 'Show results' : 'Xem kết quả'}</button></AdminDialog>}</>
}

const statuses: Record<string, [string, string, string]> = {
  ACTIVE: ['Hoạt động', 'Active', 'success'], PAID: ['Đã thanh toán', 'Paid', 'success'], SUCCESS: ['Thành công', 'Successful', 'success'],
  REFUNDED: ['Đã hoàn tiền', 'Refunded', 'success'], SCHEDULED: ['Đã lên lịch', 'Scheduled', 'info'], NOW_SHOWING: ['Đang chiếu', 'Now showing', 'success'],
  COMING_SOON: ['Sắp chiếu', 'Coming soon', 'info'], PENDING_PAYMENT: ['Chờ thanh toán', 'Awaiting payment', 'warning'], INITIATED: ['Đang xác minh', 'Verifying', 'warning'],
  PAYMENT_REVIEW: ['Cần đối soát', 'Needs review', 'warning'], REFUND_PENDING: ['Đang hoàn tiền', 'Refund in progress', 'warning'], REQUESTED: ['Chờ xử lý', 'Requested', 'warning'],
  REFUND_FAILED: ['Hoàn tiền lỗi', 'Refund failed', 'danger'], FAILED: ['Thất bại', 'Failed', 'danger'], LOCKED: ['Đã khóa', 'Locked', 'danger'],
  INACTIVE: ['Ngừng hoạt động', 'Inactive', 'neutral'], CANCELLED: ['Đã hủy', 'Cancelled', 'neutral'], EXPIRED: ['Hết hạn', 'Expired', 'neutral'], ARCHIVED: ['Đã lưu trữ', 'Archived', 'neutral'],
}
export function StatusBadge({ value }: { value: string }) {
  const { i18n } = useTranslation(), status = statuses[value]
  return <span className={`status-badge status-${status?.[2] ?? 'neutral'}`}>{status ? status[i18n.language === 'en' ? 1 : 0] : value}</span>
}

export function Notice({ error, retry }: { error?: string | null; retry?: () => void }) {
  return error ? <div role="alert" className="mt-4 rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-800"><p>{error}</p>{retry && <button type="button" onClick={retry} className="secondary-button mt-3">Thử lại</button>}</div> : null
}

export function LoadingRows({ label = 'Đang tải dữ liệu…' }: { label?: string }) {
  return <div role="status" className="space-y-3 py-6"><p className="text-sm text-text-secondary">{label}</p><div aria-hidden="true" className="space-y-3 animate-pulse">{[0, 1, 2].map(row => <div key={row} className="h-12 rounded-lg bg-slate-100" />)}</div></div>
}

export function Pagination({ page, size, totalElements, totalPages, busy, onPage }: { page: number; size: number; totalElements: number; totalPages: number; busy?: boolean; onPage: (page: number) => void }) {
  return <nav aria-label="Phân trang" className="flex flex-wrap items-center justify-between gap-3 border-t border-border px-4 py-4 text-sm"><p className="text-text-secondary">{totalElements ? `${page * size + 1}–${Math.min((page + 1) * size, totalElements)} / ${totalElements}` : '0 kết quả'} · Trang {page + 1}/{Math.max(1, totalPages)}</p><div className="flex gap-2"><button className="secondary-button" disabled={busy || page <= 0} onClick={() => onPage(page - 1)}>Trước</button><button className="secondary-button" disabled={busy || page + 1 >= totalPages} onClick={() => onPage(page + 1)}>Sau</button></div></nav>
}

export function ConfirmDialog({ title, children, busy, error, onCancel, onConfirm, confirmLabel = 'Xác nhận', danger = true }: { title: string; children: ReactNode; busy: boolean; error?: string | null; onCancel: () => void; onConfirm: () => void; confirmLabel?: string; danger?: boolean }) {
  return <AdminDialog title={title} onClose={() => { if (!busy) onCancel() }}><div className="text-sm leading-6 text-text-secondary">{children}</div><Notice error={error} /><div className="mt-6 flex flex-wrap justify-end gap-3"><button type="button" className="secondary-button" disabled={busy} onClick={onCancel}>Quay lại</button><button type="button" className={danger ? 'danger-button' : 'primary-button'} disabled={busy} onClick={onConfirm}>{busy ? 'Đang xử lý…' : confirmLabel}</button></div></AdminDialog>
}
