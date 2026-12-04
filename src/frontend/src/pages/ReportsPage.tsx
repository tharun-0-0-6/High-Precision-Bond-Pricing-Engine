import { useCallback, useEffect, useState } from 'react'
import { bondsApi } from '../api/bonds'
import { errorMessage } from '../api/client'
import { exportCashFlowsCsv, exportValuationCsv } from '../api/reports'
import { valuationsApi } from '../api/valuations'
import PageHeader from '../components/PageHeader'
import StateMessage from '../components/StateMessage'
import type { Bond, Valuation } from '../types/api'
import { formatCurrency, formatDate, formatYield, todayIsoDate } from '../utils/format'
import { portfoliosApi } from '../api/portfolios'
import { exportPortfolioCsv, exportElasticityObservationsCsv, exportElasticityResultsCsv } from '../api/reports'
import type { Portfolio } from '../types/api'

function ReportsPage() {
  const [bonds, setBonds] = useState<Bond[]>([])
  const [valuations, setValuations] = useState<Valuation[] | null>(null)
  const [selectedBondId, setSelectedBondId] = useState('')
  const [portfolios, setPortfolios] = useState<Portfolio[]>([])
  const [selectedPortfolioId, setSelectedPortfolioId] = useState('')
  const [asOfDate, setAsOfDate] = useState(todayIsoDate())
  const [loading, setLoading] = useState(true)
  const [downloading, setDownloading] = useState<string | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  const load = useCallback(async (bondId?: string) => {
    setLoading(true)
    setError(null)
    const [bondResult, valuationResult, portfolioResult] = await Promise.allSettled([
      bondsApi.list(),
      valuationsApi.history(bondId ? { bondId } : {}),
      portfoliosApi.list(),
    ])
    const errors: string[] = []
    if (bondResult.status === 'fulfilled') {
      setBonds(bondResult.value)
      setSelectedBondId((current) => current || bondResult.value[0]?.bondId || '')
    } else errors.push(`Bond list unavailable: ${errorMessage(bondResult.reason)}`)
    if (valuationResult.status === 'fulfilled') setValuations(valuationResult.value)
    else errors.push(`Valuation history unavailable: ${errorMessage(valuationResult.reason)}`)
    if (portfolioResult.status === 'fulfilled') {
      setPortfolios(portfolioResult.value)
      setSelectedPortfolioId((current) => current || String(portfolioResult.value[0]?.id || ''))
    }
    setError(errors.length ? errors.join(' ') : null)
    setLoading(false)
  }, [])

  useEffect(() => { void load() }, [load])

  async function download(kind: 'valuation' | 'cashflow', identifier: number | string) {
    const key = `${kind}-${identifier}`
    setDownloading(key)
    setError(null)
    setNotice(null)
    try {
      if (kind === 'valuation') await exportValuationCsv(Number(identifier))
      else await exportCashFlowsCsv(String(identifier))
      setNotice(`${kind === 'valuation' ? 'Valuation' : 'Cash-flow'} CSV download started.`)
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setDownloading(null)
    }
  }

  async function changeBond(bondId: string) {
    setSelectedBondId(bondId)
    setNotice(null)
    await load(bondId || undefined)
  }

  async function downloadPortfolio() {
    if (!selectedPortfolioId) return
    setDownloading(`portfolio-${selectedPortfolioId}`)
    try {
      await exportPortfolioCsv(Number(selectedPortfolioId), asOfDate)
      setNotice('Portfolio valuation CSV download started.')
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setDownloading(null)
    }
  }

  async function downloadElasticity(kind: 'observations' | 'results') {
    setDownloading(`elasticity-${kind}`)
    try {
      if (kind === 'observations') await exportElasticityObservationsCsv()
      else await exportElasticityResultsCsv()
      setNotice(`Elasticity ${kind} CSV download started.`)
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setDownloading(null)
    }
  }

  const selectedBond = bonds.find((bond) => bond.bondId === selectedBondId)
  const valuationRecords = valuations ?? []

  return (
    <section className="page-section">
      <PageHeader eyebrow="Data exports" title="Reports"
        description="Download CSV reports generated from persisted valuation and cash-flow records." />
      {error && <StateMessage kind="error">{error}</StateMessage>}
      {notice && <StateMessage kind="success">{notice}</StateMessage>}
      {loading && <StateMessage kind="loading">Loading saved valuation history…</StateMessage>}

      <section className="panel report-export-panel">
        <div className="panel-heading">
          <div><p className="eyebrow">Cash-flow export</p><h2>Bond cash-flow schedule</h2></div>
          <button type="button" className="button button-secondary" disabled={!selectedBond || downloading !== null}
            onClick={() => selectedBond && void download('cashflow', selectedBond.bondId)}>
            {downloading === `cashflow-${selectedBondId}` ? 'Preparing…' : 'Download cash flows CSV'}
          </button>
        </div>
        <label className="field report-bond-select">
          <span>Select bond</span>
          <select value={selectedBondId} onChange={(event) => void changeBond(event.target.value)}>
            <option value="">All bonds</option>
            {bonds.map((bond) => <option key={bond.bondId} value={bond.bondId}>
              {bond.bondId} · {bond.issuer}
            </option>)}
          </select>
        </label>
      </section>

      <section className="panel report-export-panel">
        <div className="panel-heading"><div><p className="eyebrow">Portfolio summary</p><h2>Portfolio valuation CSV</h2></div></div>
        <div className="form-grid">
          <label className="field"><span>Portfolio</span>
            <select value={selectedPortfolioId} onChange={(event) => setSelectedPortfolioId(event.target.value)}>
              <option value="">Select portfolio</option>
              {portfolios.map((portfolio) => <option key={portfolio.id} value={portfolio.id}>{portfolio.name}</option>)}
            </select>
          </label>
          <label className="field"><span>As of date</span>
            <input type="date" value={asOfDate} onChange={(event) => setAsOfDate(event.target.value)} />
          </label>
        </div>
        <button type="button" className="button button-secondary" disabled={!selectedPortfolioId || downloading !== null}
          onClick={() => void downloadPortfolio()}>Download portfolio CSV</button>
      </section>

      <section className="panel report-export-panel">
        <div className="panel-heading"><div><p className="eyebrow">Elasticity exports</p><h2>Observations and calculated results</h2></div></div>
        <button type="button" className="button button-secondary" disabled={downloading !== null}
          onClick={() => void downloadElasticity('observations')}>Download observations CSV</button>
        <button type="button" className="button button-secondary" disabled={downloading !== null}
          onClick={() => void downloadElasticity('results')}>Download results CSV</button>
      </section>

      <section className="panel">
        <div className="panel-heading">
          <div><p className="eyebrow">Saved calculations</p><h2>Valuation history</h2></div>
          <span className="panel-unit">{loading ? '…' : valuations === null ? 'Unavailable' : `${valuations.length} record${valuations.length === 1 ? '' : 's'}`}</span>
        </div>
        {!loading && valuations === null
        ? <StateMessage kind="error">Valuation history is unavailable because the API request failed.</StateMessage>
        : !loading && valuationRecords.length === 0
        ? <StateMessage kind="empty">No saved valuations match this selection.</StateMessage>
          : <div className="table-scroll">
            <table className="data-table">
              <thead><tr><th>Valuation</th><th>Bond / terms</th><th>Date</th><th>Yield</th><th>Dirty price</th><th>Export</th></tr></thead>
              <tbody>{valuationRecords.map((valuation) => (
                <tr key={valuation.valuationId}>
                  <td>#{valuation.valuationId}</td>
                  <td><strong>{valuation.bondId}</strong><small>Terms v{valuation.termsVersion}</small></td>
                  <td>{formatDate(valuation.valuationDate)}</td>
                  <td>{formatYield(valuation.annualYieldDecimal)}</td>
                  <td>{formatCurrency(valuation.dirtyPricePer100, valuation.currency)} / 100</td>
                  <td><button type="button" className="text-button" disabled={downloading !== null}
                    onClick={() => void download('valuation', valuation.valuationId)}>
                    {downloading === `valuation-${valuation.valuationId}` ? 'Preparing…' : 'Download CSV'}
                  </button></td>
                </tr>
              ))}</tbody>
            </table>
          </div>}
      </section>
    </section>
  )
}

export default ReportsPage
