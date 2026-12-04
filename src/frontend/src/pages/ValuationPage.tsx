import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { bondsApi } from '../api/bonds'
import { errorMessage } from '../api/client'
import { valuationsApi, type PriceRequest, type YtmRequest } from '../api/valuations'
import MetricCard from '../components/MetricCard'
import PageHeader from '../components/PageHeader'
import StateMessage from '../components/StateMessage'
import ValuationInputsForm, {
  initialValuationForm,
  toValuationInputs,
  type ValuationFormValues,
} from '../components/ValuationInputsForm'
import type { Bond, CashFlow, PriceValuationResponse, YtmValuationResponse } from '../types/api'
import { formatCurrency, formatDate, formatNumber, formatYield } from '../utils/format'

type ValuationMode = 'PRICE' | 'YTM'

function ValuationPage() {
  const [bonds, setBonds] = useState<Bond[]>([])
  const [values, setValues] = useState<ValuationFormValues>(initialValuationForm())
  const [mode, setMode] = useState<ValuationMode>('PRICE')
  const [annualYield, setAnnualYield] = useState('0.05')
  const [marketPrice, setMarketPrice] = useState('')
  const [marketPriceType, setMarketPriceType] = useState<'CLEAN' | 'DIRTY'>('CLEAN')
  const [quoteUnit, setQuoteUnit] = useState<'PRICE_PER_100' | 'CURRENCY_AMOUNT'>('PRICE_PER_100')
  const [lowerBound, setLowerBound] = useState('-0.5')
  const [upperBound, setUpperBound] = useState('1')
  const [priceTolerance, setPriceTolerance] = useState('0.000001')
  const [maxIterations, setMaxIterations] = useState('100')
  const [priceResult, setPriceResult] = useState<PriceValuationResponse | null>(null)
  const [ytmResult, setYtmResult] = useState<YtmValuationResponse | null>(null)
  const [cashFlows, setCashFlows] = useState<CashFlow[]>([])
  const [loading, setLoading] = useState(true)
  const [submitting, setSubmitting] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [cashFlowError, setCashFlowError] = useState<string | null>(null)
  const [batchSubmitting, setBatchSubmitting] = useState(false)
  const [batchNotice, setBatchNotice] = useState<string | null>(null)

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

  const selectedBond = bonds.find((bond) => bond.bondId === values.bondId)

  function updateValues(next: ValuationFormValues) {
    setValues(next)
    setPriceResult(null)
    setYtmResult(null)
    setCashFlows([])
    setCashFlowError(null)
  }

  function clearResults() {
    setPriceResult(null)
    setYtmResult(null)
    setCashFlows([])
    setCashFlowError(null)
  }

  async function loadCashFlows(termsVersion: number) {
    try {
      const result = await bondsApi.cashFlows(values.bondId, termsVersion, toValuationInputs(values).scheduleOptions)
      setCashFlows(result)
    } catch (cause) {
      setCashFlowError(`Valuation completed, but the cash-flow schedule could not be loaded: ${errorMessage(cause)}`)
    }
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (!selectedBond) {
      setError('Select a bond before requesting a valuation.')
      return
    }

    if (values.settlementDate < values.valuationDate) {
      setError('Settlement date cannot precede the valuation date.')
      return
    }
    setSubmitting(true)
    setError(null)
    clearResults()
    const valuation = toValuationInputs(values)
    try {
      if (mode === 'PRICE') {
        const request: PriceRequest = { valuation, annualYieldDecimal: annualYield }
        const result = await valuationsApi.price(request)
        setPriceResult(result)
        await loadCashFlows(result.valuation.termsVersion)
      } else {
        const request: YtmRequest = {
          valuation,
          observedMarketPrice: marketPrice,
          marketPriceType,
          quoteUnit,
          lowerYieldBound: lowerBound,
          upperYieldBound: upperBound,
          priceTolerance,
          maxIterations: Number(maxIterations),
        }
        const result = await valuationsApi.ytm(request)
        setYtmResult(result)
        if (result.valuation) await loadCashFlows(result.valuation.termsVersion)
      }
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setSubmitting(false)
    }
  }

  async function submitBatch() {
    if (!bonds.length) return
    setBatchSubmitting(true)
    setError(null)
    setBatchNotice(null)
    try {
      const base = toValuationInputs(values)
      const requests = bonds.map((bond) => ({
        valuation: { ...base, bondId: bond.bondId },
        annualYieldDecimal: annualYield,
      }))
      const result = await valuationsApi.batch(requests)
      setBatchNotice(`${result.successfulCount} of ${result.requestedCount} bond valuations completed; ${result.rejectedCount} rejected.`)
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setBatchSubmitting(false)
    }
  }

  const valuation = priceResult?.valuation ?? ytmResult?.valuation ?? null

  return (
    <section className="page-section">
      <PageHeader eyebrow="Bond valuation" title="Price and yield"
        description="Submit valuation inputs to the backend pricing engine. Cash flows, settlement, and yield conventions follow the selected request." />
      {error && <StateMessage kind="error">{error}</StateMessage>}
      {batchNotice && <StateMessage kind="success">{batchNotice}</StateMessage>}
      {loading && <StateMessage kind="loading">Loading bonds…</StateMessage>}
      {!loading && bonds.length === 0 && !error && (
        <StateMessage kind="empty">Create a bond before requesting a valuation.</StateMessage>
      )}

      {bonds.length > 0 && (
        <div className="valuation-layout">
          <form className="form-panel" onSubmit={submit}>
            <div className="form-heading">
              <div><p className="eyebrow">Calculation request</p><h2>Valuation inputs</h2></div>
            </div>
            <fieldset className="mode-tabs" aria-label="Valuation mode">
              <button type="button" className={mode === 'PRICE' ? 'selected' : ''}
                onClick={() => { setMode('PRICE'); clearResults() }}>Model price</button>
              <button type="button" className={mode === 'YTM' ? 'selected' : ''}
                onClick={() => { setMode('YTM'); clearResults() }}>Solve YTM</button>
            </fieldset>
            <ValuationInputsForm bonds={bonds} values={values} onChange={updateValues} />
            {mode === 'PRICE'
              ? <label className="field standalone-field">
                <span>Annual yield (decimal)</span>
                <input required type="number" step="any" value={annualYield}
                  onChange={(event) => { setAnnualYield(event.target.value); clearResults() }} />
                <small>Enter a decimal, for example 0.05 for 5%.</small>
              </label>
              : <div className="form-grid ytm-inputs">
                <label className="field">
                  <span>Observed market price</span>
                  <input required type="number" min="0.00000001" step="any" value={marketPrice}
                    onChange={(event) => { setMarketPrice(event.target.value); clearResults() }} />
                </label>
                <label className="field">
                  <span>Price basis</span>
                  <select value={marketPriceType}
                    onChange={(event) => { setMarketPriceType(event.target.value as 'CLEAN' | 'DIRTY'); clearResults() }}>
                    <option value="CLEAN">Clean (accrued interest added)</option>
                    <option value="DIRTY">Dirty</option>
                  </select>
                </label>
                <label className="field">
                  <span>Quote unit</span>
                  <select value={quoteUnit}
                    onChange={(event) => { setQuoteUnit(event.target.value as 'PRICE_PER_100' | 'CURRENCY_AMOUNT'); clearResults() }}>
                    <option value="PRICE_PER_100">Price per 100 face value</option>
                    <option value="CURRENCY_AMOUNT">Currency amount</option>
                  </select>
                </label>
                <label className="field">
                  <span>Lower yield bound</span>
                  <input required type="number" step="any" value={lowerBound}
                    onChange={(event) => { setLowerBound(event.target.value); clearResults() }} />
                </label>
                <label className="field">
                  <span>Upper yield bound</span>
                  <input required type="number" step="any" value={upperBound}
                    onChange={(event) => { setUpperBound(event.target.value); clearResults() }} />
                </label>
                <label className="field">
                  <span>Price tolerance</span>
                  <input required type="number" min="0.0000000001" step="any" value={priceTolerance}
                    onChange={(event) => { setPriceTolerance(event.target.value); clearResults() }} />
                </label>
                <label className="field">
                  <span>Maximum iterations</span>
                  <input required type="number" min="1" max="10000" step="1" value={maxIterations}
                    onChange={(event) => { setMaxIterations(event.target.value); clearResults() }} />
                </label>
              </div>}
            <div className="form-actions">
              <span className="field-hint">Results are calculated and persisted by the backend.</span>
              <button className="button button-primary" type="submit" disabled={submitting}>
                {submitting ? 'Calculating…' : mode === 'PRICE' ? 'Calculate price' : 'Solve yield'}
              </button>
              <button className="button button-secondary" type="button" disabled={submitting || batchSubmitting}
                onClick={() => void submitBatch()}>
                {batchSubmitting ? 'Batch valuing…' : 'Batch value all bonds'}
              </button>
            </div>
          </form>

          <div className="results-column">
            {priceResult && (
              <>
                <div className="metrics-grid result-metrics">
                  <MetricCard label="Dirty price" value={formatCurrency(priceResult.dirtyPriceAmount, valuation?.currency)}
                    note={`${formatNumber(valuation?.dirtyPricePer100, 4)} per 100 face`} />
                  <MetricCard label="Clean price" value={formatCurrency(priceResult.cleanPriceAmount, valuation?.currency)}
                    note={`${formatNumber(valuation?.cleanPricePer100, 4)} per 100 face`} />
                  <MetricCard label="Accrued interest" value={formatCurrency(priceResult.accruedInterestAmount, valuation?.currency)}
                    note={`${formatNumber(valuation?.accruedInterestPer100, 4)} per 100 face`} />
                  <MetricCard label="Yield" value={formatYield(valuation?.annualYieldDecimal)}
                    note={`${values.yieldCompounding.replaceAll('_', ' ').toLowerCase()} convention`} />
                </div>
                <ValuationSummary valuationId={valuation?.valuationId} valuationDate={valuation?.valuationDate}
                  settlementDate={valuation?.settlementDate} termsVersion={valuation?.termsVersion} />
              </>
            )}

            {ytmResult && (
              <section className="panel result-panel">
                <div className="panel-heading">
                  <div><p className="eyebrow">Bisection solver</p><h2>Yield-to-maturity result</h2></div>
                  <span className={`status-pill status-${ytmResult.status.toLowerCase()}`}>{ytmResult.status.replace('_', ' ')}</span>
                </div>
                {ytmResult.status === 'CONVERGED' && ytmResult.annualYieldDecimal !== null
                  ? <div className="metrics-grid result-metrics">
                    <MetricCard label="Solved yield" value={formatYield(ytmResult.annualYieldDecimal)}
                      note={`${ytmResult.iterations} iterations`} />
                    <MetricCard label="Model dirty price" value={formatNumber(ytmResult.modelDirtyPrice, 6)}
                      note={ytmResult.quoteUnit.replaceAll('_', ' ')} />
                    <MetricCard label="Target dirty price" value={formatNumber(ytmResult.targetDirtyPrice, 6)}
                      note="After clean-price accrued-interest adjustment" />
                    <MetricCard label="Pricing error" value={formatNumber(ytmResult.pricingError, 8)}
                      note={`Tolerance ${formatNumber(Number(priceTolerance), 8)}`} />
                  </div>
                  : <StateMessage kind="error">
                    No yield was returned: {ytmResult.status === 'NOT_BRACKETED'
                      ? 'the selected bounds do not bracket a solution.'
                      : 'the solver reached its maximum iteration count.'}
                    {' '}Pricing error: {formatNumber(ytmResult.pricingError, 8)}.
                  </StateMessage>}
                {valuation && <ValuationSummary valuationId={valuation.valuationId}
                  valuationDate={valuation.valuationDate} settlementDate={valuation.settlementDate}
                  termsVersion={valuation.termsVersion} />}
              </section>
            )}

            {!priceResult && !ytmResult && <section className="panel">
              <StateMessage kind="empty">Submit a price or YTM request to view valuation details and generated cash flows.</StateMessage>
            </section>}

            {cashFlowError && <StateMessage kind="error">{cashFlowError}</StateMessage>}
            {cashFlows.length > 0 && (
              <section className="panel">
                <div className="panel-heading">
                  <div><p className="eyebrow">Generated schedule</p><h2>Cash flows</h2></div>
                  <span className="panel-unit">{cashFlows.length} payments · {cashFlows[0]?.currency}</span>
                </div>
                <div className="table-scroll">
                  <table className="data-table">
                    <thead><tr><th>#</th><th>Accrual period</th><th>Payment date</th><th>Coupon</th><th>Principal</th><th>Total</th></tr></thead>
                    <tbody>{cashFlows.map((cashFlow) => (
                      <tr key={`${cashFlow.termsVersion}-${cashFlow.periodNumber}-${cashFlow.paymentDate}`}>
                        <td>{cashFlow.periodNumber}</td>
                        <td>{formatDate(cashFlow.accrualStartDate)} – {formatDate(cashFlow.accrualEndDate)}</td>
                        <td>{formatDate(cashFlow.paymentDate)}</td>
                        <td>{formatNumber(cashFlow.couponAmount, 4)}</td>
                        <td>{formatNumber(cashFlow.principalAmount, 4)}</td>
                        <td><strong>{formatNumber(cashFlow.totalAmount, 4)} {cashFlow.currency}</strong></td>
                      </tr>
                    ))}</tbody>
                  </table>
                </div>
              </section>
            )}
          </div>
        </div>
      )}
    </section>
  )
}

type ValuationSummaryProps = {
  valuationId?: number
  valuationDate?: string
  settlementDate?: string
  termsVersion?: number
}

function ValuationSummary({ valuationId, valuationDate, settlementDate, termsVersion }: ValuationSummaryProps) {
  return <section className="panel valuation-summary">
    <div><span>Saved valuation</span><strong>#{valuationId ?? '—'}</strong></div>
    <div><span>Valuation date</span><strong>{formatDate(valuationDate)}</strong></div>
    <div><span>Settlement date</span><strong>{formatDate(settlementDate)}</strong></div>
    <div><span>Terms version</span><strong>{termsVersion ?? '—'}</strong></div>
  </section>
}

export default ValuationPage
