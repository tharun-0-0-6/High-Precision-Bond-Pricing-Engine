# Day-count conventions

The day-count engine is isolated in `com.bondiq.calculation.daycount`. Each
convention implements `DayCountConvention.yearFraction(startDate, endDate,
context)` and returns a `BigDecimal`. Date intervals use elapsed calendar days
from the start date up to, but not including, the end date. Null dates, null
contexts, and reversed intervals are rejected; a zero-length interval returns
zero before convention-specific context is required.

## Conventions and rules

| Class | Year-fraction calculation and date adjustments |
| --- | --- |
| `Act365FixedDayCount` | Actual elapsed days / 365, including intervals containing leap days. |
| `Act360DayCount` | Actual elapsed days / 360. |
| `ActActIsdaDayCount` | Splits at January 1 boundaries; each segment is divided by 365 or 366 according to that calendar year. |
| `ActActIcmaDayCount` | For each overlap with a supplied nominal reference coupon period, adds actual overlap days / (actual reference-period days × coupon frequency). Requires a positive frequency and ordered, non-overlapping reference periods that cover the whole non-zero accrual interval. |
| `Thirty360UsBondBasisDayCount` | Applies US 30/360 adjustments. A start day 31 becomes 30; an end day 31 becomes 30 when the adjusted start day is 30. With the end-of-month convention active, a February month-end start becomes day 30 and also changes a February month-end end to day 30. |
| `ThirtyE360EurobondDayCount` | Caps day 31 at 30 on both dates. February month-ends are not changed. |
| `ThirtyE360IsdaDayCount` | Changes a start day 31 or February month-end to 30. Changes an end day 31 to 30 and a February month-end to 30 unless that end date is the termination date. |

The adjusted 30/360 numerator is
`360 * (year2 - year1) + 30 * (month2 - month1) + (day2 - day1)`,
divided by 360. The three 30/360 classes deliberately implement separate
adjustment rules.

## Context requirements and assumptions

- ACT/ACT ICMA callers provide the nominal reference periods spanning the
  accrual interval, including the nominal periods used to prorate short or long
  stubs. The engine does not infer a bond schedule from two dates.
- For US Bond Basis, `DayCountContext.withEndOfMonthConvention(false)` disables
  the February end-of-month adjustments. When not specified, the convention is
  treated as active.
- For 30E/360 ISDA, supply the contractual termination date when the end date
  is a February month-end; otherwise the maturity exception cannot be decided.
  An end date after the supplied termination date is invalid.
- Recurring fractions are calculated with `MathContext.DECIMAL128`. Consumers
  should compare decimal results numerically, not by scale-sensitive equality.

## Reference material

The formulas and adjustments were checked against the master specification
(section 9) and OpenGamma Strata's day-count API and standard implementation:

- [OpenGamma Strata DayCount API](https://strata.opengamma.io/apidocs/com/opengamma/strata/basics/date/DayCount.html)
- [OpenGamma Strata DayCounts API](https://strata.opengamma.io/apidocs/com/opengamma/strata/basics/date/DayCounts.html)
- [OpenGamma Strata StandardDayCounts source](https://github.com/OpenGamma/Strata/blob/main/modules/basics/src/main/java/com/opengamma/strata/basics/date/StandardDayCounts.java)
