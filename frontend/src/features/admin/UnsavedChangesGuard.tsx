import { useEffect, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ConfirmDialog } from './AdminUi'

export function UnsavedChangesGuard({ dirty }: { dirty: boolean }) {
  const navigate = useNavigate(), [destination, setDestination] = useState<string | null>(null)
  useEffect(() => {
    if (!dirty) return
    const unload = (event: BeforeUnloadEvent) => { event.preventDefault(); event.returnValue = '' }
    const click = (event: MouseEvent) => {
      if (event.defaultPrevented || event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return
      const anchor = event.target instanceof Element ? event.target.closest('a[href]') : null
      if (!(anchor instanceof HTMLAnchorElement) || anchor.target === '_blank' || anchor.hasAttribute('download')) return
      const next = new URL(anchor.href)
      if (next.origin !== location.origin || next.href === location.href) return
      event.preventDefault(); event.stopPropagation()
      setDestination(next.pathname + next.search + next.hash)
    }
    window.addEventListener('beforeunload', unload)
    document.addEventListener('click', click, true)
    return () => { window.removeEventListener('beforeunload', unload); document.removeEventListener('click', click, true) }
  }, [dirty])
  return destination && <ConfirmDialog title="Bỏ thay đổi chưa lưu?" busy={false} onCancel={() => setDestination(null)} onConfirm={() => { const next = destination; setDestination(null); navigate(next) }}><p>Bản nháp sẽ bị bỏ khi chuyển màn hình. Chọn Quay lại để tiếp tục chỉnh sửa và lưu.</p></ConfirmDialog>
}
