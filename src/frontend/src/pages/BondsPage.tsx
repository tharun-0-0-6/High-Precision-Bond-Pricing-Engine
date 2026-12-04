import { useCallback, useEffect, useRef, useState } from 'react'
import { bondsApi } from '../api/bonds'
import { errorMessage } from '../api/client'
import BondForm from '../components/BondForm'
import PageHeader from '../components/PageHeader'
import StateMessage from '../components/StateMessage'
import type { Bond, BondRequest } from '../types/api'
import { formatCurrency, formatDate, formatYield } from '../utils/format'

function BondsPage() {
  const [bonds, setBonds] = useState<Bond[] | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [showCreate, setShowCreate] = useState(false)
  const [editing, setEditing] = useState<Bond | null>(null)
  const [details, setDetails] = useState<Bond | null>(null)
  const [importMessage, setImportMessage] = useState<string | null>(null)
  const [busyBondId, setBusyBondId] = useState<string | null>(null)
  const fileInput = useRef<HTMLInputElement>(null)

  const loadBonds = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      setBonds(await bondsApi.list())
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { void loadBonds() }, [loadBonds])
  const bondRows = bonds ?? []

  async function saveBond(request: BondRequest) {
    if (editing) await bondsApi.update(editing.bondId, request)
    else await bondsApi.create(request)
    setEditing(null)
    setShowCreate(false)
    await loadBonds()
  }

  async function deleteBond(bond: Bond) {
    if (!window.confirm(`Delete ${bond.bondId}? Bonds with historical data cannot be deleted.`)) return
    setBusyBondId(bond.bondId)
    setError(null)
    try {
      await bondsApi.delete(bond.bondId)
      setDetails(null)
      await loadBonds()
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setBusyBondId(null)
    }
  }

  async function importCsv(file?: File) {
    if (!file) return
    setImportMessage(null)
    setError(null)
    try {
      const result = await bondsApi.importCsv(file)
      setImportMessage(`${result.importedCount} bond${result.importedCount === 1 ? '' : 's'} imported.`)
      await loadBonds()
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      if (fileInput.current) fileInput.current.value = ''
    }
  }

  return (
    <section className="page-section">
      <PageHeader eyebrow="Instrument master" title="Bond management"
        description="Maintain bond records and immutable, versioned contractual terms."
        action={<div className="header-buttons">
          <input ref={fileInput} className="visually-hidden" type="file" accept=".csv,text/csv"
            aria-label="Import bond CSV" onChange={(event) => void importCsv(event.target.files?.[0])} />
          <button type="button" className="button button-secondary" onClick={() => fileInput.current?.click()}>
            Import CSV
          </button>
          <button type="button" className="button button-primary" onClick={() => {
            setEditing(null)
            setShowCreate(true)
          }}>Create bond</button>
        </div>} />

      {error && <StateMessage kind="error">{error}</StateMessage>}
      {importMessage && <StateMessage kind="success">{importMessage}</StateMessage>}
      {loading && <StateMessage kind="loading">Loading bond register…</StateMessage>}

      <div className={showCreate || editing || details ? 'management-grid with-detail' : 'management-grid'}>
        <section className="panel">
          <div className="panel-heading">
            <div><p className="eyebrow">Register</p><h2>{loading ? '…' : bonds === null ? 'Unavailable' : `${bonds.length} instrument${bonds.length === 1 ? '' : 's'}`}</h2></div>
            <button type="button" className="text-button" onClick={() => void loadBonds()}>Refresh</button>
          </div>
          {!loading && bonds === null
            ? <StateMessage kind="error">Bond register is unavailable because the API request failed.</StateMessage>
            : !loading && bondRows.length === 0
            ? <StateMessage kind="empty">No bonds have been created. Add one or import a bond CSV.</StateMessage>
            : <div className="table-scroll">
              <table className="data-table">
                <thead><tr><th>Instrument</th><th>Issuer</th><th>Coupon</th><th>Maturity</th><th>Face value</th><th>Actions</th></tr></thead>
                <tbody>
                  {bondRows.map((bond) => (
                    <tr key={bond.bondId}>
                      <td><strong>{bond.bondId}</strong><small>{bond.instrumentIdentifier} · v{bond.termsVersion}</small></td>
                      <td>{bond.issuer}<small>{bond.currency}</small></td>
                      <td>{formatYield(bond.couponRateDecimal)}<small>{bond.couponFrequency} payments/year</small></td>
                      <td>{formatDate(bond.maturityDate)}</td>
                      <td>{formatCurrency(bond.faceValue, bond.currency)}</td>
                      <td><div className="table-actions">
                        <button className="text-button" type="button" onClick={() => setDetails(bond)}>Details</button>
                        <button className="text-button" type="button" onClick={() => {
                          setShowCreate(false)
                          setDetails(null)
                          setEditing(bond)
                        }}>Edit</button>
                        <button className="text-button text-danger" type="button"
                          disabled={busyBondId === bond.bondId} onClick={() => void deleteBond(bond)}>
                          {busyBondId === bond.bondId ? 'Deleting…' : 'Delete'}
                        </button>
                      </div></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>}
        </section>

        {(showCreate || editing) && (
          <BondForm initialBond={editing} onSubmit={saveBond}
            onCancel={() => { setShowCreate(false); setEditing(null) }}
            submitLabel={editing ? 'Save new terms version' : 'Create bond'} />
        )}
        {details && !showCreate && !editing && (
          <section className="panel detail-panel">
            <div className="panel-heading">
              <div><p className="eyebrow">Bond detail</p><h2>{details.bondId}</h2></div>
              <button type="button" className="icon-button" aria-label="Close bond details" onClick={() => setDetails(null)}>×</button>
            </div>
            <dl className="detail-list">
              <div><dt>Instrument identifier</dt><dd>{details.instrumentIdentifier}</dd></div>
              <div><dt>Issuer</dt><dd>{details.issuer}</dd></div>
              <div><dt>Current terms</dt><dd>Version {details.termsVersion}</dd></div>
              <div><dt>Face value</dt><dd>{formatCurrency(details.faceValue, details.currency)}</dd></div>
              <div><dt>Coupon</dt><dd>{formatYield(details.couponRateDecimal)} · {details.couponFrequency}/year</dd></div>
              <div><dt>Issue date</dt><dd>{formatDate(details.issueDate)}</dd></div>
              <div><dt>Maturity date</dt><dd>{formatDate(details.maturityDate)}</dd></div>
              <div><dt>Day count</dt><dd>{details.dayCountConvention}</dd></div>
              <div><dt>Business days</dt><dd>{details.businessDayConvention}</dd></div>
              <div><dt>Redemption</dt><dd>{formatCurrency(details.redemptionAmount, details.currency)}</dd></div>
              <div><dt>Principal repayment</dt><dd>{details.principalRepaymentType ?? 'Not specified'}</dd></div>
              <div><dt>Zero coupon</dt><dd>{details.zeroCoupon ? 'Yes' : 'No'}</dd></div>
              <div><dt>Terms recorded</dt><dd>{new Date(details.termsRecordedAt).toLocaleString()}</dd></div>
            </dl>
            <button className="button button-secondary" type="button" onClick={() => {
              setDetails(null)
              setEditing(details)
            }}>Edit terms</button>
          </section>
        )}
      </div>
    </section>
  )
}

export default BondsPage
