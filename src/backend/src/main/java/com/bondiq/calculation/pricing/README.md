# Bond pricing calculation

`BondPricingEngine` prices the cash flows supplied by `CashFlowScheduleEngine`. Its request explicitly includes bond terms, the generated schedule, settlement date, decimal annual yield, yield compounding/frequency, yield-time day-count convention and context, and the coupon schedule's end-of-month setting.

Only scheduled payments with an adjusted payment date after settlement are discounted. Periodic nominal compounding uses

`DF = (1 + y / m)^(-m * tau)`,

and continuous compounding uses

`DF = exp(-y * tau)`.

`tau` is calculated from settlement to the adjusted payment date using the request's yield-time convention. Coupon accrual uses the bond's day-count convention, the actual coupon-period fraction and its reference periods:

`AI = coupon * accruedYearFraction / fullCouponPeriodYearFraction`.

The result reports dirty price, clean price, and accrued interest as both currency amounts and prices per 100 of face value. Clean price is the rounded dirty amount less rounded accrued interest, preserving `dirty = clean + accrued` at the output precision.

Calculation uses `MathContext.DECIMAL128`; returned monetary amounts and prices per 100 are rounded to 8 decimal places using `HALF_UP`. The final discount factor requires fractional powers/exponentials, which Java's standard library exposes as `double`; that dimensionless factor is converted to `BigDecimal` before any cash-flow multiplication or monetary summation. Each result also retains unrounded discounted cash-flow present values and times for the risk calculations. Strata quotes are decimal price ratios; this module's price per 100 is divided by 100 to compare those values.

## Yield to maturity

`YieldToMaturitySolver` uses bisection on the same `BondPricingEngine` and cash-flow schedule. Its request makes the observed price type (clean or dirty), quote unit (currency amount or price per 100), lower and upper yield bounds, absolute price tolerance, and maximum iteration count explicit. A clean quote is converted to dirty by adding accrued interest in the same quote unit. The function must have opposite signs at the bounds; otherwise the result is `NOT_BRACKETED`. A successful root is returned only with `CONVERGED`. `MAX_ITERATIONS` and `NOT_BRACKETED` results contain no yield, so a failed solve cannot be mistaken for a valid YTM. The result includes a signed model-minus-target pricing error when a candidate was evaluated.

## Duration, convexity, and sensitivity

Macaulay duration is the present-value-weighted mean settlement-to-payment time over future scheduled cash flows. For periodic nominal compounding, modified duration is `D_Mac / (1 + y/m)` and convexity is the weighted sum of `tau * (tau + 1/m) / (1 + y/m)^2`. For continuous compounding, modified duration is Macaulay duration and convexity is the present-value-weighted `tau^2`.

`calculateWithFiniteDifferences` uses the actual pricing function and the central first- and second-derivative definitions. Its default decimal yield step is `0.0001`; callers may supply a positive explicit step. Derivatives use the unrounded present-value sum from the priced cash flows to limit output-rounding noise. Tests compare results at the default step and `0.0005` for numerical stability.

Price sensitivity reports the second-order duration/convexity approximation and actual repricing separately. Yield changes are decimal amounts (for example, `0.01` is one percentage point). Both currency-amount and per-100 changes are returned.

Ex-coupon treatment is not implemented. Accrued-interest results do not model ex-coupon periods.

## Reference checks

- [OpenGamma Strata fixed-coupon bond pricer](https://strata.opengamma.io/apidocs/com/opengamma/strata/pricer/bond/DiscountingFixedCouponBondProductPricer.html) documents dirty-price-from-yield, accrued interest, and clean/dirty conversion.
- [OpenGamma Strata yield convention](https://strata.opengamma.io/apidocs/com/opengamma/strata/product/bond/FixedCouponBondYieldConvention.html) explains that accrued interest and yield pricing depend on the selected convention.
- [OpenGamma Strata pricer source](https://github.com/OpenGamma/Strata/blob/main/modules/pricer/src/main/java/com/opengamma/strata/pricer/bond/DiscountingFixedCouponBondProductPricer.java) is the implementation reference. Strata itself is not a runtime dependency.

Tests check the master-spec periodic and continuous formulas. A regular, unadjusted two-year semiannual bond (face 100, coupon 8.5%, yield 7%) is priced at 102.75480941 per 100, matching Strata's standard periodic fixed-coupon pricing formula after converting its decimal price ratio to per-100 units; the bisection solver recovers 7%. A separate par test checks that coupon equal to yield returns par. These are formula/reference comparisons, not execution of Strata. Strata is not a runtime dependency. This module does not claim support for Strata-specific ex-coupon or regional yield conventions beyond the explicitly configured compounding and day-count inputs.
