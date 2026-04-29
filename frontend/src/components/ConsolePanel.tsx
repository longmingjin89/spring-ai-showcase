'use client'
import { useEffect, useRef, useState } from 'react'
import { LogEntry } from '@/lib/api'

interface Props {
  logs: LogEntry[]
  onClear: () => void
}

const levelColor: Record<string, string> = {
  info:    '#94a3b8',
  success: '#4ade80',
  warn:    '#fbbf24',
  error:   '#f87171',
}

const categoryColor: Record<string, string> = {
  'AI REQUEST':    '#818cf8',
  'AI RESPONSE':   '#818cf8',
  'KAFKA':         '#c084fc',
  'KAFKA CONSUMER':'#c084fc',
  'DATABASE':      '#38bdf8',
  'AUTH':          '#fb923c',
  'REQUEST IN':    '#64748b',
  'RESPONSE OUT':  '#4ade80',
  'FALLBACK':      '#fbbf24',
  '⚠ LLM FAILURE': '#f87171',
  'SIMULATION':    '#f87171',
  'IDEMPOTENT':    '#64748b',
  'DB CIRCUIT':    '#f87171',
}

export default function ConsolePanel({ logs, onClear }: Props) {
  const scrollRef  = useRef<HTMLDivElement>(null)
  const bottomRef  = useRef<HTMLDivElement>(null)
  const [autoScroll, setAutoScroll] = useState(true)

  // Auto-scroll to bottom when new logs arrive (only if autoScroll is on)
  useEffect(() => {
    if (autoScroll) {
      bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
    }
  }, [logs, autoScroll])

  // Detect manual scroll — if user scrolls up, pause auto-scroll
  const handleScroll = () => {
    const el = scrollRef.current
    if (!el) return
    const atBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 40
    setAutoScroll(atBottom)
  }

  const handleClear = () => {
    setAutoScroll(true)
    onClear()
  }

  return (
    <div style={{
      background: '#0a0a0a',
      border: '1px solid #1e293b',
      borderRadius: 8,
      display: 'flex',
      flexDirection: 'column',
      height: '100%',
      fontFamily: 'monospace',
    }}>
      {/* Title bar */}
      <div style={{
        display: 'flex', justifyContent: 'space-between', alignItems: 'center',
        padding: '8px 16px', borderBottom: '1px solid #1e293b',
        background: '#111827', borderRadius: '8px 8px 0 0', flexShrink: 0,
      }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
          <span style={{ color: '#ef4444', fontSize: 10 }}>●</span>
          <span style={{ color: '#f59e0b', fontSize: 10 }}>●</span>
          <span style={{ color: '#22c55e', fontSize: 10 }}>●</span>
          <span style={{ color: '#64748b', fontSize: 12, marginLeft: 8 }}>● Live System Log</span>
          {!autoScroll && (
            <span
              onClick={() => {
                setAutoScroll(true)
                bottomRef.current?.scrollIntoView({ behavior: 'smooth' })
              }}
              style={{
                color: '#fbbf24', fontSize: 10, cursor: 'pointer',
                marginLeft: 8, border: '1px solid #78350f',
                padding: '1px 6px', borderRadius: 3,
              }}
            >
              ↓ scroll paused — click to resume
            </span>
          )}
        </div>
        <div style={{ display: 'flex', gap: 6, alignItems: 'center' }}>
          <span style={{ color: '#334155', fontSize: 10 }}>{logs.length} lines</span>
          <button onClick={handleClear} style={{
            background: 'none', border: '1px solid #334155',
            color: '#64748b', padding: '2px 8px', borderRadius: 4,
            cursor: 'pointer', fontSize: 11,
          }}>Clear</button>
        </div>
      </div>

      {/* Log lines — scrollable */}
      <div
        ref={scrollRef}
        onScroll={handleScroll}
        style={{
          flex: 1,
          overflowY: 'scroll',
          padding: '10px 14px',
          display: 'flex',
          flexDirection: 'column',
          gap: 3,
        }}
      >
        {logs.length === 0 && (
          <span style={{ color: '#334155', fontSize: 12 }}>Waiting for request...</span>
        )}
        {logs.map((log, i) => (
          <div key={i} style={{ display: 'flex', gap: 8, fontSize: 12, lineHeight: '1.5' }}>
            <span style={{ color: '#334155', flexShrink: 0, userSelect: 'none' }}>
              [{log.timestamp}]
            </span>
            <span style={{
              color: categoryColor[log.category] || '#94a3b8',
              flexShrink: 0, minWidth: 150,
            }}>
              {log.category}
            </span>
            <span style={{ color: levelColor[log.level] || '#94a3b8', wordBreak: 'break-all' }}>
              {log.message}
            </span>
          </div>
        ))}
        <div ref={bottomRef} />
      </div>
    </div>
  )
}
