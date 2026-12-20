import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import './index.css'
import App from './App.jsx'
import ErrorBoundary from './components/common/ErrorBoundary.jsx'

// Pause continuous decorative CSS animations while the browser tab is hidden.
if (typeof document !== 'undefined') {
  const syncVisibility = () => {
    document.documentElement.dataset.tabHidden = document.hidden ? 'true' : 'false'
  }
  syncVisibility()
  document.addEventListener('visibilitychange', syncVisibility)
}

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <ErrorBoundary>
      <App />
    </ErrorBoundary>
  </StrictMode>,
)
