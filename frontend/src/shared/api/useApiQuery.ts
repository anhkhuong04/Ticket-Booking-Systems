import { useEffect, useState } from 'react'

type Loaded<T> = { kind: 'loaded'; data: T } | { kind: 'error' }
export type ApiQueryState<T> = Loaded<T> | { kind: 'loading' }

export function useApiQuery<T>(query: (signal: AbortSignal) => Promise<T>) {
  const [attempt, setAttempt] = useState(0)
  const [result, setResult] = useState<{ query: typeof query; attempt: number; state: Loaded<T> }>()

  useEffect(() => {
    const controller = new AbortController()
    void query(controller.signal).then(
      (data) => { if (!controller.signal.aborted) setResult({ query, attempt, state: { kind: 'loaded', data } }) },
      () => { if (!controller.signal.aborted) setResult({ query, attempt, state: { kind: 'error' } }) },
    )
    return () => controller.abort()
  }, [query, attempt])

  const retry = () => setAttempt((value) => value + 1)
  const state: ApiQueryState<T> = result?.query === query && result.attempt === attempt ? result.state : { kind: 'loading' }
  return { state, retry }
}
