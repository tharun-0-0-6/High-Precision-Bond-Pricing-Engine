# [1] High-Precision Bond Pricing Engine

- Candidate Name: Tharunkkumar V & High-Precision Bond Pricing Engine
- Institution & Roll Identifier: CEG, Anna University | 2023103040
- GitHub Repository Link: https://github.com/tharun-0-0-6/High-Precision-Bond-Pricing-Engine
- Target Commit Hash: [Fill in with the frozen 7-to-40 character SHA]

## 1. Problem Definition

BondIQ calculates contractual cash flows and fixed-income analytics from
explicit bond terms and market inputs. It supports fixed-rate and zero-coupon
bullet bonds, day-count conventions, clean and dirty prices, yield to maturity,
duration, convexity, sensitivity, price elasticity, portfolios, batch
valuation, history, and CSV reports.

## 2. Solution Approach

The React interface calls a Spring Boot REST API. Controllers validate request
DTOs and delegate to application services and isolated calculation engines.
CSV-backed persistence stores bonds, terms, market observations, valuations,
portfolios, and reports. The trade-off is a dependency-light local
implementation rather than an incomplete MySQL/JPA adapter.

## 3. User Interface

The interface provides dashboard, bond, terms, market-data, valuation, risk,
elasticity, portfolio, and report pages. Forms call the API and display
loading, validation, and error states.

## 4. Architecture and Mathematics

For periodic compounding, price is
`sum(CF_i/(1+y/m)^(m*tau_i))`; for continuous compounding it is
`sum(CF_i*exp(-y*tau_i))`. Dirty price is discounted present value; clean price
equals dirty price minus accrued interest. YTM uses bracket-checked bisection.
Risk analytics include Macaulay and modified duration, convexity, and finite
differences. Elasticity uses midpoint percentage changes. Monetary calculations
use `BigDecimal` with explicit rounding; discount exponents use Java `double`.

## 5. Invariants and Edge Conditions

Tests cover deterministic repricing, ordered schedules, principal paid once at
maturity, coupon/principal cash-flow totals, clean/dirty price reconciliation,
day-count conventions, yield-bracket failures, invalid and duplicate CSV rows,
persistence locking, and portfolio currency mismatches. The performance test
also evaluates generated varied workloads up to 1,000 bonds rather than
repeating one fixture. The suite contains 102 tests; the recorded `mvn test`
run passed with no failures, errors, or skips.

## 6. Benchmarks and Execution

The batch benchmark ran on Windows 11 amd64, Java 21.0.12.1, with 20
processors. It deterministically generates differing maturities, face values,
coupon rates, yields, and annual/semiannual/quarterly frequencies. After JVM
warm-up, five-run medians were 35 ms for 100 bonds/1,279 flows and 251 ms for
1,000 bonds/12,829 flows. Measurements include schedule generation and pricing,
exclude persistence, and are not throughput guarantees. The Docker image is built and tested by GitHub Actions before timed evaluation.
The evaluation command pulls and starts the published image rather than
compiling source during the timed run. Cold source builds exceeded 180 seconds
on the development network; the prebuilt-image path avoids that compilation
and base-image build work during evaluation. Pull duration still depends on the
evaluator's registry connection.

## 7. Trade-Offs and Limits

Financial precision and explicit conventions are prioritized over floating
point throughput. CSV storage is suitable for the local challenge workload but
does not scale like a database. FX conversion, ex-coupon treatment, and full
floating-rate pricing are not implemented. At 10x throughput, persistence and
CSV locking need replacement with a database and bounded concurrent workers.

## 8. AI Assistance Audit

GitHub Copilot/Copilot CLI in VS Code assisted development and verification.
[Confirm and add any other LLM engines or AI coding tools used.] One diagnosed
issue was a CSV-report constructor ambiguity that caused Spring to report `No default constructor found`; removing the obsolete constructor resolved it, and
the backend test suite was rerun.

## Empirical Verification

`mvn test` passed 102 tests. `npm run build` passed. A prior local Docker
Compose build and app startup succeeded with sample data; that cached build
took under 3 minutes. GitHub Actions completed successfully for commit
`5f25e859eaa827f273ff8be9eb6f04cd1b9514b2`, and its GHCR package is public.
The commit-tagged and `latest` registry manifests were verified anonymously.
A full cold Docker pull on the evaluator network has not been timed.
