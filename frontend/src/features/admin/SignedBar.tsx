/** Both signs share a visible zero baseline; text values remain in the chart. */
export function SignedBar({ value, scale }: { value: number; scale: number }) {
  return <div aria-hidden="true" className="relative h-4 rounded bg-slate-100"><span className="absolute inset-y-0 left-1/2 border-l border-slate-500" /><span className={`absolute inset-y-0 rounded ${value < 0 ? 'bg-amber-600' : 'bg-primary'}`} style={{ width: `${Math.min(50, Math.abs(value) / Math.max(1, scale) * 50)}%`, ...(value < 0 ? { right: '50%' } : { left: '50%' }) }} /></div>
}
