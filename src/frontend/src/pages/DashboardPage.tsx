import { useEffect, useMemo, useState } from 'react'
import {
  CartesianGrid,
  Line,
  LineChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { bondsApi } from '../api/bonds'
import { errorMessage } from '../api/client'
import { portfoliosApi } from '../api/portfolios'
import { valuationsApi } from '../api/valuations'
import MetricCard from '../components/MetricCard'
import PageHeader from '../components/PageHeader'
import StateMessage from '../components/StateMessage'
import type { Bond, PortfolioValuation, RiskValuationResponse, Valuation } from '../types/api'
import type { PageId } from '../types/navigation'
import { formatCurrency, formatDate, formatNumber, formatYield } from '../utils/format'

type DashboardPageProps = {
  riskSnapshots: Record<string, RiskValuationResponse>
  onNavigate: (page: PageId) => void
}

function DashboardPage({ riskSnapshots, onNavigate }: DashboardPageProps) {
  const [bonds, setBonds] = useState<Bond[] | null>(null)
  const [valuations, setValuations] = useState<Valuation[] | null>(null)
  const [portfolioValues, setPortfolioValues] = useState<PortfolioValuation[]>([])
  const [portfolioCount, setPortfolioCount] = useState<number | null>(null)
  const [loading, setLoading] = useState(true)
  const [errors, setErrors] = useState<string[]>([])

  useEffect(() => {
    let active = true
    async function load() {
      setLoading(true)
      const failures: string[] = []
      const [bondResult, valuationResult, portfolioResult] = await Promise.allSettled([
        bondsApi.list(),
        valuationsApi.history(),
        portfoliosApi.list(),
      ])
      if (!active) return
      if (bondResult.status === 'fulfilled') setBonds(bondResult.value)
      else failures.push(`Bond totals unavailable: ${errorMessage(bondResult.reason)}`)
      if (valuationResult.status === 'fulfilled') setValuations(valuationResult.value)
      else failures.push(`Valuation history unavailable: ${errorMessage(valuationResult.reason)}`)
      if (portfolioResult.status === 'fulfilled') {
        setPortfolioCount(portfolioResult.value.length)
        const latestDate = valuationResult.status === 'fulfilled'
          ? valuationResult.value[0]?.valuationDate
          : undefined
        if (latestDate && portfolioResult.value.length > 0) {
          const valuationResults = await Promise.allSettled(
            portfolioResult.value.map((portfolio) => portfoliosApi.valuation(portfolio.id, latestDate)),
          )
          if (!active) return
          const successful = valuationResults
            .filter((result): result is PromiseFulfilledResult<PortfolioValuation> => result.status === 'fulfilled')
            .map((result) => result.value)
          const missing = valuationResults.filter((result) => result.status === 'rejected').length
          setPortfolioValues(successful)
          if (missing > 0) {
            failures.push(`${missing} portfolio valuation${missing === 1 ? ' is' : 's are'} unavailable for ${latestDate}.`)
          }
        } else {
          setPortfolioValues([])
        }
      }
      else {
        setPortfolioCount(null)
        failures.push(`Portfolio list unavailable: ${errorMessage(portfolioResult.reason)}`)
      }
      setErrors(failures)
      setLoading(false)
    }
    void load()
    return () => { active = false }
  }, [])

  const valuationRecords = valuations ?? []
  const latestDate = valuationRecords[0]?.valuationDate
  const latestValuations = latestDate
    ? valuationRecords.filter((valuation) => valuation.valuationDate === latestDate)
    : []
  const averageYield = latestValuations.length
    ? latestValuations.reduce((total, valuation) => total + valuation.annualYieldDecimal, 0)
      / latestValuations.length
    : null
  const riskResults = Object.values(riskSnapshots)
  const durationSummary = riskResults.length
    ? riskResults.reduce((total, result) => total + result.modifiedDuration, 0) / riskResults.length
    : null
  const portfolioCurrency = portfolioValues.length > 0
    && portfolioValues.every((value) => value.baseCurrency === portfolioValues[0].baseCurrency)
    ? portfolioValues[0].baseCurrency
    : null
  const combinedPortfolioValue = portfolioCurrency
    ? portfolioValues.reduce((total, value) => total + value.totalMarketValue, 0)
    : null
  const portfolioValueLabel = loading
    ? '…'
    : portfolioCount === null
      ? 'Unavailable'
      : portfolioCount === 0
        ? '—'
        : portfolioValues.length === 0
          ? '—'
          : combinedPortfolioValue === null
            ? 'Multiple currencies'
            : formatCurrency(combinedPortfolioValue, portfolioCurrency ?? 'USD')
  const portfolioValueNote = portfolioCount === null
    ? 'Portfolio request failed'
    : portfolioCount === 0
      ? 'No portfolios created'
      : combinedPortfolioValue === null
        ? portfolioValues.length === 0 ? 'No valued holdings available' : 'View totals by portfolio'
        : `Combined across ${portfolioValues.length} portfolio${portfolioValues.length === 1 ? '' : 's'}`
  const chartData = useMemo(() => valuationRecords.slice(0, 20).reverse().map((valuation) => ({
    date: valuation.valuationDate,
    cleanPrice: valuation.cleanPricePer100,
    dirtyPrice: valuation.dirtyPricePer100,
  })), [valuationRecords])

  return (
    <section className="page-section">
      <PageHeader eyebrow="Market overview" title="Dashboard"
        description="A live view of bonds, valuations, risk activity, and portfolio coverage."
        action={<button className="button button-primary" type="button" onClick={() => onNavigate('valuation')}>
          New valuation
        </button>} />

      {errors.map((error) => <StateMessage key={error} kind="error">{error}</StateMessage>)}
      {loading && <StateMessage kind="loading">Loading current portfolio and valuation data…</StateMessage>}

      <div className="metrics-grid">
        <MetricCard label="Total bonds" value={loading ? '…' : bonds === null ? 'Unavailable' : String(bonds.length)}
          note={bonds === null ? 'Bond request failed' : bonds.length === 1 ? 'Instrument on record' : 'Instruments on record'} />
        <MetricCard label="Latest valuations"
          value={loading ? '…' : valuations === null ? 'Unavailable' : String(latestValuations.length)}
          note={valuations === null ? 'History request failed' : latestDate ? `As of ${formatDate(latestDate)}` : 'No saved valuations'} />
        <MetricCard label="Portfolio value" value={portfolioValueLabel} note={portfolioValueNote} />
        <MetricCard label="Mean latest yield"
          value={valuations === null ? 'Unavailable' : averageYield === null ? '—' : formatYield(averageYield)}
          note={valuations === null ? 'History request failed' : latestValuations.length ? 'Equal-weighted across latest valuations' : 'No yield observations'} />
        <MetricCard label="Modified duration"
          value={durationSummary === null ? '—' : `${formatNumber(durationSummary, 4)} years`}
          note={durationSummary === null
            ? 'Run risk analytics to populate this session summary'
            : `From ${riskResults.length} risk calculation${riskResults.length === 1 ? '' : 's'}`} />
      </div>

      <div className="dashboard-grid">
        <section className="panel chart-panel">
          <div className="panel-heading">
            <div><p className="eyebrow">Market history</p><h2>Recent valuation prices</h2></div>
            <span className="panel-unit">Price per 100</span>
          </div>
          {valuations === null
            ? <StateMessage kind="error">Valuation history is unavailable because the API request failed.</StateMessage>
            : chartData.length === 0
              ? <StateMessage kind="empty">No valuation history yet. Run a valuation to see price observations here.</StateMessage>
            : <div className="chart-area">
              <ResponsiveContainer width="100%" height="100%">
                <LineChart data={chartData} margin={{ top: 10, right: 12, bottom: 4, left: 0 }}>
                  <CartesianGrid stroke="#e9eef5" strokeDasharray="3 3" vertical={false} />
                  <XAxis dataKey="date" tickFormatter={formatDate} tickLine={false} axisLine={false} />
                  <YAxis tickLine={false} axisLine={false} width={56} />
                  <Tooltip labelFormatter={(label) => formatDate(String(label))}
                    formatter={(value, name) => [formatNumber(Number(value), 4), name === 'cleanPrice' ? 'Clean' : 'Dirty']} />
                  <Line type="monotone" dataKey="dirtyPrice" name="Dirty price" stroke="#1b5b88"
                    strokeWidth={2.5} dot={{ r: 3 }} activeDot={{ r: 5 }} />
                  <Line type="monotone" dataKey="cleanPrice" name="Clean price" stroke="#58a48d"
                    strokeWidth={2} dot={{ r: 2 }} />
                </LineChart>
              </ResponsiveContainer>
            </div>}
        </section>

        <section className="panel">
          <div className="panel-heading">
            <div><p className="eyebrow">Latest activity</p><h2>Recent valuations</h2></div>
            <button type="button" className="text-button" onClick={() => onNavigate('reports')}>View reports</button>
          </div>
          {valuations === null && !loading
            ? <StateMessage kind="error">Recent valuations are unavailable because the API request failed.</StateMessage>
            : valuationRecords.length === 0 && !loading
              ? <StateMessage kind="empty">Valuations will appear here after pricing or YTM requests.</StateMessage>
            : <div className="table-scroll">
              <table className="data-table">
                <thead><tr><th>Bond</th><th>Date</th><th>Yield</th><th>Dirty / 100</th></tr></thead>
                <tbody>
                  {valuationRecords.slice(0, 6).map((valuation) => (
                    <tr key={valuation.valuationId}>
                      <td><strong>{valuation.bondId}</strong><small>Terms v{valuation.termsVersion}</small></td>
                      <td>{formatDate(valuation.valuationDate)}</td>
                      <td>{formatYield(valuation.annualYieldDecimal)}</td>
                      <td>{formatNumber(valuation.dirtyPricePer100, 4)} {valuation.currency}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>}
          <div className="panel-bottom-actions">
            <button className="button button-secondary" type="button" onClick={() => onNavigate('bonds')}>Manage bonds</button>
            <button className="button button-secondary" type="button" onClick={() => onNavigate('risk')}>Open risk analytics</button>
          </div>
        </section>
      </div>
    </section>
  )
}

export default DashboardPage
