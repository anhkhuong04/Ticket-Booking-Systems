import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import i18n from '../../i18n'
import { CsvDownloadError, saveCsv, type CsvFile } from '../../shared/api/csvDownload'
import { voucherButton } from './voucherUi'

i18n.addResourceBundle('en', 'translation', { csvExport: 'Export CSV', csvHint: 'All applied filters, up to 10,000 rows.', csvBusy: 'Preparing CSV…', csvCancel: 'Cancel export', csvRetry: 'Retry CSV export', csvReady: 'CSV prepared for download.', csvCancelled: 'Export cancelled.', csvLimit: 'More than 10,000 rows. Narrow the filters.', csvRate: 'Too many exports. Please wait before retrying.', csvTimeout: 'Export timed out. Narrow the filters or retry.', csvDenied: 'You no longer have access to this export.', csvFailed: 'Unable to export CSV. Please retry.' }, true, true)
i18n.addResourceBundle('vi', 'translation', { csvExport: 'Xuất CSV', csvHint: 'Toàn bộ bộ lọc đã áp dụng, tối đa 10.000 dòng.', csvBusy: 'Đang tạo CSV…', csvCancel: 'Hủy xuất', csvRetry: 'Thử xuất CSV lại', csvReady: 'CSV sẵn sàng tải.', csvCancelled: 'Đã hủy xuất.', csvLimit: 'Hơn 10.000 dòng. Hãy thu hẹp bộ lọc.', csvRate: 'Xuất quá nhiều lần. Vui lòng chờ rồi thử lại.', csvTimeout: 'Xuất quá thời gian. Hãy thu hẹp bộ lọc hoặc thử lại.', csvDenied: 'Bạn không còn quyền xuất dữ liệu này.', csvFailed: 'Không thể xuất CSV. Vui lòng thử lại.' }, true, true)

export function CsvExportButton({ load, disabled }: { load: (signal: AbortSignal) => Promise<CsvFile>; disabled: boolean }) {
  const { t } = useTranslation()
  const [state, setState] = useState('idle'), current = useRef<AbortController | null>(null)
  useEffect(() => () => { current.current?.abort(); current.current = null }, [])
  const start = async () => {
    if (current.current) return
    const controller = new AbortController(); current.current = controller; setState('busy')
    try {
      const file = await load(controller.signal)
      if (current.current !== controller || controller.signal.aborted) return
      saveCsv(file); setState('ready')
    } catch (failure) {
      if (current.current === controller && !controller.signal.aborted) setState(failure instanceof CsvDownloadError ? failure.reason : 'failed')
    } finally { if (current.current === controller) current.current = null }
  }
  const cancel = () => { current.current?.abort(); current.current = null; setState('cancelled') }
  const errors: Record<string, string> = { limit: 'csvLimit', rate: 'csvRate', timeout: 'csvTimeout', denied: 'csvDenied', failed: 'csvFailed' }
  return <div className="mt-3 space-y-2">
    <div className="flex flex-wrap items-center gap-3"><button type="button" className={voucherButton} disabled={disabled || state === 'busy'} onClick={() => void start()}>{t(errors[state] ? 'csvRetry' : 'csvExport')}</button>{state === 'busy' && <button type="button" className={voucherButton} onClick={cancel}>{t('csvCancel')}</button>}<p className="text-xs text-text-secondary">{t('csvHint')}</p></div>
    {state === 'busy' && <p role="status">{t('csvBusy')}</p>}
    {errors[state] && <p role="alert">{t(errors[state])}</p>}
    {(state === 'ready' || state === 'cancelled') && <p role="status">{t(state === 'ready' ? 'csvReady' : 'csvCancelled')}</p>}
  </div>
}
