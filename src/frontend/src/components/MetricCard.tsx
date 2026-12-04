type MetricCardProps = {
  label: string
  value: string
  note?: string
  tone?: 'default' | 'positive' | 'warning'
}

function MetricCard({ label, value, note, tone = 'default' }: MetricCardProps) {
  return (
    <article className={`metric-card metric-${tone}`}>
      <span className="metric-label">{label}</span>
      <strong className="metric-value">{value}</strong>
      {note && <span className="metric-note">{note}</span>}
    </article>
  )
}

export default MetricCard
