import { apiClient } from '../../shared/api/apiClient'
import type { AdminResult, Auditorium, CinemaAdmin, Seat } from './adminApi'

export type ManagerCommand = { fullName: string; email: string; password: string }
export type Branch = {
  cinema: Omit<CinemaAdmin, 'auditoriumCount'>; auditoriums: Auditorium[]; seatCount: number
  activeStaff: number; inactiveStaff: number
  manager: { userId: string; fullName: string; email: string; status: string } | null
}
export type BranchStaff = {
  id: string; cinemaId: string; employeeCode: string; fullName: string
  position: 'BOX_OFFICE' | 'TICKET_ATTENDANT' | 'PROJECTIONIST' | 'CUSTOMER_SERVICE'
  status: 'ACTIVE' | 'INACTIVE'; joinedOn: string; version: number
}
export type StaffCommand = Omit<BranchStaff, 'id' | 'cinemaId'>
export type RoomLayout = { room: Auditorium; seats: Seat[]; mutable: boolean }
export async function getBranch(id: string, signal?: AbortSignal) {
  return (await apiClient.get<Branch>(`/api/admin/cinemas/${id}/branch`, { signal })).data
}
export async function saveCinema(id: string, command: Branch['cinema']) {
  return (await apiClient.put<Branch['cinema']>(`/api/admin/cinemas/${id}`, command)).data
}
export async function provisionManager(id: string, command: ManagerCommand) {
  return (await apiClient.post(`/api/admin/cinemas/${id}/manager`, command)).data
}
export async function findStaff(id: string, params: Record<string, string>, signal?: AbortSignal) {
  return (await apiClient.get<AdminResult<BranchStaff>>(`/api/admin/cinemas/${id}/staff`, { params, signal })).data
}
export async function saveStaff(cinemaId: string, id: string | undefined, command: StaffCommand) {
  const url = `/api/admin/cinemas/${cinemaId}/staff`
  return (id ? await apiClient.put<BranchStaff>(`${url}/${id}`, command) : await apiClient.post<BranchStaff>(url, command)).data
}
export async function getRoomLayout(id: string, signal?: AbortSignal) {
  return (await apiClient.get<RoomLayout>(`/api/admin/auditoriums/${id}/layout`, { signal })).data
}
export async function updateRoom(room: Auditorium) {
  return (await apiClient.put<Auditorium>(`/api/admin/auditoriums/${room.id}`, room)).data
}
