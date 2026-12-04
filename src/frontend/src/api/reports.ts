import { downloadCsv, saveDownload } from './client'

export async function exportValuationCsv(id: number): Promise<void> {
  const blob = await downloadCsv(`/reports/valuation/${id}/csv`)
  saveDownload(blob, `valuation-${id}.csv`)
}

export async function exportCashFlowsCsv(bondId: string): Promise<void> {
  const blob = await downloadCsv(`/reports/cashflows/${encodeURIComponent(bondId)}/csv`)
  saveDownload(blob, `cashflows-${bondId}.csv`)
}

export async function exportPortfolioCsv(id: number, asOfDate: string): Promise<void> {
  const blob = await downloadCsv(`/reports/portfolio/${id}/csv?asOfDate=${encodeURIComponent(asOfDate)}`)
  saveDownload(blob, `portfolio-${id}-${asOfDate}.csv`)
}

export async function exportElasticityObservationsCsv(): Promise<void> {
  const blob = await downloadCsv('/reports/elasticity-observations/csv')
  saveDownload(blob, 'elasticity-observations.csv')
}

export async function exportElasticityResultsCsv(mode = 'CONSECUTIVE_OBSERVATIONS', seriesId?: string): Promise<void> {
  const query = new URLSearchParams({ mode })
  if (seriesId) query.set('seriesId', seriesId)
  const blob = await downloadCsv(`/reports/elasticity-results/csv?${query}`)
  saveDownload(blob, 'elasticity-results.csv')
}
