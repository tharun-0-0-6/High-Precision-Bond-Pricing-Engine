import { apiRequest } from './client'
import type { ImportResult, MarketObservation, MarketObservationRequest } from '../types/api'

export const marketApi = {
  list: () => apiRequest<MarketObservation[]>('/market-observations'),
  create: (observation: MarketObservationRequest) => apiRequest<MarketObservation>(
    '/market-observations',
    { method: 'POST', body: JSON.stringify(observation) },
  ),
  importCsv: (file: File) => {
    const form = new FormData()
    form.append('file', file)
    return apiRequest<ImportResult>('/market-observations/import', {
      method: 'POST',
      body: form,
    })
  },
}
