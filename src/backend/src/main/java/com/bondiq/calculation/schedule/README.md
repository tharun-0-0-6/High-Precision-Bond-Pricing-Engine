# Cash-flow schedule engine

`CashFlowScheduleEngine` is a calculation-layer component. It accepts
`BondScheduleTerms` and explicit `ScheduleOptions`, uses the selected
`DayCountConvention`, and returns an immutable `GeneratedCashFlowSchedule`.
It does not persist flows or depend on a REST controller.

## Contract inputs and schedule rules

- Coupon frequency is annual, semiannual, quarterly, or monthly (`1`, `2`, `4`,
  or `12` payments per year).
- If neither coupon date is supplied, `ScheduleGenerationDirection` selects
  the anchor: issue date for forward generation, maturity date for backward
  generation. `firstCouponDate` explicitly anchors forward generation;
  `lastCouponDate` explicitly anchors backward generation. If both are given,
  the first date anchors forward generation and the last date must align with
  that coupon grid.
- Coupon dates are generated from the unadjusted anchor. With EOM enabled, an
  anchor that is month-end remains month-end. Short stubs are retained; a long
  first or final stub merges its adjacent regular period by removing the
  intervening coupon boundary.
- Accrual dates are never changed by business-day adjustment. The unadjusted
  payment date is the accrual end date; the selected business-day convention
  produces the adjusted payment date. Duplicate or non-chronological adjusted
  dates are rejected.
- `HolidayCalendar` explicitly configures holiday dates and weekend days.
  `weekendsOnly()` is a convenience calendar, not a representation of a
  complete market holiday calendar.
- Settlement lag advances an optional trade date by that many business days
  using the same calendar. It produces `settlementDate` on the schedule result
  and does not shift accrual or payment dates.

## Coupon and principal calculations

`CouponAmountMethod.REGULAR_PERIOD` uses
`faceValue × annualCouponRate / couponFrequency` and rejects irregular stub
periods. `DAY_COUNT_BASED` uses
`faceValue × annualCouponRate × yearFraction`, including for regular periods.
The default is `DAY_COUNT_BASED`.

The day-count fraction is calculated for each unadjusted accrual interval. For
ACT/ACT ICMA, nominal reference coupon periods are generated around the schedule
anchor and each flow retains the reference periods overlapping its accrual
interval. This supports short and long stubs without treating the stub itself
as a regular reference period.

The bond's `redemptionAmount` is emitted once, on the period ending at
maturity. Each flow's total is the exact sum of coupon and principal. Monetary
values are not rounded by this calculation layer.

## Verification scope

`tests/unit/schedule/CashFlowScheduleEngineTest.java` covers supported
frequencies, first/final short and long stubs, explicit coupon dates, EOM,
ACT/ACT ICMA stub references, coupon formulas, all five business-day
conventions, explicit holidays, settlement lag, payment-date uniqueness, and
maturity principal invariants.
