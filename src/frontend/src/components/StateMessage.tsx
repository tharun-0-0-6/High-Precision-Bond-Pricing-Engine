import type { ReactNode } from 'react'

type StateMessageProps = {
  kind: 'loading' | 'empty' | 'error' | 'success' | 'info'
  children: ReactNode
}

function StateMessage({ kind, children }: StateMessageProps) {
  return <div className={`state-message state-${kind}`} role={kind === 'error' ? 'alert' : 'status'}>
    {children}
  </div>
}

export default StateMessage
