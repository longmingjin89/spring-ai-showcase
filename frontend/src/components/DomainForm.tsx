'use client'
import { useState } from 'react'
import { evaluate } from '@/lib/api'

const domains = ['finance', 'commerce', 'health', 'logistics']

const defaultPayloads: Record<string, Record<string, unknown>> = {
  finance:   { annualIncome: 85000, creditScore: 720, requestedAmount: 25000, employmentYears: 5 },
  commerce:  { category: 'Electronics', browsingHistory: ['laptop', 'wireless mouse', 'monitor'] },
  health:    { age: 45, bmi: 26.5, systolicBp: 130, diastolicBp: 85, cholesterol: 210 },
  logistics: { origin: 'New York', destination: 'Los Angeles', priority: 'Express', weightKg: 5 },
}

interface Props {
  llmBroken: boolean
  onToggleLlm: () => void
  result: Record<string, unknown> | null
  loading: boolean
  onSubmit: (domain: string, userId: string, payload: Record<string, unknown>, useV2: boolean) => void
}

export default function DomainForm({ llmBroken, onToggleLlm, result, loading, onSubmit }: Props) {
  const [domain, setDomain]   = useState('finance')
  const [userId, setUserId]   = useState('demo-user')
  const [useV2,  setUseV2]    = useState(false)
  const [payload, setPayload] = useState(JSON.stringify(defaultPayloads.finance, null, 2))

  const handleDomainChange = (d: string) => {
    setDomain(d)
    setPayload(JSON.stringify(defaultPayloads[d], null, 2))
  }

  const handleSubmit = () => {
    try {
      onSubmit(domain, userId, JSON.parse(payload), useV2)
    } catch {
      onSubmit(domain, userId, {}, useV2)
    }
  }

  return (
    <div style={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      {/* ── Form (fixed, no flex growth) ── */}
      <div style={{
        background: '#111827', border: '1px solid #1e293b',
        borderRadius: 8, padding: 16, flexShrink: 0,
      }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 12 }}>
          <span style={{ color: '#f1f5f9', fontSize: 14, fontWeight: 600 }}>Spring AI Showcase — Playground</span>
          <span style={{ color: '#475569', fontSize: 11 }}>
            {useV2 ? 'API v2' : 'API v1'} · {llmBroken ? '💥 LLM OFF' : '✓ LLM ON'}
          </span>
        </div>

        {/* Domain tabs */}
        <div style={{ display: 'flex', gap: 6, marginBottom: 12 }}>
          {domains.map(d => (
            <button key={d} onClick={() => handleDomainChange(d)} style={{
              padding: '5px 14px', borderRadius: 6, cursor: 'pointer',
              background: domain === d ? '#3b82f6' : '#1e293b',
              color: domain === d ? '#fff' : '#94a3b8',
              border: domain === d ? '1px solid #3b82f6' : '1px solid #334155',
              textTransform: 'capitalize', fontSize: 12, flexShrink: 0,
            }}>{d}</button>
          ))}
        </div>

        {/* User ID */}
        <div style={{ marginBottom: 10 }}>
          <label style={{ color: '#64748b', fontSize: 11 }}>User ID</label>
          <input value={userId} onChange={e => setUserId(e.target.value)} style={{
            display: 'block', width: '100%', background: '#0f172a',
            border: '1px solid #334155', borderRadius: 6, color: '#f1f5f9',
            padding: '6px 10px', marginTop: 3, fontSize: 12, boxSizing: 'border-box',
          }} />
        </div>

        {/* Payload */}
        <div style={{ marginBottom: 12 }}>
          <label style={{ color: '#64748b', fontSize: 11 }}>Payload (JSON)</label>
          <textarea value={payload} onChange={e => setPayload(e.target.value)} rows={5} style={{
            display: 'block', width: '100%', background: '#0f172a',
            border: '1px solid #334155', borderRadius: 6, color: '#f1f5f9',
            padding: '6px 10px', marginTop: 3, fontSize: 11,
            fontFamily: 'monospace', resize: 'none', boxSizing: 'border-box',
          }} />
        </div>

        {/* Buttons */}
        <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
          <button onClick={handleSubmit} disabled={loading} style={{
            background: loading ? '#334155' : useV2 ? '#7c3aed' : '#3b82f6',
            color: '#fff', border: 'none', borderRadius: 6,
            padding: '8px 20px', cursor: loading ? 'not-allowed' : 'pointer',
            fontSize: 13, fontWeight: 600,
          }}>
            {loading ? 'Processing...' : `Submit (${useV2 ? 'v2' : 'v1'})`}
          </button>
          <button onClick={() => setUseV2(!useV2)} style={{
            background: useV2 ? '#2e1065' : '#1e293b',
            color: useV2 ? '#c4b5fd' : '#64748b',
            border: useV2 ? '1px solid #7c3aed' : '1px solid #334155',
            borderRadius: 6, padding: '8px 10px', cursor: 'pointer', fontSize: 12,
          }}>{useV2 ? 'API v2' : 'API v1'}</button>
          <button onClick={onToggleLlm} style={{
            background: llmBroken ? '#7f1d1d' : '#1e293b',
            color: llmBroken ? '#fca5a5' : '#94a3b8',
            border: llmBroken ? '1px solid #ef4444' : '1px solid #334155',
            borderRadius: 6, padding: '8px 10px', cursor: 'pointer', fontSize: 12,
          }}>{llmBroken ? '✓ Restore LLM' : '💥 Break LLM'}</button>
        </div>
      </div>

      {/* ── Result (scrollable, fixed height) ── */}
      <div style={{
        background: '#0f172a', border: '1px solid #1e293b',
        borderRadius: 8, marginTop: 10,
        flex: 1, overflowY: 'auto', minHeight: 0,
      }}>
        {!result && !loading && (
          <div style={{ color: '#334155', fontSize: 12, padding: 16, fontFamily: 'monospace' }}>
            Submit a request to see results...
          </div>
        )}
        {loading && (
          <div style={{ color: '#475569', fontSize: 12, padding: 16 }}>
            <span style={{ color: '#3b82f6' }}>⟳</span> Processing request...
          </div>
        )}
        {result && !loading && <ResultDisplay result={result} />}
      </div>
    </div>
  )
}

function ResultDisplay({ result }: { result: Record<string, unknown> }) {
  const { aiExplanation, aiProvider, aiTokens, aiCostUsd, processingMs, status, ...rest } = result as any
  const isError = !!result.error

  return (
    <div style={{ padding: 14, display: 'flex', flexDirection: 'column', gap: 10 }}>
      {/* Status bar */}
      <div style={{
        background: isError ? '#2d1515' : status === 'COMPLETED' ? '#052e16' : '#1e293b',
        border: `1px solid ${isError ? '#7f1d1d' : status === 'COMPLETED' ? '#166534' : '#334155'}`,
        borderRadius: 6, padding: '8px 12px',
        display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap',
      }}>
        <span style={{ color: isError ? '#f87171' : '#4ade80', fontSize: 13, fontWeight: 600 }}>
          {isError ? 'ERROR' : status}
        </span>
        {processingMs && <span style={{ color: '#475569', fontSize: 12 }}>{processingMs}ms</span>}
        {aiProvider && (
          <span style={{
            color: aiProvider === 'fallback' ? '#fbbf24' : '#64748b', fontSize: 11,
          }}>via {aiProvider}</span>
        )}
        {aiTokens && <span style={{ color: '#334155', fontSize: 11 }}>{aiTokens} tokens · ${Number(aiCostUsd).toFixed(4)}</span>}
        {/* Idempotency badge — shown when result is cached (processingMs very low) */}
        {processingMs && processingMs < 50 && aiProvider !== 'fallback' && (
          <span style={{
            background: '#1e3a5f', color: '#38bdf8',
            border: '1px solid #0ea5e9', borderRadius: 4,
            padding: '1px 8px', fontSize: 10, fontWeight: 600,
          }}>
            ⚡ CACHED (idempotent)
          </span>
        )}
      </div>

      {/* Domain result */}
      {rest.result && (
        <div style={{ background: '#0a0a0a', borderRadius: 6, padding: 10 }}>
          <div style={{ color: '#475569', fontSize: 10, marginBottom: 6 }}>DOMAIN RESULT</div>
          <pre style={{ color: '#94a3b8', fontSize: 12, margin: 0, whiteSpace: 'pre-wrap' }}>
            {JSON.stringify(rest.result, null, 2)}
          </pre>
        </div>
      )}

      {/* AI explanation */}
      {aiExplanation && (
        <div style={{
          background: '#0c0a1e', border: '1px solid #312e81',
          borderRadius: 6, padding: 12,
        }}>
          <div style={{ color: '#818cf8', fontSize: 10, marginBottom: 6 }}>AI EXPLANATION (OpenAI gpt-4o)</div>
          <p style={{ color: '#c7d2fe', fontSize: 13, margin: 0, lineHeight: 1.6 }}>
            {aiExplanation}
          </p>
        </div>
      )}

      {result.error && (
        <div style={{ color: '#f87171', fontSize: 12, fontFamily: 'monospace' }}>
          {String(result.error)}
        </div>
      )}
    </div>
  )
}
