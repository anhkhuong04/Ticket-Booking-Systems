import { ChevronDown } from 'lucide-react'
import { useId, useLayoutEffect, useRef, useState } from 'react'

type Choice = { value: string; label: string }

export function BookingPicker({ step, label, placeholder, choices, value, onChange }: {
  step: number; label: string; placeholder?: string; choices: Choice[]; value: string; onChange: (value: string) => void
}) {
  const [open, setOpen] = useState(false)
  const trigger = useRef<HTMLButtonElement>(null)
  const list = useRef<HTMLUListElement>(null)
  const id = useId()
  const selected = choices.find((choice) => choice.value === value)?.label
  const options = selected ? [{ value: '', label }, ...choices] : choices

  useLayoutEffect(() => {
    if (open) (list.current?.querySelector<HTMLButtonElement>('[aria-selected="true"]')
      ?? list.current?.querySelector<HTMLButtonElement>('button'))?.focus()
  }, [open])

  function close() {
    trigger.current?.focus()
    setOpen(false)
  }

  return <div className="catalog-quick-field" onBlur={(event) => {
    if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false)
  }} onKeyDown={(event) => {
    if (event.key === 'Escape' && open) { event.preventDefault(); close(); return }
    if (!['ArrowDown', 'ArrowUp', 'Home', 'End'].includes(event.key) || !choices.length) return
    event.preventDefault()
    if (!open) { setOpen(true); return }
    const options = Array.from(list.current?.querySelectorAll<HTMLButtonElement>('[role="option"]') ?? [])
    const focused = options.findIndex((item) => item === document.activeElement)
    const next = event.key === 'Home' ? 0 : event.key === 'End' ? options.length - 1
      : Math.min(options.length - 1, Math.max(0, focused + (event.key === 'ArrowDown' ? 1 : -1)))
    options[next]?.focus()
  }}>
    <span className="catalog-quick-step" aria-hidden="true">{step}</span>
    <button ref={trigger} type="button" className="control catalog-quick-picker" disabled={!choices.length}
      aria-label={selected ? `${label}: ${selected}` : label} aria-haspopup="listbox" aria-controls={open ? id : undefined}
      aria-expanded={open} onClick={() => setOpen(!open)}>
      <span>{selected ?? placeholder ?? label}</span><ChevronDown size={16} aria-hidden="true" />
    </button>
    {open && <ul id={id} ref={list} role="listbox" aria-label={label} className="catalog-quick-options">
      {options.map((choice) => <li key={choice.value} role="presentation">
        <button type="button" tabIndex={-1} role="option" aria-selected={choice.value === value} title={choice.label}
          onClick={() => { close(); if (choice.value !== value) onChange(choice.value) }}>{choice.label}</button>
      </li>)}
    </ul>}
  </div>
}
