import { apiRequest } from './client'
import type { Bond, BondRequest, CashFlow, ImportResult, ScheduleOptions } from '../types/api'

export const bondsApi = {
  list: () => apiRequest<Bond[]>('/bonds'),
  get: (bondId: string) => apiRequest<Bond>(`/bonds/${encodeURIComponent(bondId)}`),
  create: (bond: BondRequest) => apiRequest<Bond>('/bonds', {
    method: 'POST',
    body: JSON.stringify(bond),
  }),
  update: (bondId: string, bond: BondRequest) => apiRequest<Bond>(
    `/bonds/${encodeURIComponent(bondId)}`,
    { method: 'PUT', body: JSON.stringify(bond) },
  ),
  delete: (bondId: string) => apiRequest<void>(
    `/bonds/${encodeURIComponent(bondId)}`,
    { method: 'DELETE' },
  ),
  importCsv: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return apiRequest<ImportResult>('/bonds/import', { method: 'POST', body: form })
  },
  cashFlows: (bondId: string, termsVersion: number, scheduleOptions?: ScheduleOptions | null) => apiRequest<CashFlow[]>(
    `/bonds/${encodeURIComponent(bondId)}/cashflows`,
    { method: 'POST', body: JSON.stringify({ termsVersion, scheduleOptions }) },
  ),
}
