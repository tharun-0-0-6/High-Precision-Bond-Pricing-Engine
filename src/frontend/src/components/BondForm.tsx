import { useEffect, useState, type FormEvent } from 'react'
import type { Bond, BondRequest } from '../types/api'
import StateMessage from './StateMessage'

type BondFormProps = {
  initialBond?: Bond | null
  onSubmit: (request: BondRequest) => Promise<void>
  onCancel?: () => void
  submitLabel?: string
  lockIdentity?: boolean
}

type BondFormState = BondRequest

const emptyForm: BondFormState = {
  bondId: '',
  instrumentIdentifier: '',
  issuer: '',
  currency: 'USD',
  faceValue: '',
  couponRateDecimal: '',
  issueDate: '',
  maturityDate: '',
  couponFrequency: 2,
  dayCountConvention: 'ACT_ACT_ICMA',
  businessDayConvention: 'FOLLOWING',
  redemptionAmount: '',
  principalRepaymentType: 'BULLET',
  zeroCoupon: false,
}

function fromBond(bond: Bond): BondFormState {
  return {
    bondId: bond.bondId,
    instrumentIdentifier: bond.instrumentIdentifier,
    issuer: bond.issuer,
    currency: bond.currency,
    faceValue: String(bond.faceValue),
    couponRateDecimal: String(bond.couponRateDecimal),
    issueDate: bond.issueDate,
    maturityDate: bond.maturityDate,
    couponFrequency: bond.couponFrequency,
    dayCountConvention: bond.dayCountConvention,
    businessDayConvention: bond.businessDayConvention,
    redemptionAmount: String(bond.redemptionAmount),
    principalRepaymentType: bond.principalRepaymentType ?? 'BULLET',
    zeroCoupon: bond.zeroCoupon,
  }
}

function BondForm({
  initialBond = null,
  onSubmit,
  onCancel,
  submitLabel = 'Save bond',
  lockIdentity = false,
}: BondFormProps) {
  const [values, setValues] = useState<BondFormState>(
    initialBond ? fromBond(initialBond) : emptyForm,
  )
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState<string | null>(null)

  useEffect(() => {
    setValues(initialBond ? fromBond(initialBond) : emptyForm)
    setError(null)
  }, [initialBond])

  function update<K extends keyof BondFormState>(key: K, value: BondFormState[K]) {
    setValues((current) => ({ ...current, [key]: value }))
    setError(null)
  }

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (values.issueDate >= values.maturityDate) {
      setError('Maturity date must be later than issue date.')
      return
    }
    if (!/^[A-Z]{3}$/.test(values.currency)) {
      setError('Enter a three-letter uppercase currency code.')
      return
    }
    setSaving(true)
    setError(null)
    try {
      await onSubmit(values)
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : 'Bond could not be saved.')
    } finally {
      setSaving(false)
    }
  }

  return (
    <form className="form-panel" onSubmit={submit}>
      <div className="form-heading">
        <div>
          <p className="eyebrow">{initialBond ? `Terms version ${initialBond.termsVersion}` : 'New instrument'}</p>
          <h2>{initialBond ? 'Configure bond terms' : 'Create bond'}</h2>
        </div>
      </div>
      {error && <StateMessage kind="error">{error}</StateMessage>}
      <div className="form-grid">
        <label className="field">
          <span>Bond ID</span>
          <input required maxLength={64} value={values.bondId} disabled={lockIdentity || Boolean(initialBond)}
            onChange={(event) => update('bondId', event.target.value)} />
        </label>
        <label className="field">
          <span>Instrument identifier</span>
          <input required maxLength={64} value={values.instrumentIdentifier} disabled={lockIdentity}
            onChange={(event) => update('instrumentIdentifier', event.target.value)} />
        </label>
        <label className="field">
          <span>Issuer</span>
          <input required maxLength={160} value={values.issuer}
            onChange={(event) => update('issuer', event.target.value)} />
        </label>
        <label className="field">
          <span>Currency (ISO 4217)</span>
          <input required maxLength={3} minLength={3} pattern="[A-Z]{3}" value={values.currency}
            disabled={lockIdentity}
            onChange={(event) => update('currency', event.target.value.toUpperCase())} />
        </label>
        <label className="field">
          <span>Face value</span>
          <input required type="number" min="0.00000001" step="any" value={values.faceValue}
            onChange={(event) => update('faceValue', event.target.value)} />
        </label>
        <label className="field">
          <span>Annual coupon rate (decimal)</span>
          <input required type="number" min="0" step="any" placeholder="0.05 = 5%"
            value={values.couponRateDecimal}
            onChange={(event) => {
              const couponRateDecimal = event.target.value
              setValues((current) => ({
                ...current,
                couponRateDecimal,
                zeroCoupon: couponRateDecimal === '0',
              }))
              setError(null)
            }} />
        </label>
        <label className="field">
          <span>Issue date</span>
          <input required type="date" value={values.issueDate}
            onChange={(event) => update('issueDate', event.target.value)} />
        </label>
        <label className="field">
          <span>Maturity date</span>
          <input required type="date" value={values.maturityDate}
            onChange={(event) => update('maturityDate', event.target.value)} />
        </label>
        <label className="field">
          <span>Coupon frequency</span>
          <select value={values.couponFrequency}
            onChange={(event) => update('couponFrequency', Number(event.target.value))}>
            <option value={1}>Annual</option>
            <option value={2}>Semiannual</option>
            <option value={4}>Quarterly</option>
            <option value={12}>Monthly</option>
          </select>
        </label>
        <label className="field">
          <span>Day-count convention</span>
          <select value={values.dayCountConvention}
            onChange={(event) => update('dayCountConvention', event.target.value)}>
            <option value="ACT_365_FIXED">ACT/365 Fixed</option>
            <option value="ACT_360">ACT/360</option>
            <option value="ACT_ACT_ISDA">ACT/ACT ISDA</option>
            <option value="ACT_ACT_ICMA">ACT/ACT ICMA</option>
            <option value="THIRTY_360_US">30/360 US Bond Basis</option>
            <option value="THIRTY_E_360">30E/360 Eurobond</option>
            <option value="THIRTY_E_360_ISDA">30E/360 ISDA</option>
          </select>
        </label>
        <label className="field">
          <span>Business-day convention</span>
          <select value={values.businessDayConvention}
            onChange={(event) => update('businessDayConvention', event.target.value)}>
            <option value="FOLLOWING">Following</option>
            <option value="MODIFIED_FOLLOWING">Modified following</option>
            <option value="PRECEDING">Preceding</option>
            <option value="MODIFIED_PRECEDING">Modified preceding</option>
            <option value="UNADJUSTED">Unadjusted</option>
          </select>
        </label>
        <label className="field">
          <span>Redemption amount (currency)</span>
          <input required type="number" min="0.00000001" step="any" value={values.redemptionAmount}
            onChange={(event) => update('redemptionAmount', event.target.value)} />
        </label>
        <label className="field">
          <span>Principal repayment type</span>
          <select value={values.principalRepaymentType ?? 'BULLET'}
            onChange={(event) => update('principalRepaymentType', event.target.value)}>
            <option value="BULLET">Bullet at maturity</option>
          </select>
        </label>
        <label className="checkbox-field">
          <input type="checkbox" checked={values.zeroCoupon}
            onChange={(event) => {
              const zeroCoupon = event.target.checked
              setValues((current) => ({
                ...current,
                zeroCoupon,
                couponRateDecimal: zeroCoupon ? '0' : current.couponRateDecimal === '0' ? '' : current.couponRateDecimal,
              }))
            }} />
          <span>Zero-coupon bond</span>
        </label>
      </div>
      <div className="form-actions">
        {onCancel && <button className="button button-secondary" type="button" onClick={onCancel}>Cancel</button>}
        <button className="button button-primary" type="submit" disabled={saving}>
          {saving ? 'Saving…' : submitLabel}
        </button>
      </div>
    </form>
  )
}

export default BondForm
