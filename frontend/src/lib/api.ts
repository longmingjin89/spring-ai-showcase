const API = 'http://localhost:8081'

let token: string | null = null
let tokenUserId: string | null = null

export async function getToken(userId = 'demo-user', role = 'USER'): Promise<string> {
  if (token && tokenUserId === userId) return token
  const res = await fetch(`${API}/api/v1/auth/token`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ userId, role }),
  })
  const data = await res.json()
  token = data.token
  tokenUserId = userId
  return token!
}

export async function evaluate(domain: string, userId: string, payload: Record<string, unknown>, useV2 = false) {
  const t = await getToken(userId)
  const correlationId = crypto.randomUUID()
  const version = useV2 ? 'v2' : 'v1'
  const res = await fetch(`${API}/api/${version}/evaluate`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${t}`,
      'X-Correlation-Id': correlationId,
    },
    body: JSON.stringify({ domain, userId, payload }),
  })
  return res.json()
}

export async function getRecent() {
  const t = await getToken()
  const res = await fetch(`${API}/api/v1/requests`, {
    headers: { Authorization: `Bearer ${t}` },
  })
  return res.json()
}

export async function getActuatorHealth() {
  const res = await fetch(`${API}/actuator/health`)
  return res.json()
}

export async function getCircuitBreakerStatus() {
  const res = await fetch(`${API}/actuator/circuitbreakers`)
  return res.json()
}

export async function getStats() {
  const res = await fetch(`${API}/api/v1/events/stats`)
  return res.json()
}

export async function getKafkaEvents() {
  const res = await fetch(`${API}/api/v1/events?limit=30`)
  return res.json()
}

export async function getDlqEvents() {
  const res = await fetch(`${API}/api/v1/events/dlq`)
  return res.json()
}

export async function getMetrics(name: string) {
  const res = await fetch(`${API}/actuator/metrics/${name}`)
  return res.json()
}

export async function setLlmFailure(fail: boolean) {
  const endpoint = fail ? 'llm-failure' : 'llm-restore'
  const res = await fetch(`${API}/api/v1/simulate/${endpoint}`, { method: 'POST' })
  return res.json()
}

export async function resetDemo() {
  const res = await fetch(`${API}/api/v1/simulate/reset`, { method: 'POST' })
  return res.json()
}

export async function graphqlQuery(query: string) {
  const t = await getToken()
  const res = await fetch(`${API}/graphql`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      Authorization: `Bearer ${t}`,
    },
    body: JSON.stringify({ query }),
  })
  return res.json()
}

export function createLogStream(onMessage: (log: LogEntry) => void): EventSource {
  const es = new EventSource(`${API}/api/v1/logs/stream`)
  es.onmessage = (e) => {
    try { onMessage(JSON.parse(e.data)) } catch {}
  }
  es.onerror = () => {
    // reconnect automatically handled by browser
  }
  return es
}

export const SWAGGER_URL  = `${API}/swagger-ui/index.html`
export const GRAPHIQL_URL = `${API}/graphiql?path=/graphql`
export const ZIPKIN_URL   = 'http://localhost:9411'

export interface LogEntry {
  timestamp: string
  category: string
  message: string
  level: 'info' | 'success' | 'warn' | 'error'
}
