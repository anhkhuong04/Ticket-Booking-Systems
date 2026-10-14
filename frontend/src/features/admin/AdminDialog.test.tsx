import { afterEach, expect, it, vi } from 'vitest'
import { cleanup, fireEvent, render, screen } from '@testing-library/react'
import { AdminDialog } from './AdminDialog'
afterEach(cleanup)
it('keeps focus during parent rerenders and restores the trigger after Escape', () => {
  const trigger = document.createElement('button'); document.body.append(trigger); trigger.focus()
  const close = vi.fn()
  const view = render(<AdminDialog title="Edit" onClose={() => close()}><label>Name<input /></label><button>Save</button></AdminDialog>)
  const input = screen.getByRole('textbox'); input.focus()
  view.rerender(<AdminDialog title="Edit" onClose={() => close()}><label>Name<input /></label><button>Save</button></AdminDialog>)
  expect(input).toHaveFocus()
  expect(document.body.style.overflow).toBe('hidden')
  fireEvent.keyDown(input, { key: 'Escape' }); expect(close).toHaveBeenCalledOnce()
  view.unmount(); expect(trigger).toHaveFocus(); expect(document.body.style.overflow).not.toBe('hidden'); trigger.remove()
})
it('wraps keyboard focus at both dialog boundaries', () => {
  render(<AdminDialog title="Confirm" onClose={vi.fn()}><button>Last</button></AdminDialog>)
  const buttons = screen.getByRole('dialog').querySelectorAll('button'), first = buttons[0], last = buttons[buttons.length - 1]
  if (!first || !last) throw new Error('Missing dialog controls')
  last.focus(); fireEvent.keyDown(last, { key: 'Tab' }); expect(first).toHaveFocus()
  fireEvent.keyDown(first, { key: 'Tab', shiftKey: true }); expect(last).toHaveFocus()
})
