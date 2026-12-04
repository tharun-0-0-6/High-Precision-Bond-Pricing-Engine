import { useCallback, useEffect, useState, type FormEvent } from 'react'
import {
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'
import { bondsApi } from '../api/bonds'
import { errorMessage } from '../api/client'
import { valuationsApi, type RiskRequest } from '../api/valuations'
import MetricCard from '../components/MetricCard'
import PageHeader from '../components/PageHeader'
import StateMessage from '../components/StateMessage'
import ValuationInputsForm, {
  initialValuationForm,
  toValuationInputs,
  type ValuationFormValues,
} from '../components/ValuationInputsForm'
import type { Bond, RiskValuationResponse } from '../types/api'
import { formatCurrency, formatNumber, formatYield } from '../utils/format'

type RiskPageProps = {
  onRiskCalculated: (bondId: string, result: RiskValuationResponse) => void
}

function RiskPage({ onRiskCalculated }: RiskPageProps) {
  const [bonds, setBonds] = useState<Bond[]>([])
  const [values, setValues] = useState<ValuationFormValues>(initialValuationForm())
  const [annualYield, setAnnualYield] = useState('0.05')
  const [yieldChange, setYieldChange] = useState('0.01')
  const [derivativeStep, setDerivativeStep] = useState('0.0001')
  const [result, setResult] = useState<RiskValuationResponse | null>(null)
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)

  const loadBonds = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const results = await bondsApi.list()
      setBonds(results)
      setValues((current) => {
        const selected = results.find((bond) => bond.bondId === current.bondId) ?? results[0]
        return selected ? initialValuationForm(selected) : current
      })
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { void loadBonds() }, [loadBonds])

  function updateValues(next: ValuationFormValues) {
    setValues(next)
    setResult(null)
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!bonds.some((bond) => bond.bondId === values.bondId)) {
      setError('Select a bond before requesting risk analytics.')
      return
    }
    if (values.settlementDate < values.valuationDate) {
      setError('Settlement date cannot precede the valuation date.')
      return
    }
    setSubmitting(true)
    setError(null)
    setResult(null)
    const request: RiskRequest = {
      valuation: toValuationInputs(values),
      annualYieldDecimal: annualYield,
      yieldChange: yieldChange || undefined,
      derivativeStep: derivativeStep || undefined,
    }
    try {
      const response = await valuationsApi.risk(request)
      setResult(response)
      onRiskCalculated(values.bondId, response)
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setSubmitting(false)
    }
  }

  const sensitivityData = result ? [
    { name: 'Duration / convexity estimate', amount: result.approximateChangeAmount ?? null },
    { name: 'Actual repricing', amount: result.actualChangeAmount ?? null },
  ].filter((item): item is { name: string; amount: number } => item.amount !== null) : []

  return (
    <section className="page-section">
      <PageHeader eyebrow="Risk analytics" title="Duration and convexity"
        description="Measure rate sensitivity and compare the duration-convexity approximation with actual backend repricing." />
      {error && <StateMessage kind="error">{error}</StateMessage>}
      {loading && <StateMessage kind="loading">Loading bonds…</StateMessage>}
      {!loading && bonds.length === 0 && !error && (
        <StateMessage kind="empty">Create a bond before calculating risk metrics.</StateMessage>
      )}

      {bonds.length > 0 && (
        <div className="valuation-layout">
          <form className="form-panel" onSubmit={submit}>
            <div className="form-heading">
              <div><p className="eyebrow">Risk request</p><h2>Yield and shock inputs</h2></div>
            </div>
            <ValuationInputsForm bonds={bonds} values={values} onChange={updateValues} />
            <div className="form-grid risk-request-inputs">
              <label className="field">
                <span>Annual yield (decimal)</span>
                <input required type="number" step="any" value={annualYield}
                  onChange={(event) => { setAnnualYield(event.target.value); setResult(null) }} />
                <small>Enter a decimal, for example 0.05 for 5%.</small>
              </label>
              <label className="field">
                <span>Yield shock (decimal)</span>
                <input type="number" step="any" value={yieldChange}
                  onChange={(event) => { setYieldChange(event.target.value); setResult(null) }} />
                <small>Optional. 0.01 represents a one-percentage-point shock.</small>
              </label>
              <label className="field">
                <span>Numerical derivative step</span>
                <input type="number" min="0.0000000001" step="any" value={derivativeStep}
                  onChange={(event) => { setDerivativeStep(event.target.value); setResult(null) }} />
              </label>
            </div>
            <div className="form-actions">
              <span className="field-hint">The backend prices the base and shocked yield.</span>
              <button className="button button-primary" type="submit" disabled={submitting}>
                {submitting ? 'Calculating…' : 'Calculate risk'}
              </button>
            </div>
          </form>

          {result
            ? <div className="results-column">
              <div className="metrics-grid result-metrics">
                <MetricCard label="Macaulay duration" value={`${formatNumber(result.macaulayDuration, 4)} years`}
                  note="Present-value weighted time" />
                <MetricCard label="Modified duration" value={`${formatNumber(result.modifiedDuration, 4)} years`}
                  note={`At yield ${formatYield(Number(annualYield))}`} />
                <MetricCard label="Convexity" value={formatNumber(result.convexity, 6)}
                  note="Per backend pricing convention" />
                <MetricCard label="Base dirty price" value={formatCurrency(result.dirtyPriceAmount,
                  bonds.find((bond) => bond.bondId === values.bondId)?.currency)}
                  note={`${formatNumber(result.dirtyPricePer100, 4)} per 100 face`} />
              </div>
              <section className="panel chart-panel">
                <div className="panel-heading">
                  <div><p className="eyebrow">Sensitivity comparison</p><h2>Estimated vs actual price change</h2></div>
                  <span className="panel-unit">Currency amount</span>
                </div>
                {sensitivityData.length === 0
                  ? <StateMessage kind="info">No yield shock was included in this response.</StateMessage>
                  : <div className="chart-area">
                    <ResponsiveContainer width="100%" height="100%">
                      <BarChart data={sensitivityData} margin={{ top: 12, right: 12, bottom: 8, left: 4 }}>
                        <CartesianGrid stroke="#e9eef5" strokeDasharray="3 3" vertical={false} />
                        <XAxis dataKey="name" tickLine={false} axisLine={false} />
                        <YAxis tickLine={false} axisLine={false} />
                        <Tooltip formatter={(value) => formatNumber(Number(value), 6)} />
                        <Bar dataKey="amount" name="Price change" radius={[5, 5, 0, 0]}>
                          {sensitivityData.map((item) => <Cell key={item.name}
                            fill={item.name.startsWith('Duration') ? '#7b91a7' : '#1b5b88'} />)}
                        </Bar>
                      </BarChart>
                    </ResponsiveContainer>
                  </div>}
                <div className="risk-comparison-values">
                  <div><span>Approximate change</span><strong>
                    {formatCurrency(result.approximateChangeAmount, bonds.find((bond) => bond.bondId === values.bondId)?.currency)}
                  </strong><small>{formatNumber(result.approximateChangePer100, 6)} per 100</small></div>
                  <div><span>Actual repriced change</span><strong>
                    {formatCurrency(result.actualChangeAmount, bonds.find((bond) => bond.bondId === values.bondId)?.currency)}
                  </strong><small>{formatNumber(result.actualChangePer100, 6)} per 100</small></div>
                  <div><span>Actual shocked price</span><strong>
                    {formatCurrency(result.actualRepricedPriceAmount, bonds.find((bond) => bond.bondId === values.bondId)?.currency)}
                  </strong><small>{formatNumber(result.actualRepricedPricePer100, 6)} per 100</small></div>
                </div>
              </section>
              <section className="panel risk-method-panel">
                <p className="eyebrow">Calculation details</p>
                <div><span>Yield shock</span><strong>{formatYield(result.yieldChange)}</strong></div>
                <div><span>Derivative step used</span><strong>{formatNumber(result.derivativeStep, 8)}</strong></div>
                <div><span>Approximate relative change</span><strong>{formatNumber(result.approximateRelativeChange === null ? null : result.approximateRelativeChange * 100, 6)}%</strong></div>
                <div><span>Actual relative change</span><strong>{formatNumber(result.actualRelativeChange === null ? null : result.actualRelativeChange * 100, 6)}%</strong></div>
              </section>
            </div>
            : <section className="panel risk-placeholder">
              <StateMessage kind="empty">Submit the risk request to see duration, convexity, and repricing sensitivity.</StateMessage>
            </section>}
        </div>
      )}
    </section>
  )
}

export default RiskPage
