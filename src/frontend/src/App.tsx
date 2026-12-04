import { lazy, Suspense, useEffect, useState } from 'react'
import { apiRequest } from './api/client'
import type { RiskValuationResponse } from './types/api'
import type { PageId } from './types/navigation'

const DashboardPage = lazy(() => import('./pages/DashboardPage'))
const BondsPage = lazy(() => import('./pages/BondsPage'))
const TermsPage = lazy(() => import('./pages/TermsPage'))
const MarketDataPage = lazy(() => import('./pages/MarketDataPage'))
const ValuationPage = lazy(() => import('./pages/ValuationPage'))
const RiskPage = lazy(() => import('./pages/RiskPage'))
const ElasticityPage = lazy(() => import('./pages/ElasticityPage'))
const PortfolioPage = lazy(() => import('./pages/PortfolioPage'))
const ReportsPage = lazy(() => import('./pages/ReportsPage'))

const navigation: { id: PageId; label: string; section: string }[] = [
  { id: 'dashboard', label: 'Overview', section: 'Workspace' },
  { id: 'bonds', label: 'Bonds', section: 'Workspace' },
  { id: 'terms', label: 'Term sheets', section: 'Workspace' },
  { id: 'market', label: 'Market data', section: 'Analytics' },
  { id: 'valuation', label: 'Valuation', section: 'Analytics' },
  { id: 'risk', label: 'Risk analytics', section: 'Analytics' },
  { id: 'elasticity', label: 'Elasticity', section: 'Analytics' },
  { id: 'portfolio', label: 'Portfolios', section: 'Management' },
  { id: 'reports', label: 'Reports', section: 'Management' },
]

function App() {
  const [page, setPage] = useState<PageId>('dashboard')
  const [apiAvailable, setApiAvailable] = useState<boolean | null>(null)
  const [riskSnapshots, setRiskSnapshots] = useState<Record<string, RiskValuationResponse>>({})

  useEffect(() => {
    let active = true
    apiRequest<unknown>('/bonds')
      .then(() => { if (active) setApiAvailable(true) })
      .catch(() => { if (active) setApiAvailable(false) })
    return () => { active = false }
  }, [])

  function recordRisk(bondId: string, result: RiskValuationResponse) {
    setRiskSnapshots((current) => ({ ...current, [bondId]: result }))
  }

  const pageLabels = navigation.find((item) => item.id === page)
  const pageContent = (() => {
    switch (page) {
      case 'dashboard':
        return <DashboardPage riskSnapshots={riskSnapshots} onNavigate={setPage} />
      case 'bonds':
        return <BondsPage />
      case 'terms':
        return <TermsPage />
      case 'market':
        return <MarketDataPage />
      case 'valuation':
        return <ValuationPage />
      case 'risk':
        return <RiskPage onRiskCalculated={recordRisk} />
      case 'elasticity':
        return <ElasticityPage />
      case 'portfolio':
        return <PortfolioPage />
      case 'reports':
        return <ReportsPage />
    }
  })()

  return (
    <div className="app-layout">
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-symbol">B</div>
          <div>
            <strong>BondIQ</strong>
            <span>Fixed income analytics</span>
          </div>
        </div>
        <nav className="main-navigation" aria-label="Main navigation">
          {['Workspace', 'Analytics', 'Management'].map((section) => (
            <div className="nav-section" key={section}>
              <span className="nav-section-title">{section}</span>
              {navigation.filter((item) => item.section === section).map((item) => (
                <button key={item.id} type="button"
                  className={`nav-item ${page === item.id ? 'nav-item-active' : ''}`}
                  aria-current={page === item.id ? 'page' : undefined}
                  onClick={() => setPage(item.id)}>
                  <span className={`nav-glyph glyph-${item.id}`} aria-hidden="true" />
                  {item.label}
                </button>
              ))}
            </div>
          ))}
        </nav>
        <div className="sidebar-footer">
          <span className="sidebar-footer-mark">●</span>
          <span>{apiAvailable === true
            ? 'Pricing API connected'
            : apiAvailable === false ? 'Pricing API unavailable' : 'Checking pricing API'}</span>
        </div>
      </aside>

      <div className="main-column">
        <div className="topbar">
          <div className="breadcrumb"><span>BondIQ</span><i>/</i><strong>{pageLabels?.label}</strong></div>
          <div className={`connection-status ${apiAvailable === true ? 'connected' : apiAvailable === false ? 'disconnected' : ''}`}>
            <span className="connection-dot" />
            {apiAvailable === true ? 'API connected' : apiAvailable === false ? 'API unavailable' : 'Checking API'}
          </div>
        </div>
        <main className="workspace">
          <Suspense fallback={<div className="state-message state-loading" role="status">Loading workspace…</div>}>
            {pageContent}
          </Suspense>
          <footer className="page-footer">
            <span>BondIQ Financial Analytics</span>
            <span>Calculations are performed by the backend pricing engine</span>
          </footer>
        </main>
      </div>
    </div>
  )
}

export default App
