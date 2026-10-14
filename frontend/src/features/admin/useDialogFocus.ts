import { useEffect, useLayoutEffect, useRef, type RefObject } from 'react'

export function useDialogFocus(container: RefObject<HTMLElement | null>, onClose: () => void) {
  const close = useRef(onClose)
  useLayoutEffect(() => { close.current = onClose }, [onClose])
  useEffect(() => {
    const previous = document.activeElement instanceof HTMLElement ? document.activeElement : null
    const overflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const elements = () => [...(container.current?.querySelectorAll<HTMLElement>(
      'a[href],button:not(:disabled),input:not(:disabled):not([type="hidden"]),select:not(:disabled),textarea:not(:disabled),summary,[tabindex]:not([tabindex="-1"])',
    ) ?? [])].filter(element => {
      if (element.closest('[hidden],[inert]')) return false
      for (let current: HTMLElement | null = element; current; current = current.parentElement) {
        const style = getComputedStyle(current)
        if (style.display === 'none' || style.visibility === 'hidden') return false
      }
      return true
    })
    const first = () => elements()[0] ?? container.current
    first()?.focus()
    const keyboard = (event: KeyboardEvent) => {
      if (event.key === 'Escape') { event.preventDefault(); close.current(); return }
      if (event.key !== 'Tab') return
      const items = elements(), last = items.at(-1)
      if (!items.length || !container.current?.contains(document.activeElement)) {
        event.preventDefault(); first()?.focus()
      } else if (event.shiftKey && document.activeElement === items[0]) {
        event.preventDefault(); last?.focus()
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault(); first()?.focus()
      }
    }
    const focus = (event: FocusEvent) => {
      if (event.target instanceof Node && !container.current?.contains(event.target)) first()?.focus()
    }
    document.addEventListener('keydown', keyboard)
    document.addEventListener('focusin', focus)
    return () => {
      document.removeEventListener('keydown', keyboard)
      document.removeEventListener('focusin', focus)
      document.body.style.overflow = overflow
      if (previous?.isConnected) previous.focus()
    }
  }, [container])
}
