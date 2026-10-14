import { useEffect, useState } from 'react'
import { adminError } from './adminErrors'

/** A changed key never renders rows from the previous scope. */
export function useAdminQuery<T>(key: string, load: (signal: AbortSignal) => Promise<T>) {
  const [revision, setRevision] = useState(0)
  const requestKey = `${key}:${revision}`
  const [result, setResult] = useState<{ key: string; data?: T; error?: string }>({ key: '' })
  useEffect(() => {
    let active = true
    const abort = new AbortController()
    void load(abort.signal).then(data => {
      if (active) setResult({ key: requestKey, data })
    }, error => {
      if (active) setResult({ key: requestKey, error: adminError(error) })
    })
    return () => { active = false; abort.abort() }
  }, [requestKey, load])
  return {
    data: result.key === requestKey ? result.data : undefined,
    error: result.key === requestKey ? result.error : undefined,
    loading: result.key !== requestKey,
    reload: () => setRevision(value => value + 1),
  }
}
