# [1] High-Precision Bond Pricing Engine
Candidate Name: [Full Name]  
Institution & Roll Identifier: [College Name | Roll Number]  
GitHub Repository Link: [Repository URL]  
Target Commit Hash: [Exact 7-to-40 character SHA]

## 1. Problem Definition
BondIQ calculates contractual cash flows and fixed-income analytics from explicit
bond terms and market inputs. It supports fixed/zero-coupon bullets, clean and dirty
prices, YTM, duration, convexity, sensitivity, elasticity, portfolios, history,
batch valuation, and CSV reports.

## 2. Solution Approach
Spring Boot REST DTOs delegate to isolated Java calculation engines; React uses
browser `fetch` and real loading/error states. CSV storage is transactional and
process-locked, retaining terms, observations, schedules, and replay inputs.
Trade-off: CSV storage provided a working dependency-light local implementation
rather than an unverified database adapter.

## 3. UI Design
Responsive application-level pages cover dashboard, bonds, terms, market data,
valuation, risk, elasticity, portfolios, and reports. Controls call working APIs.

## 4. Architecture and Mathematics
Periodic price is `sum(CF_i/(1+y/m)^(m*tau_i))`; continuous price uses
`exp(-y*tau)`. Dirty price is discounted present value; clean equals dirty minus
accrued interest; price/100 divides currency amount by face value. YTM uses
bracket-checked bisection. Risk uses Macaulay/modified duration, convexity, and
finite differences. Elasticity uses midpoint percentages:
`((Q2-Q1)/((Q1+Q2)/2))/((P2-P1)/((P1+P2)/2))`.

## 5. Invariants and Edge Cases
Explicit inputs produce repeatable outputs. Schedules are ordered, bullet principal
occurs once at maturity, every flow equals coupon plus principal, dirty equals
clean plus accrued interest, and repricing uses original conventions. Tests cover
negative/zero/reversed values, missing brackets, non-convergence, duplicates,
invalid CSV, and currency mismatches. Linked ordering replaced unordered iteration
where output order is relevant.

## 6. Benchmarks
Actual Prompt 11 calculation benchmark: Windows 11, Java 21.0.12.1, 20 processors.
1 bond/4 flows: 0 ms median; 10/40: 0 ms; 100/400: 4 ms. Method: five-run median
after warm-up, calculation only. This is not a throughput claim.

## 7. Trade-offs and Limits
BigDecimal and `HALF_UP` rounding provide financial precision; Java double is
limited to fractional discount exponentiation. CSV scales below MySQL and is the
active runtime. FX, ex-coupon, and floating-rate pricing are not implemented.
MySQL/JPA is requested by the master but incomplete in this implementation.
For 10x scale, pre-load persistence data and use bounded workers or a repository.

## 8. AI Assistance Audit
GitHub Copilot/Copilot CLI in VS Code assisted implementation and verification.
One defect was a CSV-report constructor ambiguity: Spring reported `No default
constructor found`. The obsolete constructor was removed and the suite rerun.
Docker was unavailable on the verification host, so no image build is claimed.

## Empirical Verification
Actual: `mvn test` passed 102 tests, 0 failures/errors/skips, and
`npm run build` passed. OpenGamma-equivalent and P1=100/P2=110/Q1=1000/Q2=900
elasticity cases were covered.
