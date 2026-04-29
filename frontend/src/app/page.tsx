'use client'
import { useEffect, useRef, useState, useCallback, Fragment } from 'react'
import DomainForm from '@/components/DomainForm'
import ConsolePanel from '@/components/ConsolePanel'
import {
  createLogStream, setLlmFailure, resetDemo,
  getActuatorHealth, getCircuitBreakerStatus,
  getStats, getKafkaEvents, getDlqEvents, getMetrics,
  getRecent, graphqlQuery,
  SWAGGER_URL, GRAPHIQL_URL, ZIPKIN_URL, LogEntry
} from '@/lib/api'

const tabs = ['Playground', 'Operations', 'Kafka Events', 'GraphQL', 'Swagger']

export default function Home() {
  const [activeTab, setActiveTab] = useState('Playground')
  const [logs, setLogs] = useState<LogEntry[]>([])
  const [llmBroken, setLlmBroken] = useState(false)
  const [resetting, setResetting] = useState(false)
  const esRef = useRef<EventSource | null>(null)

  useEffect(() => {
    esRef.current = createLogStream((entry) => {
      setLogs(prev => [...prev.slice(-300), entry])
    })
    return () => esRef.current?.close()
  }, [])

  const handleToggleLlm = async () => {
    const next = !llmBroken
    setLlmBroken(next)
    await setLlmFailure(next)
  }

  const handleReset = async () => {
    setResetting(true)
    await resetDemo()
    setLogs([])
    setLlmBroken(false)
    setResetting(false)
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100vh', overflow: 'hidden' }}>
      <header style={{
        background: '#0f172a', borderBottom: '1px solid #1e293b',
        padding: '0 20px', display: 'flex', alignItems: 'center',
        justifyContent: 'space-between', height: 52, flexShrink: 0,
      }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <span style={{ color: '#3b82f6', fontWeight: 700, fontSize: 15 }}>◈ Spring AI Showcase</span>
          <span style={{ background: '#052e16', color: '#4ade80', fontSize: 10, padding: '2px 8px', borderRadius: 4, border: '1px solid #166534' }}>v1 + v2 LIVE</span>
        </div>
        <nav style={{ display: 'flex', gap: 2 }}>
          {tabs.map(tab => (
            <button key={tab} onClick={() => setActiveTab(tab)} style={{
              background: activeTab === tab ? '#1e293b' : 'none',
              color: activeTab === tab ? '#f1f5f9' : '#64748b',
              border: 'none', padding: '6px 14px', borderRadius: 6,
              cursor: 'pointer', fontSize: 12,
            }}>{tab}</button>
          ))}
        </nav>
        <div style={{ display: 'flex', gap: 8, alignItems: 'center' }}>
          <a href={ZIPKIN_URL} target="_blank" rel="noreferrer" style={{
            color: '#f59e0b', fontSize: 11, textDecoration: 'none',
            border: '1px solid #78350f', borderRadius: 4, padding: '3px 10px',
            background: '#1c1108',
          }}>
            ◎ Zipkin
          </a>
          <button onClick={handleReset} disabled={resetting} style={{
            background: '#2d1515', color: '#fca5a5', border: '1px solid #7f1d1d',
            borderRadius: 6, padding: '5px 14px', cursor: 'pointer', fontSize: 12,
          }}>
            {resetting ? 'Resetting...' : '↺ Reset Demo'}
          </button>
        </div>
      </header>

      <main style={{ flex: 1, overflow: 'hidden', padding: 12 }}>
        {activeTab === 'Playground' && (
          <PlaygroundTab logs={logs} llmBroken={llmBroken} onToggleLlm={handleToggleLlm} onClearLogs={() => setLogs([])} />
        )}
        {activeTab === 'Operations' && <OperationsTab />}
        {activeTab === 'Kafka Events' && <KafkaTab />}
        {activeTab === 'GraphQL' && <GraphQLTab />}
        {activeTab === 'Swagger' && <ApiDocsTab />}
      </main>
    </div>
  )
}

// ─── Playground ──────────────────────────────────────────────────────────────

function PlaygroundTab({ logs, llmBroken, onToggleLlm, onClearLogs }: {
  logs: LogEntry[], llmBroken: boolean, onToggleLlm: () => void, onClearLogs: () => void
}) {
  const [result, setResult] = useState<Record<string, unknown> | null>(null)
  const [loading, setLoading] = useState(false)

  const handleSubmit = async (domain: string, userId: string, payload: Record<string, unknown>, useV2: boolean) => {
    setLoading(true)
    setResult(null)
    try {
      const { evaluate } = await import('@/lib/api')
      const res = await evaluate(domain, userId, payload, useV2) as Record<string, unknown>
      setResult(useV2 ? (res as any).data : res)
    } catch (e) {
      setResult({ error: String(e) })
    } finally {
      setLoading(false)
    }
  }

  return (
    // Fixed grid: left half = form+result, right half = console top + server log bottom
    <div style={{
      display: 'grid',
      gridTemplateColumns: '1fr 1fr',
      gridTemplateRows: '1fr 220px',
      gap: 10,
      height: '100%',
      minHeight: 0,
    }}>
      {/* LEFT: Form + Result — full height, scrolls internally */}
      <div style={{ gridColumn: 1, gridRow: '1 / 3', minHeight: 0, overflow: 'hidden' }}>
        <DomainForm
          llmBroken={llmBroken}
          onToggleLlm={onToggleLlm}
          result={result}
          loading={loading}
          onSubmit={handleSubmit}
        />
      </div>

      {/* RIGHT TOP: Console (Live colored log) */}
      <div style={{ gridColumn: 2, gridRow: 1, minHeight: 0 }}>
        <ConsolePanel logs={logs} onClear={onClearLogs} />
      </div>

      {/* RIGHT BOTTOM: Server log (raw Spring Boot style) */}
      <div style={{
        gridColumn: 2, gridRow: 2,
        background: '#050d1a', border: '1px solid #1e293b',
        borderRadius: 8, display: 'flex', flexDirection: 'column',
        minHeight: 0, overflow: 'hidden',
      }}>
        <div style={{
          display: 'flex', justifyContent: 'space-between', alignItems: 'center',
          padding: '6px 12px', borderBottom: '1px solid #0f172a', flexShrink: 0,
        }}>
          <span style={{ color: '#1e3a5f', fontSize: 11, fontFamily: 'monospace' }}>
            Spring Boot Application Log
          </span>
          <span style={{ color: '#166534', fontSize: 10 }}>● SSE</span>
        </div>
        <div style={{ flex: 1, overflowY: 'auto', padding: '6px 12px' }}>
          {logs.map((log, i) => (
            <div key={i} style={{ fontFamily: 'monospace', fontSize: 10, lineHeight: 1.7, whiteSpace: 'nowrap' }}>
              <span style={{ color: '#1e3a5f' }}>{new Date().toISOString().slice(0, 10)} {log.timestamp}</span>
              {' '}
              <span style={{
                color: log.level === 'error' ? '#7f1d1d'
                     : log.level === 'warn'  ? '#78350f'
                     : log.level === 'success' ? '#14532d'
                     : '#1e293b',
              }}>{log.level.toUpperCase().padEnd(5)}</span>
              {' '}
              <span style={{ color: '#1e3a5f' }}>c.a.p.{log.category.toLowerCase().replace(/[\s/⚠]/g, '.')}</span>
              {' '}
              <span style={{ color: '#374151' }}>{log.message}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  )
}

// ─── Operations ──────────────────────────────────────────────────────────────

function OperationsTab() {
  const [health, setHealth]     = useState<Record<string, unknown> | null>(null)
  const [cb, setCb]             = useState<Record<string, unknown> | null>(null)
  const [stats, setStats]       = useState<Record<string, unknown> | null>(null)
  const [requests, setRequests] = useState<unknown[]>([])
  const [dlq, setDlq]           = useState<unknown[]>([])
  const [aiPool, setAiPool]     = useState<Record<string, unknown> | null>(null)

  const load = useCallback(async () => {
    try {
      const [h, c, s, r, d] = await Promise.all([
        getActuatorHealth(), getCircuitBreakerStatus(), getStats(), getRecent(), getDlqEvents()
      ])
      setHealth(h)
      setCb(c)
      setStats(s)
      setRequests(r)
      setDlq(Array.isArray(d) ? d : [])
      // Thread pool metrics
      getMetrics('executor.pool.size').then(m => setAiPool(m)).catch(() => {})
    } catch {}
  }, [])

  useEffect(() => { load(); const t = setInterval(load, 5000); return () => clearInterval(t) }, [load])

  const cbState = (cb as any)?.circuitBreakers?.llm?.state ?? 'UNKNOWN'
  const cbColor = cbState === 'CLOSED' ? '#4ade80' : cbState === 'OPEN' ? '#ef4444' : '#fbbf24'

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12, height: '100%', overflowY: 'auto' }}>
      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr 1fr', gap: 10 }}>
        {[
          { label: 'Total Requests', value: (stats as any)?.totalRequests ?? '-' },
          { label: 'Completed', value: (stats as any)?.completedRequests ?? '-' },
          { label: 'Avg Latency', value: (stats as any)?.avgProcessingMs ? `${(stats as any).avgProcessingMs}ms` : '-' },
          { label: 'AI Cost Today', value: (stats as any)?.totalAiCostUsd ? `$${(stats as any).totalAiCostUsd}` : '-' },
        ].map(({ label, value }) => (
          <div key={label} style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: '14px 16px' }}>
            <div style={{ color: '#475569', fontSize: 11 }}>{label}</div>
            <div style={{ color: '#f1f5f9', fontSize: 22, fontWeight: 700, marginTop: 4, fontFamily: 'monospace' }}>{value}</div>
          </div>
        ))}
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
        <div style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: 16 }}>
          <h3 style={{ color: '#f1f5f9', margin: '0 0 12px', fontSize: 13 }}>Service Health (Actuator)</h3>
          {health ? (
            <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
              {Object.entries((health as any).components || {}).map(([name, val]: [string, any]) => (
                <div key={name} style={{ display: 'flex', justifyContent: 'space-between', padding: '6px 10px', background: '#0f172a', borderRadius: 6 }}>
                  <span style={{ color: '#94a3b8', fontSize: 12, textTransform: 'capitalize' }}>{name}</span>
                  <span style={{ color: val.status === 'UP' ? '#4ade80' : '#ef4444', fontSize: 12 }}>● {val.status}</span>
                </div>
              ))}
            </div>
          ) : <span style={{ color: '#475569', fontSize: 12 }}>Loading...</span>}
        </div>

        <div style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: 16 }}>
          <h3 style={{ color: '#f1f5f9', margin: '0 0 12px', fontSize: 13 }}>Circuit Breaker (LLM)</h3>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 8 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 10, padding: '10px 14px', background: '#0f172a', borderRadius: 6, border: `1px solid ${cbColor}33` }}>
              <span style={{ color: cbColor, fontSize: 20 }}>●</span>
              <div>
                <div style={{ color: cbColor, fontSize: 16, fontWeight: 700, fontFamily: 'monospace' }}>{cbState}</div>
                <div style={{ color: '#475569', fontSize: 11 }}>Resilience4j Circuit Breaker</div>
              </div>
            </div>
            {(cb as any)?.circuitBreakers?.llm && (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
                {Object.entries((cb as any).circuitBreakers.llm)
                  .filter(([k]) => !['state', 'name'].includes(k))
                  .slice(0, 4)
                  .map(([k, v]) => (
                    <div key={k} style={{ display: 'flex', justifyContent: 'space-between', fontSize: 11, color: '#475569', padding: '2px 4px' }}>
                      <span>{k.replace(/([A-Z])/g, ' $1').trim()}</span>
                      <span style={{ color: '#64748b', fontFamily: 'monospace' }}>{String(v)}</span>
                    </div>
                  ))}
              </div>
            )}
          </div>
        </div>
      </div>

      <div style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: 16 }}>
        <h3 style={{ color: '#f1f5f9', margin: '0 0 12px', fontSize: 13 }}>Recent Requests ({requests.length})</h3>
        <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 12 }}>
          <thead>
            <tr style={{ color: '#475569' }}>
              {['Domain', 'Status', 'AI Provider', 'Tokens', 'Cost', 'Latency', 'Time'].map(h => (
                <th key={h} style={{ textAlign: 'left', padding: '4px 10px', fontWeight: 500 }}>{h}</th>
              ))}
            </tr>
          </thead>
          <tbody>
            {(requests as any[]).map((r) => (
              <tr key={r.id} style={{ borderTop: '1px solid #1e293b' }}>
                <td style={{ padding: '6px 10px', color: '#818cf8', textTransform: 'capitalize' }}>{r.domain}</td>
                <td style={{ padding: '6px 10px', color: r.status === 'COMPLETED' ? '#4ade80' : '#fbbf24' }}>{r.status}</td>
                <td style={{ padding: '6px 10px', color: r.aiProvider === 'fallback' ? '#fbbf24' : '#94a3b8' }}>{r.aiProvider || '-'}</td>
                <td style={{ padding: '6px 10px', color: '#64748b', fontFamily: 'monospace' }}>{r.aiTokens || '-'}</td>
                <td style={{ padding: '6px 10px', color: '#64748b', fontFamily: 'monospace' }}>{r.aiCostUsd ? `$${Number(r.aiCostUsd).toFixed(4)}` : '-'}</td>
                <td style={{ padding: '6px 10px', color: '#64748b', fontFamily: 'monospace' }}>{r.processingMs ? `${r.processingMs}ms` : '-'}</td>
                <td style={{ padding: '6px 10px', color: '#475569' }}>{r.createdAt ? new Date(r.createdAt).toLocaleTimeString() : '-'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Architecture — microservices decomposition diagram */}
      <div style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: 16 }}>
        <h3 style={{ color: '#f1f5f9', margin: '0 0 4px', fontSize: 13 }}>
          Architecture — Microservices-Ready Design
        </h3>
        <div style={{ color: '#475569', fontSize: 11, marginBottom: 12 }}>
          Domain logic is isolated per package. Each can be extracted to an independent service with its own DB and Kafka consumer group.
        </div>
        <div style={{ display: 'grid', gridTemplateColumns: '1fr auto 1fr auto 1fr', gap: 6, alignItems: 'center' }}>
          {/* Client */}
          <div style={{ background: '#0f172a', border: '1px solid #334155', borderRadius: 6, padding: '8px 12px', textAlign: 'center' }}>
            <div style={{ color: '#94a3b8', fontSize: 10 }}>CLIENT</div>
            <div style={{ color: '#f1f5f9', fontSize: 11, fontWeight: 600 }}>Next.js / REST</div>
          </div>
          <div style={{ color: '#475569', fontSize: 16, textAlign: 'center' }}>→</div>
          {/* API Gateway layer */}
          <div style={{ background: '#0f172a', border: '1px solid #3b82f6', borderRadius: 6, padding: '8px 12px', textAlign: 'center' }}>
            <div style={{ color: '#3b82f6', fontSize: 10 }}>API GATEWAY</div>
            <div style={{ color: '#f1f5f9', fontSize: 11 }}>JWT · Rate Limit</div>
            <div style={{ color: '#475569', fontSize: 10 }}>v1 / v2 routing</div>
          </div>
          <div style={{ color: '#475569', fontSize: 16, textAlign: 'center' }}>→</div>
          {/* Domain services */}
          <div style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
            {[
              { name: 'Finance Service', color: '#818cf8' },
              { name: 'Commerce Service', color: '#34d399' },
              { name: 'Health Service', color: '#f87171' },
              { name: 'Logistics Service', color: '#fbbf24' },
            ].map(({ name, color }) => (
              <div key={name} style={{
                background: '#0f172a', borderRadius: 4, padding: '4px 10px',
                borderLeft: `3px solid ${color}`, fontSize: 11, color: '#94a3b8',
              }}>{name}</div>
            ))}
          </div>
        </div>
        <div style={{ display: 'flex', gap: 8, marginTop: 10 }}>
          {['PostgreSQL', 'Kafka (domain topics)', 'OpenAI (via AI Executor)', 'Zipkin (distributed tracing)'].map(s => (
            <span key={s} style={{
              background: '#0f172a', color: '#475569', fontSize: 10,
              padding: '3px 8px', borderRadius: 4, border: '1px solid #1e293b',
            }}>{s}</span>
          ))}
        </div>
      </div>

      {/* Thread Pool — AI Executor isolation proof */}
      <div style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: 16 }}>
        <h3 style={{ color: '#f1f5f9', margin: '0 0 12px', fontSize: 13 }}>
          AI Thread Pool — Isolated from Servlet Threads
        </h3>
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(4, 1fr)', gap: 10 }}>
          {[
            { label: 'Thread Name Prefix', value: 'ai-worker-' },
            { label: 'Core Pool Size', value: '20' },
            { label: 'Max Pool Size', value: '50' },
            { label: 'Queue Capacity', value: '100' },
          ].map(({ label, value }) => (
            <div key={label} style={{ background: '#0f172a', borderRadius: 6, padding: '10px 12px' }}>
              <div style={{ color: '#475569', fontSize: 10, marginBottom: 4 }}>{label}</div>
              <div style={{ color: '#4ade80', fontSize: 14, fontWeight: 600, fontFamily: 'monospace' }}>{value}</div>
            </div>
          ))}
        </div>
        <div style={{ color: '#334155', fontSize: 11, marginTop: 8 }}>
          OpenAI calls run on ai-worker-* threads. Tomcat threads are never blocked by LLM latency.
        </div>
      </div>

      {/* DLQ Events */}
      <div style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: 16 }}>
        <h3 style={{ color: '#f1f5f9', margin: '0 0 12px', fontSize: 13 }}>
          Dead Letter Queue — Kafka Publish Failures ({(dlq as any[]).length})
        </h3>
        {(dlq as any[]).length === 0 ? (
          <div style={{ color: '#166534', fontSize: 12 }}>
            ✓ No DLQ events — all Kafka publishes succeeded
          </div>
        ) : (
          <table style={{ width: '100%', borderCollapse: 'collapse', fontSize: 12 }}>
            <thead>
              <tr style={{ color: '#475569' }}>
                {['Topic', 'Error', 'Retries', 'Time'].map(h => (
                  <th key={h} style={{ textAlign: 'left', padding: '4px 10px', fontWeight: 500 }}>{h}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {(dlq as any[]).map((e, i) => (
                <tr key={i} style={{ borderTop: '1px solid #1e293b' }}>
                  <td style={{ padding: '6px 10px', color: '#f87171' }}>{e.topic}</td>
                  <td style={{ padding: '6px 10px', color: '#64748b', fontSize: 11 }}>{e.error}</td>
                  <td style={{ padding: '6px 10px', color: '#fbbf24' }}>{e.retryCount}</td>
                  <td style={{ padding: '6px 10px', color: '#475569' }}>
                    {e.createdAt ? new Date(e.createdAt).toLocaleTimeString() : '-'}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  )
}

// ─── Kafka Events ─────────────────────────────────────────────────────────────

function KafkaTab() {
  const [events, setEvents] = useState<unknown[]>([])

  const load = useCallback(async () => {
    try { setEvents(await getKafkaEvents()) } catch {}
  }, [])

  useEffect(() => { load(); const t = setInterval(load, 3000); return () => clearInterval(t) }, [load])

  const topicColor: Record<string, string> = {
    'finance.events': '#818cf8',
    'commerce.events': '#34d399',
    'health.events': '#f87171',
    'logistics.events': '#fbbf24',
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 12, height: '100%', overflowY: 'auto' }}>
      <div style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: 16 }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginBottom: 16 }}>
          <h3 style={{ color: '#f1f5f9', margin: 0, fontSize: 13 }}>Kafka Event Stream — Live Consumer</h3>
          <div style={{ display: 'flex', gap: 12 }}>
            {Object.entries(topicColor).map(([topic, color]) => (
              <span key={topic} style={{ color, fontSize: 11 }}>● {topic.split('.')[0]}</span>
            ))}
          </div>
        </div>
        {events.length === 0 ? (
          <div style={{ color: '#334155', fontSize: 12, textAlign: 'center', padding: 24 }}>
            No events yet. Submit a request in Playground to see Kafka events here.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 6 }}>
            {(events as any[]).map((e, i) => (
              <div key={i} style={{
                display: 'flex', gap: 12, alignItems: 'center',
                padding: '8px 12px', background: '#0f172a', borderRadius: 6,
                borderLeft: `3px solid ${topicColor[e.topic] || '#64748b'}`,
                fontFamily: 'monospace', fontSize: 12,
              }}>
                <span style={{ color: topicColor[e.topic] || '#64748b', minWidth: 140 }}>{e.topic}</span>
                <span style={{ color: '#475569', minWidth: 80 }}>p={e.partition} o={e.offset}</span>
                <span style={{ color: '#64748b', minWidth: 100, textTransform: 'capitalize' }}>{e.domain}</span>
                <span style={{ color: '#334155', fontSize: 11 }}>{e.requestId?.slice(0, 16)}...</span>
                <span style={{ color: '#1e293b', marginLeft: 'auto', fontSize: 11 }}>
                  {e.timestamp ? new Date(e.timestamp).toLocaleTimeString() : ''}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}

// ─── GraphQL ──────────────────────────────────────────────────────────────────

const PRESET_QUERIES: Record<string, string> = {
  'System Health': `query {
  systemHealth {
    totalRequests
    completedRequests
    avgProcessingMs
    totalAiCost
    totalAiTokens
    domainBreakdown {
      domain
      count
      avgMs
    }
  }
}`,
  'Recent Requests': `query {
  requests(limit: 5) {
    id
    domain
    status
    aiProvider
    aiTokens
    processingMs
  }
}`,
  'Finance Requests': `query {
  requests(domain: "finance") {
    id
    status
    aiExplanation
    processingMs
  }
}`,
}

function GraphQLTab() {
  const [query, setQuery] = useState(PRESET_QUERIES['System Health'])
  const [result, setResult] = useState<unknown>(null)
  const [loading, setLoading] = useState(false)

  const run = async () => {
    setLoading(true)
    try { setResult(await graphqlQuery(query)) } catch (e) { setResult({ error: String(e) }) }
    setLoading(false)
  }

  return (
    <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12, height: '100%' }}>
      <div style={{ display: 'flex', flexDirection: 'column', gap: 10 }}>
        <div style={{ background: '#111827', border: '1px solid #1e293b', borderRadius: 8, padding: 16 }}>
          <h3 style={{ color: '#f1f5f9', margin: '0 0 12px', fontSize: 13 }}>GraphQL Playground</h3>
          <div style={{ display: 'flex', gap: 6, marginBottom: 10, flexWrap: 'wrap' }}>
            {Object.keys(PRESET_QUERIES).map(name => (
              <button key={name} onClick={() => setQuery(PRESET_QUERIES[name])} style={{
                background: '#1e293b', color: '#94a3b8', border: '1px solid #334155',
                borderRadius: 4, padding: '4px 10px', cursor: 'pointer', fontSize: 11,
              }}>{name}</button>
            ))}
          </div>
          <textarea
            value={query}
            onChange={e => setQuery(e.target.value)}
            rows={14}
            style={{
              width: '100%', background: '#0f172a', border: '1px solid #334155',
              borderRadius: 6, color: '#818cf8', padding: '10px 12px',
              fontSize: 12, fontFamily: 'monospace', resize: 'vertical', boxSizing: 'border-box',
            }}
          />
          <button onClick={run} disabled={loading} style={{
            marginTop: 10, background: '#7c3aed', color: '#fff', border: 'none',
            borderRadius: 6, padding: '8px 20px', cursor: 'pointer', fontSize: 13, fontWeight: 600,
          }}>
            {loading ? 'Running...' : '▶ Run Query'}
          </button>
        </div>
      </div>
      <div style={{ background: '#0a0a0a', border: '1px solid #1e293b', borderRadius: 8, padding: 16, overflowY: 'auto' }}>
        <div style={{ color: '#475569', fontSize: 11, marginBottom: 10 }}>Response</div>
        <pre style={{ color: '#4ade80', fontSize: 12, margin: 0, whiteSpace: 'pre-wrap' }}>
          {result ? JSON.stringify(result, null, 2) : 'Run a query to see results...'}
        </pre>
      </div>
    </div>
  )
}

// ─── API Docs ─────────────────────────────────────────────────────────────────

function ApiDocsTab() {
  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100%', gap: 10 }}>
      <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
        <a href={SWAGGER_URL} target="_blank" rel="noreferrer"
          style={{ color: '#64748b', fontSize: 12, textDecoration: 'none' }}>
          Open Swagger in new tab ↗
        </a>
      </div>
      <iframe
        src={SWAGGER_URL}
        style={{ flex: 1, border: 'none', borderRadius: 8, background: '#fff' }}
      />
    </div>
  )
}
