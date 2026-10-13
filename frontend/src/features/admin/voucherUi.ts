export const voucherControl = 'min-h-11 w-full rounded-lg border border-border bg-surface px-3 text-sm text-text-primary focus-visible:outline-2 focus-visible:outline-primary disabled:bg-background disabled:text-text-muted'
export const voucherButton = 'min-h-11 rounded-lg border border-border px-4 text-sm font-semibold text-text-primary hover:bg-primary-soft focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-50'
// Vietnam has a fixed UTC+07:00 offset; do not use the browser's local timezone.
export function vietnamInput(instant: string | null): string {
  if (!instant) return ''
  return new Date(new Date(instant).getTime() + 7 * 60 * 60 * 1000).toISOString().slice(0, 16)
}
export function vietnamInstant(value: string): string | null {
  return value ? new Date(`${value}:00+07:00`).toISOString() : null
}
