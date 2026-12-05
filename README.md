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

- Java 21
- Maven 3.9.9
- Node.js 22 with npm
- Docker Engine or Docker Desktop if using containers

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

## Docker

The `Test and publish container` GitHub Actions workflow runs the backend test
suite, builds the frontend and backend from the pushed commit, and publishes
both `latest` and the full commit SHA tags to GitHub Container Registry (GHCR).
Before evaluation, make the published GHCR package public in the GitHub package
settings. Wait for the workflow to finish successfully.

From the `yubi-challenge` directory, pull and start that prebuilt application
with its sample data using one command:

```powershell
docker compose up
```

Open `http://localhost:8081` (or the value of `BONDIQ_HOST_PORT`). The default
avoids conflicts with a local backend already using port 8080. To select another
host port in PowerShell, set `$env:BONDIQ_HOST_PORT = "8082"` before running
Compose. To run a particular frozen commit image, set
`$env:BONDIQ_IMAGE_TAG` to its full commit SHA before the command. Compose pulls
the image and starts the frontend/API together. Docker initializes the named
CSV volume from the image's sample data on first use and preserves records
between runs. Stop the foreground service with Ctrl+C; remove the container
with `docker compose down`.

Because this runtime has no MySQL mode, Docker connects to no external
database. It uses the seeded CSV volume only.

The evaluation command intentionally does not build from source: cold Docker
base-image downloads exceeded the 3-minute limit on the development network.
The commit image must be published before timed evaluation. Pull duration still
depends on the evaluator's registry connection.

## Run tests

```powershell
cd src/backend
mvn test
```

The batch benchmark generates varied bonds across annual, semiannual, and
quarterly coupons, different maturities, face values, coupon rates, and yields.
It measures batches through 1,000 bonds and 12,829 generated cash flows on the
recorded development machine.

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
