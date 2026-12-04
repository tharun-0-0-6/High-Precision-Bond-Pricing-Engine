import { apiRequest } from './client'
import type {
  ElasticityCalculationMode,
  ElasticityCalculationResponse,
  ElasticityScenarioResponse,
} from '../types/api'

export type ElasticityPairRequest = {
  instrumentIdentifier: string
  initialObservationDate: string
  newObservationDate: string
  initialPrice: string
  newPrice: string
  initialQuantity: string
  newQuantity: string
  currency: string
  quantityUnit: string
  dataSource?: string
}

export const elasticityApi = {
  calculateSeries: (mode: ElasticityCalculationMode, seriesId?: string) =>
    apiRequest<ElasticityCalculationResponse>('/elasticity/calculate', {
      method: 'POST',
      body: JSON.stringify({ mode, ...(seriesId ? { seriesId } : {}) }),
    }),
  calculatePair: (request: ElasticityPairRequest) =>
    apiRequest<ElasticityScenarioResponse>('/elasticity/calculate-pair', {
      method: 'POST',
      body: JSON.stringify(request),
    }),
  simulate: (request: ElasticityPairRequest) =>
    apiRequest<ElasticityScenarioResponse>('/elasticity/simulate', {
      method: 'POST',
      body: JSON.stringify(request),
    }),
}
