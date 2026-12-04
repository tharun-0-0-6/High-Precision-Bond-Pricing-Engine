import type { Bond, ScheduleOptions, ValuationInputs } from '../types/api'
import { todayIsoDate } from '../utils/format'

export type ValuationFormValues = {
  bondId: string
  termsVersion: string
  valuationDate: string
  settlementDate: string
  yieldCompounding: 'PERIODIC_NOMINAL' | 'CONTINUOUS'
  yieldFrequencyPerYear: string
  yieldTimeDayCountConvention: string
  generationDirection: 'FORWARD' | 'BACKWARD'
  firstCouponDate: string
  lastCouponDate: string
  firstStubType: 'SHORT' | 'LONG'
  finalStubType: 'SHORT' | 'LONG'
  endOfMonth: boolean
  couponAmountMethod: 'REGULAR_PERIOD' | 'DAY_COUNT_BASED'
  tradeDate: string
  settlementLagBusinessDays: string
  holidays: string
}

export function initialValuationForm(bond?: Bond): ValuationFormValues {
  const today = todayIsoDate()
  return {
    bondId: bond?.bondId ?? '',
    termsVersion: bond ? String(bond.termsVersion) : '',
    valuationDate: today,
    settlementDate: today,
    yieldCompounding: 'PERIODIC_NOMINAL',
    yieldFrequencyPerYear: String(bond?.couponFrequency ?? 2),
    yieldTimeDayCountConvention: bond?.dayCountConvention ?? 'ACT_ACT_ICMA',
    generationDirection: 'BACKWARD',
    firstCouponDate: '',
    lastCouponDate: '',
    firstStubType: 'SHORT',
    finalStubType: 'SHORT',
    endOfMonth: false,
    couponAmountMethod: 'REGULAR_PERIOD',
    tradeDate: '',
    settlementLagBusinessDays: '',
    holidays: '',
  }
}

export function toValuationInputs(values: ValuationFormValues): ValuationInputs {
  const scheduleOptions: ScheduleOptions = {
    generationDirection: values.generationDirection,
    firstCouponDate: values.firstCouponDate || null,
    lastCouponDate: values.lastCouponDate || null,
    firstStubType: values.firstStubType,
    finalStubType: values.finalStubType,
    endOfMonth: values.endOfMonth,
    couponAmountMethod: values.couponAmountMethod,
    holidays: values.holidays.split(',').map((date) => date.trim()).filter(Boolean),
    tradeDate: values.tradeDate || null,
    settlementLagBusinessDays: values.settlementLagBusinessDays
      ? Number(values.settlementLagBusinessDays)
      : undefined,
  }
  return {
    bondId: values.bondId,
    termsVersion: values.termsVersion ? Number(values.termsVersion) : null,
    valuationDate: values.valuationDate,
    settlementDate: values.settlementDate,
    yieldCompounding: values.yieldCompounding,
    yieldFrequencyPerYear: Number(values.yieldFrequencyPerYear),
    yieldTimeDayCountConvention: values.yieldTimeDayCountConvention,
    scheduleOptions,
  }
}

type ValuationInputsFormProps = {
  bonds: Bond[]
  values: ValuationFormValues
  onChange: (values: ValuationFormValues) => void
}

function ValuationInputsForm({ bonds, values, onChange }: ValuationInputsFormProps) {
  function update<K extends keyof ValuationFormValues>(key: K, value: ValuationFormValues[K]) {
    onChange({ ...values, [key]: value })
  }

  function selectBond(bondId: string) {
    const bond = bonds.find((item) => item.bondId === bondId)
    if (!bond) return update('bondId', bondId)
    onChange({
      ...values,
      bondId,
      termsVersion: String(bond.termsVersion),
      yieldFrequencyPerYear: String(bond.couponFrequency),
      yieldTimeDayCountConvention: bond.dayCountConvention,
    })
  }

  return (
    <div className="form-grid">
      <label className="field field-span">
        <span>Bond</span>
        <select required value={values.bondId} onChange={(event) => selectBond(event.target.value)}>
          <option value="">Select a bond</option>
          {bonds.map((bond) => <option key={bond.bondId} value={bond.bondId}>
            {bond.bondId} · {bond.issuer} · terms v{bond.termsVersion}
          </option>)}
        </select>
      </label>
      <label className="field">
        <span>Terms version</span>
        <input required type="number" min="1" step="1" value={values.termsVersion}
          onChange={(event) => update('termsVersion', event.target.value)} />
      </label>
      <label className="field">
        <span>Yield convention</span>
        <select value={values.yieldCompounding}
          onChange={(event) => update('yieldCompounding', event.target.value as ValuationFormValues['yieldCompounding'])}>
          <option value="PERIODIC_NOMINAL">Periodic nominal</option>
          <option value="CONTINUOUS">Continuous</option>
        </select>
      </label>
      <label className="field">
        <span>Valuation date</span>
        <input required type="date" value={values.valuationDate}
          onChange={(event) => update('valuationDate', event.target.value)} />
      </label>
      <label className="field">
        <span>Settlement date</span>
        <input required type="date" value={values.settlementDate}
          onChange={(event) => update('settlementDate', event.target.value)} />
      </label>
      <label className="field">
        <span>Yield frequency / year</span>
        <input required type="number" min="1" step="1" value={values.yieldFrequencyPerYear}
          onChange={(event) => update('yieldFrequencyPerYear', event.target.value)} />
      </label>
      <label className="field">
        <span>Yield time day-count</span>
        <select value={values.yieldTimeDayCountConvention}
          onChange={(event) => update('yieldTimeDayCountConvention', event.target.value)}>
          <option value="ACT_365_FIXED">ACT/365 Fixed</option>
          <option value="ACT_360">ACT/360</option>
          <option value="ACT_ACT_ISDA">ACT/ACT ISDA</option>
          <option value="ACT_ACT_ICMA">ACT/ACT ICMA</option>
          <option value="THIRTY_360_US">30/360 US Bond Basis</option>
          <option value="THIRTY_E_360">30E/360 Eurobond</option>
          <option value="THIRTY_E_360_ISDA">30E/360 ISDA</option>
        </select>
      </label>
      <details className="field-span schedule-options">
        <summary>Optional schedule and settlement conventions</summary>
        <div className="form-grid">
          <label className="field">
            <span>Schedule generation</span>
            <select value={values.generationDirection}
              onChange={(event) => update('generationDirection', event.target.value as ValuationFormValues['generationDirection'])}>
              <option value="BACKWARD">Backward from maturity</option>
              <option value="FORWARD">Forward from issue</option>
            </select>
          </label>
          <label className="field">
            <span>Coupon amount method</span>
            <select value={values.couponAmountMethod}
              onChange={(event) => update('couponAmountMethod', event.target.value as ValuationFormValues['couponAmountMethod'])}>
              <option value="REGULAR_PERIOD">Regular period</option>
              <option value="DAY_COUNT_BASED">Day-count based</option>
            </select>
          </label>
          <label className="field">
            <span>First coupon date (optional)</span>
            <input type="date" value={values.firstCouponDate}
              onChange={(event) => update('firstCouponDate', event.target.value)} />
          </label>
          <label className="field">
            <span>Last coupon date (optional)</span>
            <input type="date" value={values.lastCouponDate}
              onChange={(event) => update('lastCouponDate', event.target.value)} />
          </label>
          <label className="field">
            <span>First stub type</span>
            <select value={values.firstStubType}
              onChange={(event) => update('firstStubType', event.target.value as ValuationFormValues['firstStubType'])}>
              <option value="SHORT">Short</option>
              <option value="LONG">Long</option>
            </select>
          </label>
          <label className="field">
            <span>Final stub type</span>
            <select value={values.finalStubType}
              onChange={(event) => update('finalStubType', event.target.value as ValuationFormValues['finalStubType'])}>
              <option value="SHORT">Short</option>
              <option value="LONG">Long</option>
            </select>
          </label>
          <label className="field">
            <span>Trade date (optional)</span>
            <input type="date" value={values.tradeDate}
              onChange={(event) => update('tradeDate', event.target.value)} />
          </label>
          <label className="field">
            <span>Settlement lag business days</span>
            <input type="number" min="0" step="1" value={values.settlementLagBusinessDays}
              onChange={(event) => update('settlementLagBusinessDays', event.target.value)} />
          </label>
          <label className="field field-span">
            <span>Holiday dates (comma-separated, optional)</span>
            <input placeholder="2026-01-01, 2026-12-25" value={values.holidays}
              onChange={(event) => update('holidays', event.target.value)} />
          </label>
          <label className="checkbox-field">
            <input type="checkbox" checked={values.endOfMonth}
              onChange={(event) => update('endOfMonth', event.target.checked)} />
            <span>End-of-month schedule</span>
          </label>
        </div>
      </details>
    </div>
  )
}

export default ValuationInputsForm
