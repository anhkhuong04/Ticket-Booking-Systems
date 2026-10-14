export function AdminIdentifier({ value }: { value: string | null }) {
  return <span className="break-all font-mono text-xs text-text-secondary" title={value ?? undefined}>{!value ? '—' : value.length > 18 ? `${value.slice(0, 8)}…${value.slice(-4)}` : value}</span>
}
