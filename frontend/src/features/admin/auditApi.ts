import { requestCsv } from '../../shared/api/csvDownload'
import { apiClient } from '../../shared/api/apiClient'
export type AuditLog = { id: string; actorId: string | null; action: string; entityType: string; entityId: string | null; scopeType: 'GLOBAL' | 'CINEMA' | 'UNKNOWN'; cinemaId: string | null; requestId: string | null; createdAt: string; metadata: Record<string, string> }
export type AuditSearch = { from: string; to: string; cinemaId?: string; action?: string; actorId?: string; entityType?: string; entityId?: string; requestId?: string; page: number; size: number }
export type AuditPage = { content: AuditLog[]; page: number; size: number; totalElements: number; totalPages: number }
export async function searchAuditLogs(params: AuditSearch) { return (await apiClient.get<AuditPage>('/api/admin/audit-logs', { params })).data }
export async function findAuditLog(id: string) { return (await apiClient.get<AuditLog>(`/api/admin/audit-logs/${encodeURIComponent(id)}`)).data }

export async function exportAuditCsv(params: Omit<AuditSearch, 'page' | 'size'>, signal: AbortSignal) {
  return requestCsv('/api/admin/audit-logs/export', params, signal, 'audit-logs.csv')
}
