import { apiRequest } from './client'
import type {
  PriceValuationResponse,
  RiskValuationResponse,
  Valuation,
  ValuationInputs,
  YtmValuationResponse,
} from '../types/api'

export type BatchValuationResponse = {
  requestedCount: number
  successfulCount: number
  rejectedCount: number
  valuations: PriceValuationResponse[]
  rejected: { index: number; bondId: string; detail: string }[]
}

export type PriceRequest = {
  valuation: ValuationInputs
  annualYieldDecimal: string
}

export type YtmRequest = {
  valuation: ValuationInputs
  observedMarketPrice: string
  marketPriceType: 'CLEAN' | 'DIRTY'
  quoteUnit: 'PRICE_PER_100' | 'CURRENCY_AMOUNT'
  lowerYieldBound: string
  upperYieldBound: string
  priceTolerance: string
  maxIterations: number
}

export type RiskRequest = {
  valuation: ValuationInputs
  annualYieldDecimal: string
  yieldChange?: string
  derivativeStep?: string
}

export const valuationsApi = {
  price: (request: PriceRequest) => apiRequest<PriceValuationResponse>(
    '/valuations/price',
    { method: 'POST', body: JSON.stringify(request) },
  ),
  ytm: (request: YtmRequest) => apiRequest<YtmValuationResponse>(
    '/valuations/ytm',
    { method: 'POST', body: JSON.stringify(request) },
  ),
  risk: (request: RiskRequest) => apiRequest<RiskValuationResponse>(
    '/valuations/risk',
    { method: 'POST', body: JSON.stringify(request) },
  ),
  batch: (valuations: PriceRequest[]) => apiRequest<BatchValuationResponse>(
    '/valuations/batch',
    { method: 'POST', body: JSON.stringify({ valuations }) },
  ),
  history: (filters: { bondId?: string; fromDate?: string; toDate?: string } = {}) => {
    const query = new URLSearchParams()
    if (filters.bondId) query.set('bondId', filters.bondId)
    if (filters.fromDate) query.set('fromDate', filters.fromDate)
    if (filters.toDate) query.set('toDate', filters.toDate)
    const queryString = query.toString()
    const suffix = queryString ? `?${queryString}` : ''
    return apiRequest<Valuation[]>(`/valuations/history${suffix}`)
  },
}
