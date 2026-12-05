# BondIQ

BondIQ is a deterministic bond-pricing and financial-analytics application for
fixed-rate and zero-coupon bullet bonds. It provides day-count calculations,
cash-flow schedules, dirty/clean pricing, YTM, duration, convexity, sensitivity,
price elasticity, portfolios, valuation history, CSV workflows, and batch
valuation. It runs locally without external market feeds.

## Problem statement

Construct a deterministic, high-throughput bond pricing engine that handles market data, complex term-sheet conventions, day-count fractions, cash-flow schedules, price elasticity of demand.

## Technology stack

| Layer       | Technology                                  |
| ----------- | ------------------------------------------- |
| Backend     | Java 21, Spring Boot 3.5.7, Maven           |
| Web API     | Spring Web, Bean Validation                 |
| Persistence | CSV-backed transactional storage            |
| CSV         | Apache Commons CSV 1.14.1                   |
| Frontend    | React 19.1.1, TypeScript 5.9.3, Vite 7.1.12 |
| Charts      | Recharts 3.11.3                             |
| Testing     | JUnit 5, Spring Test, Mockito               |

### Dependencies

- `spring-boot-starter-web`: REST controllers, JSON, embedded Tomcat.
- `spring-boot-starter-validation`: DTO validation.
- `commons-csv`: safe CSV parsing and generation.
- `spring-boot-starter-test`: test framework, Spring MockMvc, and Mockito.
- `react`, `react-dom`: UI rendering.
- `recharts`: analytics charts.
- `typescript`, `vite`, `@vitejs/plugin-react`: typed frontend build.

No frontend router, state-management framework, Axios client, database ORM, or
calculation dependency is added beyond the required dependencies.

## Architecture

```text
Browser
  -> React/TypeScript frontend
  -> REST DTO/controller layer
  -> application services
  -> independent calculation engines
  -> CSV persistence repositories
  -> atomic CSV files under data/
```

The calculation layer is independent of HTTP and persistence. Valuation inputs
contain valuation date, settlement date, bond terms, market observation, day
count, yield convention, compounding, and rounding policy. Financial values use
`BigDecimal` and 8-place `HALF_UP` result rounding.

## Directory structure

```text
yubi-challenge/
├── README.md
├── SUBMISSION.md
├── Dockerfile
├── compose.yaml
├── .dockerignore
├── .github/
│   └── workflows/
│       └── publish-container.yml
├── data/
├── src/
│   ├── backend/
│   │   ├── pom.xml
│   │   └── src/
│   │       ├── main/java/com/bondiq/
│   │       └── main/resources/
│   └── frontend/
│       ├── package.json
│       ├── package-lock.json
│       └── src/
└── tests/
    ├── unit/
    ├── integration/
    ├── api/
    └── performance/
```

## Prerequisites

For the timed, containerized evaluation:

- Docker Engine/Desktop with Docker Compose v2.
- Outbound network access to GitHub Container Registry (GHCR) for the initial
  image pull. The published package is public; no registry login is required.
- Host port `8081` available, or choose another with `BONDIQ_HOST_PORT`.

Java 21, Maven 3.9.9, Node.js 22, and npm are needed only for local source
development. The evaluation container already contains the built frontend and
backend.

## Environment variables

| Variable              | Default              | Purpose               |
| --------------------- | -------------------- | --------------------- |
| `BONDIQ_DATA_DIR`   | Project `data/`    | CSV storage directory |
| `SERVER_PORT`       | `8080`             | Backend HTTP port     |
| `BONDIQ_HOST_PORT`  | `8081`             | Docker host port      |
| `VITE_API_BASE_URL` | Same-origin `/api` | Frontend API URL      |

Example:

```powershell
$env:BONDIQ_DATA_DIR = "C:\BondIQ\data"
$env:SERVER_PORT = "8080"
```

The data directory must be writable. One application process may lock a CSV
directory at a time. Writes use temporary files, atomic replacement, and `.bak`
files. The supplied fixture `expected_elasticity_results.csv` is read-only.

## Start locally

From the project root:

```powershell
# Terminal 1
cd src/backend
mvn spring-boot:run

# Terminal 2
cd src/frontend
npm ci
npm run dev
```

Open `http://localhost:5173`. The API is at `http://localhost:8080/api`.

Only start one backend process because the CSV storage directory is locked
against concurrent writers.

## Automated evaluation

The `Test and publish container` GitHub Actions workflow runs the backend test
suite, builds the frontend and backend from each pushed `main` commit, and
publishes a public GHCR image tagged `latest` and with the full source commit
SHA. The package is available at
`ghcr.io/tharun-0-0-6/high-precision-bond-pricing-engine`. For a timed
evaluation, ensure the workflow for the submitted commit completed
successfully before the evaluator starts.

From this project directory, pull and start the application and sample data
with one command:

```powershell
docker compose up
```

Compose pulls the image and serves the React UI and Spring Boot API together.
Open `http://localhost:8081`. The named CSV volume is initialized from the
image's sample data on its first run and preserves changes between runs.

An evaluator can verify the running application by loading the UI at `/` and
requesting `GET /api/bonds` on the same host and port; the API should return
JSON containing the seeded bonds. To use the exact submitted source revision
instead of the moving `latest` tag, set `BONDIQ_IMAGE_TAG` to that commit's
full SHA before starting Compose. To avoid a host-port conflict, set
`BONDIQ_HOST_PORT` to another available port, such as `8082`.

The timed command deliberately pulls a prebuilt image; it does not compile
source on the evaluator's machine. GitHub Actions builds and tests that image
before evaluation. A source build from the Dockerfile is available separately,
but cold base-image downloads exceeded three minutes on the development
network, so the source-build path is not the timed evaluation path.

Stop the foreground service with Ctrl+C; remove the container with
`docker compose down`.

Because this runtime has no MySQL mode, Docker connects to no external
database. It uses the seeded CSV volume only.

## Run tests

```powershell
cd src/backend
mvn test
```

The 102 backend tests verify, among other cases, deterministic pricing,
cash-flow schedule and maturity-principal invariants, dirty/clean/accrued-price
identity, day-count conventions, invalid and duplicate CSV rejection,
persistence locking, and portfolio currency validation. The performance test
generates differing bonds across annual, semiannual, and quarterly coupons,
maturities, face values, coupon rates, and yields, and measures through 1,000
bonds / 12,829 cash flows. These are local calculation benchmarks, not a
production throughput guarantee.

Frontend production build:

```powershell
cd src/frontend
npm ci
npm run build
```

There is no frontend test runner; browser/API behavior is verified by the
backend integration suite and the production build.

## REST API reference

### Bonds

- `GET /api/bonds`
- `GET /api/bonds/{id}`
- `POST /api/bonds`
- `PUT /api/bonds/{id}`
- `DELETE /api/bonds/{id}`

### Market data

- `GET /api/market-observations`
- `POST /api/market-observations`
- `POST /api/market-observations/import`

### Schedules and valuations

- `POST /api/bonds/{id}/cashflows`
- `POST /api/valuations/price`
- `POST /api/valuations/ytm`
- `POST /api/valuations/risk`
- `POST /api/valuations/batch`
- `GET /api/valuations/history`

### Elasticity

- `POST /api/elasticity/calculate`
- `POST /api/elasticity/calculate-pair`
- `POST /api/elasticity/simulate`
- `POST /api/elasticity-observations/import`

### Portfolios

- `GET /api/portfolios`
- `POST /api/portfolios`
- `POST /api/portfolios/{id}/holdings`
- `PUT /api/portfolios/{id}/holdings/{bondId}`
- `DELETE /api/portfolios/{id}/holdings/{bondId}`
- `GET /api/portfolios/{id}/valuation?asOfDate=YYYY-MM-DD`

### CSV reports

- `GET /api/reports/valuation/{id}/csv`
- `GET /api/reports/cashflows/{bondId}/csv`
- `GET /api/reports/portfolio/{id}/csv?asOfDate=YYYY-MM-DD`
- `GET /api/reports/elasticity-observations/csv`
- `GET /api/reports/elasticity-results/csv`

## Sample inputs

Price a bond:

```json
{
  "valuation": {
    "bondId": "BOND-001",
    "termsVersion": 1,
    "valuationDate": "2025-01-14",
    "settlementDate": "2025-01-15",
    "yieldCompounding": "PERIODIC_NOMINAL",
    "yieldFrequencyPerYear": 2,
    "yieldTimeDayCountConvention": "ACT_365_FIXED"
  },
  "annualYieldDecimal": 0.045
}
```

Import sample CSV files:

```powershell
curl.exe -F "file=@..\..\data\sample_bonds.csv;type=text/csv" http://localhost:8080/api/bonds/import
curl.exe -F "file=@..\..\data\sample_market_data.csv;type=text/csv" http://localhost:8080/api/market-observations/import
curl.exe -F "file=@..\..\data\sample_elasticity_data.csv;type=text/csv" http://localhost:8080/api/elasticity-observations/import
```

Batch valuation:

```json
{
  "valuations": [
    {
      "valuation": {
        "bondId": "BOND-001",
        "termsVersion": 1,
        "valuationDate": "2025-01-14",
        "settlementDate": "2025-01-15",
        "yieldCompounding": "PERIODIC_NOMINAL",
        "yieldFrequencyPerYear": 2,
        "yieldTimeDayCountConvention": "ACT_365_FIXED"
      },
      "annualYieldDecimal": 0.045
    }
  ]
}
```

## Limitations

- MySQL/JPA persistence is not implemented in the verified runtime.
- FX conversion is not implemented; portfolio holdings must match the base currency.
- Ex-coupon treatment is not implemented.
- Floating-rate products are not fully priced.
