export type MonitorType = 'HTTP' | 'TCP'
export type MonitorState = 'UNKNOWN' | 'UP' | 'DOWN' | 'PAUSED'
export type Overall = 'OPERATIONAL' | 'DEGRADED' | 'OUTAGE' | 'UNKNOWN'

export interface DayBar {
  date: string
  uptime: number | null
  checks: number
  incidents: number
}

export interface MonitorStatus {
  name: string
  slug: string
  state: MonitorState
  lastCheckedAt: string | null
  uptime24h: number | null
  uptime30d: number | null
  uptime90d: number | null
  avgLatencyMs24h: number | null
  days: DayBar[]
}

export interface IncidentSummary {
  monitorName: string
  monitorSlug: string
  startedAt: string
  resolvedAt: string | null
  durationSeconds: number
  cause: string | null
}

export interface StatusPage {
  title: string
  overall: Overall
  generatedAt: string
  monitors: MonitorStatus[]
  incidents: IncidentSummary[]
}

export interface RecentCheck {
  at: string
  up: boolean
  latencyMs: number | null
  message: string | null
}

export interface MonitorDetail {
  monitor: MonitorStatus
  recent: RecentCheck[]
  incidents: IncidentSummary[]
}

export interface Monitor {
  id: number
  name: string
  slug: string
  type: MonitorType
  target: string
  intervalSeconds: number
  timeoutMs: number
  expectedStatus: string | null
  keyword: string | null
  failureThreshold: number
  publicVisible: boolean
  enabled: boolean
  state: MonitorState
  consecutiveFailures: number
  lastCheckedAt: string | null
  lastMessage: string | null
  createdAt: string
}

export interface MonitorRequest {
  name: string
  slug?: string | null
  type: MonitorType
  target: string
  intervalSeconds?: number | null
  timeoutMs?: number | null
  expectedStatus?: string | null
  keyword?: string | null
  failureThreshold?: number | null
  publicVisible?: boolean
  enabled?: boolean
}

export interface CheckOutcome {
  up: boolean
  latencyMs: number | null
  statusCode: number | null
  message: string | null
}
