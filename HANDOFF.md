# BondIQ project handoff

## Current status

Prompts 1–9 are implemented: project setup, day-count conventions, cash-flow
schedules, bond pricing, yield/risk analytics, price elasticity of demand,
CSV-backed persistence with reproducible valuation inputs, REST APIs, and the
React analytics frontend. Backend APIs use DTO validation and consistent
errors. The supplied BondIQ CSV imports and historical series analyses remain
available.

## Completed implementation

- Spring Boot 3 / Java 21 backend in `src/backend`; React, TypeScript, and Vite
  frontend in `src/frontend`. CSV storage is configured through
  `BONDIQ_DATA_DIR`; Maven discovers test sources from `tests/`.
- Day-count support includes ACT/ACT ISDA and ICMA, ACT/365 Fixed, ACT/360,
  US Bond Basis 30/360, Eurobond 30E/360, and ISDA 30E/360.
- Cash-flow schedules cover annual, semiannual, quarterly, and monthly
  frequencies, schedule anchors, stubs, EOM, business-day adjustments, and
  settlement lag.
- Bond pricing covers dirty/clean prices, accrued interest, zero-coupon and
  fixed-rate bonds, periodic and continuous compounding, and per-100 prices.
- Yield/risk analytics include bracket-checked bisection YTM, Macaulay and
  modified duration, convexity, and approximate versus actual price sensitivity.
- CSV import supports the supplied BondIQ sample headers and preserves
  elasticity observations grouped by `series_id`, without linking them to bonds.
- `POST /api/elasticity/calculate` defaults to `CONSECUTIVE_OBSERVATIONS` and
  also supports `OVERALL_SERIES`; requests may include an optional `seriesId`.
  The service uses the midpoint formula, sorts by date, validates missing or
  insufficient observations, duplicate dates, incompatible currencies/units,
  and undefined zero-change cases. Invalid calculations return descriptive
  HTTP 400 responses.
- `POST /api/elasticity/calculate-pair` accepts a historical pair with an
  instrument identifier, dates, prices, quantities, currency, quantity unit,
  and required source. `POST /api/elasticity/simulate` accepts hypothetical
  values and labels them exactly `Illustrative simulation — not observed
  market behaviour.` Simulated source is `USER_SUPPLIED_ASSUMPTIONS`.
- Pair calculations preserve the elasticity sign, reject non-positive prices,
  same/reversed dates, and zero price-change denominators; zero quantity change
  returns zero elasticity. Historical series reject mixed explicit bond
  identifiers, currencies, or quantity units.
- The frontend separates historical pair calculations, simulations, and
  imported-series analysis (consecutive pairs or first-to-last).
- Persistence retains all eight specified logical entity types. `Bond` owns
  immutable, numbered `BondTerms` versions; `CashFlow` and `Valuation` refer to
  the exact terms version; `Valuation` may also reference its source market
  observation. Portfolio and portfolio-bond records preserve holdings without
  duplicating bond terms.
- `CsvStorageService` loads and persists application data using the six
  supplied source tables plus supplemental `bond_metadata.csv`,
  `bond_terms_history.csv`, `market_observation_metadata.csv`,
  `elasticity_metadata.csv`, `valuation_metadata.csv`, and `cashflows.csv`.
  The expected elasticity results file remains a read-only test fixture.
  Existing supplied files are header-validated and left unchanged on startup.
- CSV mutations are serialized within the application, protected by an
  exclusive process lock per data directory, and persisted through temporary
  files and atomic replacement. Previous versions are retained as `.bak`
  files. `BONDIQ_DATA_DIR` selects a writable data directory; otherwise the
  project `data/` directory is used.
- `ValuationPersistenceService` adapts the pure pricing engine to storage. It
  validates the selected terms version, stores the generated schedule once per
  terms version, and persists the exact yield convention/context and a
  reference to that schedule version in valuation metadata.
  `ValuationReplayService` rebuilds and reruns the original engine request.
  Persistence rejects a different schedule for the same terms version rather
  than silently mixing schedule histories.
- CSV valuation reports now include the terms version, source observation ID,
  and calculation-input snapshot; cash-flow reports include schedule dates,
  year fractions, reference periods, and terms version.
- Prompt 8 REST APIs now expose bond CRUD with immutable terms version updates,
  market observation creation/list/import, cash-flow generation, price/YTM/risk
  calculation, elasticity, portfolio CRUD and as-of valuation, valuation
  history, and both CSV reports. Successful price and risk calculations and
  converged YTM results persist through the existing valuation adapter.
- API requests use DTOs and Bean Validation. A single advice returns
  `status`, `error`, `message`, `detail`, `path`, and field errors while hiding
  unexpected exception details. Historical records prevent bond deletion and
  changes to its instrument identifier or currency.
- Portfolio valuation requires an explicit `asOfDate`, uses the latest
  persisted dirty-price valuation on or before that date, and rejects
  cross-currency holdings because FX conversion is not supported.
- Prompt 9 adds dashboard, bond CRUD and term-sheet editing, market-data entry
  and CSV import, price/YTM valuation with cash-flow schedules, risk analytics,
  historical/simulated elasticity, portfolio creation/valuation, and CSV
  exports. Screens use the typed API layer, show loading/empty/error states,
  and leave financial calculations to the backend. Page bundles are lazy
  loaded; the dashboard only displays observed data and in-session risk results.
- Dashboard and report counts now distinguish failed API reads from successful
  empty results: failed reads display `Unavailable`, not misleading zero counts.
  The connection indicator and sidebar status reflect the API probe result.
- The risk API includes the actual repriced price so the UI can report it
  without recalculating bond values in the browser.
- The supplied CSV files and expected-results fixture were not modified.
- Prompt 10 adds portfolio holding add/update/remove operations, portfolio
  modified-duration aggregation, market-observation import row feedback,
  portfolio and elasticity CSV exports, and a batch valuation API and frontend action.
- Prompt 11 verification adds repeatability and dirty/clean/accrued invariants,
  a 1/10/100-bond batch scaling measurement, and batch API integration coverage.
  Calculation iteration moved to LinkedHashMap/LinkedHashSet structures where
  ordering could otherwise vary. No database or calculation optimization was
  added because the measured 100-bond calculation case completed in 4 ms and
  no scaling defect was demonstrated.
- Prompt 12 adds the complete submission README, a concise PDF-compatible
  SUBMISSION report, and a Dockerfile that builds frontend assets and the backend
  jar. Docker itself was unavailable on the verification host, so no Docker
  image build is claimed. The active runtime remains CSV-backed; MySQL/JPA is
  an explicit incomplete master-spec requirement.

## Latest verification

- From `src/backend`: `mvn test` — PASS, 102 tests, 0 failures, 0 errors,
  0 skipped.
- REST integration tests cover bond lifecycle, market observations, cash-flow
  generation, pricing, converged and non-converged YTM, risk/sensitivity,
  portfolios, history, validation, and missing/conflicting records. Existing
  CSV and elasticity API integration tests also pass.
- From `src/frontend`: `npm run build` — PASS.
- Browser smoke check: all nine page headings render and navigation between
  bond management, terms, market data, valuation, risk, elasticity, portfolio,
  and reports passes. The latest dashboard view shows API connected and loaded
  sample data.
- Live HTTP checks with a temporary backend verified pair inputs
  using string decimals, `Ed = -1.10526316` in both modes, the historical
  source, the simulation source, and the exact simulation label. The temporary
  server was stopped afterward.
- No dependencies were added for Prompt 9. There is no frontend test runner;
  verification used the production build and browser smoke checks.
- On 2026-12-04, live checks against the user's current services returned HTTP
  200 from the frontend at port 5173 and from `GET /api/bonds`,
  `/api/market-observations`, `/api/portfolios`, and `/api/valuations/history`
  on port 8080. Counts were 8 bonds, 8 market observations, 3 portfolios, and
  8 valuation-history records.
- All three portfolio valuation endpoints returned HTTP 200 for
  `asOfDate=2026-11-01`; their total, INR 36,772.18, matches the dashboard.
  The dashboard's latest valuation count of 1 and mean yield of 7.400% reflect
  the single valuation on that latest date. The duration card remains blank
  until risk analytics are run in the current frontend session.
- An earlier Java debug launch returned 404, but the user's current runtime
  now passes the live API checks above. No unresolved live endpoint failure
  remains from that earlier attempt.

## Project conventions and next-work notes

- The master specification is `../Detailed documentation.txt`.
- Preserve the sample CSV files and financial values. The user prefers to
  download/install dependencies themselves; avoid adding dependencies unless
  required and explain any install command they need to run.
- Tests use isolated temporary CSV directories. Normal startup uses
  `BONDIQ_DATA_DIR` or the project `data/` directory.
- Resume by opening the `yubi-challenge` folder. Start the backend from
  `src/backend` with `mvn spring-boot:run`; start the frontend from
  `src/frontend` with `npm run dev`. The default ports are 8080 and 5173.
- Docker runs should mount the project `data/` directory at `/app/data` to
  preserve and load the supplied sample records.
- Persistence integration tests verify reload/replay using a temporary data
  directory and check that later terms versions do not alter a saved
  valuation.
- To connect the frontend to a backend on a non-default port, set
  `VITE_API_BASE_URL` (for example `http://localhost:8081/api`) before starting
  Vite.
