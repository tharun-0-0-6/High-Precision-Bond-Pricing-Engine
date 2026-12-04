import { apiRequest } from './client'
import type { Portfolio, PortfolioValuation } from '../types/api'

export type PortfolioRequest = {
  name: string
  baseCurrency: string
  description: string
  holdings: { bondId: string; faceValueHeld: string }[]
}

export const portfoliosApi = {
  list: () => apiRequest<Portfolio[]>('/portfolios'),
  create: (request: PortfolioRequest) => apiRequest<Portfolio>('/portfolios', {
    method: 'POST',
    body: JSON.stringify(request),
  }),
  addHolding: (id: number, request: { bondId: string; faceValueHeld: string }) =>
    apiRequest<Portfolio>(`/portfolios/${id}/holdings`, {
      method: 'POST',
      body: JSON.stringify(request),
    }),
  updateHolding: (id: number, bondId: string, request: { bondId: string; faceValueHeld: string }) =>
    apiRequest<Portfolio>(`/portfolios/${id}/holdings/${encodeURIComponent(bondId)}`, {
      method: 'PUT',
      body: JSON.stringify(request),
    }),
  removeHolding: (id: number, bondId: string) =>
    apiRequest<Portfolio>(`/portfolios/${id}/holdings/${encodeURIComponent(bondId)}`, {
      method: 'DELETE',
    }),
  valuation: (id: number, asOfDate: string) => apiRequest<PortfolioValuation>(
    `/portfolios/${id}/valuation?asOfDate=${encodeURIComponent(asOfDate)}`,
  ),
}
