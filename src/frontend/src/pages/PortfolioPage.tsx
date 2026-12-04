import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { bondsApi } from '../api/bonds'
import { errorMessage } from '../api/client'
import { portfoliosApi, type PortfolioRequest } from '../api/portfolios'
import PageHeader from '../components/PageHeader'
import StateMessage from '../components/StateMessage'
import type { Bond, Portfolio, PortfolioValuation } from '../types/api'
import { formatCurrency, formatDate, formatNumber, todayIsoDate } from '../utils/format'
import { exportPortfolioCsv } from '../api/reports'

type HoldingInput = { bondId: string; faceValueHeld: string }

function PortfolioPage() {
  const [bonds, setBonds] = useState<Bond[] | null>(null)
  const [portfolios, setPortfolios] = useState<Portfolio[] | null>(null)
  const [portfolioValues, setPortfolioValues] = useState<Record<number, PortfolioValuation>>({})
  const [name, setName] = useState('')
  const [baseCurrency, setBaseCurrency] = useState('USD')
  const [description, setDescription] = useState('')
  const [holdings, setHoldings] = useState<HoldingInput[]>([{ bondId: '', faceValueHeld: '' }])
  const [asOfDate, setAsOfDate] = useState(todayIsoDate())
  const [valuing, setValuing] = useState<number | null>(null)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)

  const loadData = useCallback(async () => {
    setLoading(true)
    setError(null)
    const [bondResult, portfolioResult] = await Promise.allSettled([bondsApi.list(), portfoliosApi.list()])
    const errors: string[] = []
    if (bondResult.status === 'fulfilled') {
      setBonds(bondResult.value)
      const currencies = Array.from(new Set(bondResult.value.map((bond) => bond.currency)))
      if (currencies.length && !currencies.includes(baseCurrency)) setBaseCurrency(currencies[0])
    } else {
      setBonds(null)
      errors.push(`Bond list unavailable: ${errorMessage(bondResult.reason)}`)
    }
    if (portfolioResult.status === 'fulfilled') setPortfolios(portfolioResult.value)
    else {
      setPortfolios(null)
      errors.push(`Portfolio list unavailable: ${errorMessage(portfolioResult.reason)}`)
    }
    setError(errors.length ? errors.join(' ') : null)
    setLoading(false)
  }, [baseCurrency])

  useEffect(() => { void loadData() }, [loadData])

  const bondRows = bonds ?? []
  const portfolioRows = portfolios ?? []
  const availableBonds = bondRows.filter((bond) => bond.currency === baseCurrency)
  const currencies = Array.from(new Set(bondRows.map((bond) => bond.currency)))

  function updateHolding(index: number, patch: Partial<HoldingInput>) {
    setHoldings((current) => current.map((holding, row) => row === index ? { ...holding, ...patch } : holding))
  }

  function changeCurrency(currency: string) {
    setBaseCurrency(currency)
    setHoldings([{ bondId: '', faceValueHeld: '' }])
  }

  async function createPortfolio(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (holdings.some((holding) => !holding.bondId || !holding.faceValueHeld)) {
      setError('Choose a bond and enter its face value for each holding.')
      return
    }
    if (holdings.some((holding) => !availableBonds.some((bond) => bond.bondId === holding.bondId))) {
      setError('Every holding must use the selected portfolio currency. Foreign-currency conversion is not supported.')
      return
    }
    if (new Set(holdings.map((holding) => holding.bondId)).size !== holdings.length) {
      setError('Each bond can only be added once to this portfolio.')
      return
    }
    const request: PortfolioRequest = {
      name: name.trim(),
      baseCurrency,
      description: description.trim(),
      holdings,
    }
    setSaving(true)
    setError(null)
    setNotice(null)
    try {
      const created = await portfoliosApi.create(request)
      setNotice(`Portfolio “${created.name}” created.`)
      setName('')
      setDescription('')
      setHoldings([{ bondId: '', faceValueHeld: '' }])
      await loadData()
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setSaving(false)
    }
  }

  async function valuePortfolio(portfolio: Portfolio) {
    setValuing(portfolio.id)
    setError(null)
    setNotice(null)
    try {
      const result = await portfoliosApi.valuation(portfolio.id, asOfDate)
      setPortfolioValues((current) => ({ ...current, [portfolio.id]: result }))
    } catch (cause) {
      setError(`${portfolio.name}: ${errorMessage(cause)}`)
    } finally {
      setValuing(null)
    }
  }

  async function removeHolding(portfolio: Portfolio, bondId: string) {
    setError(null)
    setNotice(null)
    try {
      const updated = await portfoliosApi.removeHolding(portfolio.id, bondId)
      setPortfolios((current) => current?.map((item) => item.id === updated.id ? updated : item) ?? null)
      setNotice(`Removed ${bondId} from ${portfolio.name}.`)
    } catch (cause) {
      setError(errorMessage(cause))
    }
  }

  async function exportPortfolio(portfolio: Portfolio) {
    setError(null)
    setNotice(null)
    try {
      await exportPortfolioCsv(portfolio.id, asOfDate)
      setNotice(`Portfolio ${portfolio.name} CSV download started.`)
    } catch (cause) {
      setError(errorMessage(cause))
    }
  }

  return (
    <section className="page-section">
      <PageHeader eyebrow="Portfolio management" title="Portfolios"
        description="Build currency-consistent holdings and request a backend valuation as of a selected date." />
      {error && <StateMessage kind="error">{error}</StateMessage>}
      {notice && <StateMessage kind="success">{notice}</StateMessage>}
      {loading && <StateMessage kind="loading">Loading bonds and portfolios…</StateMessage>}

      <div className="portfolio-layout">
        <form className="form-panel" onSubmit={createPortfolio}>
          <div className="form-heading">
            <div><p className="eyebrow">Portfolio setup</p><h2>Create portfolio</h2></div>
          </div>
          <div className="form-grid">
            <label className="field field-span">
              <span>Portfolio name</span>
              <input required maxLength={120} value={name} onChange={(event) => setName(event.target.value)} />
            </label>
            <label className="field">
              <span>Base currency</span>
              <select value={baseCurrency} required onChange={(event) => changeCurrency(event.target.value)}>
                {currencies.length === 0 && <option value="USD">USD</option>}
                {currencies.map((currency) => <option key={currency} value={currency}>{currency}</option>)}
              </select>
            </label>
            <label className="field">
              <span>Description (optional)</span>
              <input maxLength={255} value={description}
                onChange={(event) => setDescription(event.target.value)} />
            </label>
          </div>
          <div className="holding-editor">
            <div className="subsection-heading"><h3>Holdings</h3>
              <button className="text-button" type="button" disabled={availableBonds.length === 0}
                onClick={() => setHoldings((current) => [...current, { bondId: '', faceValueHeld: '' }])}>
                + Add holding
              </button>
            </div>
            {holdings.map((holding, index) => (
              <div className="holding-row" key={`holding-${index}`}>
                <label className="field">
                  <span>Bond</span>
                  <select required value={holding.bondId}
                    onChange={(event) => updateHolding(index, { bondId: event.target.value })}>
                    <option value="">Select bond</option>
                    {availableBonds.map((bond) => <option key={bond.bondId} value={bond.bondId}>
                      {bond.bondId} · {bond.issuer}
                    </option>)}
                  </select>
                </label>
                <label className="field">
                  <span>Face value held</span>
                  <input required type="number" min="0.00000001" step="any" value={holding.faceValueHeld}
                    onChange={(event) => updateHolding(index, { faceValueHeld: event.target.value })} />
                </label>
                {holdings.length > 1 && <button className="icon-button" type="button"
                  aria-label={`Remove holding ${index + 1}`}
                  onClick={() => setHoldings((current) => current.filter((_, row) => row !== index))}>×</button>}
              </div>
            ))}
            {!loading && bonds === null
              ? <StateMessage kind="error">The bond list could not be loaded. Confirm the backend connection.</StateMessage>
              : !loading && availableBonds.length === 0
                ? <StateMessage kind="info">No bonds in {baseCurrency} are available. Holdings must match the portfolio currency because no FX conversion is applied.</StateMessage>
                : !loading && <p className="field-hint">Only {baseCurrency} bonds are shown; the API does not convert foreign currencies.</p>}
          </div>
          <div className="form-actions">
            <button type="submit" className="button button-primary" disabled={saving || availableBonds.length === 0}>
              {saving ? 'Creating…' : 'Create portfolio'}
            </button>
          </div>
        </form>

        <section className="portfolio-list">
          <div className="panel portfolio-date-panel">
            <label className="field">
              <span>Valuation as of date</span>
              <input type="date" required value={asOfDate} onChange={(event) => setAsOfDate(event.target.value)} />
            </label>
            <span className="field-hint">Each portfolio uses its saved valuations on or before this date.</span>
          </div>
          {!loading && portfolios === null
            ? <section className="panel"><StateMessage kind="error">Portfolio list is unavailable because the API request failed.</StateMessage></section>
            : !loading && portfolioRows.length === 0
              ? <section className="panel"><StateMessage kind="empty">No portfolios have been created yet.</StateMessage></section>
            : portfolioRows.map((portfolio) => {
              const valuation = portfolioValues[portfolio.id]
              return <section className="panel portfolio-card" key={portfolio.id}>
                <div className="panel-heading">
                  <div><p className="eyebrow">{portfolio.baseCurrency} · {portfolio.holdings.length} holdings</p>
                    <h2>{portfolio.name}</h2></div>
                  <button type="button" className="button button-secondary" disabled={valuing === portfolio.id}
                    onClick={() => void valuePortfolio(portfolio)}>
                    {valuing === portfolio.id ? 'Valuing…' : 'Value portfolio'}
                  </button>
                  {valuation && <button type="button" className="button button-secondary"
                    onClick={() => void exportPortfolio(portfolio)}>Download CSV</button>}
                </div>
                {portfolio.description && <p className="panel-description">{portfolio.description}</p>}
                <div className="holding-chips">{portfolio.holdings.map((holding) => (
                  <span key={holding.bondId}>{holding.bondId}<strong>{formatNumber(holding.faceValueHeld, 2)}</strong>
                    <button type="button" className="text-button"
                      onClick={() => void removeHolding(portfolio, holding.bondId)}>Remove</button>
                  </span>
                ))}</div>
                {valuation && <>
                  <div className="portfolio-total">
                    <span>Total market value · {formatDate(valuation.asOfDate)}</span>
                    <strong>{formatCurrency(valuation.totalMarketValue, valuation.baseCurrency)}</strong>
                    {valuation.portfolioModifiedDuration !== null &&
                      <small>Portfolio modified duration: {formatNumber(valuation.portfolioModifiedDuration, 4)}</small>}
                  </div>
                  <div className="table-scroll">
                    <table className="data-table">
                      <thead><tr><th>Bond</th><th>Face value</th><th>Dirty price / 100</th><th>Market value</th><th>Valuation date</th></tr></thead>
                      <tbody>{valuation.positions.map((position) => (
                        <tr key={`${portfolio.id}-${position.bondId}`}>
                          <td>{position.bondId}</td>
                          <td>{formatNumber(position.faceValueHeld, 2)} {position.currency}</td>
                          <td>{formatNumber(position.dirtyPricePer100, 4)}</td>
                          <td>{formatCurrency(position.marketValue, position.currency)}</td>
                          <td>{formatDate(position.valuationDate)}</td>
                        </tr>
                      ))}</tbody>
                    </table>
                  </div>
                </>}
              </section>
            })}
        </section>
      </div>
    </section>
  )
}

export default PortfolioPage
