import { describe, expect, it } from 'vitest'
import { barTone, duration, percent, stateTone, timeAgo } from '../lib/format'

describe('percent', () => {
  it('truncates so missed checks never round up to 100%', () => {
    expect(percent(1)).toBe('100%')
    expect(percent(0.99999)).toBe('99.99%')
    expect(percent(0.9)).toBe('90.00%')
    expect(percent(null)).toBe('–')
  })

  it('is not thrown off by binary rounding', () => {
    expect(percent(0.29)).toBe('29.00%')
    expect(percent(0.57)).toBe('57.00%')
    expect(percent(1 - 1e-12)).toBe('99.99%')
    expect(percent(0)).toBe('0.00%')
  })
})

describe('duration', () => {
  it('uses the two largest units', () => {
    expect(duration(42)).toBe('42s')
    expect(duration(600)).toBe('10m')
    expect(duration(3600)).toBe('1h')
    expect(duration(5400)).toBe('1h 30m')
    expect(duration(90000)).toBe('1d 1h')
    expect(duration(172800)).toBe('2d')
  })
})

describe('timeAgo', () => {
  const now = new Date('2026-03-10T03:00:00Z')
  it('describes how long ago a check ran', () => {
    expect(timeAgo(null, now)).toBe('never')
    expect(timeAgo('2026-03-10T02:59:58Z', now)).toBe('just now')
    expect(timeAgo('2026-03-10T02:58:00Z', now)).toBe('2m ago')
  })
})

describe('tones', () => {
  it('colors bars by uptime', () => {
    expect(barTone(null)).toBe('none')
    expect(barTone(1)).toBe('good')
    expect(barTone(0.995)).toBe('warn')
    expect(barTone(0.9)).toBe('bad')
  })
  it('colors states', () => {
    expect(stateTone('UP')).toBe('good')
    expect(stateTone('DOWN')).toBe('bad')
    expect(stateTone('PAUSED')).toBe('none')
  })
})
