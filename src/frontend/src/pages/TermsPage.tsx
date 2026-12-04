import { useCallback, useEffect, useState } from 'react'
import { bondsApi } from '../api/bonds'
import { errorMessage } from '../api/client'
import BondForm from '../components/BondForm'
import PageHeader from '../components/PageHeader'
import StateMessage from '../components/StateMessage'
import type { Bond, BondRequest } from '../types/api'

function TermsPage() {
  const [bonds, setBonds] = useState<Bond[]>([])
  const [selectedId, setSelectedId] = useState('')
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState<string | null>(null)
  const [savedVersion, setSavedVersion] = useState<number | null>(null)

  const loadBonds = useCallback(async () => {
    setLoading(true)
    setError(null)
    try {
      const results = await bondsApi.list()
      setBonds(results)
      setSelectedId((current) => results.some((bond) => bond.bondId === current)
        ? current
        : results[0]?.bondId ?? '')
    } catch (cause) {
      setError(errorMessage(cause))
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { void loadBonds() }, [loadBonds])

  const selectedBond = bonds.find((bond) => bond.bondId === selectedId) ?? null

  async function saveTerms(request: BondRequest) {
    if (!selectedBond) return
    const updated = await bondsApi.update(selectedBond.bondId, request)
    setSavedVersion(updated.termsVersion)
    await loadBonds()
  }

  return (
    <section className="page-section">
      <PageHeader eyebrow="Contractual configuration" title="Term sheets"
        description="Review or revise the current terms. Updates are saved as new terms versions, preserving valuation history." />

      {error && <StateMessage kind="error">{error}</StateMessage>}
      {savedVersion !== null && <StateMessage kind="success">
        Terms saved as version {savedVersion}. Previous terms remain available for historical valuations.
      </StateMessage>}
      {loading && <StateMessage kind="loading">Loading instrument terms…</StateMessage>}
      {!loading && bonds.length === 0 && !error && (
        <StateMessage kind="empty">Create a bond before configuring its term sheet.</StateMessage>
      )}

      {bonds.length > 0 && (
        <>
          <section className="panel selector-panel">
            <label className="field">
              <span>Select bond</span>
              <select value={selectedId} onChange={(event) => {
                setSelectedId(event.target.value)
                setSavedVersion(null)
              }}>
                {bonds.map((bond) => (
                  <option key={bond.bondId} value={bond.bondId}>
                    {bond.bondId} · {bond.issuer} · terms v{bond.termsVersion}
                  </option>
                ))}
              </select>
            </label>
            <p className="field-hint">Saved valuations retain the exact terms version used at calculation time.</p>
          </section>
          {selectedBond && <BondForm key={selectedBond.bondId} initialBond={selectedBond}
            onSubmit={saveTerms} submitLabel="Save new terms version" lockIdentity />}
        </>
      )}
    </section>
  )
}

export default TermsPage
