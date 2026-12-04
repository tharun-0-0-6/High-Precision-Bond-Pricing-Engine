import { useState, type FormEvent } from 'react'
import { elasticityApi, type ElasticityPairRequest } from '../api/elasticity'
import { errorMessage } from '../api/client'
import PageHeader from '../components/PageHeader'
import type {
  ElasticityCalculationMode as CalculationMode,
  ElasticityCalculationResponse as CalculationResponse,
  ElasticityScenarioResponse as ScenarioResponse,
} from '../types/api'

type ScenarioMode = 'HISTORICAL' | 'SIMULATION'
type ViewMode = 'PAIR' | 'SERIES'

type PairFormValues = {
  instrumentIdentifier: string
  initialObservationDate: string
  newObservationDate: string
  initialPrice: string
  newPrice: string
  initialQuantity: string
  newQuantity: string
  currency: string
  quantityUnit: string
  dataSource: string
}

function formatNumber(value: number, digits = 2) {
  return new Intl.NumberFormat(undefined, { maximumFractionDigits: digits, minimumFractionDigits: digits }).format(value)
}

function ElasticityPage() {
  const [view, setView] = useState<ViewMode>('PAIR')
  const [scenarioMode, setScenarioMode] = useState<ScenarioMode>('HISTORICAL')
  const [pairForm, setPairForm] = useState<PairFormValues>({
    instrumentIdentifier: '',
    initialObservationDate: '',
    newObservationDate: '',
    initialPrice: '',
    newPrice: '',
    initialQuantity: '',
    newQuantity: '',
    currency: 'INR',
    quantityUnit: 'UNITS',
    dataSource: '',
  })
  const [scenarioResponse, setScenarioResponse] = useState<ScenarioResponse | null>(null)
  const [mode, setMode] = useState<CalculationMode>('CONSECUTIVE_OBSERVATIONS')
  const [response, setResponse] = useState<CalculationResponse | null>(null)
  const [error, setError] = useState<string | null>(null)
  const [loading, setLoading] = useState(false)

  function updatePairField(field: keyof PairFormValues, value: string) {
    setPairForm((current) => ({ ...current, [field]: value }))
    setScenarioResponse(null)
    setError(null)
  }

  async function submitPair(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setLoading(true)
    setError(null)
    setScenarioResponse(null)
    setResponse(null)

    try {
      const { dataSource, ...commonValues } = pairForm
      const request: ElasticityPairRequest = scenarioMode === 'HISTORICAL'
        ? { ...commonValues, dataSource }
        : commonValues
      const result = scenarioMode === 'HISTORICAL'
        ? await elasticityApi.calculatePair(request)
        : await elasticityApi.simulate(request)
      if (result.mode !== scenarioMode) throw new Error('The API returned an unexpected calculation mode.')
      setScenarioResponse(result)
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setLoading(false)
    }
  }

  async function calculateSeries(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    setLoading(true)
    setError(null)
    setResponse(null)
    setScenarioResponse(null)

    try {
      const result = await elasticityApi.calculateSeries(mode)
      if (result.mode !== mode) throw new Error('The API returned an unexpected calculation mode.')
      setResponse(result)
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setLoading(false)
    }
  }

  const isOverall = response?.mode === 'OVERALL_SERIES'

  return (
    <div className="elasticity-page">
      <PageHeader eyebrow="BondIQ · Market analytics" title="Price elasticity"
        description="Explore how demand changes as prices move across an observation series." />

      <nav className="view-switcher" aria-label="Elasticity analysis type">
        <button type="button" className={view === 'PAIR' ? 'active' : ''} onClick={() => {
          setView('PAIR')
          setScenarioResponse(null)
          setResponse(null)
          setError(null)
        }}>
          Two-observation comparison
        </button>
        <button type="button" className={view === 'SERIES' ? 'active' : ''} onClick={() => {
          setView('SERIES')
          setScenarioResponse(null)
          setResponse(null)
          setError(null)
        }}>
          Imported series analysis
        </button>
      </nav>

      {view === 'PAIR' && (
        <section className="calculator-card" aria-labelledby="calculation-title">
          <div className="section-heading">
            <div>
              <p className="eyebrow">Calculation setup</p>
              <h2 id="calculation-title">Enter two comparable observations</h2>
            </div>
            <span className="formula-chip">Midpoint method</span>
          </div>

          <fieldset className="scenario-options">
            <legend className="visually-hidden">Observation mode</legend>
            <label className={`scenario-option ${scenarioMode === 'HISTORICAL' ? 'selected' : ''}`}>
              <input
                type="radio"
                name="scenario-mode"
                value="HISTORICAL"
                checked={scenarioMode === 'HISTORICAL'}
                onChange={() => {
                  setScenarioMode('HISTORICAL')
                  setScenarioResponse(null)
                }}
              />
              <span><strong>Historical observations</strong><small>Use observed values and identify their data source.</small></span>
            </label>
            <label className={`scenario-option ${scenarioMode === 'SIMULATION' ? 'selected' : ''}`}>
              <input
                type="radio"
                name="scenario-mode"
                value="SIMULATION"
                checked={scenarioMode === 'SIMULATION'}
                onChange={() => {
                  setScenarioMode('SIMULATION')
                  setScenarioResponse(null)
                }}
              />
              <span><strong>Illustrative simulation</strong><small>Use hypothetical prices and quantities.</small></span>
            </label>
          </fieldset>

          {scenarioMode === 'SIMULATION' && (
            <p className="simulation-notice">Illustrative simulation — not observed market behaviour.</p>
          )}

          <form onSubmit={submitPair}>
            <div className="pair-form-grid">
              <label className="input-field instrument-field">
                <span>Bond or instrument identifier</span>
                <input required maxLength={64} value={pairForm.instrumentIdentifier}
                  onChange={(event) => updatePairField('instrumentIdentifier', event.target.value)} />
              </label>
              <label className="input-field">
                <span>Currency</span>
                <input required maxLength={3} pattern="[A-Za-z]{3}" value={pairForm.currency}
                  onChange={(event) => updatePairField('currency', event.target.value.toUpperCase())} />
              </label>
              <label className="input-field">
                <span>Quantity unit</span>
                <input required maxLength={40} value={pairForm.quantityUnit}
                  onChange={(event) => updatePairField('quantityUnit', event.target.value)} />
              </label>
              <label className="input-field">
                <span>Initial observation date</span>
                <input required type="date" value={pairForm.initialObservationDate}
                  onChange={(event) => updatePairField('initialObservationDate', event.target.value)} />
              </label>
              <label className="input-field">
                <span>New observation date</span>
                <input required type="date" value={pairForm.newObservationDate}
                  onChange={(event) => updatePairField('newObservationDate', event.target.value)} />
              </label>
              <label className="input-field">
                <span>Initial price</span>
                <input required type="number" min="0.00000001" step="any" value={pairForm.initialPrice}
                  onChange={(event) => updatePairField('initialPrice', event.target.value)} />
              </label>
              <label className="input-field">
                <span>New price</span>
                <input required type="number" min="0.00000001" step="any" value={pairForm.newPrice}
                  onChange={(event) => updatePairField('newPrice', event.target.value)} />
              </label>
              <label className="input-field">
                <span>Initial quantity</span>
                <input required type="number" min="0" step="any" value={pairForm.initialQuantity}
                  onChange={(event) => updatePairField('initialQuantity', event.target.value)} />
              </label>
              <label className="input-field">
                <span>New quantity</span>
                <input required type="number" min="0" step="any" value={pairForm.newQuantity}
                  onChange={(event) => updatePairField('newQuantity', event.target.value)} />
              </label>
              {scenarioMode === 'HISTORICAL' ? (
                <label className="input-field source-field">
                  <span>Data source</span>
                  <input required maxLength={120} value={pairForm.dataSource}
                    onChange={(event) => updatePairField('dataSource', event.target.value)} />
                </label>
              ) : (
                <div className="input-field source-field">
                  <span>Data source</span>
                  <div className="read-only-value">USER_SUPPLIED_ASSUMPTIONS</div>
                </div>
              )}
            </div>
            <div className="form-footer">
              <p>One instrument, currency, and quantity unit are applied to both observations.</p>
              <button type="submit" disabled={loading}>
                {loading ? 'Calculating…' : 'Calculate elasticity'}
                {!loading && <span aria-hidden="true">→</span>}
              </button>
            </div>
          </form>
        </section>
      )}

      {view === 'SERIES' && (
        <section className="calculator-card" aria-labelledby="series-title">
          <div className="section-heading">
            <div>
              <p className="eyebrow">Historical series</p>
              <h2 id="series-title">Choose a comparison method</h2>
            </div>
            <span className="formula-chip">Midpoint method</span>
          </div>
          <form onSubmit={calculateSeries}>
            <fieldset className="mode-options">
              <legend className="visually-hidden">Series calculation mode</legend>
              <label className={`mode-option ${mode === 'CONSECUTIVE_OBSERVATIONS' ? 'selected' : ''}`}>
                <input
                  type="radio"
                  name="calculation-mode"
                  value="CONSECUTIVE_OBSERVATIONS"
                  checked={mode === 'CONSECUTIVE_OBSERVATIONS'}
                  onChange={() => {
                    setMode('CONSECUTIVE_OBSERVATIONS')
                    setResponse(null)
                  }}
                />
                <span className="radio-indicator" aria-hidden="true" />
                <span>
                  <strong>Consecutive observations</strong>
                  <small>Calculate elasticity for every adjacent pair of dates.</small>
                </span>
                <span className="mode-count">Pairwise</span>
              </label>
              <label className={`mode-option ${mode === 'OVERALL_SERIES' ? 'selected' : ''}`}>
                <input
                  type="radio"
                  name="calculation-mode"
                  value="OVERALL_SERIES"
                  checked={mode === 'OVERALL_SERIES'}
                  onChange={() => {
                    setMode('OVERALL_SERIES')
                    setResponse(null)
                  }}
                />
                <span className="radio-indicator" aria-hidden="true" />
                <span>
                  <strong>Overall series</strong>
                  <small>Compare the first and last observations in each series.</small>
                </span>
                <span className="mode-count">First → last</span>
              </label>
            </fieldset>
            <div className="form-footer">
              <p>Imported observations are grouped by series and sorted by date.</p>
              <button type="submit" disabled={loading}>
                {loading ? 'Calculating…' : 'Calculate series'}
                {!loading && <span aria-hidden="true">→</span>}
              </button>
            </div>
          </form>
        </section>
      )}

      {error && <p className="notice error-notice" role="alert">{error}</p>}

      {view === 'PAIR' && scenarioResponse && (
        <section className="results-section scenario-results" aria-labelledby="scenario-results-title" aria-live="polite">
          <div className="results-heading">
            <div>
              <p className="eyebrow">{scenarioResponse.mode === 'SIMULATION' ? 'Simulation result' : 'Historical result'}</p>
              <h2 id="scenario-results-title">Price elasticity for {scenarioResponse.instrumentIdentifier}</h2>
            </div>
            <span className={`interpretation ${scenarioResponse.interpretation.toLowerCase().replace('_', '-')}`}>
              {scenarioResponse.interpretation.replace('_', ' ')}
            </span>
          </div>
          {scenarioResponse.mode === 'SIMULATION' && (
            <p className="simulation-notice result-disclaimer">{scenarioResponse.resultLabel}</p>
          )}
          <div className="scenario-metrics">
            <div className="elasticity-metric">
              <span>Elasticity</span>
              <strong>{formatNumber(scenarioResponse.priceElasticity, 4)}</strong>
            </div>
            <div><span>Price movement</span><strong>{formatNumber(scenarioResponse.midpointPriceChangePct)}%</strong></div>
            <div><span>Demand movement</span><strong>{formatNumber(scenarioResponse.midpointQuantityChangePct)}%</strong></div>
            <div><span>Observation dates</span><strong>{scenarioResponse.initialObservationDate} → {scenarioResponse.newObservationDate}</strong></div>
          </div>
          <p className="data-note">
            {scenarioResponse.mode === 'HISTORICAL' ? 'Source' : 'Simulation data source'}: {scenarioResponse.dataSource}
            {' · '}{scenarioResponse.currency} · {scenarioResponse.quantityUnit}
          </p>
        </section>
      )}

      {view === 'SERIES' && response && (
        <section className="results-section" aria-labelledby="results-title" aria-live="polite">
          <div className="results-heading">
            <div>
              <p className="eyebrow">{isOverall ? 'First-to-last comparison' : 'Adjacent date comparisons'}</p>
              <h2 id="results-title">
                {isOverall ? 'Overall series elasticity' : 'Consecutive-observation elasticity'}
              </h2>
            </div>
            <div className="result-count">
              <strong>{response.results.length}</strong>
              <span>{response.results.length === 1 ? 'comparison' : 'comparisons'}</span>
            </div>
          </div>
          <div className="results-table-wrap">
            <table>
              <thead>
                <tr>
                  <th scope="col">Series</th>
                  <th scope="col">{isOverall ? 'First → last date' : 'Date interval'}</th>
                  <th scope="col">Price change</th>
                  <th scope="col">Demand change</th>
                  <th scope="col">Elasticity</th>
                  <th scope="col">Interpretation</th>
                </tr>
              </thead>
              <tbody>
                {response.results.map((result) => (
                  <tr key={`${result.seriesId}-${result.fromObservationDate}-${result.toObservationDate}`}>
                    <td>
                      <strong>{result.seriesId}</strong>
                      {result.instrumentOrSegment && <small>{result.instrumentOrSegment}</small>}
                    </td>
                    <td>{result.fromObservationDate}<span className="date-arrow"> → </span>{result.toObservationDate}</td>
                    <td>{formatNumber(result.midpointPriceChangePct)}%</td>
                    <td>{formatNumber(result.midpointQuantityChangePct)}%</td>
                    <td className="elasticity-value">{formatNumber(result.priceElasticity, 4)}</td>
                    <td><span className={`interpretation ${result.interpretation.toLowerCase().replace('_', '-')}`}>
                      {result.interpretation.replace('_', ' ')}
                    </span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <p className="data-note">
            Midpoint percentage changes; quantity is measured in {response.results[0]?.quantityUnit ?? 'the supplied unit'}.
            {response.results[0]?.sourceDataStatus && ` Source status: ${response.results[0].sourceDataStatus}.`}
          </p>
        </section>
      )}
    </div>
  )
}

export default ElasticityPage
