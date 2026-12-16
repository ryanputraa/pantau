import type { MonitorState, Overall } from './types'

/** 0.99987 → "99.98%". Truncates, so a monitor that missed one check never shows 100%. */
export function percent(value: number | null | undefined): string {
  if (value == null) return '–'
  if (value >= 1) return '100%'
  // The nudge stops binary rounding from turning 0.29 into 28.99%; the cap keeps 99.999...% from showing as 100.00%.
  const hundredths = Math.min(9999, Math.floor(value * 10000 + 1e-9))
  return `${(hundredths / 100).toFixed(2)}%`
}

export function duration(seconds: number): string {
  if (seconds < 60) return `${seconds}s`
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes}m`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return minutes % 60 ? `${hours}h ${minutes % 60}m` : `${hours}h`
  const days = Math.floor(hours / 24)
  return hours % 24 ? `${days}d ${hours % 24}h` : `${days}d`
}

export function timeAgo(iso: string | null, now: Date = new Date()): string {
  if (!iso) return 'never'
  const seconds = Math.max(0, Math.round((now.getTime() - new Date(iso).getTime()) / 1000))
  if (seconds < 5) return 'just now'
  return `${duration(seconds)} ago`
}

export type Tone = 'good' | 'warn' | 'bad' | 'none'

/** Color for one day's bar: green at 99.9% and up, amber down to 99%, red below. */
export function barTone(uptime: number | null): Tone {
  if (uptime == null) return 'none'
  if (uptime >= 0.999) return 'good'
  if (uptime >= 0.99) return 'warn'
  return 'bad'
}

export function stateTone(state: MonitorState): Tone {
  switch (state) {
    case 'UP':
      return 'good'
    case 'DOWN':
      return 'bad'
    default:
      return 'none'
  }
}

export const overallText: Record<Overall, string> = {
  OPERATIONAL: 'All systems operational',
  DEGRADED: 'Some systems are down',
  OUTAGE: 'Major outage',
  UNKNOWN: 'Waiting for the first checks',
}

export const stateText: Record<MonitorState, string> = {
  UP: 'Up',
  DOWN: 'Down',
  UNKNOWN: 'Pending',
  PAUSED: 'Paused',
}

export function dateLabel(iso: string): string {
  return new Date(`${iso}T00:00:00`).toLocaleDateString(undefined, { day: 'numeric', month: 'short', year: 'numeric' })
}

export function dateTime(iso: string): string {
  return new Date(iso).toLocaleString(undefined, { dateStyle: 'medium', timeStyle: 'short' })
}
