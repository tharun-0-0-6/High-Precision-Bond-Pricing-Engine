export type ApiErrorResponse = {
  status: number
  error: string
  message: string
  detail: string
  path: string
  fieldErrors: Record<string, string>
}

export type Bond = {
  bondId: string
  instrumentIdentifier: string
  issuer: string
  currency: string
  termsVersion: number
  faceValue: number
  couponRateDecimal: number
  issueDate: string
  maturityDate: string
  couponFrequency: number
  dayCountConvention: string
  businessDayConvention: string
  redemptionAmount: number
  principalRepaymentType: string | null
  zeroCoupon: boolean
  termsRecordedAt: string
}

export type BondRequest = {
  bondId: string
  instrumentIdentifier: string
  issuer: string
  currency: string
  faceValue: string
  couponRateDecimal: string
  issueDate: string
  maturityDate: string
  couponFrequency: number
  dayCountConvention: string
  businessDayConvention: string
  redemptionAmount: string
  principalRepaymentType: string | null
  zeroCoupon: boolean
}

export type MarketObservation = {
  id: number
  bondId: string
  instrumentIdentifier: string
  observationDate: string
  observationTime: string | null
  marketYieldDecimal: number
  observedCleanPricePer100: number
  currency: string
  source: string
  importedAt: string
  marketDataId: string | null
  settlementDate: string | null
  dirtyPricePer100: number | null
  accruedInterestPer100: number | null
  yieldCompounding: string | null
  yieldFrequencyPerYear: number | null
  priceBasis: string | null
  dataStatus: string | null
}

export type MarketObservationRequest = {
  bondId: string
  observationDate: string
  observationTime: string | null
  settlementDate: string | null
  marketYieldDecimal: string
  observedCleanPricePer100: string
  currency: string
  source: string
  marketDataId: string | null
  dirtyPricePer100: string | null
  accruedInterestPer100: string | null
  yieldCompounding: string | null
  yieldFrequencyPerYear: number | null
  priceBasis: string | null
  dataStatus: string | null
}

export type CashFlow = {
  id: number
  bondId: string
  termsVersion: number
  periodNumber: number
  accrualStartDate: string
  accrualEndDate: string
  unadjustedPaymentDate: string
  paymentDate: string
  yearFraction: number
  couponAmount: number
  principalAmount: number
  totalAmount: number
  currency: string
}

export type Valuation = {
  valuationId: number
  bondId: string
  termsVersion: number
  marketObservationId: number | null
  valuationDate: string
  settlementDate: string
  annualYieldDecimal: number
  cleanPricePer100: number
  dirtyPricePer100: number
  accruedInterestPer100: number
  currency: string
  createdAt: string
}

export type ValuationInputs = {
  bondId: string
  termsVersion: number | null
  valuationDate: string
  settlementDate: string
  yieldCompounding: 'PERIODIC_NOMINAL' | 'CONTINUOUS'
  yieldFrequencyPerYear: number
  yieldTimeDayCountConvention: string
  yieldTimeDayCountContext?: {
    couponFrequency?: number
    referenceCouponPeriods?: { startDate: string; endDate: string }[]
    endOfMonthConvention?: boolean
    terminationDate?: string
  } | null
  scheduleOptions?: ScheduleOptions | null
  marketObservationId?: number | null
}

export type ScheduleOptions = {
  generationDirection?: 'FORWARD' | 'BACKWARD'
  firstCouponDate?: string | null
  lastCouponDate?: string | null
  firstStubType?: 'SHORT' | 'LONG'
  finalStubType?: 'SHORT' | 'LONG'
  endOfMonth?: boolean
  couponAmountMethod?: 'REGULAR_PERIOD' | 'DAY_COUNT_BASED'
  holidays?: string[]
  tradeDate?: string | null
  settlementLagBusinessDays?: number
}

export type PriceValuationResponse = {
  valuation: Valuation
  dirtyPriceAmount: number
  cleanPriceAmount: number
  accruedInterestAmount: number
}

export type YtmValuationResponse = {
  status: 'CONVERGED' | 'NOT_BRACKETED' | 'MAX_ITERATIONS'
  annualYieldDecimal: number | null
  quoteUnit: string
  targetDirtyPrice: number
  modelDirtyPrice: number | null
  pricingError: number | null
  iterations: number
  valuation: Valuation | null
}

export type RiskValuationResponse = {
  macaulayDuration: number
  modifiedDuration: number
  convexity: number
  dirtyPriceAmount: number
  dirtyPricePer100: number
  actualRepricedPriceAmount: number | null
  actualRepricedPricePer100: number | null
  derivativeStep: number | null
  yieldChange: number | null
  approximateRelativeChange: number | null
  actualRelativeChange: number | null
  approximateChangeAmount: number | null
  actualChangeAmount: number | null
  approximateChangePer100: number | null
  actualChangePer100: number | null
}

export type PortfolioHolding = {
  bondId: string
  instrumentIdentifier: string
  faceValueHeld: number
  currency: string
}

export type Portfolio = {
  id: number
  name: string
  baseCurrency: string
  description: string | null
  createdAt: string
  holdings: PortfolioHolding[]
}

export type PortfolioPositionValuation = {
  bondId: string
  faceValueHeld: number
  dirtyPricePer100: number
  marketValue: number
  currency: string
  valuationId: number
  valuationDate: string
  modifiedDuration: number | null
}

export type PortfolioValuation = {
  portfolioId: number
  baseCurrency: string
  asOfDate: string
  totalMarketValue: number
  portfolioModifiedDuration: number | null
  positions: PortfolioPositionValuation[]
}

export type ImportResult = {
  importedCount: number
  rejectedCount: number
  importedRows: { rowNumber: number; identifier: string }[]
  rejectedRows: { rowNumber: number; reason: string }[]
}

export type ElasticityInterpretation = 'ELASTIC' | 'INELASTIC' | 'UNIT_ELASTIC'
export type ElasticityCalculationMode = 'CONSECUTIVE_OBSERVATIONS' | 'OVERALL_SERIES'

export type ElasticityResult = {
  seriesId: string
  instrumentOrSegment: string | null
  fromObservationDate: string
  toObservationDate: string
  price1: number
  price2: number
  quantity1: number
  quantity2: number
  midpointPriceChangePct: number
  midpointQuantityChangePct: number
  priceElasticity: number
  interpretation: ElasticityInterpretation
  currency: string
  quantityUnit: string
  sourceDataStatus: string | null
  calculationMode: ElasticityCalculationMode
}

export type ElasticityCalculationResponse = {
  mode: ElasticityCalculationMode
  results: ElasticityResult[]
}

export type ElasticityScenarioResponse = {
  instrumentIdentifier: string
  initialObservationDate: string
  newObservationDate: string
  initialPrice: number
  newPrice: number
  initialQuantity: number
  newQuantity: number
  midpointPriceChangePct: number
  midpointQuantityChangePct: number
  priceElasticity: number
  interpretation: ElasticityInterpretation
  currency: string
  quantityUnit: string
  dataSource: string
  mode: 'HISTORICAL' | 'SIMULATION'
  resultLabel: string
}
