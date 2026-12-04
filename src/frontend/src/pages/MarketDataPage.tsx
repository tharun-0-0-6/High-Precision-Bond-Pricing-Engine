import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { bondsApi } from '../api/bonds'
import { errorMessage } from '../api/client'
import { marketApi } from '../api/market'
import PageHeader from '../components/PageHeader'
import StateMessage from '../components/StateMessage'
import type { Bond, MarketObservation, MarketObservationRequest } from '../types/api'
import { formatDate, formatNumber, todayIsoDate } from '../utils/format'

type MarketForm = {
  bondId: string
  observationDate: string
  observationTime: string
  settlementDate: string
  marketYieldDecimal: string
  observedCleanPricePer100: string
  source: string
  marketDataId: string
  dirtyPricePer100: string
  accruedInterestPer100: string
  yieldCompounding: string
  yieldFrequencyPerYear: string
  priceBasis: string
  dataStatus: string
}

const initialForm: MarketForm = {
  bondId: '',
  observationDate: todayIsoDate(),
  observationTime: '',
  settlementDate: '',
  marketYieldDecimal: '',
  observedCleanPricePer100: '',
  source: '',
  marketDataId: '',
  dirtyPricePer100: '',
  accruedInterestPer100: '',
  yieldCompounding: '',
  yieldFrequencyPerYear: '',
  priceBasis: 'CLEAN',
  dataStatus: 'OBSERVED',
}

function MarketDataPage() {
  const [bonds, setBonds] = useState<Bond[] | null>(null)
  const [observations, setObservations] = useState<MarketObservation[] | null>(null)
  const [form, setForm] = useState<MarketForm>(initialForm)
  const [loading, setLoading] = useState(true)
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const [notice, setNotice] = useState<string | null>(null)
  const fileInput = useRef<HTMLInputElement>(null)

  const loadData = useCallback(async () => {
    setLoading(true)
    setError(null)
    const [bondResult, observationResult] = await Promise.allSettled([
      bondsApi.list(),
      marketApi.list(),
    ])
    const errors: string[] = []
    if (bondResult.status === 'fulfilled') {
      setBonds(bondResult.value)
      setForm((current) => ({
        ...current,
        bondId: current.bondId || bondResult.value[0]?.bondId || '',
      }))
    } else {
      setBonds(null)
      errors.push(`Bond list unavailable: ${errorMessage(bondResult.reason)}`)
    }
    if (observationResult.status === 'fulfilled') setObservations(observationResult.value)
    else {
      setObservations(null)
      errors.push(`Observation history unavailable: ${errorMessage(observationResult.reason)}`)
    }
    setError(errors.length ? errors.join(' ') : null)
    setLoading(false)
  }, [])

  useEffect(() => { void loadData() }, [loadData])

  const bondRows = bonds ?? []
  const observationRows = observations ?? []

  function update<K extends keyof MarketForm>(key: K, value: MarketForm[K]) {
    setForm((current) => ({ ...current, [key]: value }))
    setError(null)
    setNotice(null)
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const bond = bondRows.find((item) => item.bondId === form.bondId)
    if (!bond) {
      setError('Select a bond before saving a market observation.')
      return
    }
    if (form.settlementDate && form.settlementDate < form.observationDate) {
      setError('Settlement date cannot precede the observation date.')
      return
    }
    const request: MarketObservationRequest = {
      bondId: bond.bondId,
      observationDate: form.observationDate,
      observationTime: form.observationTime || null,
      settlementDate: form.settlementDate || null,
      marketYieldDecimal: form.marketYieldDecimal,
      observedCleanPricePer100: form.observedCleanPricePer100,
      currency: bond.currency,
      source: form.source.trim(),
      marketDataId: form.marketDataId.trim() || null,
      dirtyPricePer100: form.dirtyPricePer100 || null,
      accruedInterestPer100: form.accruedInterestPer100 || null,
      yieldCompounding: form.yieldCompounding || null,
      yieldFrequencyPerYear: form.yieldFrequencyPerYear ? Number(form.yieldFrequencyPerYear) : null,
      priceBasis: form.priceBasis || null,
      dataStatus: form.dataStatus || null,
    }
    setSaving(true)
    setError(null)
    setNotice(null)
    try {
      await marketApi.create(request)
      setNotice('Market observation saved.')
      await loadData()
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setSaving(false)
    }
  }

  async function importCsv(file?: File) {
    if (!file) return
    setError(null)
    setNotice(null)
    try {
      const result = await marketApi.importCsv(file)
      const rejectionSummary = result.rejectedRows.length
        ? ` ${result.rejectedCount} row${result.rejectedCount === 1 ? '' : 's'} rejected: ` +
          result.rejectedRows.map((row) => `row ${row.rowNumber}: ${row.reason}`).join('; ')
        : ''
      setNotice(`${result.importedCount} market observation${result.importedCount === 1 ? '' : 's'} imported.${rejectionSummary}`)
      await loadData()
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      if (fileInput.current) fileInput.current.value = ''
    }
  }

  return (
    <section className="page-section">
      <PageHeader eyebrow="Market data" title="Market observations"
        description="Record sourced clean prices and yields or import a CSV. Observations are stored as historical market inputs."
        action={<>
          <input ref={fileInput} className="visually-hidden" type="file" accept=".csv,text/csv"
            aria-label="Import market observations CSV"
            onChange={(event) => void importCsv(event.target.files?.[0])} />
          <button type="button" className="button button-secondary" onClick={() => fileInput.current?.click()}>
            Import CSV
          </button>
        </>} />

      {error && <StateMessage kind="error">{error}</StateMessage>}
      {notice && <StateMessage kind="success">{notice}</StateMessage>}
      {loading && <StateMessage kind="loading">Loading market data…</StateMessage>}

      <div className="market-layout">
        <form className="form-panel" onSubmit={submit}>
          <div className="form-heading">
            <div><p className="eyebrow">Manual entry</p><h2>New observation</h2></div>
          </div>
          {bonds === null && !loading
            ? <StateMessage kind="error">The bond list could not be loaded. Confirm the backend connection.</StateMessage>
            : bondRows.length === 0 && !loading
              ? <StateMessage kind="info">Create a bond before entering a market observation.</StateMessage>
              : <div className="form-grid">
              <label className="field field-span">
                <span>Bond</span>
                <select required value={form.bondId} onChange={(event) => update('bondId', event.target.value)}>
                  {bondRows.map((bond) => <option key={bond.bondId} value={bond.bondId}>
                    {bond.bondId} · {bond.issuer} ({bond.currency})
                  </option>)}
                </select>
              </label>
              <label className="field">
                <span>Observation date</span>
                <input required type="date" value={form.observationDate}
                  onChange={(event) => update('observationDate', event.target.value)} />
              </label>
              <label className="field">
                <span>Observation time (optional)</span>
                <input type="time" value={form.observationTime}
                  onChange={(event) => update('observationTime', event.target.value)} />
              </label>
              <label className="field">
                <span>Settlement date (optional)</span>
                <input type="date" value={form.settlementDate}
                  onChange={(event) => update('settlementDate', event.target.value)} />
              </label>
              <label className="field">
                <span>Annual market yield (decimal)</span>
                <input required type="number" step="any" placeholder="0.05 = 5%"
                  value={form.marketYieldDecimal}
                  onChange={(event) => update('marketYieldDecimal', event.target.value)} />
              </label>
              <label className="field">
                <span>Observed clean price per 100</span>
                <input required type="number" min="0.00000001" step="any"
                  value={form.observedCleanPricePer100}
                  onChange={(event) => update('observedCleanPricePer100', event.target.value)} />
              </label>
              <label className="field">
                <span>Source</span>
                <input required maxLength={120} value={form.source}
                  onChange={(event) => update('source', event.target.value)} />
              </label>
              <label className="field">
                <span>Market data ID (optional)</span>
                <input maxLength={64} value={form.marketDataId}
                  onChange={(event) => update('marketDataId', event.target.value)} />
              </label>
              <label className="field">
                <span>Dirty price per 100 (optional)</span>
                <input type="number" min="0.00000001" step="any" value={form.dirtyPricePer100}
                  onChange={(event) => update('dirtyPricePer100', event.target.value)} />
              </label>
              <label className="field">
                <span>Accrued interest per 100 (optional)</span>
                <input type="number" step="any" value={form.accruedInterestPer100}
                  onChange={(event) => update('accruedInterestPer100', event.target.value)} />
              </label>
              <label className="field">
                <span>Yield compounding (optional)</span>
                <select value={form.yieldCompounding}
                  onChange={(event) => update('yieldCompounding', event.target.value)}>
                  <option value="">Not specified</option>
                  <option value="PERIODIC_NOMINAL">Periodic nominal</option>
                  <option value="CONTINUOUS">Continuous</option>
                </select>
              </label>
              <label className="field">
                <span>Yield frequency/year (optional)</span>
                <input type="number" min="1" step="1" value={form.yieldFrequencyPerYear}
                  onChange={(event) => update('yieldFrequencyPerYear', event.target.value)} />
              </label>
              <label className="field">
                <span>Price basis</span>
                <select value={form.priceBasis} onChange={(event) => update('priceBasis', event.target.value)}>
                  <option value="CLEAN">Clean</option>
                  <option value="DIRTY">Dirty</option>
                </select>
              </label>
              <label className="field">
                <span>Data status</span>
                <input maxLength={80} value={form.dataStatus}
                  onChange={(event) => update('dataStatus', event.target.value)} />
              </label>
            </div>}
          <div className="form-actions">
            <span className="field-hint">Currency is taken from the selected bond.</span>
            <button type="submit" className="button button-primary" disabled={saving || bondRows.length === 0}>
              {saving ? 'Saving…' : 'Save observation'}
            </button>
          </div>
        </form>

        <section className="panel">
          <div className="panel-heading">
            <div><p className="eyebrow">Stored inputs</p><h2>Observation history</h2></div>
            <button type="button" className="text-button" onClick={() => void loadData()}>Refresh</button>
          </div>
          {!loading && observations === null
            ? <StateMessage kind="error">Observation history is unavailable because the API request failed.</StateMessage>
            : !loading && observationRows.length === 0
              ? <StateMessage kind="empty">No market observations are available yet.</StateMessage>
            : <div className="table-scroll">
              <table className="data-table">
                <thead><tr><th>Bond</th><th>Date</th><th>Clean price / 100</th><th>Yield</th><th>Source</th></tr></thead>
                <tbody>
                  {observationRows.map((observation) => (
                    <tr key={observation.id}>
                      <td><strong>{observation.bondId}</strong><small>{observation.currency}</small></td>
                      <td>{formatDate(observation.observationDate)}</td>
                      <td>{formatNumber(observation.observedCleanPricePer100, 4)}</td>
                      <td>{formatNumber(observation.marketYieldDecimal * 100, 4)}%</td>
                      <td>{observation.source}<small>{observation.dataStatus ?? 'Status not supplied'}</small></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>}
        </section>
      </div>
    </section>
  )
}

export default MarketDataPage
